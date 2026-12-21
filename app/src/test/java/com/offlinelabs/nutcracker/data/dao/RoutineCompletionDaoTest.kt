package com.offlinelabs.nutcracker.data.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.offlinelabs.nutcracker.data.AppDatabase
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.Gym
import com.offlinelabs.nutcracker.data.model.Routine
import com.offlinelabs.nutcracker.data.model.RoutineExercise
import com.offlinelabs.nutcracker.data.workout.lastWorkoutOfDays
import com.offlinelabs.nutcracker.data.workout.routineLastDoneCheckIns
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

/** The per-day routine completion aggregate and the last-done / banner picks built on it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RoutineCompletionDaoTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun ex(name: String) = db.exerciseDao().upsertExercise(Exercise(name = name))

    private suspend fun log(exercise: Long, routine: Long?, date: String, time: String, slot: Long? = null) {
        db.exerciseLogDao().insertLogWithUniformSets(
            ExerciseLog(
                exerciseId = exercise, logDate = date, logDateTime = "$date $time",
                weight = 50.0, reps = 5, sets = 1, caloriesBurned = 0.0,
                routineId = routine, routineSlotExerciseId = slot
            )
        )
    }

    @Test
    fun strayTickInOtherRoutine_doesNotCount() = runBlocking {
        val gym = db.gymDao().upsertGym(Gym(name = "Uni", unit = "North"))
        val a = db.routineDao().upsertRoutine(Routine(name = "A", gymId = gym))
        val b = db.routineDao().upsertRoutine(Routine(name = "B", gymId = gym))
        val aEx = (1..4).map { ex("a$it") }
        val bEx = (1..4).map { ex("b$it") }
        aEx.forEachIndexed { i, e -> db.routineDao().insertRoutineExercise(RoutineExercise(a, e, i)) }
        bEx.forEachIndexed { i, e -> db.routineDao().insertRoutineExercise(RoutineExercise(b, e, i)) }
        aEx.forEachIndexed { i, e -> log(e, a, "2026-12-20", "09:0$i:00") }
        log(bEx[0], b, "2026-12-20", "10:00:00")

        val days = db.workoutDao().observeRoutineDayCompletions().first()
        assertEquals(2, days.size)
        assertEquals(4, days.first { it.routineId == a }.slotsDone)
        assertEquals(1, days.first { it.routineId == b }.slotsDone)
        assertEquals(4, days.first { it.routineId == b }.size)

        val last = lastWorkoutOfDays(days)!!
        assertEquals(a, last.routineId)
        assertEquals("Uni", last.gymName)
        assertEquals("North", last.gymUnit)
        assertEquals("2026-12-20 09:03:00", last.logDateTime)
        assertEquals(listOf(a), routineLastDoneCheckIns(days).map { it.routineId })
    }

    @Test
    fun standInCountsForItsSlot_andRemovedExerciseDoesNot_andDistinctSlots() = runBlocking {
        val gym = db.gymDao().upsertGym(Gym(name = "Basic"))
        val a = db.routineDao().upsertRoutine(Routine(name = "A", gymId = gym))
        val e1 = ex("e1"); val e2 = ex("e2"); val standIn = ex("standIn"); val removed = ex("removed")
        db.routineDao().insertRoutineExercise(RoutineExercise(a, e1, 0))
        db.routineDao().insertRoutineExercise(RoutineExercise(a, e2, 1))
        log(standIn, a, "2026-12-20", "09:00:00", slot = e1)
        log(e1, a, "2026-12-20", "09:05:00") // same slot again: counted once
        log(removed, a, "2026-12-20", "09:10:00") // not (or no longer) in the routine
        log(removed, a, "2026-12-21", "09:00:00")

        val days = db.workoutDao().observeRoutineDayCompletions().first()
        assertEquals(1, days.size)
        val d = days.single()
        assertEquals(1, d.slotsDone)
        assertEquals(2, d.size)
        assertEquals("2026-12-20 09:05:00", d.lastDateTime)
        // 1 of 2 is exactly half, so it counts as done on that day
        assertEquals("2026-12-20 09:05:00", routineLastDoneCheckIns(days).single().lastCheckIn)
    }

    @Test
    fun noRoutineCheckIns_isEmpty() = runBlocking {
        val e = ex("e")
        log(e, null, "2026-12-20", "09:00:00")
        val days = db.workoutDao().observeRoutineDayCompletions().first()
        assertEquals(0, days.size)
        assertNull(lastWorkoutOfDays(days))
    }
}
