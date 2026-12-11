package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.dao.ExerciseHistorySet
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.ui.navigation.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutSummaryTest {
    private fun input(id: Long, type: ExerciseType, vararg sets: Pair<Double, Int>) =
        SummaryExerciseInput(id, "Ex$id", type, sets.map { SummarySet(it.first, it.second) })

    private fun hist(id: Long, date: String, w: Double, r: Int) = ExerciseHistorySet(id, date, w, r)

    @Test fun volumeIsRepsTimesWeight() {
        assertEquals(1000.0, volumeOf(ExerciseType.STRENGTH, listOf(SummarySet(50.0, 10), SummarySet(50.0, 10))), 1e-9)
    }

    @Test fun bodyweightAndCardioHaveNoVolume() {
        assertEquals(0.0, volumeOf(ExerciseType.BODYWEIGHT, listOf(SummarySet(0.0, 15))), 1e-9)
        assertEquals(0.0, volumeOf(ExerciseType.CARDIO, listOf(SummarySet(5.0, 30))), 1e-9)
        assertEquals(0.0, volumeOf(ExerciseType.STRENGTH, emptyList()), 1e-9)
    }

    @Test fun zeroSetsMeansNothingDone() {
        val s = buildWorkoutSummary("Leg", 0, 0.0, listOf(input(1, ExerciseType.STRENGTH)), emptyMap())
        assertEquals(0, s.exercisesDone)
        assertEquals(0, s.setsCompleted)
        assertEquals(0.0, s.totalVolume, 0.0)
        assertTrue(s.personalBests.isEmpty())
    }

    @Test fun coreStatsAddUp() {
        val s = buildWorkoutSummary(
            "Push", 3_600_000, 250.0,
            listOf(
                input(1, ExerciseType.STRENGTH, 60.0 to 5, 60.0 to 5),
                input(2, ExerciseType.BODYWEIGHT, 0.0 to 20),
                input(3, ExerciseType.CARDIO, 0.0 to 10)
            ),
            emptyMap()
        )
        assertEquals(3, s.exercisesDone)
        assertEquals(4, s.setsCompleted)
        assertEquals(600.0, s.totalVolume, 1e-9)
        assertEquals(250.0, s.kcal, 0.0)
        assertEquals(3_600_000L, s.durationMillis)
    }

    @Test fun firstEverSessionClaimsNoPersonalBest() {
        val s = buildWorkoutSummary("A", 1, 0.0, listOf(input(1, ExerciseType.STRENGTH, 100.0 to 5)), emptyMap())
        assertTrue(s.personalBests.isEmpty())
    }

    @Test fun newMaxWeightAndVolumeAreDetected() {
        val prev = previousBests(listOf(hist(1, "2026-01-01", 50.0, 10), hist(1, "2026-01-01", 50.0, 10)))
        assertEquals(50.0, prev.getValue(1).maxWeight, 0.0)
        assertEquals(1000.0, prev.getValue(1).bestSessionVolume, 0.0)
        val s = buildWorkoutSummary("A", 1, 0.0, listOf(input(1, ExerciseType.STRENGTH, 60.0 to 10, 60.0 to 10)), prev)
        val e = s.exercises.single()
        assertTrue(e.newMaxWeight)
        assertTrue(e.newBestVolume)
    }

    @Test fun equalOrLowerIsNoPersonalBest() {
        val prev = previousBests(listOf(hist(1, "2026-01-01", 60.0, 10)))
        val s = buildWorkoutSummary("A", 1, 0.0, listOf(input(1, ExerciseType.STRENGTH, 60.0 to 5, 50.0 to 5)), prev)
        assertFalse(s.exercises.single().hasPersonalBest)
    }

    @Test fun volumeIsComparedPerDay() {
        // Two earlier days of 300 each (not 600): 400 today is a best volume
        val prev = previousBests(listOf(hist(1, "2026-01-01", 30.0, 10), hist(1, "2026-01-02", 30.0, 10)))
        assertEquals(300.0, prev.getValue(1).bestSessionVolume, 0.0)
        val s = buildWorkoutSummary("A", 1, 0.0, listOf(input(1, ExerciseType.STRENGTH, 20.0 to 20)), prev)
        assertTrue(s.exercises.single().newBestVolume)
        assertFalse(s.exercises.single().newMaxWeight)
    }

    @Test fun bodyweightNeverClaimsAPersonalBest() {
        val prev = previousBests(listOf(hist(2, "2026-01-01", 0.0, 10)))
        val s = buildWorkoutSummary("A", 1, 0.0, listOf(input(2, ExerciseType.BODYWEIGHT, 0.0 to 30)), prev)
        assertTrue(s.personalBests.isEmpty())
    }

    @Test fun workoutSummaryRouteRoundTrips() {
        val screen = Screen.WorkoutSummary(42)
        assertEquals(screen, Screen.decode(Screen.encode(screen)))
        assertNull(Screen.decode("workoutsummary"))
    }
}
