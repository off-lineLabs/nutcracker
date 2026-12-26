package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.dao.DailyNutritionEntry
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.MealCheckIn
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Food tab rows: logged amounts, per-log updates and log times. */
class FoodAmountLogicTest {
    private fun meal(serving: Double = 200.0, unit: ServingSizeUnit = ServingSizeUnit.MILLILITERS) = Meal(
        name = "Milk", calories = 100, carbohydrates_g = 0.0, protein_g = 0.0, fat_g = 0.0, fiber_g = 0.0,
        sodium_mg = 0.0, servingSize_value = serving, servingSize_unit = unit
    )

    private fun ci(id: Long, size: Double, cat: Long? = 5, time: String = "2026-01-01 08:00:00") =
        MealCheckIn(id = id, mealId = 1, checkInDate = "2026-01-01", checkInDateTime = time, servingSize = size, mealCategoryId = cat)

    @Test fun loggedAmount_isTotalInUnit() = assertEquals(400.0, loggedAmount(2.0, meal()), 0.0)

    @Test fun loggedAmount_roundsLikeTheWheel() {
        assertEquals(33.0, loggedAmount(1.0 / 3, meal(100.0, ServingSizeUnit.GRAMS)), 0.0)
        assertEquals(0.3, loggedAmount(1.0 / 3, meal(1.0, ServingSizeUnit.LITERS)), 1e-9)
    }

    @Test fun loggedAmount_isAWheelValue() {
        listOf(1.0 / 3, 0.75, 2.0, 1.234).forEach { m ->
            val amount = loggedAmount(m, meal(150.0, ServingSizeUnit.GRAMS))
            assertTrue(portionWheelValues(amount, ServingSizeUnit.GRAMS).any { kotlin.math.abs(it - amount) < 1e-9 })
        }
        val pieces = loggedAmount(0.75, meal(2.0, ServingSizeUnit.PIECES))
        assertTrue(portionWheelValues(pieces, ServingSizeUnit.PIECES).any { kotlin.math.abs(it - pieces) < 1e-9 })
    }

    @Test fun loggedAmount_neverZero() = assertEquals(10.0, loggedAmount(0.001, meal()), 0.0)

    @Test fun logMultiplier_isAmountOverServing() = assertEquals(2.0, amountToLogMultiplier(400.0, meal()), 1e-9)

    @Test fun logMultiplier_clampedToMinimum() =
        assertEquals(MIN_SERVING_MULTIPLIER, amountToLogMultiplier(5.0, meal(1000.0)), 1e-9)

    @Test fun update_200To400() = assertEquals(2.0, logUpdateMultiplier(400.0, ci(1, 1.0), meal())!!, 1e-9)

    @Test fun update_unchangedWheelIsNull() {
        // 33.3 g shown as 33: an untouched wheel must not round the log
        assertNull(logUpdateMultiplier(33.0, ci(1, 1.0 / 3), meal(100.0, ServingSizeUnit.GRAMS)))
    }

    @Test fun update_clampedToMinimum() =
        assertEquals(MIN_SERVING_MULTIPLIER, logUpdateMultiplier(5.0, ci(1, 1.0), meal(1000.0))!!, 1e-9)

    @Test fun logTime_isHourAndMinute() = assertEquals("15:40", logTime(ci(1, 1.0, time = "2026-01-01 15:40:12")))

    @Test fun logTime_malformedIsEmpty() = assertEquals("", logTime(ci(1, 1.0, time = "2026-01-01")))

    @Test fun logAgain_twoLogsShow400Times2() {
        val logs = groupDayLogs(listOf(ci(1, 1.0), ci(2, 1.0, time = "2026-01-01 09:00:00")), 1, 5, listOf(5L))
        assertEquals(400.0, loggedAmount(logs.totalMultiplier, meal()), 0.0)
        assertEquals(2, logs.count)
        assertEquals(2L, logs.latest!!.id)
    }

    @Test fun summaryEntry_mapsToCheckIn() {
        val entry = DailyNutritionEntry(
            checkInId = 7, mealId = 3, checkInDate = "2026-01-01", checkInDateTime = "2026-01-01 08:00:00",
            servingSize = 1.5, notes = "n", mealName = "Milk", mealBrand = null, mealCalories = 100, mealCarbs = 0.0,
            mealProtein = 0.0, mealFat = 0.0, mealFiber = 0.0, mealSodium = 0.0, mealSaturatedFat = null, mealSugars = null,
            mealCholesterol = null, mealVitaminC = null, mealCalcium = null, mealIron = null, mealImageUrl = null,
            mealLocalImagePath = null, mealNovaClassification = null, mealGreenScore = null, mealNutriscore = null,
            mealSource = "manual", totalCalories = 150.0, totalCarbs = 0.0, totalProtein = 0.0, totalFat = 0.0,
            totalFiber = 0.0, totalSodium = 0.0, totalSaturatedFat = null, totalSugars = null, totalCholesterol = null,
            totalVitaminC = null, totalCalcium = null, totalIron = null, mealCategoryId = 4
        )
        assertEquals(
            MealCheckIn(7, 3, "2026-01-01", "2026-01-01 08:00:00", 1.5, "n", 4),
            entry.toMealCheckIn()
        )
    }

}
