package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.LoggedSession
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.model.WorkoutSession
import com.offlinelabs.nutcracker.data.workout.SetPrefill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

/** rebuildState must give back what the live engine had, from what its effects stored. */
class WorkoutRebuildTest {

    private val utc = ZoneOffset.UTC
    private val t0 = 1_700_000_000_000L // whole seconds: stored completedAt has second precision
    private fun sec(s: Long) = t0 + s * 1000

    private val bench = Exercise(id = 1, name = "Bench", category = "strength", defaultSets = 2, defaultReps = 8, defaultWeight = 40.0, kcalBurnedPerUnit = 5.0)
    private val pushUp = Exercise(id = 2, name = "Push-up", category = "stretching", defaultSets = 2, defaultReps = 15, kcalBurnedPerUnit = 0.4)
    private val run = Exercise(id = 3, name = "Run", category = "cardio", defaultReps = 20, kcalBurnedPerUnit = 10.0)

    private val items = listOf(buildWorkoutItem(bench, emptyList()), buildWorkoutItem(pushUp, emptyList()), buildWorkoutItem(run, emptyList()))

    /** Stores effects the way WorkoutSessionController does. */
    private class FakeDb(var session: WorkoutSession) {
        val phases = mutableListOf<WorkoutPhase>()
        /** Sets of slots doing their own exercise, by exercise (= slot) id. */
        val sets = mutableMapOf<Long, MutableList<ExerciseSet>>()
        /** Sets of stand-ins, by (slot id, exercise id). */
        val standInSets = mutableMapOf<Pair<Long, Long>, MutableList<ExerciseSet>>()
        private var nextId = 100L
        private var nextPhaseId = 1000L

        fun setsOf(slot: Long, exercise: Long): MutableList<ExerciseSet> =
            if (slot == exercise) sets.getOrPut(exercise) { mutableListOf() }
            else standInSets.getOrPut(slot to exercise) { mutableListOf() }

        /** The routine's sets of each item's slot, as the controller reads them (see routineSetsBySlot). */
        fun setsBySlot(items: List<WorkoutItem>): Map<Long, List<ExerciseSet>> =
            items.associate { it.slotExerciseId to setsOf(it.slotExerciseId, it.exerciseId).toList() }

        fun apply(tr: Transition, zone: ZoneOffset): WorkoutState {
            var state = tr.state
            var lastSetId: Long? = null
            for (e in tr.effects) when (e) {
                is WorkoutEffect.CheckInSet -> {
                    val id = nextId++
                    setsOf(e.slotExerciseId, e.exerciseId)
                        .add(ExerciseSet(id, 1, e.setIndex, e.weight, e.reps, localDateTimeString(e.at, zone)))
                    lastSetId = id
                    state = state.withCheckedInSet(e.slotExerciseId, e.setIndex, e.setIndex, id)
                }
                is WorkoutEffect.ClosePhase -> phases.replaceAll {
                    if (it.endedAt == null && it.type != WorkoutPhase.TYPE_PAUSE) {
                        it.copy(endedAt = e.endedAt, endReason = e.reason, setId = if (e.attachCheckedInSet) lastSetId else it.setId)
                    } else it
                }
                is WorkoutEffect.OpenPhase -> phases += WorkoutPhase(
                    id = nextPhaseId++, sessionId = session.id, type = e.type, exerciseId = e.exerciseId,
                    setIndex = e.setIndex, startedAt = e.startedAt, plannedSeconds = e.plannedSeconds
                )
                is WorkoutEffect.OpenPause -> phases += WorkoutPhase(
                    id = nextPhaseId++, sessionId = session.id, type = WorkoutPhase.TYPE_PAUSE,
                    exerciseId = e.exerciseId, setIndex = e.setIndex, startedAt = e.at
                )
                is WorkoutEffect.ClosePause -> phases.replaceAll {
                    if (it.endedAt == null && it.type == WorkoutPhase.TYPE_PAUSE) it.copy(endedAt = e.endedAt, endReason = e.reason) else it
                }
                is WorkoutEffect.UpdateDoneSet -> setsOf(e.slotExerciseId, e.exerciseId).replaceAll {
                    if (it.id == e.setId) it.copy(reps = e.reps, weight = e.weight) else it
                }
                is WorkoutEffect.UpdateSession -> session = session.copy(
                    currentExerciseId = e.currentExerciseId, skippedExerciseIds = WorkoutSession.encodeSkippedIds(e.skippedIds)
                )
                is WorkoutEffect.UpdateSwaps -> session = session.copy(swaps = WorkoutSession.encodeSwaps(e.swaps))
                is WorkoutEffect.UpdateRestPlanned -> phases.replaceAll {
                    if (it.endedAt == null && it.type == WorkoutPhase.TYPE_REST) it.copy(plannedSeconds = e.seconds) else it
                }
                else -> Unit
            }
            return state
        }
    }

