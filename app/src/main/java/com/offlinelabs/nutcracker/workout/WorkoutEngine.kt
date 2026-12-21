package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.workout.WorkoutSettingsDefaults

/**
 * Something the user (or the rest timer) did.
 *
 * While paused ([WorkoutState.isPaused]) only [Resume], [Finish], the value edits ([EditCurrent],
 * [AdjustCurrent], [EditLastDone], [AdjustLastDone]) and the settings ([AdjustRest], [SetRest],
 * [SetAutoStart]: stored, but they never start a set or time a rest out until [Resume]) do anything.
 * [Done], [StartNow], [Skip], [JumpTo], [ReplaceCurrent], [RestTimeout] and a second [Pause] are ignored.
 */
sealed interface WorkoutEvent {
    /** ACTIVE: check the current set in with the shown values, then rest (or complete). */
    data object Done : WorkoutEvent

    /** REST: end the rest early (MANUAL_START) and start the next set. */
    data object StartNow : WorkoutEvent

    /** The rest countdown reached 0 (sent by the controller's timer). Ignored before restOverAt. */
    data object RestTimeout : WorkoutEvent

    /**
     * Freezes the workout (any phase): the set's count-up, the rest countdown and the workout time
     * stop until [Resume]. A rest already over is timed out first, as the timer would have.
     */
    data object Pause : WorkoutEvent

    /** Ends the pause: the clocks go on from where they stopped (a running rest is rescheduled). */
    data object Resume : WorkoutEvent

    /**
     * Sets the values of the last done set ([WorkoutState.lastDoneSet]); null keeps a value. Reps are
     * minutes for cardio. Reps >= 0, cardio minutes >= 1, weight >= 0 (and only for strength).
     */
    data class EditLastDone(val reps: Int?, val weight: Double?) : WorkoutEvent

    /** Steps the last done set's values (resolved when processed, so fast taps add up); clamped like [EditLastDone]. */
    data class AdjustLastDone(val repsDelta: Int, val weightDelta: Double) : WorkoutEvent

    /**
     * Rest time += [deltaSeconds] (the running rest and future ones). When the rest controls act on
     * an exercise's own rest ([WorkoutState.usesOwnRest]) only the running rest changes (nothing
     * while exercising) and the global setting stays as it is.
     */
    data class AdjustRest(val deltaSeconds: Int) : WorkoutEvent

    /** Rest time = [seconds] (the running rest and future ones); an own rest as in [AdjustRest]. */
    data class SetRest(val seconds: Int) : WorkoutEvent

    /** Edits the current set's values (null keeps the current edit). Reps are minutes for cardio. */
    data class EditCurrent(val reps: Int?, val weight: Double?) : WorkoutEvent

    /**
     * Steps the current set's values relative to what is shown when it is processed (the edit, else
     * the prefill; cardio: the live minutes). Reps >= 0, weight >= 0, cardio minutes >= 1.
     * A zero delta leaves that value alone.
     */
    data class AdjustCurrent(val repsDelta: Int, val weightDelta: Double) : WorkoutEvent

    /**
     * Goes to slot [exerciseId] ([WorkoutItem.slotExerciseId]; the id of the exercise done in a slot
     * is accepted too), unskipping it, and starts ACTIVE on its first pending set.
     */
    data class JumpTo(val exerciseId: Long) : WorkoutEvent

    /**
     * Puts [item] (built by the controller for another exercise, with its done sets of this slot)
     * in the current item's slot for this session; [item]'s own slot fields are replaced by the
     * slot's. Swapping back is the same with the slot's own exercise. ACTIVE: the open phase closes
     * (SWAP) and a new set of [item] starts now; REST: the rest goes on and the next set is [item]'s.
     * Ignored when complete, while paused, for the exercise already done, and for an exercise
     * another item of the session uses (as slot or exercise).
     */
    data class ReplaceCurrent(val item: WorkoutItem) : WorkoutEvent

