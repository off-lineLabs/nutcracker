package com.offlinelabs.nutcracker.ui.screens.dashboard

import com.offlinelabs.nutcracker.ui.components.HISTORY_INITIAL_LIMIT
import com.offlinelabs.nutcracker.ui.components.historyVisibleItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutLogicTest {

    @Test
    fun overBy_isNullAtOrUnderGoal() {
        assertNull(overBy(1500.0, 2000.0))
        assertNull(overBy(2000.0, 2000.0))
    }

    @Test
    fun overBy_isTheExcess() {
        assertEquals(150.0, overBy(2150.0, 2000.0)!!, 1e-9)
    }

    @Test
    fun progressFraction_isClampedAndZeroWithoutGoal() {
        assertEquals(0.5f, progressFraction(50.0, 100.0), 1e-6f)
        assertEquals(1f, progressFraction(250.0, 100.0), 1e-6f)
        assertEquals(0f, progressFraction(10.0, 0.0), 1e-6f)
        assertEquals(0f, progressFraction(0.0, 100.0), 1e-6f)
    }

    @Test
    fun history_showsEverythingUnderTheLimit() {
        val items = (1..HISTORY_INITIAL_LIMIT).toList()
        assertEquals(items, historyVisibleItems(items, showAll = false))
    }

    @Test
    fun history_capsUntilShowAll_andNeverDropsWhenExpanded() {
        val items = (1..HISTORY_INITIAL_LIMIT + 12).toList()
        assertEquals(HISTORY_INITIAL_LIMIT, historyVisibleItems(items, showAll = false).size)
        assertEquals(items, historyVisibleItems(items, showAll = true))
    }

    @Test
    fun header_staysOnOneRowOnWideScreens_andStacksOnPhonesAndAtLargeScale() {
        assertFalse(headerNeedsTwoRows(widthDp = 480f, fontScale = 1f))
        assertTrue(headerNeedsTwoRows(widthDp = 412f, fontScale = 1f))
        assertTrue(headerNeedsTwoRows(widthDp = 360f, fontScale = 1f))
        assertTrue(headerNeedsTwoRows(widthDp = 412f, fontScale = 2f))
    }
}