    /** [routine] are the slots' own items; [exercises] the items any exercise (stand-ins too) is built as. */
    private inner class Run(
        autoStart: Boolean,
        preDone: Map<Long, List<ExerciseSet>> = emptyMap(),
        val routine: List<WorkoutItem> = items,
        val exercises: Map<Long, WorkoutItem> = routine.associateBy { it.exerciseId }
    ) {
        val settings = WorkoutRuntimeSettings(90, autoStart)
        val db = FakeDb(WorkoutSession(id = 7, routineId = 10, gymId = 3, startedAt = t0))
        var state: WorkoutState

        init {
            preDone.forEach { (k, v) -> db.sets[k] = v.toMutableList() }
            val base = WorkoutState(
                sessionId = 7, routineId = 10, routineName = "Push", gymId = 3, sessionStartedAt = t0,
                items = attachDoneSets(routine, db.sets, utc), currentIndex = -1, phase = WorkoutPhaseKind.COMPLETE,
                phaseStartedAt = t0, settings = settings
            )
            state = db.apply(WorkoutEngine.begin(base, t0), utc)
        }

        fun on(event: WorkoutEvent, at: Long) {
            state = db.apply(WorkoutEngine.reduce(state, event, at), utc)
        }

        /** What the controller's replaceCurrent feeds the engine: the item with its sets of the slot. */
        fun replace(exerciseId: Long, at: Long) {
            val built = exercises.getValue(exerciseId).inSlotOf(state.currentItem!!)
            on(WorkoutEvent.ReplaceCurrent(attachDoneSets(listOf(built), db.setsBySlot(listOf(built)), utc).single()), at)
        }

        /** The items the controller builds on restore: each slot with the session's swap, if any. */
        fun restoredItems(): List<WorkoutItem> {
            val swaps = db.session.swapMap()
            return routine.map { slot -> swaps[slot.slotExerciseId]?.let { exercises.getValue(it).inSlotOf(slot) } ?: slot }
        }

        fun rebuild(now: Long): Transition {
            val restored = restoredItems()
            // The settings as persisted by the live run (rest/auto-start changes go to prefs)
            return rebuildState(db.session, "Push", db.phases.toList(), restored, db.setsBySlot(restored), state.settings, now, utc)
        }
    }

    @Test
    fun activeOpen_rebuildsToTheLiveState() {
        val r = Run(autoStart = false)
        r.on(WorkoutEvent.EditCurrent(10, 45.0), sec(5))
        r.on(WorkoutEvent.Done, sec(30))
        r.on(WorkoutEvent.StartNow, sec(60))
        val rebuilt = r.rebuild(sec(75))
        assertEquals(r.state, rebuilt.state)
        assertTrue(rebuilt.effects.isEmpty())
        assertEquals(WorkoutPhaseKind.ACTIVE, rebuilt.state.phase)
        assertEquals(listOf(DoneSet(0, 10, 45.0, sec(30), 100)), rebuilt.state.items[0].doneSets)
        // The DONE phase holds the set
        assertEquals(100L, r.db.phases.first { it.endReason == WorkoutPhase.END_DONE }.setId)
    }

    @Test
    fun restOpenWithinTime_rebuildsAndReschedules() {
        val r = Run(autoStart = false)
        r.on(WorkoutEvent.Done, sec(30))
        r.on(WorkoutEvent.AdjustRest(30), sec(40))
        val rebuilt = r.rebuild(sec(100))
        assertEquals(r.state, rebuilt.state)
        assertEquals(listOf(WorkoutEffect.ScheduleRestTimeout(sec(150))), rebuilt.effects)
    }