    /**
     * The exercises were edited meanwhile: refreshes the display and metadata fields of the items
     * ([ItemRefresh]) and recomputes the alternatives. Never touches done sets, prefills, target sets,
     * the phase, the timers, the edits or the swaps; an update matching no item is ignored. Works
     * while paused, and has no effects.
     */
    data class RefreshItems(val updates: List<ItemRefresh>) : WorkoutEvent

    /** Skips the current exercise and starts ACTIVE on the next remaining one (or completes). */
    data object Skip : WorkoutEvent

    /** Closes the open phase (FINISH) and finishes the session. */
    data object Finish : WorkoutEvent

    /** Turns auto-start on/off; on during extra rest starts ACTIVE right away (AUTO_START). */
    data class SetAutoStart(val enabled: Boolean) : WorkoutEvent
}

/** A side effect for the controller to perform, in list order. */
sealed interface WorkoutEffect {
    /** Insert an open phase row ([type] is WorkoutPhase.TYPE_*). */
    data class OpenPhase(
        val type: String,
        val exerciseId: Long,
        val setIndex: Int,
        val startedAt: Long,
        val plannedSeconds: Int? = null
    ) : WorkoutEffect

    /**
     * Close the session's open ACTIVE/REST phase (never the PAUSE row) with [reason] (WorkoutPhase.END_*) at [endedAt]. With
     * [attachCheckedInSet], its setId is the set stored by the preceding [CheckInSet].
     */
    data class ClosePhase(val reason: String, val endedAt: Long, val attachCheckedInSet: Boolean = false) : WorkoutEffect

    /**
     * Store a done set of [exerciseId] (reps are minutes for cardio; weight 0 unless strength) at
     * [at], done in routine slot [slotExerciseId] (a stand-in when they differ).
     */
    data class CheckInSet(
        val exerciseId: Long,
        val setIndex: Int,
        val reps: Int,
        val weight: Double,
        val at: Long,
        val slotExerciseId: Long = exerciseId
    ) : WorkoutEffect

    /**
     * A stored done set got new values: update row [setId] (null: it was never stored, nothing to
     * write) and its log's summary and kcal.
     */
    data class UpdateDoneSet(
        val exerciseId: Long,
        val setIndex: Int,
        val setId: Long?,
        val reps: Int,
        val weight: Double,
        val slotExerciseId: Long = exerciseId
    ) : WorkoutEffect

    /**
     * Insert an open PAUSE row from [at], alongside the open ACTIVE/REST phase (which stays open).
     * [exerciseId]/[setIndex] are the current set's (null/0 when complete).
     */
    data class OpenPause(val at: Long, val exerciseId: Long?, val setIndex: Int) : WorkoutEffect

    /** Close the open PAUSE row with [reason] (WorkoutPhase.END_RESUME or END_FINISH) at [endedAt]. */
    data class ClosePause(val reason: String, val endedAt: Long) : WorkoutEffect

    /** Update the session row's pointer (a slot id; null = complete) and skipped list (slot ids). */
    data class UpdateSession(val currentExerciseId: Long?, val skippedIds: List<Long>) : WorkoutEffect

    /** Store the session's swaps (slot id to the exercise done instead; see WorkoutSession.swaps). */
    data class UpdateSwaps(val swaps: Map<Long, Long>) : WorkoutEffect

    /** The open REST phase's planned seconds changed. */
    data class UpdateRestPlanned(val seconds: Int) : WorkoutEffect

    /** (Re)schedule the rest timeout at [at], replacing any scheduled one. */
    data class ScheduleRestTimeout(val at: Long) : WorkoutEffect

    data object CancelRestTimeout : WorkoutEffect

    /** Rest is over: vibrate/beep (played by a later group). */
    data object PlayRestOverAlert : WorkoutEffect

    /** Every exercise is done or skipped. */
    data object SessionCompleted : WorkoutEffect

    data class PersistRestSeconds(val seconds: Int) : WorkoutEffect
    data class PersistAutoStart(val enabled: Boolean) : WorkoutEffect

    /** Close the open phase with FINISH and mark the session finished at [at]; the state goes away. */
    data class FinishSession(val at: Long) : WorkoutEffect
}

data class Transition(val state: WorkoutState, val effects: List<WorkoutEffect> = emptyList())

