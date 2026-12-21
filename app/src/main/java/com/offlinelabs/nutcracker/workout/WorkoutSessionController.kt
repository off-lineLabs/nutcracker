package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.workout.resolveAlternative
import com.offlinelabs.nutcracker.util.logger.AppLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** One-off cues for the UI/service (sound and vibration are played by a later group). */
sealed interface WorkoutAlert {
    /** The rest countdown reached 0 (auto-started or now in extra rest). */
    data object RestOver : WorkoutAlert
}

sealed interface WorkoutStartResult {
    data class Started(val state: WorkoutState) : WorkoutStartResult

    /** A session is already active (possibly of another routine); nothing was started. */
    data class AlreadyActive(val state: WorkoutState) : WorkoutStartResult

    data class Failed(val reason: Reason) : WorkoutStartResult {
        enum class Reason { ROUTINE_NOT_FOUND, NO_EXERCISES, ERROR }
    }
}

/**
 * Runs the workout: one app-wide instance (FoodLogApplication.workoutSessionController). It feeds
 * events to [WorkoutEngine], performs the effects (DB writes, the rest timer, alerts, settings),
 * exposes the result as [state] and rebuilds an active session after process death ([restore]).
 *
 * Threading: everything goes through one command channel processed in order by a single coroutine
 * on [scope] (Dispatchers.Default by default); Room runs the queries on its own executors. The
 * event functions never block and can be called from the main thread; events are timestamped
 * when called. DB errors are logged and never crash the app (the in-memory state still moves on).
 */
