package com.offlinelabs.nutcracker.data.migrations

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.offlinelabs.nutcracker.data.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A real v26 database (current schema minus the v27 columns) migrated to v27 and validated by Room. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Migration26To27Test {

    private val dbName = "migration_26_27_test.db"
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

    private fun createV26() {
        val statements = OldSchemaBuilder.statements(
            context, dbName, skipTables = emptySet(), skipIndices = emptySet(),
            keepCheckInContext = true, keepExerciseSets = true, keepPillAppearance = true,
            keepWorkoutTables = true
        ) { _, sql -> sql }
        val file = context.getDatabasePath(dbName)
        file.parentFile?.mkdirs()
        val raw = SQLiteDatabase.openOrCreateDatabase(file, null)
        try {
            statements.forEach { raw.execSQL(it) }
            raw.execSQL(
                "INSERT INTO exercises (id, name, defaultWeight, defaultReps, defaultSets, category, primaryMuscles, " +
                    "secondaryMuscles, instructions, imagePaths, isVisible, sortOrder) " +
                    "VALUES (7, 'Bench', 40.0, 10, 3, 'strength', 'chest', '', '', '', 1, 2)"
            )
            raw.execSQL(
                "INSERT INTO exercise_logs (id, exerciseId, logDate, logDateTime, weight, reps, sets, caloriesBurned, routineId) " +
                    "VALUES (1, 7, '2026-12-01', '2026-12-01 10:00:00', 40.0, 10, 3, 120.0, 5)"
            )
            raw.execSQL(
                "INSERT INTO workout_sessions (id, routineId, startedAt, zoneOffsetMinutes, status, skippedExerciseIds) " +
                    "VALUES (1, 5, 1000, 60, 'ACTIVE', '3,4')"
            )
            raw.version = 26
        } finally {
            raw.close()
        }
    }

    @Test
    fun migrate26To27_keepsRows_andAddsEmptyColumns() = runBlocking {
        createV26()
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(DatabaseMigrations.MIGRATION_26_27)
            .allowMainThreadQueries()
            .build()
        try {
            val exercise = db.exerciseDao().getAllExercisesIncludingHiddenSync().single()
            assertEquals("Bench", exercise.name)
            assertEquals(40.0, exercise.defaultWeight, 0.0)
            assertEquals(2, exercise.sortOrder)
            assertEquals(null, exercise.restSeconds)
            assertEquals(null, exercise.rirTarget)
            assertEquals(null, exercise.alternativeExerciseId)

            val log = db.exerciseLogDao().getLogById(1)!!
            assertEquals(5L, log.routineId)
            assertEquals(120.0, log.caloriesBurned, 0.0)
            assertEquals(null, log.routineSlotExerciseId)

            val session = db.workoutDao().getSession(1)!!
            assertEquals(listOf(3L, 4L), session.skippedIds())
            assertEquals("", session.swaps)
            assertTrue(session.swapMap().isEmpty())
        } finally {
            db.close()
        }
    }
}