/**
 * The workout state machine: a pure reducer. Exercises are walked in routine order as straight
 * sets; see the KDoc of [WorkoutEvent] for each event.
 */
object WorkoutEngine {

    /**
     * First transition of a new session: ACTIVE on the first remaining exercise at [now], or
     * COMPLETE when everything is already done today. [state]'s phase fields are overwritten.
     */
    fun begin(state: WorkoutState, now: Long): Transition {
        val first = state.copy(currentIndex = -1).nextRemainingIndex(-1)
        val effects = mutableListOf<WorkoutEffect>()
        // Slots that start swapped (a stand-in was checked in before the workout) are stored first
        if (state.swaps.isNotEmpty()) effects += WorkoutEffect.UpdateSwaps(state.swaps)
        val base = state.copy(isExtraRest = false, editReps = null, editWeight = null, ownRest = false)
        return if (first == null) {
            Transition(complete(base, now, effects), effects)
        } else {
            val s = startActive(base, first, now, effects)
            effects.add(effects.indexOfFirst { it is WorkoutEffect.OpenPhase }, WorkoutEffect.UpdateSession(s.items[first].slotExerciseId, s.skippedIds))
            Transition(s, effects)
        }
    }

    fun reduce(state: WorkoutState, event: WorkoutEvent, now: Long): Transition {
        // While paused, nothing that moves the workout on (see WorkoutEvent)
        if (state.isPaused) when (event) {
            WorkoutEvent.Done, WorkoutEvent.StartNow, WorkoutEvent.RestTimeout, WorkoutEvent.Skip,
            WorkoutEvent.Pause, is WorkoutEvent.JumpTo, is WorkoutEvent.ReplaceCurrent -> return Transition(state)
            else -> Unit
        }
        return when (event) {
            WorkoutEvent.Done -> done(state, now)
            WorkoutEvent.StartNow -> startNow(state, now)
            WorkoutEvent.RestTimeout -> restTimeout(state, now)
            WorkoutEvent.Pause -> pause(state, now)
            WorkoutEvent.Resume -> resume(state, now)
            is WorkoutEvent.AdjustRest -> {
                val base = if (state.phase == WorkoutPhaseKind.REST) state.restPlannedSeconds else state.shownRestSeconds
                setRest(state, base + event.deltaSeconds, now)
            }
            is WorkoutEvent.SetRest -> setRest(state, event.seconds, now)
            is WorkoutEvent.EditCurrent -> edit(state, event)
            is WorkoutEvent.AdjustCurrent -> adjust(state, event, now)
            is WorkoutEvent.EditLastDone -> editLastDone(state, event.reps, event.weight)
            is WorkoutEvent.AdjustLastDone -> adjustLastDone(state, event)
            is WorkoutEvent.JumpTo -> jumpTo(state, event.exerciseId, now)
            WorkoutEvent.Skip -> skip(state, now)
            WorkoutEvent.Finish -> finish(state, now)
            is WorkoutEvent.SetAutoStart -> setAutoStart(state, event.enabled, now)
            is WorkoutEvent.ReplaceCurrent -> replaceCurrent(state, event.item, now)
            is WorkoutEvent.RefreshItems -> Transition(refreshItems(state, event.updates))
        }
    }

    private fun refreshItems(s: WorkoutState, updates: List<ItemRefresh>): WorkoutState {
        if (updates.isEmpty()) return s
        val items = s.items.map { item ->
            var refreshed = item
            for (u in updates) {
                if (u.slotExerciseId != item.slotExerciseId || u.exerciseId != item.exerciseId) continue
                refreshed = u.applyTo(refreshed)
            }
            refreshed
        }
        val result = withSessionAlternatives(items)
        return if (result == s.items) s else s.copy(items = result)
    }

    // ----- Events -----