class WorkoutSessionController(
    private val store: WorkoutStore,
    private val prefs: WorkoutPrefs,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    /**
     * Plays the rest-over alert (vibration/beep). Called right here when the rest runs out, so the
     * alert doesn't depend on the timer service being up.
     */
    private val playRestOverAlert: () -> Unit = {}
) {
    private val _state = MutableStateFlow<WorkoutState?>(null)

    /** The running workout; null when there's no active session. */
    val state: StateFlow<WorkoutState?> = _state.asStateFlow()

    private val _restored = MutableStateFlow(false)

    /**
     * True once [restore] has completed (successfully or not). Until then a null [state] may just
     * mean "not rebuilt yet" after process death, not "no session".
     */
    val restored: StateFlow<Boolean> = _restored.asStateFlow()

    private val _alerts = MutableSharedFlow<WorkoutAlert>(extraBufferCapacity = 16)
    val alerts: SharedFlow<WorkoutAlert> = _alerts.asSharedFlow()

    private sealed interface Command {
        data class Event(val event: WorkoutEvent, val at: Long) : Command
        data class TimerFired(val at: Long) : Command
        data class Start(val routineId: Long, val result: CompletableDeferred<WorkoutStartResult>) : Command
        data class Finish(val at: Long, val done: CompletableDeferred<Unit>) : Command
        data class Restore(val done: CompletableDeferred<Unit>) : Command

        /** Replace the current exercise with [exerciseId], or (null) toggle its alternative / swap back. */
        data class Replace(val exerciseId: Long?, val at: Long) : Command
        data object SessionMaybeGone : Command
        /** The visible exercises changed: refresh the items' display fields. */
        data class ExercisesChanged(val exercises: List<Exercise>) : Command
        data class Sync(val done: CompletableDeferred<Unit>) : Command
    }

    private val commands = Channel<Command>(Channel.UNLIMITED)

    /** Only touched by the command coroutine. */
    private var timerJob: Job? = null

    init {
        scope.launch {
            for (command in commands) {
                try {
                    process(command)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    AppLogger.exception(TAG, "Workout command failed: $command", e)
                    when (command) {
                        is Command.Start -> command.result.complete(WorkoutStartResult.Failed(WorkoutStartResult.Failed.Reason.ERROR))
                        is Command.Finish -> command.done.complete(Unit)
                        is Command.Restore -> command.done.complete(Unit)
                        is Command.Sync -> command.done.complete(Unit)
                        else -> Unit
                    }
                }
            }
        }
        // The active session can vanish behind our back (REPLACE import wipes the tables)
        scope.launch {
            try {
                store.observeActiveSession().collect { session ->
                    val current = _state.value
                    if (current != null && session?.id != current.sessionId) commands.trySend(Command.SessionMaybeGone)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.exception(TAG, "Observing the active workout session failed", e)
            }
        }
        // Exercise edits during a session (RIR, rest, notes, names, alternative...) reach the items
        scope.launch {
            try {
                store.observeExercises().collect { commands.trySend(Command.ExercisesChanged(it)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.exception(TAG, "Observing the exercises failed", e)
            }
        }
    }

    // ----- Public API -----

    /**
     * Starts a workout of [routineId] at its first remaining exercise (sets already ticked today
     * under the routine count as done). Does nothing if a session is already active.
     */
    suspend fun start(routineId: Long): WorkoutStartResult {
        val result = CompletableDeferred<WorkoutStartResult>()
        commands.send(Command.Start(routineId, result))
        return result.await()
    }

    /** Whether [routineId] exists and has at least one visible exercise, i.e. [start] would not fail on it. */
    suspend fun canStart(routineId: Long): Boolean =
        store.getRoutine(routineId) != null && store.getRoutineExercises(routineId).isNotEmpty()

    fun done() = send(WorkoutEvent.Done)
    fun startNow() = send(WorkoutEvent.StartNow)
    /** Freezes the set/rest/workout clocks until [resume] (persisted, so it survives process death). */
    fun pause() = send(WorkoutEvent.Pause)
    fun resume() = send(WorkoutEvent.Resume)
    /** Sets the last done set's reps (minutes for cardio) / weight in kg; null keeps one. Updates the stored set. */
    fun editLastDone(reps: Int?, weight: Double?) = send(WorkoutEvent.EditLastDone(reps, weight))
    /** Steps the last done set's values, resolved in the event loop so fast taps add up. */
    fun adjustLastDone(repsDelta: Int = 0, weightDelta: Double = 0.0) = send(WorkoutEvent.AdjustLastDone(repsDelta, weightDelta))
    fun adjustRest(deltaSeconds: Int) = send(WorkoutEvent.AdjustRest(deltaSeconds))
    fun setRest(seconds: Int) = send(WorkoutEvent.SetRest(seconds))
    fun editCurrent(reps: Int?, weight: Double?) = send(WorkoutEvent.EditCurrent(reps, weight))
    /** Steps the shown reps (minutes for cardio) / weight, resolved in the event loop so fast taps add up. */
    fun adjustCurrent(repsDelta: Int = 0, weightDelta: Double = 0.0) = send(WorkoutEvent.AdjustCurrent(repsDelta, weightDelta))
    /** Goes to the item of slot [slotExerciseId] ([WorkoutItem.slotExerciseId]). */
    fun jumpTo(slotExerciseId: Long) = send(WorkoutEvent.JumpTo(slotExerciseId))
    fun skip() = send(WorkoutEvent.Skip)
    fun setAutoStart(enabled: Boolean) = send(WorkoutEvent.SetAutoStart(enabled))

    /**
     * For this session only: swaps the current exercise for its alternative
     * ([WorkoutItem.alternativeExerciseId]), or back to the slot's own exercise when it is already
     * swapped ([WorkoutItem.isSwapped]). Does nothing without either (or while paused / complete).
     */
    fun swapToAlternative() {
        commands.trySend(Command.Replace(null, clock()))
    }

    /**
     * For this session only: does [exerciseId] instead of the current exercise (in ACTIVE a new set
     * of it starts now; in REST the rest goes on). [exerciseId] should come from
     * [replacementCandidates]; one already used by another item of the session is ignored. The
     * slot's own exercise swaps back.
     */
    fun replaceCurrent(exerciseId: Long) {
        commands.trySend(Command.Replace(exerciseId, clock()))
    }

    /**
     * What [replaceCurrent] can swap in: the visible exercises available at the session's gym
     * (shared, or of that gym), without any exercise the session already uses (as a routine slot or
     * as the exercise done in one). Empty without a session.
     */
    suspend fun replacementCandidates(): List<Exercise> {
        val s = _state.value ?: return emptyList()
        val used = s.usedExerciseIds
        val all = store.getVisibleExercises()
        // Same rule as the alternative (resolveAlternative): the slot exercise's gym, else the session's
        val slotGym = s.currentItem?.let { item -> all.firstOrNull { it.id == item.slotExerciseId }?.gymId }
        val gym = slotGym ?: s.gymId
        return all.filter { e ->
            e.id !in used && (e.gymId == null || gym == null || e.gymId == gym)
        }
    }

    /** Closes the open phase (FINISH) and finishes the session; done sets stay checked in. */
    suspend fun finish() {
        val done = CompletableDeferred<Unit>()
        commands.send(Command.Finish(clock(), done))
        done.await()
    }

    /** Rebuilds the active session from the DB (after process death); no-op without one. */
    suspend fun restore() {
        val done = CompletableDeferred<Unit>()
        try {
            commands.send(Command.Restore(done))
            done.await()
        } finally {
            _restored.value = true
        }
    }

    /** Waits until every command sent so far is processed (tests). */
    internal suspend fun awaitIdle() {
        val done = CompletableDeferred<Unit>()
        commands.send(Command.Sync(done))
        done.await()
    }

    /** Stops the controller's coroutines (tests). */
    internal fun close() {
        commands.close()
        scope.cancel()
    }

    private fun send(event: WorkoutEvent) {
        commands.trySend(Command.Event(event, clock()))
    }

    // ----- Command processing (single coroutine) -----

    private suspend fun process(command: Command) {
        when (command) {
            is Command.Event -> {
                val s = _state.value ?: return
                apply(WorkoutEngine.reduce(s, command.event, command.at))
            }
            is Command.TimerFired -> {
                val s = _state.value ?: return
                // A stale timer (the rest changed, ended or was paused since it was scheduled) is ignored
                if (s.phase != WorkoutPhaseKind.REST || s.isExtraRest || s.isPaused || s.restOverAt != command.at) return
                apply(WorkoutEngine.reduce(s, WorkoutEvent.RestTimeout, maxOf(clock(), command.at)))
            }
            is Command.Start -> command.result.complete(doStart(command.routineId))
            is Command.Finish -> {
                doFinish(command.at)
                command.done.complete(Unit)
            }
            is Command.Restore -> {
                doRestore()
                command.done.complete(Unit)
            }
            is Command.Replace -> doReplace(command.exerciseId, command.at)
            Command.SessionMaybeGone -> {
                val s = _state.value ?: return
                if (store.getActiveSession()?.id != s.sessionId) {
                    AppLogger.i(TAG, "Active workout session ${s.sessionId} disappeared; dropping it")
                    cancelTimer()
                    _state.value = null
                }
            }
            is Command.ExercisesChanged -> {
                val s = _state.value ?: return
                val updates = refreshesFor(s, command.exercises)
                if (updates.isNotEmpty()) apply(WorkoutEngine.reduce(s, WorkoutEvent.RefreshItems(updates), clock()))
            }
            is Command.Sync -> command.done.complete(Unit)
        }
    }

    /**
     * What each item shows now, from the visible [exercises]: the exercise being done (name, notes,
     * RIR, rest, pictures, instructions, kcal) and its slot (name, alternative, resolved like at the
     * start). An exercise that is gone (deleted/hidden) leaves its part of the item as it is.
     */
    private fun refreshesFor(s: WorkoutState, exercises: List<Exercise>): List<ItemRefresh> {
        val visible = exercises.associateBy { it.id }
        return s.items.mapNotNull { item ->
            val doing = visible[item.exerciseId] ?: return@mapNotNull null
            val slot = visible[item.slotExerciseId]
            val alternative = slot?.let { resolveAlternative(it, visible, s.gymId) }
            ItemRefresh(
                slotExerciseId = item.slotExerciseId,
                exerciseId = item.exerciseId,
                name = doing.name,
                imagePaths = doing.imagePaths,
                instructions = doing.instructions,
                kcalPerUnit = doing.kcalBurnedPerUnit ?: 0.0,
                restSeconds = doing.restSeconds,
                rirTarget = doing.rirTarget,
                notes = doing.notes,
                updatesSlot = slot != null,
                slotName = slot?.name ?: item.slotName,
                slotAlternativeId = alternative?.id,
                slotAlternativeName = alternative?.name
            )
        }
    }

    private suspend fun doStart(routineId: Long): WorkoutStartResult {
        _state.value?.let { return WorkoutStartResult.AlreadyActive(it) }
        if (store.getActiveSession() != null) {
            doRestore()
            return _state.value?.let { WorkoutStartResult.AlreadyActive(it) }
                ?: WorkoutStartResult.Failed(WorkoutStartResult.Failed.Reason.ERROR)
        }
        val routine = store.getRoutine(routineId)
            ?: return WorkoutStartResult.Failed(WorkoutStartResult.Failed.Reason.ROUTINE_NOT_FOUND)
        val exercises = store.getRoutineExercises(routineId)
        if (exercises.isEmpty()) return WorkoutStartResult.Failed(WorkoutStartResult.Failed.Reason.NO_EXERCISES)

        val now = clock()
        val z = zone()
        val today = localDateString(now, z)
        val logs = store.getRoutineLogs(routineId, listOf(today))
        // A slot with a stand-in checked in today (Exercise tab) starts swapped to it
        val standIns = standInsBySlot(exercises.map { it.id }, logs.map { it.log })
        val items = buildItems(exercises, standIns, routine.gymId, today)
        val withDone = attachDoneSets(items, routineSetsBySlot(items, logs), z)
        val offsetMinutes = z.rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds / 60
        val session = store.startSession(routineId, routine.gymId, now, offsetMinutes, currentExerciseId = null)
        val base = WorkoutState(
            sessionId = session.id,
            routineId = routineId,
            routineName = routine.name,
            gymId = routine.gymId,
            sessionStartedAt = now,
            items = withDone,
            currentIndex = -1,
            phase = WorkoutPhaseKind.COMPLETE,
            phaseStartedAt = now,
            settings = currentSettings()
        )
        apply(WorkoutEngine.begin(base, now))
        AppLogger.i(TAG, "Workout ${session.id} started for routine $routineId")
        return WorkoutStartResult.Started(_state.value ?: base)
    }

    private suspend fun doFinish(at: Long) {
        val s = _state.value
        if (s != null) {
            apply(WorkoutEngine.reduce(s, WorkoutEvent.Finish, at))
        } else {
            // No state (e.g. restore failed): still close a lingering active session
            store.getActiveSession()?.let { store.finishSession(it.id, at) }
        }
    }

    private suspend fun doRestore() {
        if (_state.value != null) return
        val session = store.getActiveSession() ?: return
        val now = clock()
        val z = zone()
        val startDate = sessionStartDate(session)
        val routine = store.getRoutine(session.routineId)
        val items = buildItems(store.getRoutineExercises(session.routineId), session.swapMap(), session.gymId, startDate)
        val dates = listOf(startDate, localDateString(now, z)).distinct()
        val sets = routineSetsBySlot(items, store.getRoutineLogs(session.routineId, dates))
        val transition = rebuildState(
            session, routine?.name.orEmpty(), store.getPhases(session.id), items, sets, currentSettings(), now, z
        )
        apply(transition)
        AppLogger.i(TAG, "Workout ${session.id} restored (${transition.state.phase})")
    }

    /**
     * The items of routine slots [slots] (no done sets): each slot does its own exercise, or the one
     * [swaps] puts in it (when that still exists), with its alternative resolved at [gymId].
     */
    private suspend fun buildItems(
        slots: List<Exercise>,
        swaps: Map<Long, Long>,
        gymId: Long?,
        prefillBeforeDate: String
    ): List<WorkoutItem> {
        val visible = store.getVisibleExercises().associateBy { it.id }
        val items = slots.map { slot ->
            val alternative = resolveAlternative(slot, visible, gymId)
            val doing = swaps[slot.id]?.takeIf { it != slot.id }?.let { visible[it] ?: store.getExercise(it) } ?: slot
            buildWorkoutItem(doing, store.getLastSessionSets(doing.id, prefillBeforeDate), slot, alternative)
        }
        return withSessionAlternatives(items)
    }

    /**
     * Swaps the current item for [exerciseId] (null: its alternative, or back to the slot's own
     * exercise when swapped): builds the item (prefill, and its sets already done in this slot) and
     * feeds [WorkoutEvent.ReplaceCurrent] to the engine.
     */
    private suspend fun doReplace(exerciseId: Long?, at: Long) {
        val s = _state.value ?: return
        if (s.isPaused) return
        val current = s.currentItem ?: return
        val targetId = exerciseId
            ?: (if (current.isSwapped) current.slotExerciseId else current.alternativeExerciseId)
            ?: return
        if (targetId == current.exerciseId) return
        val swappingBack = targetId == current.slotExerciseId
        if (!swappingBack && targetId in s.usedExerciseIds) return
        val exercise = store.getExercise(targetId) ?: return
        if (!swappingBack && !exercise.isVisible) return

        val z = zone()
        val startDate = store.getActiveSession()?.takeIf { it.id == s.sessionId }?.let { sessionStartDate(it) }
            ?: localDateString(s.sessionStartedAt, z)
        val built = buildWorkoutItem(exercise, store.getLastSessionSets(targetId, startDate)).inSlotOf(current)
        val dates = listOf(startDate, localDateString(at, z)).distinct()
        val logs = store.getRoutineLogs(s.routineId, dates)
        val item = attachDoneSets(listOf(built), routineSetsBySlot(listOf(built), logs), z).single()
        // Nothing else touched the state meanwhile: only this coroutine changes it
        apply(WorkoutEngine.reduce(s, WorkoutEvent.ReplaceCurrent(item), at))
    }

    private fun currentSettings() = WorkoutRuntimeSettings(prefs.restSeconds, prefs.autoStart)

    // ----- Effects -----

    /** Publishes [transition]'s state, then performs its effects in order; each failure is logged and skipped. */
    private suspend fun apply(transition: Transition) {
        var state: WorkoutState? = transition.state
        val sessionId = transition.state.sessionId
        if (transition.effects.none { it is WorkoutEffect.FinishSession }) _state.value = state
        var checkedInSetId: Long? = null
        for (effect in transition.effects) {
            try {
                when (effect) {
                    is WorkoutEffect.CheckInSet -> {
                        checkedInSetId = null
                        val stored = checkIn(transition.state, effect)
                        if (stored != null) {
                            checkedInSetId = stored.setId
                            state = state?.withCheckedInSet(effect.slotExerciseId, effect.setIndex, stored.setIndex, stored.setId)
                        }
                    }
                    is WorkoutEffect.ClosePhase -> store.closeOpenPhase(
                        sessionId, effect.endedAt, effect.reason, if (effect.attachCheckedInSet) checkedInSetId else null
                    )
                    is WorkoutEffect.OpenPhase -> store.insertPhase(
                        WorkoutPhase(
                            sessionId = sessionId,
                            type = effect.type,
                            exerciseId = effect.exerciseId,
                            setIndex = effect.setIndex,
                            startedAt = effect.startedAt,
                            plannedSeconds = effect.plannedSeconds
                        )
                    )
                    is WorkoutEffect.OpenPause -> store.insertPhase(
                        WorkoutPhase(
                            sessionId = sessionId,
                            type = WorkoutPhase.TYPE_PAUSE,
                            exerciseId = effect.exerciseId,
                            setIndex = effect.setIndex,
                            startedAt = effect.at
                        )
                    )
                    is WorkoutEffect.ClosePause -> store.closeOpenPause(sessionId, effect.endedAt, effect.reason)
                    is WorkoutEffect.UpdateDoneSet -> updateDoneSet(transition.state, effect)
                    is WorkoutEffect.UpdateSession -> store.updateSessionPointer(sessionId, effect.currentExerciseId, effect.skippedIds)
                    is WorkoutEffect.UpdateSwaps -> store.updateSessionSwaps(sessionId, effect.swaps)
                    is WorkoutEffect.UpdateRestPlanned -> store.setOpenRestPlanned(sessionId, effect.seconds)
                    is WorkoutEffect.ScheduleRestTimeout -> scheduleTimer(effect.at)
                    WorkoutEffect.CancelRestTimeout -> cancelTimer()
                    WorkoutEffect.PlayRestOverAlert -> {
                        AppLogger.i(TAG, "Rest over: playing the alert")
                        _alerts.tryEmit(WorkoutAlert.RestOver)
                        playRestOverAlert()
                    }
                    WorkoutEffect.SessionCompleted -> AppLogger.i(TAG, "Workout $sessionId complete")
                    is WorkoutEffect.PersistRestSeconds -> prefs.restSeconds = effect.seconds
                    is WorkoutEffect.PersistAutoStart -> prefs.autoStart = effect.enabled
                    is WorkoutEffect.FinishSession -> {
                        cancelTimer()
                        state = null
                        store.finishSession(sessionId, effect.at)
                        AppLogger.i(TAG, "Workout $sessionId finished")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AppLogger.exception(TAG, "Workout effect failed: $effect", e)
            }
        }
        _state.value = state
    }

    private data class StoredSet(val setIndex: Int, val setId: Long?)

    /**
     * Stores a Done set in today's log of the exercise in its routine slot (or a new one), with the
     * kcal the Exercise tab would give it. A stand-in's log names the slot it stands in for
     * ([ExerciseLog.routineSlotExerciseId]), so the Exercise tab counts the slot done. Never
     * overwrites a set: if the log already has [WorkoutEffect.CheckInSet.setIndex] (ticked
     * elsewhere meanwhile), the set goes after its last one.
     */
    private suspend fun checkIn(state: WorkoutState, effect: WorkoutEffect.CheckInSet): StoredSet? {
        val item = state.items.firstOrNull { it.slotExerciseId == effect.slotExerciseId && it.exerciseId == effect.exerciseId }
            ?: return null
        val z = zone()
        val date = localDateString(effect.at, z)
        val stamp = localDateTimeString(effect.at, z)
        val sessionLog = store.getRoutineLogs(state.routineId, listOf(date))
            .filter { isLogOfItem(it.log, item) }
            .maxWithOrNull(compareBy({ it.log.logDateTime }, { it.log.id }))
        val existing = sessionLog?.sets.orEmpty()
        val used = existing.mapTo(HashSet()) { it.setIndex }
        val setIndex = if (effect.setIndex in used) used.max() + 1 else effect.setIndex
        val newSet = ExerciseSet(logId = 0, setIndex = setIndex, weight = effect.weight, reps = effect.reps, completedAt = stamp)
        val kcalPerSet = workoutKcalPerSet(item.type, item.kcalPerUnit, (existing + newSet).map { it.reps })
        val newLog = ExerciseLog(
            exerciseId = effect.exerciseId,
            logDate = date,
            logDateTime = stamp,
            weight = effect.weight,
            reps = effect.reps,
            sets = 1,
            caloriesBurned = 0.0, // recomputed from the sets by checkInSets
            routineId = state.routineId,
            routineSlotExerciseId = effect.slotExerciseId.takeIf { it != effect.exerciseId }
        )
        val logId = store.checkInSets(sessionLog?.log?.id, newLog, listOf(newSet), kcalPerSet)
        val setId = store.getSetsForLog(logId).firstOrNull { it.setIndex == setIndex }?.id
        return StoredSet(setIndex, setId)
    }

    /**
     * Writes the new values of a done set to its row (same id, so its phase still points at it) and
     * recomputes its log's kcal the way [checkIn] does, from all the log's sets with the new reps.
     */
    private suspend fun updateDoneSet(state: WorkoutState, effect: WorkoutEffect.UpdateDoneSet) {
        val setId = effect.setId ?: run {
            AppLogger.w(TAG, "Done set ${effect.exerciseId}/${effect.setIndex} was never stored; not updating it")
            return
        }
        val item = state.items.firstOrNull { it.slotExerciseId == effect.slotExerciseId && it.exerciseId == effect.exerciseId }
            ?: return
        val stored = store.getSet(setId) ?: return
        val reps = store.getSetsForLog(stored.logId).map { if (it.id == setId) effect.reps else it.reps }
        val kcalPerSet = workoutKcalPerSet(item.type, item.kcalPerUnit, reps)
        store.updateSet(setId, effect.reps, effect.weight, kcalPerSet)
    }

    private fun scheduleTimer(at: Long) {
        timerJob?.cancel()
        timerJob = scope.launch {
            val wait = at - clock()
            if (wait > 0) sleep(wait)
            commands.send(Command.TimerFired(at))
        }
    }

    private fun cancelTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private companion object {
        const val TAG = "WorkoutSession"
    }
}