    @Test
    fun restOpenPastRestOverAt_autoStartOn_startsActiveAtRestOverAt() {
        val r = Run(autoStart = true)
        r.on(WorkoutEvent.Done, sec(30))
        val rebuilt = r.rebuild(sec(500))
        r.on(WorkoutEvent.RestTimeout, sec(500)) // what the live timer would have done
        assertEquals(r.state, rebuilt.state)
        assertEquals(sec(120), rebuilt.state.phaseStartedAt)
        assertEquals(
            listOf(
                WorkoutEffect.ClosePhase(WorkoutPhase.END_AUTO_START, sec(120)),
                WorkoutEffect.OpenPhase(WorkoutPhase.TYPE_ACTIVE, 1, 1, sec(120))
            ),
            rebuilt.effects
        ) // no alert for a rest that ended while the app was dead
    }

    @Test
    fun restOpenPastRestOverAt_autoStartOff_isExtraRest() {
        val r = Run(autoStart = false)
        r.on(WorkoutEvent.Done, sec(30))
        val rebuilt = r.rebuild(sec(500))
        r.on(WorkoutEvent.RestTimeout, sec(500))
        assertEquals(r.state, rebuilt.state)
        assertTrue(rebuilt.state.isExtraRest)
        assertTrue(rebuilt.effects.isEmpty())
    }

    @Test
    fun skipsJumpsAndCompletion_rebuild() {
        val r = Run(autoStart = false)
        r.on(WorkoutEvent.Skip, sec(10))           // skip bench -> push-ups
        r.on(WorkoutEvent.Done, sec(40))           // push-ups set 1 -> rest
        assertEquals(r.state, r.rebuild(sec(50)).state)
        r.on(WorkoutEvent.JumpTo(3), sec(60))      // run
        assertEquals(r.state, r.rebuild(sec(70)).state)
        r.on(WorkoutEvent.Done, sec(660))          // 10 minutes -> back to push-ups (rest)
        assertEquals(10, r.db.sets.getValue(3).single().reps)
        r.on(WorkoutEvent.StartNow, sec(700))
        r.on(WorkoutEvent.Done, sec(730))          // push-ups done -> complete (bench skipped)
        assertEquals(WorkoutPhaseKind.COMPLETE, r.state.phase)
        val rebuilt = r.rebuild(sec(800))
        assertEquals(r.state, rebuilt.state)
        assertEquals(listOf(1L), rebuilt.state.skippedIds)
        assertTrue(rebuilt.effects.isEmpty())
    }

    @Test
    fun setsTickedBeforeTheWorkout_areDone_inBothPaths() {
        val pre = mapOf(1L to listOf(ExerciseSet(50, 1, 0, 40.0, 8, localDateTimeString(sec(-600), utc))))
        val r = Run(autoStart = false, preDone = pre)
        assertEquals(1, r.state.currentSetIndex)
        r.on(WorkoutEvent.Done, sec(30))
        assertEquals(listOf(0, 1), r.db.sets.getValue(1).map { it.setIndex })
        assertEquals(WorkoutPhaseKind.REST, r.state.phase)
        assertEquals(1, r.state.currentIndex) // bench (2 sets) done -> push-ups
        assertEquals(r.state, r.rebuild(sec(40)).state)
    }

    @Test
    fun pausedDuringRest_rebuildsPaused_withThePausedTotals() {
        val r = Run(autoStart = false)
        r.on(WorkoutEvent.Pause, sec(10)); r.on(WorkoutEvent.Resume, sec(40))   // 30 s in the set
        r.on(WorkoutEvent.Done, sec(60))                                        // rest from 60 (90 s)
        r.on(WorkoutEvent.Pause, sec(70)); r.on(WorkoutEvent.Resume, sec(100))  // 30 s in the rest
        r.on(WorkoutEvent.Pause, sec(110))                                      // 20 s of rest done
        val rebuilt = r.rebuild(sec(5000))
        assertEquals(r.state, rebuilt.state)
        assertTrue(rebuilt.effects.isEmpty()) // no timer while paused
        assertTrue(rebuilt.state.isPaused)
        assertEquals(60_000L, rebuilt.state.pausedMillis)
        assertEquals(30_000L, rebuilt.state.phasePausedMillis)
        assertEquals(70_000L, rebuilt.state.remainingRestMillis(sec(5000)))
        assertEquals(50_000L, rebuilt.state.workoutElapsedMillis(sec(5000)))
        assertEquals(DoneRef(1, 0), rebuilt.state.lastDone)

        // Resuming the rebuilt state goes on like the live one
        val live = WorkoutEngine.reduce(r.state, WorkoutEvent.Resume, sec(5000))
        assertEquals(live, WorkoutEngine.reduce(rebuilt.state, WorkoutEvent.Resume, sec(5000)))
        assertEquals(WorkoutEffect.ScheduleRestTimeout(sec(5070)), live.effects.last())
    }

