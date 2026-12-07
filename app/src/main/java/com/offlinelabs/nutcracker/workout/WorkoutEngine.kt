package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.workout.WorkoutSettingsDefaults

/** Something the user (or the rest timer) did. */
sealed interface WorkoutEvent {
    /** ACTIVE: check the current set in with the shown values, then rest (or complete). */
    data object Done : WorkoutEvent

    /** REST: end the rest early (MANUAL_START) and start the next set. */
    data object StartNow : WorkoutEvent

    /** ACTIVE: rest without checking in (REST_NOW); the same set stays pending. */
    data object RestNow : WorkoutEvent

    /** The rest countdown reached 0 (sent by the controller's timer). Ignored before restOverAt. */
    data object RestTimeout : WorkoutEvent

    /** Rest time += [deltaSeconds] (the running rest and future ones). */
    data class AdjustRest(val deltaSeconds: Int) : WorkoutEvent

    /** Rest time = [seconds] (the running rest and future ones). */
    data class SetRest(val seconds: Int) : WorkoutEvent

    /** Edits the current set's values (null keeps the current edit). Reps are minutes for cardio. */
    data class EditCurrent(val reps: Int?, val weight: Double?) : WorkoutEvent

    /**
     * Steps the current set's values relative to what is shown when it is processed (the edit, else
     * the prefill; cardio: the live minutes). Reps >= 0, weight >= 0, cardio minutes >= 1.
     * A zero delta leaves that value alone.
     */
    data class AdjustCurrent(val repsDelta: Int, val weightDelta: Double) : WorkoutEvent

    /** Goes to [exerciseId] (unskipping it) and starts ACTIVE on its first pending set. */
    data class JumpTo(val exerciseId: Long) : WorkoutEvent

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
     * Close the session's open phase with [reason] (WorkoutPhase.END_*) at [endedAt]. With
     * [attachCheckedInSet], its setId is the set stored by the preceding [CheckInSet].
     */
    data class ClosePhase(val reason: String, val endedAt: Long, val attachCheckedInSet: Boolean = false) : WorkoutEffect

    /** Store a done set (reps are minutes for cardio; weight 0 unless strength) at [at]. */
    data class CheckInSet(val exerciseId: Long, val setIndex: Int, val reps: Int, val weight: Double, val at: Long) : WorkoutEffect

