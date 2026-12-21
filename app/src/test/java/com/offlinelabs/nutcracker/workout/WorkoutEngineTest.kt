package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.workout.SetPrefill
import com.offlinelabs.nutcracker.workout.WorkoutEffect.CancelRestTimeout
import com.offlinelabs.nutcracker.workout.WorkoutEffect.CheckInSet
import com.offlinelabs.nutcracker.workout.WorkoutEffect.ClosePhase
import com.offlinelabs.nutcracker.workout.WorkoutEffect.OpenPhase
import com.offlinelabs.nutcracker.workout.WorkoutEffect.PlayRestOverAlert
import com.offlinelabs.nutcracker.workout.WorkoutEffect.ScheduleRestTimeout
import com.offlinelabs.nutcracker.workout.WorkoutEffect.SessionCompleted
import com.offlinelabs.nutcracker.workout.WorkoutEffect.UpdateSession
import com.offlinelabs.nutcracker.workout.WorkoutEffect.ClosePause
import com.offlinelabs.nutcracker.workout.WorkoutEffect.OpenPause
import com.offlinelabs.nutcracker.workout.WorkoutEffect.UpdateDoneSet
import com.offlinelabs.nutcracker.workout.WorkoutEvent.AdjustLastDone
import com.offlinelabs.nutcracker.workout.WorkoutEvent.Done
import com.offlinelabs.nutcracker.workout.WorkoutEvent.EditLastDone
import com.offlinelabs.nutcracker.workout.WorkoutEvent.Pause
import com.offlinelabs.nutcracker.workout.WorkoutEvent.RestTimeout
import com.offlinelabs.nutcracker.workout.WorkoutEvent.Resume
import com.offlinelabs.nutcracker.workout.WorkoutEvent.StartNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutEngineTest {

    private val t0 = 1_700_000_000_000L
    private fun sec(s: Long) = t0 + s * 1000

    private fun item(
        id: Long,
        type: ExerciseType = ExerciseType.STRENGTH,
        target: Int = 3,
        prefills: List<SetPrefill> = List(target) { SetPrefill(50.0, 8) },
        done: List<DoneSet> = emptyList(),
        kcal: Double = 5.0
    ) = WorkoutItem(id, "Ex $id", type, kcalPerUnit = kcal, targetSets = target, prefills = prefills, doneSets = done)

    private fun begin(vararg items: WorkoutItem, autoStart: Boolean = false, rest: Int = 90, at: Long = t0): WorkoutState {
        val base = WorkoutState(
            sessionId = 1, routineId = 10, routineName = "Push", gymId = null, sessionStartedAt = at,
            items = items.toList(), currentIndex = -1, phase = WorkoutPhaseKind.COMPLETE, phaseStartedAt = at,
            settings = WorkoutRuntimeSettings(rest, autoStart)
        )
        return WorkoutEngine.begin(base, at).state
    }

    private fun WorkoutState.on(event: WorkoutEvent, now: Long) = WorkoutEngine.reduce(this, event, now)

    @Test
    fun begin_opensActiveOnFirstExercise() {
        val tr = WorkoutEngine.begin(begin(item(1), item(2)).copy(phase = WorkoutPhaseKind.COMPLETE, currentIndex = -1), t0)
        assertEquals(WorkoutPhaseKind.ACTIVE, tr.state.phase)
        assertEquals(0, tr.state.currentIndex)
        assertEquals(
            listOf(UpdateSession(1, emptyList()), OpenPhase(WorkoutPhase.TYPE_ACTIVE, 1, 0, t0)),
            tr.effects
        )
        assertEquals(SetLabel(1, 3), tr.state.setLabel)
    }

    @Test
    fun done_checksInEditedValues_thenRests_andAutoStartsAtRestOverAt() {
        var s = begin(item(1), autoStart = true)
        s = s.on(WorkoutEvent.EditCurrent(10, 62.5), sec(5)).state
        val done = s.on(Done, sec(40))
        assertEquals(CheckInSet(1, 0, 10, 62.5, sec(40)), done.effects[0])
        assertEquals(ClosePhase(WorkoutPhase.END_DONE, sec(40), attachCheckedInSet = true), done.effects[1])
        assertTrue(OpenPhase(WorkoutPhase.TYPE_REST, 1, 1, sec(40), 90) in done.effects)
        assertTrue(ScheduleRestTimeout(sec(130)) in done.effects)
        s = done.state
        assertEquals(WorkoutPhaseKind.REST, s.phase)
        assertEquals(sec(130), s.restOverAt)
        assertEquals(1, s.currentSetIndex)
        assertNull(s.editReps)
        assertEquals(listOf(DoneSet(0, 10, 62.5, sec(40))), s.items[0].doneSets)

        // The timer fires a bit late: everything is dated restOverAt
        val timeout = s.on(RestTimeout, sec(131))
        assertEquals(
            listOf(
                ClosePhase(WorkoutPhase.END_AUTO_START, sec(130)),
                OpenPhase(WorkoutPhase.TYPE_ACTIVE, 1, 1, sec(130)),
                PlayRestOverAlert
            ),
            timeout.effects
        )
        assertEquals(WorkoutPhaseKind.ACTIVE, timeout.state.phase)
        assertEquals(sec(130), timeout.state.phaseStartedAt)

        // Done then StartNow: a manual start
        val rest = timeout.state.on(Done, sec(150)).state
        val start = rest.on(StartNow, sec(160))
        assertTrue(ClosePhase(WorkoutPhase.END_MANUAL_START, sec(160)) in start.effects)
        assertTrue(CancelRestTimeout in start.effects)
        assertEquals(WorkoutPhaseKind.ACTIVE, start.state.phase)
    }

    @Test
    fun restTimeout_withAutoStartOff_isExtraRest_withAlert_andNoPhaseChange() {
        val s = begin(item(1)).on(Done, sec(30)).state
        val timeout = s.on(RestTimeout, sec(120))
        assertEquals(listOf(PlayRestOverAlert), timeout.effects)
        assertTrue(timeout.state.isExtraRest)
        assertEquals(WorkoutPhaseKind.REST, timeout.state.phase)
        assertEquals(sec(30), timeout.state.phaseStartedAt)
        assertEquals(5_000L, timeout.state.extraRestMillis(sec(125)))
        assertEquals(0L, timeout.state.remainingRestMillis(sec(125)))
        // A second timeout does nothing
        assertTrue(timeout.state.on(RestTimeout, sec(200)).effects.isEmpty())

        val start = timeout.state.on(StartNow, sec(140))
        assertTrue(ClosePhase(WorkoutPhase.END_MANUAL_START, sec(140)) in start.effects)
        assertEquals(WorkoutPhaseKind.ACTIVE, start.state.phase)
        assertFalse(start.state.isExtraRest)
    }

    @Test
    fun restTimeout_beforeRestOverAt_isIgnored() {
        val s = begin(item(1)).on(Done, sec(30)).state
        val early = s.on(RestTimeout, sec(119))
        assertEquals(s, early.state)
        assertTrue(early.effects.isEmpty())
    }

    @Test
    fun adjustRest_midRest_movesRestOverAt_andReschedules() {
        val s = begin(item(1)).on(Done, sec(0)).state
        val tr = s.on(WorkoutEvent.AdjustRest(30), sec(10))
        assertEquals(sec(120), tr.state.restOverAt)
        assertEquals(120, tr.state.settings.restSeconds)
        assertTrue(WorkoutEffect.PersistRestSeconds(120) in tr.effects)
        assertTrue(WorkoutEffect.UpdateRestPlanned(120) in tr.effects)
        assertTrue(ScheduleRestTimeout(sec(120)) in tr.effects)
        // Future rests use it too
        val next = tr.state.on(StartNow, sec(20)).state.on(Done, sec(50)).state
        assertEquals(120, next.restPlannedSeconds)
    }

    @Test
    fun adjustRest_belowElapsed_timesOut_autoStartOff() {
        val s = begin(item(1)).on(Done, sec(0)).state
        val tr = s.on(WorkoutEvent.SetRest(30), sec(60))
        assertTrue(tr.state.isExtraRest)
        assertTrue(PlayRestOverAlert in tr.effects)
        assertTrue(CancelRestTimeout in tr.effects)
        assertEquals(sec(30), tr.state.restOverAt)
        // Back up: no longer extra rest, and the countdown is scheduled again
        val back = tr.state.on(WorkoutEvent.AdjustRest(60), sec(61))
        assertFalse(back.state.isExtraRest)
        assertEquals(sec(90), back.state.restOverAt)
        assertTrue(ScheduleRestTimeout(sec(90)) in back.effects)
        assertTrue(back.effects.none { it == PlayRestOverAlert })
    }

    @Test
    fun adjustRest_belowElapsed_timesOut_autoStartOn_atRestOverAt() {
        val s = begin(item(1), autoStart = true).on(Done, sec(0)).state
        val tr = s.on(WorkoutEvent.AdjustRest(-60), sec(45))
        assertEquals(WorkoutPhaseKind.ACTIVE, tr.state.phase)
        assertEquals(sec(30), tr.state.phaseStartedAt)
        assertTrue(ClosePhase(WorkoutPhase.END_AUTO_START, sec(30)) in tr.effects)
        assertTrue(PlayRestOverAlert in tr.effects)
    }

    @Test
    fun setRest_isClamped_andOutsideRestOnlyPersists() {
        val s = begin(item(1))
        val tr = s.on(WorkoutEvent.SetRest(1), sec(1))
        assertEquals(5, tr.state.settings.restSeconds)
        assertEquals(listOf(WorkoutEffect.PersistRestSeconds(5)), tr.effects)
    }

    @Test
    fun lastSet_goesToNextExercise_andLastOfLast_completesWithoutRest() {
        var s = begin(item(1, target = 2), item(2, target = 1))
        s = s.on(Done, sec(10)).state.on(StartNow, sec(20)).state
        val toNext = s.on(Done, sec(30))
        assertEquals(1, toNext.state.currentIndex)
        assertEquals(0, toNext.state.currentSetIndex)
        assertEquals(WorkoutPhaseKind.REST, toNext.state.phase)
        assertTrue(UpdateSession(2, emptyList()) in toNext.effects)
        assertTrue(OpenPhase(WorkoutPhase.TYPE_REST, 2, 0, sec(30), 90) in toNext.effects)

        val last = toNext.state.on(StartNow, sec(40)).state.on(Done, sec(50))
        assertEquals(WorkoutPhaseKind.COMPLETE, last.state.phase)
        assertNull(last.state.currentItem)
        assertTrue(last.effects.none { it is OpenPhase || it is ScheduleRestTimeout })
        assertTrue(SessionCompleted in last.effects)
        assertTrue(UpdateSession(null, emptyList()) in last.effects)
        assertTrue(ClosePhase(WorkoutPhase.END_DONE, sec(50), true) in last.effects)
        // Done / StartNow / Skip do nothing once complete
        assertTrue(last.state.on(Done, sec(60)).effects.isEmpty())
        assertTrue(last.state.on(WorkoutEvent.Skip, sec(60)).effects.isEmpty())
    }

    @Test
    fun skipAndJump_inActive() {
        val s = begin(item(1), item(2), item(3))
        val skipped = s.on(WorkoutEvent.Skip, sec(10))
        assertEquals(ClosePhase(WorkoutPhase.END_SKIP, sec(10)), skipped.effects[0])
        assertTrue(OpenPhase(WorkoutPhase.TYPE_ACTIVE, 2, 0, sec(10)) in skipped.effects)
        assertTrue(UpdateSession(2, listOf(1L)) in skipped.effects)
        assertEquals(1, skipped.state.currentIndex)
        assertEquals(listOf(1L), skipped.state.skippedIds)

        val jumped = skipped.state.on(WorkoutEvent.JumpTo(3), sec(20))
        assertEquals(ClosePhase(WorkoutPhase.END_JUMP, sec(20)), jumped.effects[0])
        assertEquals(2, jumped.state.currentIndex)
        assertEquals(WorkoutPhaseKind.ACTIVE, jumped.state.phase)
        assertEquals(sec(20), jumped.state.phaseStartedAt)

        // Jumping back to the skipped one unmarks it
        val back = jumped.state.on(WorkoutEvent.JumpTo(1), sec(30))
        assertEquals(0, back.state.currentIndex)
        assertTrue(back.state.skippedIds.isEmpty())
        assertTrue(UpdateSession(1, emptyList()) in back.effects)
        // Jumping to the current one or an unknown id does nothing
        assertTrue(back.state.on(WorkoutEvent.JumpTo(1), sec(31)).effects.isEmpty())
        assertTrue(back.state.on(WorkoutEvent.JumpTo(99), sec(31)).effects.isEmpty())
    }

    @Test
    fun skipAndJump_inRest_endTheRest_andStartActive() {
        val rest = begin(item(1), item(2), item(3)).on(Done, sec(10)).state
        val skipped = rest.on(WorkoutEvent.Skip, sec(20))
        assertEquals(listOf(CancelRestTimeout, ClosePhase(WorkoutPhase.END_SKIP, sec(20))), skipped.effects.take(2))
        assertEquals(WorkoutPhaseKind.ACTIVE, skipped.state.phase)
        assertEquals(1, skipped.state.currentIndex)

        val rest2 = skipped.state.on(Done, sec(30)).state
        val jumped = rest2.on(WorkoutEvent.JumpTo(3), sec(40))
        assertEquals(listOf(CancelRestTimeout, ClosePhase(WorkoutPhase.END_JUMP, sec(40))), jumped.effects.take(2))
        assertEquals(WorkoutPhaseKind.ACTIVE, jumped.state.phase)
        assertEquals(2, jumped.state.currentIndex)
    }

    @Test
    fun skipLastRemaining_completes_andJumpToSkippedFromComplete_reopens() {
        var s = begin(item(1, target = 1), item(2, target = 1))
        s = s.on(Done, sec(10)).state // -> REST for exercise 2
        val complete = s.on(WorkoutEvent.Skip, sec(20))
        assertEquals(WorkoutPhaseKind.COMPLETE, complete.state.phase)
        assertTrue(SessionCompleted in complete.effects)
        assertTrue(UpdateSession(null, listOf(2L)) in complete.effects)

        val reopened = complete.state.on(WorkoutEvent.JumpTo(2), sec(30))
        assertTrue(reopened.effects.none { it is ClosePhase })
        assertEquals(WorkoutPhaseKind.ACTIVE, reopened.state.phase)
        assertEquals(1, reopened.state.currentIndex)
        assertTrue(reopened.state.skippedIds.isEmpty())
        // Done there completes again
        assertEquals(WorkoutPhaseKind.COMPLETE, reopened.state.on(Done, sec(40)).state.phase)
    }

    @Test
    fun pendingExerciseLeftByAJump_comesBackAfterTheEnd() {
        var s = begin(item(1, target = 1), item(2, target = 1), item(3, target = 1))
        s = s.on(WorkoutEvent.JumpTo(3), sec(1)).state
        val tr = s.on(Done, sec(10))
        assertEquals(0, tr.state.currentIndex) // wraps around to the pending first one
    }

    @Test
    fun nextSet_getsItsOwnRepsPrefill_andTheLastDoneWeight() {
        val prefills = listOf(SetPrefill(50.0, 8), SetPrefill(55.0, 6), SetPrefill(60.0, 4))
        var s = begin(item(1, prefills = prefills))
        assertEquals(8, s.currentReps)
        assertEquals(50.0, s.currentWeight, 0.0)
        s = s.on(WorkoutEvent.EditCurrent(5, 70.0), sec(1)).state
        assertEquals(70.0, s.currentWeight, 0.0)
        s = s.on(Done, sec(10)).state
        assertEquals(6, s.currentReps)
        assertEquals(70.0, s.currentWeight, 0.0) // carried over from the set just done (2.3.1)
        // Editing only the weight keeps the prefilled reps
        s = s.on(WorkoutEvent.EditCurrent(null, 57.5), sec(11)).state
        assertEquals(6, s.currentReps)
        assertEquals(57.5, s.currentWeight, 0.0)
    }

    @Test
    fun cardio_isOneTimedBlock_withElapsedMinutes() {
        val s = begin(item(1, type = ExerciseType.CARDIO, target = 1, prefills = listOf(SetPrefill(0.0, 20))))
        assertEquals(3, s.currentMinutes(sec(125)))
        val tr = s.on(Done, sec(125))
        assertEquals(CheckInSet(1, 0, 3, 0.0, sec(125)), tr.effects[0])
        assertEquals(WorkoutPhaseKind.COMPLETE, tr.state.phase)

        val edited = s.on(WorkoutEvent.EditCurrent(25, 10.0), sec(5)).state.on(Done, sec(125))
        assertEquals(CheckInSet(1, 0, 25, 0.0, sec(125)), edited.effects[0])
    }

    @Test
    fun adjustCurrent_severalDeltasInARow_buildOnEachOther_fromThePrefill() {
        var s = begin(item(1, prefills = List(3) { SetPrefill(40.0, 8) }))
        repeat(4) { s = s.on(WorkoutEvent.AdjustCurrent(0, 2.5), sec(1)).state }
        assertEquals(50.0, s.currentWeight, 0.0)
        assertEquals(8, s.currentReps)
        repeat(3) { s = s.on(WorkoutEvent.AdjustCurrent(1, 0.0), sec(2)).state }
        assertEquals(11, s.currentReps)
        assertEquals(50.0, s.currentWeight, 0.0)
        // An exact edit is the new base
        s = s.on(WorkoutEvent.EditCurrent(5, 20.0), sec(3)).state
        s = s.on(WorkoutEvent.AdjustCurrent(-1, -2.5), sec(4)).state
        assertEquals(4, s.currentReps)
        assertEquals(17.5, s.currentWeight, 0.0)
    }

    @Test
    fun adjustCurrent_clamps_andCardioStartsFromLiveMinutes() {
        var s = begin(item(1, prefills = List(3) { SetPrefill(1.0, 1) }))
        s = s.on(WorkoutEvent.AdjustCurrent(-5, -10.0), sec(1)).state
        assertEquals(0, s.currentReps)
        assertEquals(0.0, s.currentWeight, 0.0)

        var c = begin(item(2, type = ExerciseType.CARDIO, target = 1, prefills = listOf(SetPrefill(0.0, 20))))
        // 5 minutes into the block: live minutes = 5, a +1 makes 6 and then sticks
        c = c.on(WorkoutEvent.AdjustCurrent(1, 0.0), sec(300)).state
        assertEquals(6, c.currentMinutes(sec(900)))
        c = c.on(WorkoutEvent.AdjustCurrent(-10, 0.0), sec(301)).state
        assertEquals(1, c.currentMinutes(sec(900)))
        // Weight deltas are ignored for non-strength
        assertNull(c.editWeight)
    }

    @Test
    fun setLabel_isCountBased_evenWithAGapInTheStoredIndexes() {
        val s = begin(item(1, done = listOf(DoneSet(0, 8, 50.0, null, 1), DoneSet(2, 8, 50.0, null, 2))))
        assertEquals(1, s.currentSetIndex) // persisted index: smallest unused
        assertEquals(SetLabel(3, 3), s.setLabel) // label: done + 1
        val one = begin(item(1, done = listOf(DoneSet(2, 8, 50.0, null, 2))))
        assertEquals(SetLabel(2, 3), one.setLabel)
    }

    @Test
    fun bodyweight_checksInRepsOnly() {
        val s = begin(item(1, type = ExerciseType.BODYWEIGHT, prefills = List(3) { SetPrefill(20.0, 15) }))
        assertEquals(0.0, s.currentWeight, 0.0)
        assertEquals(CheckInSet(1, 0, 15, 0.0, sec(9)), s.on(Done, sec(9)).effects[0])
    }

    @Test
    fun setsTickedBeforeTheWorkout_countAsDone_andNewOnesContinue() {
        val done = listOf(DoneSet(0, 8, 50.0, null, 100), DoneSet(1, 8, 50.0, null, 101))
        val s = begin(item(1, done = done), item(2))
        assertEquals(0, s.currentIndex)
        assertEquals(2, s.currentSetIndex)
        assertEquals(SetLabel(3, 3), s.setLabel)
        val tr = s.on(Done, sec(10))
        assertEquals(2, (tr.effects[0] as CheckInSet).setIndex)
        assertEquals(1, tr.state.currentIndex) // exercise 1 is now done

        // A gap is filled first, never overwriting
        val gap = begin(item(1, done = listOf(DoneSet(0, 8, 50.0, null, 1), DoneSet(2, 8, 50.0, null, 2))))
        assertEquals(1, gap.currentSetIndex)
        // A fully done exercise is passed over
        val skipDone = begin(item(1, target = 2, done = done), item(2))
        assertEquals(1, skipDone.currentIndex)
        // Everything done: complete at once
        assertEquals(WorkoutPhaseKind.COMPLETE, begin(item(1, target = 2, done = done)).phase)
    }

    @Test
    fun setAutoStart_duringExtraRest_startsActiveNow() {
        val extra = begin(item(1)).on(Done, sec(0)).state.on(RestTimeout, sec(90)).state
        assertTrue(extra.isExtraRest)
        val tr = extra.on(WorkoutEvent.SetAutoStart(true), sec(100))
        assertEquals(WorkoutPhaseKind.ACTIVE, tr.state.phase)
        assertEquals(sec(100), tr.state.phaseStartedAt)
        assertTrue(tr.state.settings.autoStart)
        assertTrue(WorkoutEffect.PersistAutoStart(true) in tr.effects)
        assertTrue(ClosePhase(WorkoutPhase.END_AUTO_START, sec(100)) in tr.effects)

        // During a running rest it only changes the setting (the timeout will auto-start)
        val rest = begin(item(1)).on(Done, sec(0)).state
        val on = rest.on(WorkoutEvent.SetAutoStart(true), sec(10))
        assertEquals(listOf(WorkoutEffect.PersistAutoStart(true)), on.effects)
        assertEquals(WorkoutPhaseKind.ACTIVE, on.state.on(RestTimeout, sec(90)).state.phase)
    }

    @Test
    fun finish_cancelsTheTimer_andFinishesTheSession() {
        val tr = begin(item(1)).on(Done, sec(0)).state.on(WorkoutEvent.Finish, sec(10))
        assertEquals(listOf(CancelRestTimeout, WorkoutEffect.FinishSession(sec(10))), tr.effects)
    }

    // ----- Pause -----

    @Test
    fun pauseDuringActive_freezesTheSetAndWorkoutClocks_andCardioMinutes() {
        val s = begin(item(1, type = ExerciseType.CARDIO, target = 1, prefills = listOf(SetPrefill(0.0, 20))))
        val p = s.on(Pause, sec(90))
        assertEquals(listOf(OpenPause(sec(90), 1, 0)), p.effects)
        assertTrue(p.state.isPaused)
        // Frozen at the pause, however late it is
        assertEquals(90_000L, p.state.activeElapsedMillis(sec(1000)))
        assertEquals(90_000L, p.state.workoutElapsedMillis(sec(1000)))
        assertEquals(2, p.state.currentMinutes(sec(1000)))

        val r = p.state.on(Resume, sec(600))
        assertEquals(listOf(ClosePause(WorkoutPhase.END_RESUME, sec(600))), r.effects)
        assertFalse(r.state.isPaused)
        assertEquals(510_000L, r.state.pausedMillis)
        assertEquals(510_000L, r.state.phasePausedMillis)
        assertEquals(sec(510), r.state.phaseClockOrigin)
        assertEquals(100_000L, r.state.activeElapsedMillis(sec(610)))
        // Done stores the unpaused minutes: 100 s -> 2 min
        assertEquals(CheckInSet(1, 0, 2, 0.0, sec(610)), r.state.on(Done, sec(610)).effects[0])
    }

    @Test
    fun pauseDuringRest_keepsTheRemainingRest_noTimeoutWhilePaused_andResumeReschedules() {
        val s = begin(item(1)).on(Done, sec(0)).state // rest over at 90
        val p = s.on(Pause, sec(30))
        assertEquals(listOf(CancelRestTimeout, OpenPause(sec(30), 1, 1)), p.effects)
        assertEquals(60_000L, p.state.remainingRestMillis(sec(500)))
        assertEquals(0L, p.state.extraRestMillis(sec(500)))
        // A (stale) timeout while paused does nothing
        val t = p.state.on(RestTimeout, sec(500))
        assertEquals(p.state, t.state)
        assertTrue(t.effects.isEmpty())

        val r = p.state.on(Resume, sec(200))
        assertEquals(sec(260), r.state.restOverAt)
        assertEquals(listOf(ClosePause(WorkoutPhase.END_RESUME, sec(200)), ScheduleRestTimeout(sec(260))), r.effects)
        assertEquals(60_000L, r.state.remainingRestMillis(sec(200)))
        assertTrue(r.state.on(RestTimeout, sec(259)).effects.isEmpty())
        val over = r.state.on(RestTimeout, sec(260))
        assertTrue(over.state.isExtraRest)
        assertEquals(listOf(PlayRestOverAlert), over.effects)
        assertEquals(5_000L, over.state.extraRestMillis(sec(265)))
    }

    @Test
    fun pause_onARestAlreadyOver_timesItOutFirst() {
        val s = begin(item(1), autoStart = true).on(Done, sec(0)).state
        val p = s.on(Pause, sec(91))
        assertEquals(
            listOf(
                ClosePhase(WorkoutPhase.END_AUTO_START, sec(90)),
                OpenPhase(WorkoutPhase.TYPE_ACTIVE, 1, 1, sec(90)),
                PlayRestOverAlert,
                OpenPause(sec(91), 1, 1)
            ),
            p.effects
        )
        assertEquals(WorkoutPhaseKind.ACTIVE, p.state.phase)
        assertTrue(p.state.isPaused)
        // Extra rest (auto-start off): no timer to cancel
        val extra = begin(item(1)).on(Done, sec(0)).state.on(RestTimeout, sec(90)).state
        assertEquals(listOf(OpenPause(sec(100), 1, 1)), extra.on(Pause, sec(100)).effects)
        assertEquals(10_000L, extra.on(Pause, sec(100)).state.extraRestMillis(sec(999)))
    }

    @Test
    fun workoutElapsed_excludesEveryPause_andPhasePausedResetsWithThePhase() {
        var s = begin(item(1))
        s = s.on(Pause, sec(60)).state.on(Resume, sec(100)).state // 40 s in the set
        s = s.on(Done, sec(130)).state                            // rest from 130
        assertEquals(0L, s.phasePausedMillis)
        s = s.on(Pause, sec(140)).state
        assertEquals(100_000L, s.workoutElapsedMillis(sec(999)))
        s = s.on(Resume, sec(200)).state                         // 60 s in the rest
        assertEquals(100_000L, s.pausedMillis)
        assertEquals(60_000L, s.phasePausedMillis)
        assertEquals(110_000L, s.workoutElapsedMillis(sec(210)))
        assertEquals(sec(130 + 60 + 90), s.restOverAt)
        assertEquals(20_000L, s.phaseElapsedMillis(sec(210)))
    }

    @Test
    fun whilePaused_onlyResumeFinishEditsAndSettingsDoAnything() {
        val p = begin(item(1), item(2)).on(Pause, sec(10)).state
        listOf(Done, StartNow, WorkoutEvent.Skip, WorkoutEvent.JumpTo(2), RestTimeout, Pause).forEach {
            assertEquals(Transition(p), p.on(it, sec(20)))
        }
        assertEquals(12, p.on(WorkoutEvent.EditCurrent(12, null), sec(20)).state.currentReps)
        assertEquals(9, p.on(WorkoutEvent.AdjustCurrent(1, 0.0), sec(20)).state.currentReps)
        assertEquals(listOf(WorkoutEffect.PersistRestSeconds(120)), p.on(WorkoutEvent.SetRest(120), sec(20)).effects)
        // Finish closes the pause too
        assertEquals(
            listOf(CancelRestTimeout, ClosePause(WorkoutPhase.END_FINISH, sec(30)), WorkoutEffect.FinishSession(sec(30))),
            p.on(WorkoutEvent.Finish, sec(30)).effects
        )
        // Resume without a pause does nothing
        val running = begin(item(1))
        assertEquals(Transition(running), running.on(Resume, sec(5)))
    }

    @Test
    fun restShortenedWhilePaused_timesOutAtResume_notInThePast() {
        val p = begin(item(1), autoStart = true).on(Done, sec(0)).state.on(Pause, sec(60)).state
        val shorter = p.on(WorkoutEvent.SetRest(30), sec(70))
        assertEquals(listOf(WorkoutEffect.PersistRestSeconds(30), WorkoutEffect.UpdateRestPlanned(30)), shorter.effects)
        assertEquals(WorkoutPhaseKind.REST, shorter.state.phase)
        assertEquals(0L, shorter.state.remainingRestMillis(sec(80)))
        val r = shorter.state.on(Resume, sec(100))
        assertEquals(
            listOf(
                ClosePause(WorkoutPhase.END_RESUME, sec(100)),
                ClosePhase(WorkoutPhase.END_AUTO_START, sec(100)),
                OpenPhase(WorkoutPhase.TYPE_ACTIVE, 1, 1, sec(100)),
                PlayRestOverAlert
            ),
            r.effects
        )
        assertEquals(sec(100), r.state.phaseStartedAt)
        assertEquals(0L, r.state.phasePausedMillis)
        // Turning auto-start on in a paused extra rest only stores it
        val extra = begin(item(1)).on(Done, sec(0)).state.on(RestTimeout, sec(90)).state.on(Pause, sec(95)).state
        val on = extra.on(WorkoutEvent.SetAutoStart(true), sec(96))
        assertEquals(listOf(WorkoutEffect.PersistAutoStart(true)), on.effects)
        assertEquals(WorkoutPhaseKind.REST, on.state.phase)
    }

    @Test
    fun existingFlow_withoutPauses_hasNoPauseTime() {
        val s = begin(item(1)).on(Done, sec(30)).state
        assertEquals(0L, s.pausedMillis)
        assertEquals(sec(120), s.restOverAt)
        assertEquals(50_000L, s.workoutElapsedMillis(sec(50)))
    }

    // ----- Editing the last done set -----

    @Test
    fun editLastDone_updatesTheDoneSet_andEmitsTheUpdate_clamped() {
        var s = begin(item(1)).on(Done, sec(10)).state.withCheckedInSet(1, 0, 0, 77)
        val last = s.lastDoneSet!!
        assertEquals(1, last.number)
        assertEquals(3, last.total)
        assertEquals(DoneSet(0, 8, 50.0, sec(10), 77), last.set)

        val e = s.on(EditLastDone(10, 52.5), sec(20))
        assertEquals(listOf(UpdateDoneSet(1, 0, 77, 10, 52.5)), e.effects)
        assertEquals(DoneSet(0, 10, 52.5, sec(10), 77), e.state.items[0].doneSets.single())
        s = e.state
        // Steps add up from the edited values, clamped at 0
        s = s.on(AdjustLastDone(2, 2.5), sec(21)).state
        assertEquals(DoneSet(0, 12, 55.0, sec(10), 77), s.lastDoneSet!!.set)
        val a = s.on(AdjustLastDone(-20, -100.0), sec(22))
        assertEquals(listOf(UpdateDoneSet(1, 0, 77, 0, 0.0)), a.effects)
        // No change: no write
        assertTrue(a.state.on(AdjustLastDone(-1, 0.0), sec(23)).effects.isEmpty())
        // The next set's reps are untouched; its weight follows the edited last set (2.3.1 carry-over)
        assertEquals(8, a.state.currentReps)
        assertEquals(0.0, a.state.currentWeight, 0.0)
        // Still editable while paused
        assertEquals(1, a.state.on(Pause, sec(24)).state.on(EditLastDone(5, null), sec(25)).effects.size)
        // Starting the next set ends it
        val next = a.state.on(StartNow, sec(30)).state
        assertNull(next.lastDoneSet)
        assertTrue(next.on(EditLastDone(5, null), sec(31)).effects.isEmpty())
    }

    @Test
    fun editLastDone_cardioAtLeastOneMinute_bodyweightNoWeight_andOnceComplete() {
        val cardio = begin(item(1, type = ExerciseType.CARDIO, target = 1, prefills = listOf(SetPrefill(0.0, 20)))).on(Done, sec(125)).state
        assertEquals(WorkoutPhaseKind.COMPLETE, cardio.phase)
        assertEquals(listOf(UpdateDoneSet(1, 0, null, 1, 0.0)), cardio.on(AdjustLastDone(-10, 5.0), sec(130)).effects)

        val body = begin(item(1, type = ExerciseType.BODYWEIGHT, prefills = List(3) { SetPrefill(0.0, 15) })).on(Done, sec(9)).state
        assertEquals(listOf(UpdateDoneSet(1, 0, null, 20, 0.0)), body.on(EditLastDone(20, 30.0), sec(10)).effects)

        // Skipping away (or jumping) ends it too
        val skipped = begin(item(1), item(2)).on(Done, sec(5)).state.on(WorkoutEvent.Skip, sec(6)).state
        assertNull(skipped.lastDone)
    }

    @Test
    fun lastDone_followsTheStoredSetIndex_whenTheStoreMovedIt() {
        val s = begin(item(1)).on(Done, sec(10)).state.withCheckedInSet(1, 0, 3, 77)
        assertEquals(DoneRef(1, 3), s.lastDone)
        assertEquals(77L, s.lastDoneSet!!.set.setId)
    }

    @Test
    fun cardioMinutes_isCeilOfElapsed_atLeastOne() {
        assertEquals(1, cardioMinutes(0))
        assertEquals(1, cardioMinutes(60))
        assertEquals(2, cardioMinutes(61))
        assertEquals(30, cardioMinutes(1800))
        assertEquals(1, cardioMinutes(-5))
    }

    @Test
    fun workoutKcalPerSet_matchesEachType() {
        // Strength: per set
        assertEquals(6.0, workoutKcalPerSet(ExerciseType.STRENGTH, 6.0, listOf(8, 8, 8)), 1e-9)
        // Bodyweight: the log's kcal (sets x kcalPerSet) is total reps x per-rep
        val reps = listOf(10, 20, 15)
        val perSet = workoutKcalPerSet(ExerciseType.BODYWEIGHT, 0.5, reps)
        assertEquals(45 * 0.5, perSet * reps.size, 1e-9)
        // Cardio: minutes x per-minute with one set
        assertEquals(25 * 8.0, workoutKcalPerSet(ExerciseType.CARDIO, 8.0, listOf(25)), 1e-9)
        assertEquals(0.0, workoutKcalPerSet(ExerciseType.BODYWEIGHT, 0.5, emptyList()), 0.0)
    }
}