    @Test
    fun pausedDuringActive_andInExtraRest_andComplete_rebuild() {
        val active = Run(autoStart = false)
        active.on(WorkoutEvent.Pause, sec(5)); active.on(WorkoutEvent.Resume, sec(15))
        active.on(WorkoutEvent.Pause, sec(20))
        assertEquals(active.state, active.rebuild(sec(900)).state)
        assertEquals(10_000L, active.rebuild(sec(900)).state.activeElapsedMillis(sec(900)))

        val extra = Run(autoStart = false)
        extra.on(WorkoutEvent.Done, sec(30))
        extra.on(WorkoutEvent.RestTimeout, sec(120))
        extra.on(WorkoutEvent.Pause, sec(130))
        val rebuiltExtra = extra.rebuild(sec(900))
        assertEquals(extra.state, rebuiltExtra.state)
        assertTrue(rebuiltExtra.state.isExtraRest)

        val complete = Run(autoStart = false)
        complete.on(WorkoutEvent.Skip, sec(10))  // bench
        complete.on(WorkoutEvent.Skip, sec(20))  // push-ups -> run
        complete.on(WorkoutEvent.Done, sec(200)) // complete
        complete.on(WorkoutEvent.Pause, sec(300))
        val rebuiltComplete = complete.rebuild(sec(900))
        assertEquals(complete.state, rebuiltComplete.state)
        assertEquals(DoneRef(3, 0), rebuiltComplete.state.lastDone)
        assertTrue(rebuiltComplete.effects.isEmpty())
    }

    @Test
    fun lastDoneSet_isRebuilt_withItsEditedValues() {
        val r = Run(autoStart = false)
        r.on(WorkoutEvent.Done, sec(30))
        r.on(WorkoutEvent.EditLastDone(12, 47.5), sec(40))
        assertEquals(12, r.db.sets.getValue(1).single().reps)
        val rebuilt = r.rebuild(sec(50))
        assertEquals(r.state, rebuilt.state)
        assertEquals(DoneSet(0, 12, 47.5, sec(30), 100), rebuilt.state.lastDoneSet!!.set)
    }

    @Test
    fun noOpenPhase_withExercisesLeft_resumesActiveNow() {
        val session = WorkoutSession(id = 7, routineId = 10, startedAt = t0, currentExerciseId = 2)
        val tr = rebuildState(session, "Push", emptyList(), items, emptyMap(), WorkoutRuntimeSettings(90, false), sec(5), utc)
        assertEquals(WorkoutPhaseKind.ACTIVE, tr.state.phase)
        assertEquals(1, tr.state.currentIndex)
        assertEquals(sec(5), tr.state.phaseStartedAt)
        assertEquals(WorkoutEffect.OpenPhase(WorkoutPhase.TYPE_ACTIVE, 2, 0, sec(5)), tr.effects.last())
    }

    @Test
    fun buildWorkoutItem_prefillsFromLastSession_elseDefaults() {
        val last = listOf(ExerciseSet(1, 9, 0, 60.0, 8), ExerciseSet(2, 9, 1, 65.0, 6))
        val item = buildWorkoutItem(bench.copy(defaultSets = 3), last)
        assertEquals(ExerciseType.STRENGTH, item.type)
        assertEquals(3, item.targetSets)
        assertEquals(SetPrefill(60.0, 8), item.prefillFor(0))
        assertEquals(SetPrefill(65.0, 6), item.prefillFor(1))
        assertEquals(SetPrefill(65.0, 6), item.prefillFor(2))
        assertEquals(SetPrefill(65.0, 6), item.prefillFor(7))

        val fresh = buildWorkoutItem(pushUp, emptyList())
        assertEquals(ExerciseType.BODYWEIGHT, fresh.type)
        assertEquals(SetPrefill(0.0, 15), fresh.prefillFor(1))
        assertEquals(1, buildWorkoutItem(run, last).targetSets)
    }

