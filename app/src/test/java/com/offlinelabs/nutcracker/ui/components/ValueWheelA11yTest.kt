package com.offlinelabs.nutcracker.ui.components

import com.offlinelabs.nutcracker.ui.components.dialogs.snapThumbwheelValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ValueWheelA11yTest {
    private val values = listOf(0.0, 5.0, 10.0, 15.0)

    @Test
    fun adjacentValue_stepsToNeighbour() {
        assertEquals(10.0, adjacentValue(values, 5.0, 1)!!, 0.0)
        assertEquals(0.0, adjacentValue(values, 5.0, -1)!!, 0.0)
    }

    @Test
    fun adjacentValue_snapsOffGridCurrentFirst() {
        assertEquals(15.0, adjacentValue(values, 9.0, 1)!!, 0.0)
    }

    @Test
    fun adjacentValue_pastEnds_isNull() {
        assertNull(adjacentValue(values, 0.0, -1))
        assertNull(adjacentValue(values, 15.0, 1))
        assertNull(adjacentValue(emptyList(), 1.0, 1))
    }

    @Test
    fun nearestValue_picksClosest() {
        assertEquals(10.0, nearestValue(values, 8.0)!!, 0.0)
    }

    @Test
    fun closeReport_onlyATurnedWheelShowingAnotherValue() {
        assertEquals(10.0, wheelCloseReport(10.0, 5.0)!!, 0.0)
        assertNull(wheelCloseReport(5.0, 5.0))
        assertNull(wheelCloseReport(null, 5.0))
    }

    @Test
    fun thumbwheelSnap_roundsToTenthsAndKeepsMinimum() {
        assertEquals(1.3, snapThumbwheelValue(1.26), 1e-9)
        assertEquals(0.1, snapThumbwheelValue(-3.0), 1e-9)
        assertEquals(0.1, snapThumbwheelValue(0.02), 1e-9)
    }
}