    private fun done(s: WorkoutState, now: Long): Transition {
        if (s.phase != WorkoutPhaseKind.ACTIVE) return Transition(s)
        val item = s.currentItem ?: return Transition(s)
        val setIndex = item.nextSetIndex
        val (reps, weight) = when (item.type) {
            ExerciseType.STRENGTH -> s.currentReps to s.currentWeight
            ExerciseType.BODYWEIGHT -> s.currentReps to 0.0
            ExerciseType.CARDIO -> s.currentMinutes(now) to 0.0
        }
        val newItem = item.copy(
            doneSets = (item.doneSets + DoneSet(setIndex, reps, weight, now)).sortedWith(DONE_SET_ORDER)
        )
        val s1 = s.copy(
            items = s.items.toMutableList().also { it[s.currentIndex] = newItem },
            editReps = null,
            editWeight = null,
            lastDone = DoneRef(item.slotExerciseId, setIndex, item.exerciseId)
        )
        val effects = mutableListOf<WorkoutEffect>(
            WorkoutEffect.CheckInSet(item.exerciseId, setIndex, reps, weight, now, item.slotExerciseId),
            WorkoutEffect.ClosePhase(WorkoutPhase.END_DONE, now, attachCheckedInSet = true)
        )
        val next = if (!newItem.isDone) s.currentIndex else s1.nextRemainingIndex(s.currentIndex)
            ?: return Transition(complete(s1, now, effects), effects)
        if (next != s.currentIndex) {
            effects += WorkoutEffect.UpdateSession(s1.items[next].slotExerciseId, s1.skippedIds)
        }
        // The rest after a set is the just-finished exercise's (also before the next exercise)
        val rested = startRest(s1.copy(currentIndex = next), now, effects, s.restAfter(item), own = item.restSeconds != null)
        return Transition(rested, effects)
    }

    private fun startNow(s: WorkoutState, now: Long): Transition {
        if (s.phase != WorkoutPhaseKind.REST) return Transition(s)
        val effects = mutableListOf<WorkoutEffect>(
            WorkoutEffect.CancelRestTimeout,
            WorkoutEffect.ClosePhase(WorkoutPhase.END_MANUAL_START, now)
        )
        return Transition(startActive(s, s.currentIndex, now, effects, keepEdits = true), effects)
    }

    private fun restTimeout(s: WorkoutState, now: Long): Transition {
        val over = s.restOverAt ?: return Transition(s)
        if (s.isExtraRest || now < over) return Transition(s)
        val effects = mutableListOf<WorkoutEffect>()
        val next = timeOut(s, effects)
        return Transition(next, effects)
    }

    private fun pause(s: WorkoutState, now: Long): Transition {
        val effects = mutableListOf<WorkoutEffect>()
        var st = s
        if (st.phase == WorkoutPhaseKind.REST && !st.isExtraRest) {
            // A rest that is already over (its timer just hasn't fired) times out first
            if (now >= st.restOverAt!!) st = timeOut(st, effects)
            if (st.phase == WorkoutPhaseKind.REST && !st.isExtraRest) effects += WorkoutEffect.CancelRestTimeout
        }
        val item = st.currentItem
        effects += WorkoutEffect.OpenPause(now, item?.exerciseId, if (item != null) st.currentSetIndex else 0)
        return Transition(st.copy(pausedAt = now), effects)
    }

    private fun resume(s: WorkoutState, now: Long): Transition {
        val at = s.pausedAt ?: return Transition(s)
        val paused = (now - at).coerceAtLeast(0L)
        var st = s.copy(
            pausedAt = null,
            pausedMillis = s.pausedMillis + paused,
            phasePausedMillis = s.phasePausedMillis + paused
        )
        val effects = mutableListOf<WorkoutEffect>(WorkoutEffect.ClosePause(WorkoutPhase.END_RESUME, now))
        if (st.phase == WorkoutPhaseKind.REST && !st.isExtraRest) {
            val over = st.restOverAt!!
            // Only when the rest was shortened during the pause: time out now, not in the past
            if (now >= over) st = timeOut(st, effects, at = now) else effects += WorkoutEffect.ScheduleRestTimeout(over)
        }
        return Transition(st, effects)
    }

    private fun finish(s: WorkoutState, now: Long): Transition {
        val effects = mutableListOf<WorkoutEffect>(WorkoutEffect.CancelRestTimeout)
        if (s.isPaused) effects += WorkoutEffect.ClosePause(WorkoutPhase.END_FINISH, now)
        effects += WorkoutEffect.FinishSession(now)
        return Transition(s, effects)
    }

