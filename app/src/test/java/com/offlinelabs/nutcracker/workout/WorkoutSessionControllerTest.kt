package com.offlinelabs.nutcracker.workout

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.offlinelabs.nutcracker.data.AppDatabase
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.Gym
import com.offlinelabs.nutcracker.data.model.Routine
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.model.WorkoutSession
import com.offlinelabs.nutcracker.data.repo.OfflineFoodLogRepository
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicLong

/** The controller against a real (in-memory) DB: what the effects store, finish, restore, wipe. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkoutSessionControllerTest {

    private val t0 = 1_700_000_000_000L // 2023-11-14 22:13:20 UTC
    private val now = AtomicLong(t0)
    private fun advance(seconds: Long) = now.addAndGet(seconds * 1000)

    private lateinit var db: AppDatabase
    private lateinit var repo: OfflineFoodLogRepository
    private val controllers = mutableListOf<WorkoutSessionController>()
    private val prefs = object : WorkoutPrefs {
        override var restSeconds = 90
        override var autoStart = false
    }
    private var routineId = 0L
    private var gymId = 0L
    private var benchId = 0L
    private var pushUpId = 0L

    @Before
    fun setUp() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = OfflineFoodLogRepository(
            db.mealDao(), db.userGoalDao(), db.mealCheckInDao(), db.exerciseDao(), db.exerciseLogDao(),
            db.pillDao(), db.pillCheckInDao(), db.recipeDao(), db.recipeIngredientDao(), db.gymDao(),
            db.routineDao(), db.mealCategoryDao(), db.workoutDao()
        )
        gymId = repo.upsertGym(Gym(name = "Gym"))
        benchId = repo.insertExercise(
            Exercise(name = "Bench", category = "strength", defaultSets = 2, defaultReps = 8, defaultWeight = 40.0, kcalBurnedPerUnit = 5.0, gymId = gymId)
        )
        pushUpId = repo.insertExercise(
            Exercise(name = "Push-up", category = "stretching", defaultSets = 2, defaultReps = 10, kcalBurnedPerUnit = 0.5, gymId = gymId)
        )
        val hidden = repo.insertExercise(Exercise(name = "Gone", gymId = gymId, isVisible = false))
        routineId = repo.saveRoutine(Routine(name = "Push", gymId = gymId), listOf(benchId, hidden, pushUpId))
    }

    @After
    fun tearDown() {
        controllers.forEach { it.close() }
        db.close()
    }

    private fun controller(sleep: suspend (Long) -> Unit = { awaitCancellation() }) =
        WorkoutSessionController(
            RepositoryWorkoutStore(repo), prefs, clock = { now.get() }, zone = { ZoneOffset.UTC }, sleep = sleep
        ).also { controllers += it }

    private suspend fun waitFor(condition: () -> Boolean) = withTimeout(5_000) {
        while (!condition()) delay(10)
    }

    @Test
    fun start_thenDone_storesTheSetInTheRoutineLog_andLinksItToThePhase() = runBlocking {
        val c = controller()
        val started = c.start(routineId) as WorkoutStartResult.Started
        assertEquals(listOf(benchId, pushUpId), started.state.items.map { it.exerciseId }) // hidden one left out
        assertEquals(WorkoutPhaseKind.ACTIVE, started.state.phase)
        assertTrue(c.start(routineId) is WorkoutStartResult.AlreadyActive)

        c.editCurrent(10, 45.0)
        advance(30)
        c.done()
        c.awaitIdle()

        val state = c.state.value!!
        assertEquals(WorkoutPhaseKind.REST, state.phase)
        val log = db.exerciseLogDao().getAllExerciseLogsSync().single()
        assertEquals(routineId, log.routineId)
        assertEquals("2023-11-14", log.logDate)
        assertEquals(5.0, log.caloriesBurned, 1e-9)
        val set = repo.getSetsForLog(log.id).single()
        assertEquals(10, set.reps)
        assertEquals(45.0, set.weight, 0.0)
        assertEquals("2023-11-14 22:13:50", set.completedAt)
        assertEquals(set.id, state.items[0].doneSets.single().setId)

        val phases = repo.getWorkoutPhases(state.sessionId)
        assertEquals(2, phases.size)
        assertEquals(WorkoutPhase.END_DONE, phases[0].endReason)
        assertEquals(set.id, phases[0].setId)
        assertEquals(WorkoutPhase.TYPE_REST, phases[1].type)
        assertNull(phases[1].endedAt)
        assertEquals(90, phases[1].plannedSeconds)

        // Rest changes are persisted to the settings and the open rest
        c.adjustRest(15)
        c.awaitIdle()
        assertEquals(105, prefs.restSeconds)
        assertEquals(105, repo.getOpenWorkoutPhase(state.sessionId)?.plannedSeconds)
    }

    @Test
    fun canStart_isFalseForUnknownOrEmptyRoutines_andTrueWithVisibleExercises() = runBlocking<Unit> {
        val c = controller()
        assertTrue(c.canStart(routineId))
        assertFalse(c.canStart(routineId + 999))
        val hidden = repo.insertExercise(Exercise(name = "Hidden only", isVisible = false))
        val onlyHidden = repo.saveRoutine(Routine(name = "Empty", gymId = gymId), listOf(hidden))
        assertFalse(c.canStart(onlyHidden))
    }

    @Test
    fun setsTickedBefore_continueInTheSameLog_andBodyweightKcalIsTotalReps() = runBlocking {
        repo.checkInSets(
            null,
            ExerciseLog(exerciseId = benchId, logDate = "2023-11-14", logDateTime = "2023-11-14 21:00:00",
                weight = 40.0, reps = 8, sets = 1, caloriesBurned = 0.0, routineId = routineId),
            listOf(ExerciseSet(logId = 0, setIndex = 0, weight = 40.0, reps = 8, completedAt = "2023-11-14 21:00:00")),
            5.0
        )
        val c = controller()
        val started = (c.start(routineId) as WorkoutStartResult.Started).state
        assertEquals(1, started.currentSetIndex)

        advance(20); c.done()                          // bench set 2 -> rest for push-ups
        advance(30); c.startNow()
        c.editCurrent(10, null); advance(20); c.done() // push-ups 10
        advance(30); c.startNow()
        c.editCurrent(20, null); advance(20); c.done() // push-ups 20 -> complete
        c.awaitIdle()

        assertEquals(WorkoutPhaseKind.COMPLETE, c.state.value!!.phase)
        val logs = db.exerciseLogDao().getAllExerciseLogsSync().groupBy { it.exerciseId }
        val benchLog = logs.getValue(benchId).single()
        assertEquals(listOf(0, 1), repo.getSetsForLog(benchLog.id).map { it.setIndex })
        assertEquals(10.0, benchLog.caloriesBurned, 1e-9)
        val pushLog = logs.getValue(pushUpId).single()
        assertEquals(2, pushLog.sets)
        assertEquals(30 * 0.5, pushLog.caloriesBurned, 1e-9)
    }

    @Test
    fun finish_closesThePhase_andKeepsTheSets() = runBlocking {
        val c = controller()
        val id = (c.start(routineId) as WorkoutStartResult.Started).state.sessionId
        advance(30); c.done()
        advance(10); c.finish()

        assertNull(c.state.value)
        assertNull(repo.getActiveWorkoutSession())
        assertEquals(WorkoutSession.STATUS_FINISHED, repo.getWorkoutSession(id)?.status)
        val phases = repo.getWorkoutPhases(id)
        assertTrue(phases.all { it.endedAt != null })
        assertEquals(WorkoutPhase.END_FINISH, phases.last().endReason)
        assertEquals(1, db.exerciseLogDao().getAllSetsSync().size)
    }

    @Test
    fun restore_rebuildsTheSameState_inANewController() = runBlocking {
        val first = controller()
        first.start(routineId)
        first.editCurrent(9, 42.5)
        advance(30); first.done()
        advance(10); first.skip()          // bench skipped -> push-ups
        advance(15); first.done()          // push-ups set 1 -> rest
        first.awaitIdle()
        val live = first.state.value!!
        first.close()

        advance(20)
        val second = controller()
        second.restore()
        assertEquals(live, second.state.value)
    }

    @Test
    fun restored_isFalseUntilRestoreCompletes_withOrWithoutASession() = runBlocking {
        val first = controller()
        first.start(routineId)
        first.close()

        val second = controller()
        assertEquals(false, second.restored.value)
        assertNull(second.state.value)
        second.restore()
        assertEquals(true, second.restored.value)
        assertTrue(second.state.value != null)
        second.finish()

        val third = controller()
        assertEquals(false, third.restored.value)
        third.restore()
        assertEquals(true, third.restored.value)
        assertNull(third.state.value)
    }

    @Test
    fun activeSessionWipedExternally_dropsTheState() = runBlocking {
        val c = controller()
        c.start(routineId)
        db.workoutDao().deleteAllPhases()
        db.workoutDao().deleteAllSessions()
        waitFor { c.state.value == null }
    }

    @Test
    fun editLastDone_updatesTheStoredSetInPlace_andTheLogsSummaryAndKcal() = runBlocking {
        val c = controller()
        val id = (c.start(routineId) as WorkoutStartResult.Started).state.sessionId
        advance(30); c.done()                         // bench 8 x 40
        c.editLastDone(null, 45.0)
        c.awaitIdle()
        val benchLog = db.exerciseLogDao().getAllExerciseLogsSync().single()
        val benchSet = repo.getSetsForLog(benchLog.id).single()
        assertEquals(45.0, benchSet.weight, 0.0)
        assertEquals(8, benchSet.reps)
        assertEquals(45.0, benchLog.weight, 0.0)       // the log's summary follows
        assertEquals(5.0, benchLog.caloriesBurned, 1e-9)
        // Same row, so the DONE phase still points at it
        assertEquals(benchSet.id, repo.getWorkoutPhases(id).first { it.endReason == WorkoutPhase.END_DONE }.setId)
        assertEquals(benchSet.id, c.state.value!!.lastDoneSet!!.set.setId)

        // Bodyweight: kcal follows the reps (per rep)
        advance(10); c.skip()                          // -> push-ups
        c.editCurrent(10, null); advance(20); c.done()
        c.adjustLastDone(repsDelta = 5)
        c.adjustLastDone(repsDelta = 5)                // fast taps add up
        c.awaitIdle()
        val pushLog = db.exerciseLogDao().getAllExerciseLogsSync().single { it.exerciseId == pushUpId }
        assertEquals(20, repo.getSetsForLog(pushLog.id).single().reps)
        assertEquals(20 * 0.5, pushLog.caloriesBurned, 1e-9)
        assertEquals(20, c.state.value!!.lastDoneSet!!.set.reps)
    }

    @Test
    fun pauseAndResume_arePersisted_survivesARestart_andIsLeftOutOfTheDuration() = runBlocking {
        val first = controller()
        val id = (first.start(routineId) as WorkoutStartResult.Started).state.sessionId
        advance(30); first.done()                      // rest from 30 (90 s)
        advance(10); first.pause()                     // 10 s of rest done
        first.awaitIdle()
        val pause = repo.getWorkoutPhases(id).single { it.type == WorkoutPhase.TYPE_PAUSE }
        assertNull(pause.endedAt)
        assertEquals(benchId, pause.exerciseId)
        // The rest stays open beside it
        assertEquals(WorkoutPhase.TYPE_REST, repo.getOpenWorkoutPhase(id)?.type)
        val live = first.state.value!!
        first.close()

        advance(600)                                   // the app was dead meanwhile
        val second = controller()
        second.restore()
        assertEquals(live, second.state.value)
        assertTrue(second.state.value!!.isPaused)
        assertEquals(80_000L, second.state.value!!.remainingRestMillis(now.get()))

        second.resume()
        second.awaitIdle()
        val resumed = repo.getWorkoutPhases(id).single { it.type == WorkoutPhase.TYPE_PAUSE }
        assertEquals(WorkoutPhase.END_RESUME, resumed.endReason)
        assertEquals(600_000L, resumed.durationMillis(0))
        assertFalse(second.state.value!!.isPaused)
        assertEquals(80_000L, second.state.value!!.remainingRestMillis(now.get()))
        assertNull(repo.getWorkoutPhases(id).single { it.type == WorkoutPhase.TYPE_REST }.endedAt)

        advance(20); second.pause()
        advance(40); second.finish()                   // finished while paused
        val phases = repo.getWorkoutPhases(id)
        assertTrue(phases.all { it.endedAt != null })
        assertEquals(WorkoutPhase.END_FINISH, phases.filter { it.type == WorkoutPhase.TYPE_PAUSE }.maxBy { it.startedAt }.endReason)
        // 700 s in all, 640 s of it paused
        assertEquals(60_000L, loadWorkoutSummary(repo, id)!!.durationMillis)
    }

    // ----- 2.3.1: own rest, weight carry-over, swaps -----

    private suspend fun insertDips(gym: Long? = gymId) = repo.insertExercise(
        Exercise(name = "Dips", category = "strength", defaultSets = 2, defaultReps = 10, defaultWeight = 10.0, kcalBurnedPerUnit = 4.0, gymId = gym)
    )

    @Test
    fun ownRest_drivesTheRestTimer_andItsChipsDontChangeTheSetting() = runBlocking {
        db.exerciseDao().updateExercise(db.exerciseDao().getExerciseByIdSync(benchId)!!.copy(restSeconds = 45))
        val c = controller()
        val id = (c.start(routineId) as WorkoutStartResult.Started).state.sessionId
        advance(30); c.done()
        c.awaitIdle()
        assertEquals(45, c.state.value!!.restPlannedSeconds)
        assertEquals(45, repo.getOpenWorkoutPhase(id)?.plannedSeconds)
        c.adjustRest(15)
        c.awaitIdle()
        assertEquals(60, repo.getOpenWorkoutPhase(id)?.plannedSeconds)
        assertEquals(90, prefs.restSeconds) // the global setting is untouched
        // After bench's last set the rest before push-ups is still bench's own
        advance(10); c.startNow(); advance(20); c.done()
        c.awaitIdle()
        assertEquals(1, c.state.value!!.currentIndex)
        assertEquals(45, repo.getOpenWorkoutPhase(id)?.plannedSeconds)
        // Push-ups have none: the global setting
        advance(10); c.startNow(); advance(20); c.done()
        c.awaitIdle()
        assertEquals(90, repo.getOpenWorkoutPhase(id)?.plannedSeconds)
    }

    @Test
    fun carriedOverWeight_isCheckedIn_andSurvivesARestore() = runBlocking {
        val first = controller()
        first.start(routineId)
        first.editCurrent(null, 47.5)
        advance(30); first.done()
        advance(30); first.startNow()
        first.awaitIdle()
        assertEquals(47.5, first.state.value!!.currentWeight, 0.0)
        val live = first.state.value!!
        first.close()

        val second = controller()
        second.restore()
        assertEquals(live, second.state.value)
        assertEquals(47.5, second.state.value!!.currentWeight, 0.0)
        advance(20); second.done()
        second.awaitIdle()
        val sets = repo.getSetsForLog(db.exerciseLogDao().getAllExerciseLogsSync().single().id)
        assertEquals(listOf(47.5, 47.5), sets.map { it.weight })
    }

    @Test
    fun swapToAlternative_andBack_logsUnderTheSlot_andTheExerciseTabCountsItDone() = runBlocking {
        val dipsId = insertDips()
        db.exerciseDao().setAlternative(benchId, dipsId)
        val c = controller()
        val started = (c.start(routineId) as WorkoutStartResult.Started).state
        assertEquals(dipsId, started.items[0].alternativeExerciseId)
        assertEquals("Dips", started.items[0].alternativeName)

        c.swapToAlternative()                          // ACTIVE: bench -> dips
        c.awaitIdle()
        val swapped = c.state.value!!.currentItem!!
        assertEquals(dipsId, swapped.exerciseId)
        assertEquals(benchId, swapped.slotExerciseId)
        assertEquals("Bench", swapped.slotName)
        assertEquals(10.0, c.state.value!!.currentWeight, 0.0) // dips' own prefill
        val session = repo.getActiveWorkoutSession()!!
        assertEquals(mapOf(benchId to dipsId), session.swapMap())
        assertEquals(benchId, session.currentExerciseId)

        advance(30); c.done()
        c.awaitIdle()
        val dipsLog = db.exerciseLogDao().getAllExerciseLogsSync().single()
        assertEquals(dipsId, dipsLog.exerciseId)
        assertEquals(routineId, dipsLog.routineId)
        assertEquals(benchId, dipsLog.routineSlotExerciseId)
        assertEquals(setOf(benchId to routineId), com.offlinelabs.nutcracker.data.workout.routineSlotDoneKeys(listOf(dipsLog)))

        c.swapToAlternative()                          // REST: back to bench, the rest goes on
        c.awaitIdle()
        assertEquals(WorkoutPhaseKind.REST, c.state.value!!.phase)
        assertEquals(benchId, c.state.value!!.currentItem!!.exerciseId)
        assertTrue(repo.getActiveWorkoutSession()!!.swapMap().isEmpty())
        advance(30); c.startNow(); advance(20); c.done()
        c.awaitIdle()
        val benchLog = db.exerciseLogDao().getAllExerciseLogsSync().single { it.exerciseId == benchId }
        assertEquals(routineId, benchLog.routineId)
        assertNull(benchLog.routineSlotExerciseId)
        assertEquals(1, c.state.value!!.items[0].doneCount) // the dips set doesn't count for bench
    }

    @Test
    fun replaceCurrent_andCandidates_excludeWhatTheSessionUses_andRespectTheGym() = runBlocking {
        val dipsId = insertDips()
        val sharedId = repo.insertExercise(Exercise(name = "Plank", category = "stretching", defaultReps = 60))
        val otherGym = repo.upsertGym(Gym(name = "Other"))
        val elsewhereId = insertDips(otherGym)
        val c = controller()
        c.start(routineId)
        val candidates = c.replacementCandidates().map { it.id }.toSet()
        assertEquals(setOf(dipsId, sharedId), candidates)   // not bench / push-ups / hidden / the other gym's

        advance(30); c.done()                               // bench set 1 -> rest
        c.replaceCurrent(dipsId)
        c.awaitIdle()
        assertEquals(WorkoutPhaseKind.REST, c.state.value!!.phase)
        assertEquals(dipsId, c.state.value!!.currentItem!!.exerciseId)
        assertEquals(setOf(sharedId), c.replacementCandidates().map { it.id }.toSet())
        assertFalse(elsewhereId in c.replacementCandidates().map { it.id })
        // Push-ups (another slot) can't be put in this slot
        c.replaceCurrent(pushUpId)
        c.awaitIdle()
        assertEquals(dipsId, c.state.value!!.currentItem!!.exerciseId)
    }

    @Test
    fun alternativeUsedBySession_isNotOffered() = runBlocking {
        db.exerciseDao().setAlternative(benchId, pushUpId)  // push-ups are a slot of the routine
        val c = controller()
        val started = (c.start(routineId) as WorkoutStartResult.Started).state
        assertNull(started.items[0].alternativeExerciseId)
        c.swapToAlternative()
        c.awaitIdle()
        assertEquals(benchId, c.state.value!!.currentItem!!.exerciseId)
        assertTrue(repo.getActiveWorkoutSession()!!.swapMap().isEmpty())
    }

    @Test
    fun swaps_surviveARestore_andTheNotificationAndSummaryShowTheStandIn() = runBlocking {
        val dipsId = insertDips()
        val first = controller()
        val id = (first.start(routineId) as WorkoutStartResult.Started).state.sessionId
        first.replaceCurrent(dipsId)
        advance(30); first.done()                      // dips set 1 -> rest
        first.awaitIdle()
        val live = first.state.value!!
        first.close()

        advance(20)
        val second = controller()
        second.restore()
        assertEquals(live, second.state.value)
        assertEquals("Dips", second.state.value!!.currentItem!!.name)
        val strings = WorkoutNotificationStrings(
            setTitle = { n, total, name -> "Set $n of $total · $name" }, resting = { "Resting · $it" },
            extraRest = "Extra", complete = "Complete", completeShort = "Done", reps = { "$it reps" },
            minutes = { "$it min" }, kg = { "$it kg" }, join = { a, b -> "$a · $b" }, paused = "Paused"
        )
        assertEquals("Resting · Set 2 of 2 · Dips", WorkoutNotifications.content(second.state.value!!, now.get(), strings).title)

        // Jump away and back by slot, then finish: the summary lists the stand-in
        second.jumpTo(pushUpId)
        second.jumpTo(benchId)
        second.awaitIdle()
        assertEquals(dipsId, second.state.value!!.currentItem!!.exerciseId)
        advance(10); second.finish()
        assertEquals(listOf("Dips"), loadWorkoutSummary(repo, id)!!.exercises.map { it.name })
    }

    @Test
    fun start_withAStandInLoggedBefore_startsThatSlotSwapped_withItsSets() = runBlocking {
        val dipsId = insertDips()
        repo.checkInSets(
            null,
            ExerciseLog(exerciseId = dipsId, logDate = "2023-11-14", logDateTime = "2023-11-14 21:00:00",
                weight = 12.5, reps = 10, sets = 1, caloriesBurned = 0.0, routineId = routineId, routineSlotExerciseId = benchId),
            listOf(ExerciseSet(logId = 0, setIndex = 0, weight = 12.5, reps = 10, completedAt = "2023-11-14 21:00:00")),
            4.0
        )
        val c = controller()
        val started = (c.start(routineId) as WorkoutStartResult.Started).state
        val slot = started.items[0]
        assertEquals(dipsId, slot.exerciseId)
        assertEquals(benchId, slot.slotExerciseId)
        assertEquals(1, slot.doneCount)
        assertEquals(1, started.currentSetIndex)
        assertEquals(12.5, started.currentWeight, 0.0)   // carried over from the set done before
        assertEquals(mapOf(benchId to dipsId), repo.getActiveWorkoutSession()!!.swapMap())
        assertEquals(0, started.items[1].doneCount)      // push-ups untouched
        // The next set goes into the same stand-in log
        advance(30); c.done()
        c.awaitIdle()
        val log = db.exerciseLogDao().getAllExerciseLogsSync().single()
        assertEquals(2, repo.getSetsForLog(log.id).size)
        assertEquals(benchId, log.routineSlotExerciseId)
    }

    @Test
    fun restTimer_autoStartOff_givesExtraRestAndTheAlert() = runBlocking {
        val c = controller(sleep = { })
        c.start(routineId)
        val alert = async(start = CoroutineStart.UNDISPATCHED) { withTimeout(5_000) { c.alerts.first() } }
        advance(30); c.done()
        assertEquals(WorkoutAlert.RestOver, alert.await())
        waitFor { c.state.value?.isExtraRest == true }
        assertEquals(WorkoutPhaseKind.REST, c.state.value!!.phase)
    }

    @Test
    fun editingAnExerciseDuringTheWorkout_refreshesItsItem_withoutTouchingDoneSetsOrPrefills() = runBlocking {
        val c = controller()
        c.start(routineId)
        advance(30); c.done()
        c.awaitIdle()
        val before = c.state.value!!
        val bench = before.items[0]
        assertNull(bench.rirTarget)

        val stored = repo.getExerciseById(benchId).first()!!
        repo.updateExercise(stored.copy(name = "Bench press", rirTarget = 2, notes = "Pause", restSeconds = 45))
        waitFor { c.state.value?.items?.get(0)?.rirTarget == 2 }

        val after = c.state.value!!
        val item = after.items[0]
        assertEquals("Bench press", item.name)
        assertEquals("Bench press", item.slotName)
        assertEquals("Pause", item.notes)
        assertEquals(45, item.restSeconds)
        assertEquals(bench.doneSets, item.doneSets)
        assertEquals(bench.prefills, item.prefills)
        assertEquals(before.phase, after.phase)
        assertEquals(before.restPlannedSeconds, after.restPlannedSeconds)
        assertEquals(before.phaseStartedAt, after.phaseStartedAt)
    }
}
