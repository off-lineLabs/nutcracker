package com.offlinelabs.nutcracker.ui.screens.dashboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TabBarLabelPolicyTest {
    @Test
    fun collapsedByDefault() {
        assertFalse(TabBarLabelPolicy.labelsVisible(tutorialActive = false, pagerScrolling = false, pulse = false))
    }

    @Test
    fun expandedOnTapOrPageChange() {
        assertTrue(TabBarLabelPolicy.labelsVisible(false, false, pulse = true))
        assertTrue(TabBarLabelPolicy.pulseAfterEvent(pagerScrolling = false, pulse = false, tapped = true))
        assertTrue(TabBarLabelPolicy.pulseAfterEvent(pagerScrolling = true, pulse = false, tapped = false))
    }

    @Test
    fun staysExpandedWhileDraggingAndTimerWaitsForRest() {
        assertTrue(TabBarLabelPolicy.labelsVisible(false, pagerScrolling = true, pulse = false))
        assertFalse(TabBarLabelPolicy.shouldRunRetractTimer(pagerScrolling = true, pulse = true))
        assertTrue(TabBarLabelPolicy.shouldRunRetractTimer(pagerScrolling = false, pulse = true))
    }

    @Test
    fun noTimerWithoutPulseAndPulseSurvivesUntilTimer() {
        assertFalse(TabBarLabelPolicy.shouldRunRetractTimer(pagerScrolling = false, pulse = false))
        assertTrue(TabBarLabelPolicy.pulseAfterEvent(false, pulse = true, tapped = false))
        assertEquals(1500L, TabBarLabelPolicy.RETRACT_DELAY_MS)
    }

    @Test
    fun tutorialKeepsLabelsVisible() {
        assertTrue(TabBarLabelPolicy.labelsVisible(tutorialActive = true, pagerScrolling = false, pulse = false))
    }
}