    private fun editLastDone(s: WorkoutState, reps: Int?, weight: Double?): Transition {
        val last = s.lastDoneSet ?: return Transition(s)
        val type = last.item.type
        val newReps = (reps ?: last.set.reps).coerceAtLeast(if (type == ExerciseType.CARDIO) 1 else 0)
        val newWeight = if (type != ExerciseType.STRENGTH) 0.0 else roundWeight(weight ?: last.set.weight)
        if (newReps == last.set.reps && newWeight == last.set.weight) return Transition(s)
        val items = s.items.map { item ->
            if (item.slotExerciseId != last.item.slotExerciseId) item
            else item.copy(doneSets = item.doneSets.map {
                if (it === last.set) it.copy(reps = newReps, weight = newWeight) else it
            })
        }
        return Transition(
            s.copy(items = items),
            listOf(
                WorkoutEffect.UpdateDoneSet(
                    last.item.exerciseId, last.set.setIndex, last.set.setId, newReps, newWeight, last.item.slotExerciseId
                )
            )
        )
    }

    private fun adjustLastDone(s: WorkoutState, e: WorkoutEvent.AdjustLastDone): Transition {
        val set = s.lastDoneSet?.set ?: return Transition(s)
        return editLastDone(
            s,
            if (e.repsDelta == 0) null else set.reps + e.repsDelta,
            if (e.weightDelta == 0.0) null else set.weight + e.weightDelta
        )
    }

    private fun setRest(s: WorkoutState, seconds: Int, now: Long): Transition {
        val n = WorkoutSettingsDefaults.clampRest(seconds)
        // An exercise's own rest: only the running rest changes (nothing while exercising), never the setting
        val own = s.usesOwnRest
        if (own && s.phase != WorkoutPhaseKind.REST) return Transition(s)
        var st = if (own) s else s.copy(settings = s.settings.copy(restSeconds = n))
        val effects = mutableListOf<WorkoutEffect>()
        if (!own) effects += WorkoutEffect.PersistRestSeconds(n)
        if (s.phase != WorkoutPhaseKind.REST) return Transition(st, effects)
        st = st.copy(restPlannedSeconds = n)
        effects += WorkoutEffect.UpdateRestPlanned(n)
        val over = st.restOverAt!!
        if (st.isPaused) {
            // No timer runs while paused; Resume reschedules or times out
            if (st.effectiveNow(now) < over) st = st.copy(isExtraRest = false)
            return Transition(st, effects)
        }
        if (now >= over) {
            effects += WorkoutEffect.CancelRestTimeout
            if (!st.isExtraRest) st = timeOut(st, effects)
        } else {
            st = st.copy(isExtraRest = false)
            effects += WorkoutEffect.ScheduleRestTimeout(over)
        }
        return Transition(st, effects)
    }

    private fun edit(s: WorkoutState, e: WorkoutEvent.EditCurrent): Transition {
        if (s.currentItem == null) return Transition(s)
        return Transition(s.copy(editReps = e.reps ?: s.editReps, editWeight = e.weight ?: s.editWeight))
    }

    private fun adjust(s: WorkoutState, e: WorkoutEvent.AdjustCurrent, now: Long): Transition {
        val item = s.currentItem ?: return Transition(s)
        val reps = when {
            e.repsDelta == 0 -> null
            item.type == ExerciseType.CARDIO -> (s.currentMinutes(now) + e.repsDelta).coerceAtLeast(1)
            else -> (s.currentReps + e.repsDelta).coerceAtLeast(0)
        }
        val weight = if (e.weightDelta == 0.0 || item.type != ExerciseType.STRENGTH) null else {
            roundWeight(s.currentWeight + e.weightDelta)
        }
        return Transition(s.copy(editReps = reps ?: s.editReps, editWeight = weight ?: s.editWeight))
    }

