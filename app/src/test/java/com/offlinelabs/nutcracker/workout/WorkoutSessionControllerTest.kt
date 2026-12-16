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
}
