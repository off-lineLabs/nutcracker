package com.offlinelabs.nutcracker.data.migrations

import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A real v25 database (current schema minus the workout tables) migrated to v26. Room validates the
 * migrated tables, foreign keys and indices against the entities when it opens, so a mismatch in
 * MIGRATION_25_26 fails here. Also covers the workout DAO queries.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration25To26Test {

    private val dbName = "migration_25_26_test.db"
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    private fun createV25() {
        val statements = OldSchemaBuilder.statements(
            context, dbName, skipTables = emptySet(), skipIndices = emptySet(),
            keepCheckInContext = true, keepExerciseSets = true, keepPillAppearance = true
        ) { _, sql -> sql }
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val raw = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            statements.forEach { raw.execSQL(it) }
            raw.execSQL("INSERT INTO gyms (id, name, isVisible) VALUES (1, 'Home', 1)")
            raw.version = 25
        } finally {
            raw.close()
        }
    }

    private fun open() = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
        .addMigrations(DatabaseMigrations.MIGRATION_25_26, DatabaseMigrations.MIGRATION_26_27)
        .allowMainThreadQueries()
        .build()

    @Test
    fun migrate25To26_createsWorkoutTables_andDaoWorks() = runBlocking {
        createV25()
        val db = open()
        try {
            val dao = db.workoutDao()
            assertNull(dao.getActiveSession())

            val sessionId = dao.insertSession(
                WorkoutSession(routineId = 7, gymId = 1, startedAt = 1_000, zoneOffsetMinutes = 60, currentExerciseId = 3)
            )
            assertEquals(sessionId, dao.getActiveSession()?.id)
            assertEquals(sessionId, dao.observeActiveSession().first()?.id)

            val p1 = dao.insertPhase(WorkoutPhase(sessionId = sessionId, type = "ACTIVE", startedAt = 1_000))
            dao.closePhase(p1, 5_000, "DONE")
            val p2 = dao.insertPhase(WorkoutPhase(sessionId = sessionId, type = "REST", startedAt = 5_000, plannedSeconds = 90))
            assertEquals(p2, dao.getOpenPhase(sessionId)?.id)
            assertEquals(listOf(p1, p2), dao.getPhases(sessionId).map { it.id })
            assertEquals("DONE", dao.getPhases(sessionId)[0].endReason)

            dao.finishSession(sessionId, 9_000)
            assertNull(dao.getActiveSession())
            assertNull(dao.getOpenPhase(sessionId))
            val finished = dao.getSession(sessionId)!!
            assertEquals("FINISHED", finished.status)
            assertEquals(9_000L, finished.endedAt)
            val last = dao.getPhases(sessionId).last()
            assertEquals("FINISH", last.endReason)
            assertEquals(9_000L, last.endedAt)

            // Deleting the session cascades to its phases
            db.openHelper.writableDatabase.execSQL("DELETE FROM workout_sessions WHERE id = $sessionId")
            assertEquals(0, dao.getPhases(sessionId).size)
        } finally {
            db.close()
        }
    }

    @Test
    fun deletingSet_nullsPhaseSetId() = runBlocking {
        createV25()
        val db = open()
        try {
            val exerciseId = db.exerciseDao().upsertExercise(Exercise(name = "Squat"))
            val logId = db.exerciseLogDao().insertLogWithSets(
                ExerciseLog(exerciseId = exerciseId, logDate = "2026-12-01", logDateTime = "2026-12-01 10:00:00",
                    weight = 50.0, reps = 5, sets = 1, caloriesBurned = 0.0),
                listOf(ExerciseSet(logId = 0, setIndex = 0, weight = 50.0, reps = 5))
            )
            val setId = db.exerciseLogDao().getSetsForLog(logId).single().id
            val dao = db.workoutDao()
            val sessionId = dao.insertSession(WorkoutSession(routineId = 1, startedAt = 0))
            val phaseId = dao.insertPhase(WorkoutPhase(sessionId = sessionId, type = "ACTIVE", setId = setId, startedAt = 0))
            db.exerciseLogDao().deleteLogById(logId)
            val phase = dao.getPhases(sessionId).single()
            assertEquals(phaseId, phase.id)
            assertNull(phase.setId)
        } finally {
            db.close()
        }
    }

    @Test
    fun routineLastCheckIns_andLastSessionSets() = runBlocking {
        createV25()
        val db = open()
        try {
            val gymId = db.gymDao().upsertGym(Gym(name = "Uni", unit = "North", isVisible = false))
            val routineA = db.routineDao().upsertRoutine(Routine(name = "Legs", gymId = gymId, isVisible = false))
            val routineB = db.routineDao().upsertRoutine(Routine(name = "Push", gymId = gymId))
            val ex = db.exerciseDao().upsertExercise(Exercise(name = "Squat"))
            db.routineDao().insertRoutineExercise(com.offlinelabs.nutcracker.data.model.RoutineExercise(routineA, ex, 0))
            db.routineDao().insertRoutineExercise(com.offlinelabs.nutcracker.data.model.RoutineExercise(routineB, ex, 0))
            val logs = db.exerciseLogDao()
            fun log(date: String, time: String, routine: Long?) = ExerciseLog(
                exerciseId = ex, logDate = date, logDateTime = "$date $time",
                weight = 60.0, reps = 5, sets = 2, caloriesBurned = 0.0, routineId = routine
            )
            val l1 = logs.insertLogWithUniformSets(log("2026-12-01", "09:00:00", routineA))
            logs.insertLogWithUniformSets(log("2026-12-03", "09:00:00", routineA))
            logs.insertLogWithUniformSets(log("2026-12-05", "09:00:00", routineB))
            logs.insertLogWithUniformSets(log("2026-12-06", "09:00:00", null))

            val wdao = db.workoutDao()
            val days = wdao.observeRoutineDayCompletions().first()
            val perRoutine = com.offlinelabs.nutcracker.data.workout.routineLastDoneCheckIns(days)
                .associate { it.routineId to it.lastCheckIn }
            assertEquals(2, perRoutine.size)
            assertEquals("2026-12-03 09:00:00", perRoutine[routineA])
            assertEquals("2026-12-05 09:00:00", perRoutine[routineB])

            val last = com.offlinelabs.nutcracker.data.workout.lastWorkoutOfDays(days)!!
            assertEquals(routineB, last.routineId)
            assertEquals("Push", last.routineName)
            assertEquals("Uni", last.gymName)
            assertEquals("North", last.gymUnit)
            assertEquals(gymId, last.gymId)

            // Prefill source: the latest log strictly before the date
            assertEquals(2, logs.getLastSessionSets(ex, "2026-12-04").size)
            assertEquals(l1 + 1, logs.getLastSessionSets(ex, "2026-12-04").first().logId)
            assertEquals(l1, logs.getLastSessionSets(ex, "2026-12-03").first().logId)
            assertEquals(listOf(0, 1), logs.getLastSessionSets(ex, "2026-12-04").map { it.setIndex })
            assertEquals(0, logs.getLastSessionSets(ex, "2026-12-01").size)
            assertEquals(0, logs.getLastSessionSets(ex + 99, "2027-01-01").size)
        } finally {
            db.close()
        }
    }

    @Test
    fun lastRoutineCheckIn_emptyIsNull() = runBlocking {
        createV25()
        val db = open()
        try {
            assertEquals(0, db.workoutDao().observeRoutineDayCompletions().first().size)
        } finally {
            db.close()
        }
    }
}