    private fun jumpTo(s: WorkoutState, id: Long, now: Long): Transition {
        // A slot id; the exercise done in a slot also finds it (callers holding WorkoutItem.exerciseId)
        val target = s.indexOfSlot(id).takeIf { it >= 0 } ?: s.items.indexOfFirst { it.exerciseId == id }
        if (target < 0) return Transition(s)
        if (target == s.currentIndex && s.phase != WorkoutPhaseKind.COMPLETE) return Transition(s)
        val slot = s.items[target].slotExerciseId
        val effects = mutableListOf<WorkoutEffect>()
        closeForMove(s, WorkoutPhase.END_JUMP, now, effects)
        val st = s.copy(skippedIds = s.skippedIds - slot)
        effects += WorkoutEffect.UpdateSession(slot, st.skippedIds)
        return Transition(startActive(st, target, now, effects), effects)
    }

    private fun skip(s: WorkoutState, now: Long): Transition {
        if (s.phase == WorkoutPhaseKind.COMPLETE) return Transition(s)
        val item = s.currentItem ?: return Transition(s)
        val effects = mutableListOf<WorkoutEffect>()
        closeForMove(s, WorkoutPhase.END_SKIP, now, effects)
        val st = s.copy(skippedIds = s.skippedIds + item.slotExerciseId, lastDone = null)
        val next = st.nextRemainingIndex(s.currentIndex)
            ?: return Transition(complete(st, now, effects), effects)
        effects += WorkoutEffect.UpdateSession(st.items[next].slotExerciseId, st.skippedIds)
        return Transition(startActive(st, next, now, effects), effects)
    }

    private fun replaceCurrent(s: WorkoutState, replacement: WorkoutItem, now: Long): Transition {
        if (s.phase == WorkoutPhaseKind.COMPLETE) return Transition(s)
        val current = s.currentItem ?: return Transition(s)
        val newId = replacement.exerciseId
        if (newId == current.exerciseId) return Transition(s)
        // Never two items doing the same exercise (the slot's own exercise is always allowed back)
        val usedElsewhere = s.items.withIndex().any { (i, it) ->
            i != s.currentIndex && (it.slotExerciseId == newId || it.exerciseId == newId)
        }
        if (newId != current.slotExerciseId && usedElsewhere) return Transition(s)

        val placed = replacement.inSlotOf(current)
        val items = withSessionAlternatives(s.items.toMutableList().also { it[s.currentIndex] = placed })
        val st = s.copy(items = items, editReps = null, editWeight = null)
        val effects = mutableListOf<WorkoutEffect>(WorkoutEffect.UpdateSwaps(st.swaps))
        if (placed.isDone) {
            // The new exercise's sets were all done in this slot already (swapped back and forth):
            // the slot is done, so move on as a Done of its last set would
            val next = st.nextRemainingIndex(s.currentIndex)
            if (next == null) {
                closeForMove(st, WorkoutPhase.END_SWAP, now, effects)
                return Transition(complete(st, now, effects), effects)
            }
            effects += WorkoutEffect.UpdateSession(st.items[next].slotExerciseId, st.skippedIds)
            if (s.phase == WorkoutPhaseKind.REST) return Transition(st.copy(currentIndex = next), effects)
            effects += WorkoutEffect.ClosePhase(WorkoutPhase.END_SWAP, now)
            return Transition(startActive(st, next, now, effects), effects)
        }
        return when (s.phase) {
            WorkoutPhaseKind.ACTIVE -> {
                effects += WorkoutEffect.ClosePhase(WorkoutPhase.END_SWAP, now)
                Transition(startActive(st, s.currentIndex, now, effects), effects)
            }
            // The rest goes on; the set it leads to is now the new exercise's
            else -> Transition(st, effects)
        }
    }

    private fun setAutoStart(s: WorkoutState, enabled: Boolean, now: Long): Transition {
        val st = s.copy(settings = s.settings.copy(autoStart = enabled))
        val effects = mutableListOf<WorkoutEffect>(WorkoutEffect.PersistAutoStart(enabled))
        // While paused it's only stored: no set starts until Resume (and Resume doesn't auto-start one)
        if (enabled && !st.isPaused && st.phase == WorkoutPhaseKind.REST && st.isExtraRest) {
            effects += WorkoutEffect.CancelRestTimeout
            effects += WorkoutEffect.ClosePhase(WorkoutPhase.END_AUTO_START, now)
            return Transition(startActive(st, st.currentIndex, now, effects, keepEdits = true), effects)
        }
        return Transition(st, effects)
    }