    // ----- 2.3.1: own rest, weight carry-over, swaps -----

    private val dips = Exercise(id = 4, name = "Dips", category = "strength", defaultSets = 2, defaultReps = 10, defaultWeight = 10.0, kcalBurnedPerUnit = 4.0)
    private fun swapRun() = Run(
        autoStart = false,
        exercises = (items + buildWorkoutItem(dips, emptyList())).associateBy { it.exerciseId }
    )

    @Test
    fun ownRest_isRebuilt_andItsChipsStillLeaveTheSettingAlone() {
        val routine = listOf(buildWorkoutItem(bench.copy(restSeconds = 60), emptyList()), buildWorkoutItem(pushUp, emptyList()))
        val r = Run(autoStart = false, routine = routine)
        r.on(WorkoutEvent.Done, sec(30))
        assertEquals(60, r.state.restPlannedSeconds)
        val rebuilt = r.rebuild(sec(40))
        assertEquals(r.state, rebuilt.state)
        assertTrue(rebuilt.state.ownRest)
        assertTrue(WorkoutEngine.reduce(rebuilt.state, WorkoutEvent.AdjustRest(15), sec(41)).effects.none { it is WorkoutEffect.PersistRestSeconds })
    }

    @Test
    fun carriedOverWeight_survivesARebuild() {
        val r = Run(autoStart = false, routine = listOf(buildWorkoutItem(bench.copy(defaultSets = 3), emptyList())))
        r.on(WorkoutEvent.EditCurrent(null, 47.5), sec(5))
        r.on(WorkoutEvent.Done, sec(30))
        assertEquals(47.5, r.rebuild(sec(40)).state.currentWeight, 0.0) // shown during the rest
        r.on(WorkoutEvent.StartNow, sec(60))
        r.on(WorkoutEvent.EditLastDone(null, 45.0), sec(61)) // too late: the set already started
        val rebuilt = r.rebuild(sec(70))
        assertEquals(r.state, rebuilt.state)
        assertEquals(47.5, rebuilt.state.currentWeight, 0.0)
        assertEquals(8, rebuilt.state.currentReps)
    }

    @Test
    fun swapInActive_isStored_andRebuilds_withTheStandInsSets() {
        val r = swapRun()
        r.replace(4, sec(10))                       // bench -> dips
        assertEquals(mapOf(1L to 4L), r.db.session.swapMap())
        assertEquals(r.state, r.rebuild(sec(15)).state)
        r.on(WorkoutEvent.Done, sec(40))            // dips set 1 -> rest
        assertEquals(1, r.db.standInSets.getValue(1L to 4L).size)
        val rebuilt = r.rebuild(sec(50))
        assertEquals(r.state, rebuilt.state)
        assertEquals("Dips", rebuilt.state.currentItem!!.name)
        assertEquals("Bench", rebuilt.state.currentItem!!.slotName)
        assertEquals(DoneRef(1, 0, 4), rebuilt.state.lastDone)
        // Bench's own sets are not the stand-in's
        assertTrue(r.db.sets[1].isNullOrEmpty())
    }

    @Test
    fun swapInRest_rebuilds_andSwapBackGetsTheOriginalsSetsAgain() {
        val r = swapRun()
        r.on(WorkoutEvent.Done, sec(30))            // bench set 1 -> rest
        r.replace(4, sec(40))                       // the next set is dips
        val rebuilt = r.rebuild(sec(45))
        // The bench set can't be edited any more either way (the live ref just dangles)
        assertNull(r.state.lastDoneSet)
        assertEquals(r.state.copy(lastDone = null), rebuilt.state)
        r.on(WorkoutEvent.StartNow, sec(60))
        r.on(WorkoutEvent.Done, sec(90))            // dips set 1
        r.on(WorkoutEvent.StartNow, sec(120))
        r.replace(1, sec(130))                      // back to bench: its set 1 is done
        assertTrue(r.db.session.swapMap().isEmpty())
        assertEquals(1, r.state.currentItem!!.doneCount)
        assertEquals(1, r.state.currentSetIndex)
        assertEquals(r.state, r.rebuild(sec(140)).state)
    }

