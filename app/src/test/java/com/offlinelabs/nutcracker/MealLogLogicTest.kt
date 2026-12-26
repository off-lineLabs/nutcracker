package com.offlinelabs.nutcracker

import com.offlinelabs.nutcracker.data.MealGrouping
import com.offlinelabs.nutcracker.data.groupMeals
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.MealCategory
import com.offlinelabs.nutcracker.data.model.MealCategoryMeal
import com.offlinelabs.nutcracker.data.model.MealCheckIn
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import com.offlinelabs.nutcracker.ui.components.dialogs.checkInMealType
import com.offlinelabs.nutcracker.ui.components.dialogs.inOrder
import com.offlinelabs.nutcracker.ui.components.dialogs.mealTypeIdsByMeal
import com.offlinelabs.nutcracker.ui.components.dialogs.mealTypesOf
import com.offlinelabs.nutcracker.ui.components.dialogs.wheelStartMultiplier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MealLogLogicTest {
    private fun ci(id: Long, cat: Long?, time: String = "2026-01-01 08:00:00", size: Double = 1.0, meal: Long = 1) =
        MealCheckIn(id = id, mealId = meal, checkInDate = "2026-01-01", checkInDateTime = time, servingSize = size, mealCategoryId = cat)

    @Test fun wheelStart_byCategoryHit() =
        assertEquals(2.0, wheelStartMultiplier(1, 5, mapOf((1L to 5L) to 2.0), mapOf(1L to 3.0))!!, 0.0)

    @Test fun wheelStart_categoryMissFallsBackToAnywhere() =
        assertEquals(3.0, wheelStartMultiplier(1, 6, mapOf((1L to 5L) to 2.0), mapOf(1L to 3.0))!!, 0.0)

    @Test fun wheelStart_nullCategoryUsesAnywhere() =
        assertEquals(3.0, wheelStartMultiplier(1, null, mapOf((1L to null) to 9.0), mapOf(1L to 3.0))!!, 0.0)

    @Test fun wheelStart_nothingIsNull() = assertNull(wheelStartMultiplier(1, 5, emptyMap(), emptyMap()))

    /** A food of the types 5 and 6, in that order. */
    private fun groupDayLogs(logs: List<MealCheckIn>, meal: Long, cat: Long?, types: List<Long> = listOf(5L, 6L)) =
        com.offlinelabs.nutcracker.ui.components.dialogs.groupDayLogs(logs, meal, cat, types)

    private fun ids(logs: List<MealCheckIn>, cat: Long?, types: List<Long> = listOf(5L, 6L)) =
        groupDayLogs(logs, 1, cat, types).inOrder().map { it.id }

    @Test fun group_typedCountsInItsGroupOnly() {
        val logs = listOf(ci(1, 6))
        assertEquals(emptyList<Long>(), ids(logs, 5))
        assertEquals(listOf(1L), ids(logs, 6))
    }

    @Test fun group_untypedCountsInFirstTypeOnly() {
        val logs = listOf(ci(1, null))
        assertEquals(listOf(1L), ids(logs, 5))
        assertEquals(emptyList<Long>(), ids(logs, 6))
    }

    @Test fun group_staleTypeCountsInFirstTypeOnly() {
        val logs = listOf(ci(1, 99))
        assertEquals(listOf(1L), ids(logs, 5))
        assertEquals(emptyList<Long>(), ids(logs, 6))
    }

    @Test fun group_oneTypeTakesEverything() =
        assertEquals(listOf(1L, 2L, 3L), ids(listOf(ci(1, null), ci(2, 6), ci(3, 99)), 6, listOf(6L)))

    @Test fun group_noTypesHasNoTypeGroupButCountsUngrouped() {
        val logs = listOf(ci(1, null), ci(2, 6))
        assertEquals(emptyList<Long>(), ids(logs, 5, emptyList()))
        assertEquals(listOf(1L, 2L), ids(logs, null, emptyList()))
    }

    @Test fun group_everyCheckInIsInExactlyOneGroup() {
        // Breakfast 1, Dinner 3, Snack 4: 13:31 breakfast, 17:43 snack, 20:57 none, 21:31 dinner
        val logs = listOf(
            ci(1, 1, "2026-01-01 13:31:00"), ci(2, 4, "2026-01-01 17:43:00"),
            ci(3, null, "2026-01-01 20:57:00"), ci(4, 3, "2026-01-01 21:31:00")
        )
        val types = listOf(1L, 3L, 4L)
        assertEquals(listOf(1L, 3L), ids(logs, 1, types))
        assertEquals(listOf(4L), ids(logs, 3, types))
        assertEquals(listOf(2L), ids(logs, 4, types))
        assertEquals(listOf(1L, 2L, 3L, 4L), ids(logs, null, types))
    }

    @Test fun typeIds_followTheOrderOfTheGroups() {
        val milk = Meal(
            id = 1, name = "Milk", calories = 60, carbohydrates_g = 0.0, protein_g = 0.0, fat_g = 0.0, fiber_g = 0.0,
            sodium_mg = 0.0, servingSize_value = 100.0, servingSize_unit = ServingSizeUnit.MILLILITERS
        )
        val categories = listOf(MealCategory(id = 9, name = "B"), MealCategory(id = 2, name = "D"), MealCategory(id = 3, name = "S"))
        val links = listOf(MealCategoryMeal(2, 1), MealCategoryMeal(9, 1))
        val groups = groupMeals(listOf(milk), MealGrouping.MEAL_TYPE, categories, links)
        assertEquals(mapOf(1L to listOf(9L, 2L)), mealTypeIdsByMeal(groups))
        assertEquals(listOf(9L, 2L), mealTypesOf(1, categories, links).map { it.id })
        assertEquals(emptyList<MealCategory>(), mealTypesOf(7, categories, links))
    }

    @Test fun preselect_newTakesTheOnlyType() {
        assertEquals(5L, checkInMealType(false, null, listOf(5L), false, null))
        assertNull(checkInMealType(false, null, listOf(5L, 6L), false, null))
        assertNull(checkInMealType(false, null, emptyList(), false, null))
    }

    @Test fun preselect_editKeepsTheStoredType() {
        assertEquals(99L, checkInMealType(true, 99, listOf(5L), false, null))
        assertNull(checkInMealType(true, null, listOf(5L), false, null))
    }

    @Test fun preselect_aTapWinsOverLateTypes() {
        assertNull(checkInMealType(false, null, listOf(5L), true, null))
        assertEquals(6L, checkInMealType(true, 5, listOf(5L, 6L), true, 6))
    }

    @Test fun group_nullCategoryCountsAll() =
        assertEquals(2, groupDayLogs(listOf(ci(1, 5), ci(2, 6)), 1, null).count)

    @Test fun group_otherMealIgnored() =
        assertEquals(0, groupDayLogs(listOf(ci(1, 5, meal = 2)), 1, 5).count)

    @Test fun group_latestByTimeThenId() {
        val byTime = groupDayLogs(listOf(ci(2, 5, "2026-01-01 09:00:00"), ci(1, 5, "2026-01-01 10:00:00")), 1, 5)
        assertEquals(1L, byTime.latest!!.id)
        val tie = groupDayLogs(listOf(ci(1, 5), ci(2, 5)), 1, 5)
        assertEquals(2L, tie.latest!!.id)
        assertEquals(listOf(1L), tie.others.map { it.id })
    }

    @Test fun group_totalIsSum() {
        val g = groupDayLogs(listOf(ci(1, 5, size = 1.5), ci(2, 5, size = 0.5), ci(3, 5, size = 2.0)), 1, 5)
        assertEquals(4.0, g.totalMultiplier, 1e-9)
        assertEquals(3, g.count)
    }

    @Test fun group_emptyIsNotLogged() {
        val g = groupDayLogs(emptyList(), 1, 5)
        assertEquals(0, g.count)
        assertNull(g.latest)
        assertEquals(emptyList<MealCheckIn>(), g.inOrder())
    }

    @Test fun inOrder_oldestFirstByTimeThenId() {
        val g = groupDayLogs(
            listOf(ci(3, 5, "2026-01-01 15:40:00"), ci(2, 5, "2026-01-01 08:12:00"), ci(1, null, "2026-01-01 15:40:00")),
            1, 5
        )
        assertEquals(listOf(2L, 1L, 3L), g.inOrder().map { it.id })
    }

    @Test fun inOrder_singleLog() =
        assertEquals(listOf(7L), groupDayLogs(listOf(ci(7, 5)), 1, 5).inOrder().map { it.id })
}
