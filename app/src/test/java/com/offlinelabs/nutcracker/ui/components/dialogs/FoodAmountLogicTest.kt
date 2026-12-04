package com.offlinelabs.nutcracker.ui.components.dialogs

import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.offlinelabs.nutcracker.data.dao.DailyNutritionEntry
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.MealCheckIn
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Food tab amount box: amounts, buttons, descriptions and where its popup goes. */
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

    @Test fun actions_notLoggedOnlyLog() = assertEquals(listOf(AmountAction.LOG), amountActions(false))

    @Test fun actions_loggedUpdateLogAgainRemove() =
        assertEquals(listOf(AmountAction.UPDATE, AmountAction.LOG_AGAIN, AmountAction.REMOVE), amountActions(true))

    @Test fun update_200To400() {
        val logs = groupDayLogs(listOf(ci(1, 1.0)), 1, 5)
        assertEquals(2.0, updateTargetMultiplier(400.0, logs, meal())!!, 1e-9)
    }

    @Test fun update_unchangedWheelIsNull() {
        // 33.3 g shown as 33: an untouched wheel must not round the log
        val logs = groupDayLogs(listOf(ci(1, 1.0 / 3)), 1, 5)
        assertNull(updateTargetMultiplier(33.0, logs, meal(100.0, ServingSizeUnit.GRAMS)))
    }

    @Test fun update_notLoggedIsNull() = assertNull(updateTargetMultiplier(400.0, groupDayLogs(emptyList(), 1, 5), meal()))

    @Test fun description_kinds() {
        assertEquals(AmountDescriptionKind.NOT_LOGGED, amountDescriptionKind(0))
        assertEquals(AmountDescriptionKind.LOGGED, amountDescriptionKind(1))
        assertEquals(AmountDescriptionKind.LOGGED_SEVERAL, amountDescriptionKind(2))
    }

    @Test fun badge_fromTwoLogs() {
        assertFalse(showsCountBadge(0))
        assertFalse(showsCountBadge(1))
        assertTrue(showsCountBadge(2))
    }

    @Test fun logAgain_twoLogsShow400Times2() {
        val logs = groupDayLogs(listOf(ci(1, 1.0), ci(2, 1.0, time = "2026-01-01 09:00:00")), 1, 5)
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

    @Test fun popup_centredOnBox() {
        val o = amountPopupOffset(500, 800, 100, IntSize(200, 300), IntSize(1080, 2000), 20)
        assertEquals(IntOffset(400, 700), o)
    }

    @Test fun popup_keptInsideNearEdges() {
        val window = IntSize(1080, 2000)
        assertEquals(20, amountPopupOffset(30, 800, 100, IntSize(200, 300), window, 20).x)
        assertEquals(1080 - 200 - 20, amountPopupOffset(1070, 800, 100, IntSize(200, 300), window, 20).x)
        // Near the bottom it moves up above the navigation bar
        assertEquals(2000 - 50 - 300 - 20, amountPopupOffset(500, 1990, 100, IntSize(200, 300), window, 20, 60, 50).y)
        // Near the top it stays below the status bar
        assertEquals(60 + 20, amountPopupOffset(500, 10, 100, IntSize(200, 300), window, 20, 60, 50).y)
    }

    @Test fun popup_largerThanWindowSticksToTopLeft() {
        val o = amountPopupOffset(100, 100, 50, IntSize(2000, 3000), IntSize(1080, 2000), 20)
        assertEquals(IntOffset(20, 20), o)
    }
}
