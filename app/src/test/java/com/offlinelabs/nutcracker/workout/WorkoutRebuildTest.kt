package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.model.WorkoutSession
import com.offlinelabs.nutcracker.data.workout.SetPrefill
import org.junit.Assert.assertEquals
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
        val sets = mutableMapOf<Long, MutableList<ExerciseSet>>()
        private var nextId = 100L
        private var nextPhaseId = 1000L

        fun apply(tr: Transition, zone: ZoneOffset): WorkoutState {
            var state = tr.state
            var lastSetId: Long? = null
            for (e in tr.effects) when (e) {
                is WorkoutEffect.CheckInSet -> {
                    val id = nextId++
                    sets.getOrPut(e.exerciseId) { mutableListOf() }
                        .add(ExerciseSet(id, 1, e.setIndex, e.weight, e.reps, localDateTimeString(e.at, zone)))
                    lastSetId = id
                    state = state.withCheckedInSet(e.exerciseId, e.setIndex, e.setIndex, id)
                }
                is WorkoutEffect.ClosePhase -> phases.replaceAll {
                    if (it.endedAt == null) it.copy(endedAt = e.endedAt, endReason = e.reason, setId = if (e.attachCheckedInSet) lastSetId else it.setId) else it
                }
                is WorkoutEffect.OpenPhase -> phases += WorkoutPhase(
                    id = nextPhaseId++, sessionId = session.id, type = e.type, exerciseId = e.exerciseId,
                    setIndex = e.setIndex, startedAt = e.startedAt, plannedSeconds = e.plannedSeconds
                )
                is WorkoutEffect.UpdateSession -> session = session.copy(
                    currentExerciseId = e.currentExerciseId, skippedExerciseIds = WorkoutSession.encodeSkippedIds(e.skippedIds)
                )
                is WorkoutEffect.UpdateRestPlanned -> phases.replaceAll {
                    if (it.endedAt == null && it.type == WorkoutPhase.TYPE_REST) it.copy(plannedSeconds = e.seconds) else it
                }
                else -> Unit
            }
            return state
        }
    }

    private inner class Run(autoStart: Boolean, preDone: Map<Long, List<ExerciseSet>> = emptyMap()) {
        val settings = WorkoutRuntimeSettings(90, autoStart)
        val db = FakeDb(WorkoutSession(id = 7, routineId = 10, gymId = 3, startedAt = t0))
        val todaySets: Map<Long, List<ExerciseSet>> get() = db.sets
        var state: WorkoutState

        init {
            preDone.forEach { (k, v) -> db.sets[k] = v.toMutableList() }
            val base = WorkoutState(
                sessionId = 7, routineId = 10, routineName = "Push", gymId = 3, sessionStartedAt = t0,
                items = attachDoneSets(items, db.sets, utc), currentIndex = -1, phase = WorkoutPhaseKind.COMPLETE,
                phaseStartedAt = t0, settings = settings
            )
            state = db.apply(WorkoutEngine.begin(base, t0), utc)
        }

        fun on(event: WorkoutEvent, at: Long) {
            state = db.apply(WorkoutEngine.reduce(state, event, at), utc)
        }

        fun rebuild(now: Long): Transition =
            // The settings as persisted by the live run (rest/auto-start changes go to prefs)
            rebuildState(db.session, "Push", db.phases.toList(), items, todaySets, state.settings, now, utc)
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

    @Test
    fun sessionStartDate_usesTheSessionsOwnOffset() {
        // 2023-11-14 22:13:20 UTC is already the 15th at UTC+3
        assertEquals("2023-11-14", sessionStartDate(WorkoutSession(routineId = 1, startedAt = t0, zoneOffsetMinutes = 0)))
        assertEquals("2023-11-15", sessionStartDate(WorkoutSession(routineId = 1, startedAt = t0, zoneOffsetMinutes = 180)))
    }
}