    /** Update the session row's pointer (null = complete) and skipped list. */
    data class UpdateSession(val currentExerciseId: Long?, val skippedIds: List<Long>) : WorkoutEffect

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
        val base = state.copy(isExtraRest = false, editReps = null, editWeight = null)
        return if (first == null) {
            Transition(complete(base, now, effects), effects)
        } else {
            val s = startActive(base, first, now, effects)
            effects.add(0, WorkoutEffect.UpdateSession(s.items[first].exerciseId, s.skippedIds))
            Transition(s, effects)
        }
    }

    fun reduce(state: WorkoutState, event: WorkoutEvent, now: Long): Transition = when (event) {
        WorkoutEvent.Done -> done(state, now)
        WorkoutEvent.StartNow -> startNow(state, now)
        WorkoutEvent.RestNow -> restNow(state, now)
        WorkoutEvent.RestTimeout -> restTimeout(state, now)
        is WorkoutEvent.AdjustRest -> {
            val base = if (state.phase == WorkoutPhaseKind.REST) state.restPlannedSeconds else state.settings.restSeconds
            setRest(state, base + event.deltaSeconds, now)
        }
        is WorkoutEvent.SetRest -> setRest(state, event.seconds, now)
        is WorkoutEvent.EditCurrent -> edit(state, event)
        is WorkoutEvent.AdjustCurrent -> adjust(state, event, now)
        is WorkoutEvent.JumpTo -> jumpTo(state, event.exerciseId, now)
        WorkoutEvent.Skip -> skip(state, now)
        WorkoutEvent.Finish -> Transition(
            state,
            listOf(WorkoutEffect.CancelRestTimeout, WorkoutEffect.FinishSession(now))
        )
        is WorkoutEvent.SetAutoStart -> setAutoStart(state, event.enabled, now)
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
            editWeight = null
        )
        val effects = mutableListOf<WorkoutEffect>(
            WorkoutEffect.CheckInSet(item.exerciseId, setIndex, reps, weight, now),
            WorkoutEffect.ClosePhase(WorkoutPhase.END_DONE, now, attachCheckedInSet = true)
        )
        val next = if (!newItem.isDone) s.currentIndex else s1.nextRemainingIndex(s.currentIndex)
            ?: return Transition(complete(s1, now, effects), effects)
        if (next != s.currentIndex) {
            effects += WorkoutEffect.UpdateSession(s1.items[next].exerciseId, s1.skippedIds)
        }
        val rested = startRest(s1.copy(currentIndex = next), now, effects)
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

    private fun restNow(s: WorkoutState, now: Long): Transition {
        if (s.phase != WorkoutPhaseKind.ACTIVE || s.currentItem == null) return Transition(s)
        val effects = mutableListOf<WorkoutEffect>(WorkoutEffect.ClosePhase(WorkoutPhase.END_REST_NOW, now))
        return Transition(startRest(s, now, effects), effects)
    }

    private fun restTimeout(s: WorkoutState, now: Long): Transition {
        val over = s.restOverAt ?: return Transition(s)
        if (s.isExtraRest || now < over) return Transition(s)
        val effects = mutableListOf<WorkoutEffect>()
        val next = timeOut(s, effects)
        return Transition(next, effects)
    }

    private fun setRest(s: WorkoutState, seconds: Int, now: Long): Transition {
        val n = WorkoutSettingsDefaults.clampRest(seconds)
        var st = s.copy(settings = s.settings.copy(restSeconds = n))
        val effects = mutableListOf<WorkoutEffect>(WorkoutEffect.PersistRestSeconds(n))
        if (s.phase != WorkoutPhaseKind.REST) return Transition(st, effects)
        st = st.copy(restPlannedSeconds = n)
        effects += WorkoutEffect.UpdateRestPlanned(n)
        val over = st.restOverAt!!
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
            Math.round((s.currentWeight + e.weightDelta).coerceAtLeast(0.0) * 100) / 100.0
        }
        return Transition(s.copy(editReps = reps ?: s.editReps, editWeight = weight ?: s.editWeight))
    }

    private fun jumpTo(s: WorkoutState, exerciseId: Long, now: Long): Transition {
        val target = s.items.indexOfFirst { it.exerciseId == exerciseId }
        if (target < 0) return Transition(s)
        if (target == s.currentIndex && s.phase != WorkoutPhaseKind.COMPLETE) return Transition(s)
        val effects = mutableListOf<WorkoutEffect>()
        closeForMove(s, WorkoutPhase.END_JUMP, now, effects)
        val st = s.copy(skippedIds = s.skippedIds - exerciseId)
        effects += WorkoutEffect.UpdateSession(exerciseId, st.skippedIds)
        return Transition(startActive(st, target, now, effects), effects)
    }

    private fun skip(s: WorkoutState, now: Long): Transition {
        if (s.phase == WorkoutPhaseKind.COMPLETE) return Transition(s)
        val item = s.currentItem ?: return Transition(s)
        val effects = mutableListOf<WorkoutEffect>()
        closeForMove(s, WorkoutPhase.END_SKIP, now, effects)
        val st = s.copy(skippedIds = s.skippedIds + item.exerciseId)
        val next = st.nextRemainingIndex(s.currentIndex)
            ?: return Transition(complete(st, now, effects), effects)
        effects += WorkoutEffect.UpdateSession(st.items[next].exerciseId, st.skippedIds)
        return Transition(startActive(st, next, now, effects), effects)
    }

    private fun setAutoStart(s: WorkoutState, enabled: Boolean, now: Long): Transition {
        val st = s.copy(settings = s.settings.copy(autoStart = enabled))
        val effects = mutableListOf<WorkoutEffect>(WorkoutEffect.PersistAutoStart(enabled))
        if (enabled && st.phase == WorkoutPhaseKind.REST && st.isExtraRest) {
            effects += WorkoutEffect.CancelRestTimeout
            effects += WorkoutEffect.ClosePhase(WorkoutPhase.END_AUTO_START, now)
            return Transition(startActive(st, st.currentIndex, now, effects, keepEdits = true), effects)
        }
        return Transition(st, effects)
    }

    // ----- Building blocks -----

    /** The countdown is over: auto-start ACTIVE at restOverAt, or extra rest; the alert in both cases. */
    private fun timeOut(s: WorkoutState, effects: MutableList<WorkoutEffect>): WorkoutState {
        val over = s.restOverAt!!
        val next = if (s.settings.autoStart) {
            effects += WorkoutEffect.ClosePhase(WorkoutPhase.END_AUTO_START, over)
            startActive(s, s.currentIndex, over, effects, keepEdits = true)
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
            restPlannedSeconds = 0,
            isExtraRest = false,
            editReps = if (keepEdits) s.editReps else null,
            editWeight = if (keepEdits) s.editWeight else null
        )
        val item = st.items[index]
        effects += WorkoutEffect.OpenPhase(WorkoutPhase.TYPE_ACTIVE, item.exerciseId, item.nextSetIndex, at)
        return st
    }

    /** REST for the current item's next set, with the global rest time. */
    private fun startRest(s: WorkoutState, now: Long, effects: MutableList<WorkoutEffect>): WorkoutState {
        val planned = s.settings.restSeconds
        val st = s.copy(
            phase = WorkoutPhaseKind.REST,
            phaseStartedAt = now,
            restPlannedSeconds = planned,
            isExtraRest = false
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
            restPlannedSeconds = 0,
            isExtraRest = false,
            editReps = null,
            editWeight = null
        )
    }
}
