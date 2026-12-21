package com.offlinelabs.nutcracker.ui.screens.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardTabBarMathTest {
    @Test fun positionAddsFractionAndClamps() {
        assertEquals(1.25f, tabHighlightPosition(1, 0.25f), 0.0001f)
        assertEquals(0f, tabHighlightPosition(0, -0.3f), 0.0001f)
        assertEquals(2f, tabHighlightPosition(2, 0.4f), 0.0001f)
    }

    @Test fun segmentAtEndsStaysInRange() {
        assertEquals(0 to 0f, tabSegment(0f))
        assertEquals(1 to 1f, tabSegment(2f))
        val (lower, fraction) = tabSegment(1.5f)
        assertEquals(1, lower)
        assertEquals(0.5f, fraction, 0.0001f)
    }

    @Test fun interpolatesBetweenNeighbours() {
        val v = floatArrayOf(10f, 20f, 60f)
        assertEquals(10f, interpolateTabValue(0f, v), 0.0001f)
        assertEquals(15f, interpolateTabValue(0.5f, v), 0.0001f)
        assertEquals(20f, interpolateTabValue(1f, v), 0.0001f)
        assertEquals(40f, interpolateTabValue(1.5f, v), 0.0001f)
        assertEquals(60f, interpolateTabValue(5f, v), 0.0001f)
    }
}
