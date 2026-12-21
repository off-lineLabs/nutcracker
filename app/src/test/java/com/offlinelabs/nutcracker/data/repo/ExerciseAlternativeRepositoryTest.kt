package com.offlinelabs.nutcracker.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.offlinelabs.nutcracker.data.AppDatabase
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.Gym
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExerciseAlternativeRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repo: OfflineFoodLogRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = OfflineFoodLogRepository(
            db.mealDao(), db.userGoalDao(), db.mealCheckInDao(), db.exerciseDao(), db.exerciseLogDao(),
            db.pillDao(), db.pillCheckInDao(), db.recipeDao(), db.recipeIngredientDao(), db.gymDao(),
            db.routineDao(), db.mealCategoryDao(), db.workoutDao()
        )
    }

    @After
    fun tearDown() = db.close()

    private suspend fun get(id: Long) = db.exerciseDao().getExerciseById(id).first()!!

    @Test fun newFields_roundTrip() = runBlocking {
        val b = repo.insertExercise(Exercise(name = "B"))
        val a = repo.insertExercise(Exercise(name = "A", restSeconds = 75, rirTarget = 3, alternativeExerciseId = b))
        val read = get(a)
        assertEquals(75, read.restSeconds)
        assertEquals(3, read.rirTarget)
        assertEquals(b, read.alternativeExerciseId)
        assertNull(get(b).restSeconds)
    }

    @Test fun logSlotAndSessionSwaps_roundTrip() = runBlocking {
        val e = repo.insertExercise(Exercise(name = "A"))
        val logId = repo.insertExerciseLog(
            ExerciseLog.create(e, 10.0, 5, 3, 0.0, routineId = 4, routineSlotExerciseId = 99)
        )
        assertEquals(99L, db.exerciseLogDao().getLogById(logId)?.routineSlotExerciseId)
        val sid = db.workoutDao().insertSession(WorkoutSession(routineId = 4, startedAt = 0, swaps = "1:2"))
        assertEquals(mapOf(1L to 2L), db.workoutDao().getSession(sid)!!.swapMap())
    }

    @Test fun selfAlternative_isCoercedToNull() = runBlocking {
        val a = repo.insertExercise(Exercise(name = "A"))
        repo.updateExercise(get(a).copy(alternativeExerciseId = a))
        assertNull(get(a).alternativeExerciseId)
        val withId = repo.insertExercise(Exercise(id = a, name = "A", alternativeExerciseId = a))
        assertNull(get(withId).alternativeExerciseId)
    }

    @Test fun deleteExercise_clearsLinksToIt() = runBlocking {
        val b = repo.insertExercise(Exercise(name = "B"))
        val c = repo.insertExercise(Exercise(name = "C"))
        val a1 = repo.insertExercise(Exercise(name = "A1", alternativeExerciseId = b))
        val a2 = repo.insertExercise(Exercise(name = "A2", alternativeExerciseId = b))
        val a3 = repo.insertExercise(Exercise(name = "A3", alternativeExerciseId = c))
        repo.deleteExercise(get(b))
        assertNull(get(a1).alternativeExerciseId)
        assertNull(get(a2).alternativeExerciseId)
        assertEquals(c, get(a3).alternativeExerciseId)
    }

    @Test fun deleteGymWithExercises_clearsLinksToItsExercises() = runBlocking {
        val gym = repo.upsertGym(Gym(name = "G"))
        val b = repo.insertExercise(Exercise(name = "B", gymId = gym))
        val a = repo.insertExercise(Exercise(name = "A", alternativeExerciseId = b))
        repo.deleteGym(gym, removeExercises = true)
        assertNull(get(a).alternativeExerciseId)
    }

    @Test fun deleteGymKeepingExercises_keepsLinks() = runBlocking {
        val gym = repo.upsertGym(Gym(name = "G"))
        val b = repo.insertExercise(Exercise(name = "B", gymId = gym))
        val a = repo.insertExercise(Exercise(name = "A", alternativeExerciseId = b))
        repo.deleteGym(gym, removeExercises = false)
        assertEquals(b, get(a).alternativeExerciseId)
    }
}
