package com.offlinelabs.nutcracker

import com.offlinelabs.nutcracker.data.model.MealCheckIn
import com.offlinelabs.nutcracker.ui.components.dialogs.groupDayLogs
import com.offlinelabs.nutcracker.ui.components.dialogs.planSetGroupTotal
import com.offlinelabs.nutcracker.ui.components.dialogs.wheelStartMultiplier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test fun group_nullTypeCountsInEveryGroup() {
        val logs = listOf(ci(1, null))
        assertEquals(1, groupDayLogs(logs, 1, 5).count)
        assertEquals(1, groupDayLogs(logs, 1, 6).count)
    }

    @Test fun group_otherTypeDoesNotCount() =
        assertEquals(0, groupDayLogs(listOf(ci(1, 6)), 1, 5).count)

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
        assertNull(planSetGroupTotal(g, 1.0))
    }

    @Test fun plan_singleLog200To400() {
        // 200 g serving: multiplier 1.0 -> 2.0
        val plan = planSetGroupTotal(groupDayLogs(listOf(ci(1, 5, size = 1.0)), 1, 5), 2.0)!!
        assertEquals(2.0, plan.updated.servingSize, 1e-9)
        assertEquals(0, plan.deleted.size)
    }

    @Test fun plan_twoLogsRaiseTotal() {
        val plan = planSetGroupTotal(groupDayLogs(listOf(ci(1, 5), ci(2, 5)), 1, 5), 3.0)!!
        assertEquals(2L, plan.updated.id)
        assertEquals(2.0, plan.updated.servingSize, 1e-9)
        assertEquals(0, plan.deleted.size)
    }

    @Test fun plan_twoLogsLowerTotalMerges() {
        val plan = planSetGroupTotal(groupDayLogs(listOf(ci(1, 5), ci(2, 5)), 1, 5), 0.5)!!
        assertEquals(2L, plan.updated.id)
        assertEquals(0.5, plan.updated.servingSize, 1e-9)
        assertEquals(listOf(1L), plan.deleted.map { it.id })
        assertNotNull(plan.updated)
    }
}
