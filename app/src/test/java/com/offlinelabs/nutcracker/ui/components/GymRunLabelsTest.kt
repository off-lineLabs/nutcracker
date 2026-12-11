package com.offlinelabs.nutcracker.ui.components

import com.offlinelabs.nutcracker.data.dao.DailyExerciseEntry
import com.offlinelabs.nutcracker.data.dao.DailyNutritionEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class GymRunLabelsTest {
    private fun ex(gym: String?, unit: String? = null) = HistoryItem.ExerciseItem(
        DailyExerciseEntry(
            logId = 1, exerciseId = 1, logDate = "2026-01-01", logDateTime = "2026-01-01 10:00:00",
            weight = 0.0, reps = 1, sets = 1, caloriesBurned = 0.0, notes = null,
            exerciseName = "x", exerciseType = "STRENGTH", gymName = gym, gymUnit = unit
        )
    )

    private fun meal() = HistoryItem.MealItem(
        DailyNutritionEntry(
            checkInId = 1, mealId = 1, checkInDate = "2026-01-01", checkInDateTime = "2026-01-01 09:00:00",
            servingSize = 1.0, notes = null, mealName = "m", mealBrand = null, mealCalories = 0,
            mealCarbs = 0.0, mealProtein = 0.0, mealFat = 0.0, mealFiber = 0.0, mealSodium = 0.0,
            mealSaturatedFat = null, mealSugars = null, mealCholesterol = null, mealVitaminC = null,
            mealCalcium = null, mealIron = null, mealImageUrl = null, mealLocalImagePath = null,
            mealNovaClassification = null, mealGreenScore = null, mealNutriscore = null, mealSource = "",
            totalCalories = 0.0, totalCarbs = 0.0, totalProtein = 0.0, totalFat = 0.0, totalFiber = 0.0,
            totalSodium = 0.0, totalSaturatedFat = null, totalSugars = null, totalCholesterol = null,
            totalVitaminC = null, totalCalcium = null, totalIron = null
        )
    )

    @Test
    fun consecutiveSameGymGetsOneLabel() {
        val labels = gymRunLabels(listOf(ex("A"), ex("A"), ex("A")))
        assertEquals(mapOf(0 to ("A" to null)), labels)
    }

    @Test
    fun mealBreaksRun() {
        val labels = gymRunLabels(listOf(ex("A"), meal(), ex("A")))
        assertEquals(setOf(0, 2), labels.keys)
    }

    @Test
    fun sharedExercisesGetNoLabelAndBreakRun() {
        val labels = gymRunLabels(listOf(ex(null), ex("A"), ex(null), ex("A")))
        assertEquals(setOf(1, 3), labels.keys)
    }

    @Test
    fun differentGymOrUnitStartsNewRun() {
        val labels = gymRunLabels(listOf(ex("A", "1"), ex("A", "2"), ex("B")))
        assertEquals(setOf(0, 1, 2), labels.keys)
        assertEquals("A" to "2", labels[1])
    }

    @Test
    fun exercisesOnlyFilterAndMealsOnly() {
        assertEquals(setOf(0), gymRunLabels(listOf(ex("A"), ex("A"))).keys)
        assertEquals(emptyMap<Int, Pair<String, String?>>(), gymRunLabels(listOf(meal(), meal())))
    }
}
