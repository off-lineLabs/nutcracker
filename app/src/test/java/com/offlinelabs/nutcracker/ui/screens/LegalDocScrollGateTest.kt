package com.offlinelabs.nutcracker.ui.screens

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalDocScrollGateTest {
    @Test fun unmeasuredContentIsNotRead() {
        assertFalse(hasReachedEnd(contentHeightPx = 0, scrollY = 0, viewHeightPx = 1000))
        assertFalse(hasReachedEnd(contentHeightPx = 5000, scrollY = 0, viewHeightPx = 0))
    }

    @Test fun longContentNeedsTheEnd() {
        assertFalse(hasReachedEnd(5000, 0, 1000))
        assertFalse(hasReachedEnd(5000, 3900, 1000))
        assertTrue(hasReachedEnd(5000, 4000, 1000))
        assertTrue(hasReachedEnd(5000, 3997, 1000))
    }

    @Test fun shortContentIsReadAtOnce() {
        assertTrue(hasReachedEnd(800, 0, 1000))
        assertTrue(hasReachedEnd(1000, 0, 1000))
    }
}