    // ----- Building blocks -----

    /** The countdown is over: auto-start ACTIVE [at] (restOverAt), or extra rest; the alert in both cases. */
    private fun timeOut(s: WorkoutState, effects: MutableList<WorkoutEffect>, at: Long = s.restOverAt!!): WorkoutState {
        val next = if (s.settings.autoStart) {
            effects += WorkoutEffect.ClosePhase(WorkoutPhase.END_AUTO_START, at)
            startActive(s, s.currentIndex, at, effects, keepEdits = true)
        } else {
            s.copy(isExtraRest = true)
        }
        effects += WorkoutEffect.PlayRestOverAlert
        return next
    }

    /** Closes the open ACTIVE/REST phase before a jump or skip (nothing is open when COMPLETE). */
    private fun closeForMove(s: WorkoutState, reason: String, now: Long, effects: MutableList<WorkoutEffect>) {
        when (s.phase) {
            WorkoutPhaseKind.REST -> {
                effects += WorkoutEffect.CancelRestTimeout
                effects += WorkoutEffect.ClosePhase(reason, now)
            }
            WorkoutPhaseKind.ACTIVE -> effects += WorkoutEffect.ClosePhase(reason, now)
            WorkoutPhaseKind.COMPLETE -> Unit
        }
    }

    private fun startActive(
        s: WorkoutState,
        index: Int,
        at: Long,
        effects: MutableList<WorkoutEffect>,
        keepEdits: Boolean = false
    ): WorkoutState {
        val st = s.copy(
            currentIndex = index,
            phase = WorkoutPhaseKind.ACTIVE,
            phaseStartedAt = at,
            phasePausedMillis = 0L,
            restPlannedSeconds = 0,
            isExtraRest = false,
            editReps = if (keepEdits) s.editReps else null,
            editWeight = if (keepEdits) s.editWeight else null,
            lastDone = null,
            ownRest = false
        )
        val item = st.items[index]
        effects += WorkoutEffect.OpenPhase(WorkoutPhase.TYPE_ACTIVE, item.exerciseId, item.nextSetIndex, at)
        return st
    }

    /**
     * REST for the current item's next set, [planned] seconds long; [own] when that is an
     * exercise's own rest time rather than the global setting (see [WorkoutState.ownRest]).
     */
    private fun startRest(
        s: WorkoutState,
        now: Long,
        effects: MutableList<WorkoutEffect>,
        planned: Int,
        own: Boolean
    ): WorkoutState {
        val st = s.copy(
            phase = WorkoutPhaseKind.REST,
            phaseStartedAt = now,
            phasePausedMillis = 0L,
            restPlannedSeconds = planned,
            isExtraRest = false,
            ownRest = own
        )
        val item = st.items[st.currentIndex]
        effects += WorkoutEffect.OpenPhase(WorkoutPhase.TYPE_REST, item.exerciseId, item.nextSetIndex, now, planned)
        effects += WorkoutEffect.ScheduleRestTimeout(st.restOverAt!!)
        return st
    }

    private fun complete(s: WorkoutState, now: Long, effects: MutableList<WorkoutEffect>): WorkoutState {
        effects += WorkoutEffect.UpdateSession(null, s.skippedIds)
        effects += WorkoutEffect.SessionCompleted
        return s.copy(
            currentIndex = -1,
            phase = WorkoutPhaseKind.COMPLETE,
            phaseStartedAt = now,
            phasePausedMillis = 0L,
            restPlannedSeconds = 0,
            isExtraRest = false,
            editReps = null,
            editWeight = null,
            ownRest = false
        )
    }

    /** Weight >= 0, rounded to 0.01 kg. */
    private fun roundWeight(kg: Double): Double = Math.round(kg.coerceAtLeast(0.0) * 100) / 100.0
}