    @Test
    fun skipAndJump_acrossASwap_rebuild() {
        val r = swapRun()
        r.replace(4, sec(10))
        r.on(WorkoutEvent.Skip, sec(20))            // slot 1 (doing dips) skipped
        assertEquals(listOf(1L), WorkoutSession.decodeSkippedIds(r.db.session.skippedExerciseIds))
        assertEquals(r.state, r.rebuild(sec(25)).state)
        r.on(WorkoutEvent.JumpTo(1), sec(30))       // back to slot 1, still dips
        assertEquals(1L, r.db.session.currentExerciseId)
        val rebuilt = r.rebuild(sec(35))
        assertEquals(r.state, rebuilt.state)
        assertEquals(4L, rebuilt.state.currentItem!!.exerciseId)
    }

    @Test
    fun routineSetsBySlot_matchesExerciseAndSlot_andStandInsBySlotTakesTheLatest() {
        fun log(id: Long, exercise: Long, slot: Long?, at: String) = ExerciseLog(
            id = id, exerciseId = exercise, logDate = "2023-11-14", logDateTime = at, weight = 0.0, reps = 8, sets = 1,
            caloriesBurned = 0.0, routineId = 10, routineSlotExerciseId = slot
        )
        fun set(id: Long, log: Long) = ExerciseSet(id, log, 0, 0.0, 8)
        val logs = listOf(
            LoggedSession(log(1, 1, null, "2023-11-14 10:00:00"), listOf(set(11, 1))),  // bench, own
            LoggedSession(log(2, 2, 1, "2023-11-14 10:05:00"), listOf(set(21, 2))),     // push-ups standing in for bench
            LoggedSession(log(3, 2, null, "2023-11-14 10:10:00"), listOf(set(31, 3))),  // push-ups, own
            LoggedSession(log(4, 4, 1, "2023-11-14 10:20:00"), listOf(set(41, 4)))      // dips standing in for bench
        )
        val own = listOf(buildWorkoutItem(bench, emptyList()), buildWorkoutItem(pushUp, emptyList()))
        assertEquals(mapOf(1L to listOf(11L), 2L to listOf(31L)), routineSetsBySlot(own, logs).mapValues { (_, s) -> s.map { it.id } })
        val swapped = listOf(buildWorkoutItem(dips, emptyList(), slot = bench), own[1])
        assertEquals(mapOf(1L to listOf(41L), 2L to listOf(31L)), routineSetsBySlot(swapped, logs).mapValues { (_, s) -> s.map { it.id } })
        assertEquals(mapOf(1L to 4L), standInsBySlot(listOf(1L, 2L), logs.map { it.log }))
        assertTrue(standInsBySlot(listOf(2L), logs.map { it.log }).isEmpty())
    }

    @Test
    fun buildWorkoutItem_carriesRestRirNotes_andTheSlot() {
        val routineBench = bench.copy(alternativeExerciseId = 4)
        val item = buildWorkoutItem(dips.copy(restSeconds = 75, rirTarget = 2, notes = "Lean forward"), emptyList(), routineBench, dips)
        assertEquals(4L, item.exerciseId)
        assertEquals(1L, item.slotExerciseId)
        assertEquals("Bench", item.slotName)
        assertTrue(item.isSwapped)
        assertEquals(75, item.restSeconds)
        assertEquals(2, item.rirTarget)
        assertEquals("Lean forward", item.notes)
        assertEquals(4L, item.slotAlternativeId)
        assertNull(withSessionAlternatives(listOf(item)).single().alternativeExerciseId) // swapped: none offered
        val own = buildWorkoutItem(routineBench, emptyList(), routineBench, dips)
        assertFalse(own.isSwapped)
        assertEquals(4L, withSessionAlternatives(listOf(own)).single().alternativeExerciseId)
    }

    @Test
    fun sessionStartDate_usesTheSessionsOwnOffset() {
        // 2023-11-14 22:13:20 UTC is already the 15th at UTC+3
        assertEquals("2023-11-14", sessionStartDate(WorkoutSession(routineId = 1, startedAt = t0, zoneOffsetMinutes = 0)))
        assertEquals("2023-11-15", sessionStartDate(WorkoutSession(routineId = 1, startedAt = t0, zoneOffsetMinutes = 180)))
    }
}
