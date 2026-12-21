package com.offlinelabs.nutcracker.ui.components.workout

import com.offlinelabs.nutcracker.data.workout.PaceMotion
import com.offlinelabs.nutcracker.data.workout.WorkoutSettingsDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaceMotionTest {
    private val eps = 1e-4f

    @Test
    fun linearWithNoHoldsMatchesTheOldMaths() {
        for (ms in listOf(0L, 500L, 1_000L, 2_000L, 3_000L, 3_500L, 4_000L, 4_500L)) {
            assertEquals(paceFill(ms, 2, 2), paceFill(ms, 2, 2, 0, 0, PaceMotion.LINEAR), eps)
        }
        assertEquals(0.5f, paceFill(1_000, 2, 2, 0, 0, PaceMotion.LINEAR), eps)
        assertEquals(0.5f, paceFill(3_000, 2, 2, 0, 0, PaceMotion.LINEAR), eps)
    }

    @Test
    fun smoothEndpointsAndMidpoint() {
        assertEquals(0f, paceEase(0f, PaceMotion.SMOOTH), eps)
        assertEquals(0.5f, paceEase(0.5f, PaceMotion.SMOOTH), eps)
        assertEquals(1f, paceEase(1f, PaceMotion.SMOOTH), eps)
        assertEquals(0.5f, paceFill(1_000, 2, 2, 0, 0, PaceMotion.SMOOTH), eps)
        assertEquals(1f, paceFill(2_000, 2, 2, 0, 0, PaceMotion.SMOOTH), eps)
        assertEquals(0f, paceFill(4_000, 2, 2, 0, 0, PaceMotion.SMOOTH), eps)
    }

    @Test
    fun smoothIsSlowerNearTheEndsAndFasterInTheMiddle() {
        val nearStart = paceEase(0.1f, PaceMotion.SMOOTH)
        assertTrue(nearStart < 0.1f)
        assertTrue(paceEase(0.9f, PaceMotion.SMOOTH) > 0.9f)
        val middleStep = paceEase(0.55f, PaceMotion.SMOOTH) - paceEase(0.45f, PaceMotion.SMOOTH)
        assertTrue(middleStep > 0.1f)
        assertEquals(1f - paceEase(0.3f, PaceMotion.SMOOTH), paceEase(0.7f, PaceMotion.SMOOTH), eps)
    }

    @Test
    fun smoothIsSymmetricOnTheWayDown() {
        assertEquals(1f - paceEase(0.25f, PaceMotion.SMOOTH), paceFill(2_500, 2, 2, 0, 0, PaceMotion.SMOOTH), eps)
    }

    @Test
    fun holdsKeepTheBarFullAndEmptyForTheirDuration() {
        // 2 up, 1 hold top, 2 down, 3 hold bottom = 8 s
        for (ms in 2_000L..3_000L step 250L) assertEquals(1f, paceFill(ms, 2, 2, 1, 3), eps)
        assertEquals(0.75f, paceFill(3_500, 2, 2, 1, 3), eps)
        for (ms in 5_000L..7_999L step 250L) assertEquals(0f, paceFill(ms, 2, 2, 1, 3), eps)
        assertEquals(0f, paceFill(8_000, 2, 2, 1, 3), eps)
        assertEquals(0.5f, paceFill(9_000, 2, 2, 1, 3), eps)
        assertEquals(1f, paceFill(3_000, 2, 2, 1, 3, PaceMotion.SMOOTH), eps)
        assertEquals(0f, paceFill(6_000, 2, 2, 1, 3, PaceMotion.SMOOTH), eps)
    }

    @Test
    fun cycleLengthAndRepsIncludeHolds() {
        assertEquals(8_000L, paceCycleMillis(2, 2, 1, 3))
        assertEquals(4_000L, paceCycleMillis(2, 2, 0, 0))
        assertEquals(0, paceReps(7_999, 2, 2, 1, 3))
        assertEquals(1, paceReps(8_000, 2, 2, 1, 3))
        assertEquals(2, paceReps(16_001, 2, 2, 1, 3))
    }

    @Test
    fun clampsHoldsAndTempo() {
        assertEquals(0, WorkoutSettingsDefaults.clampHold(-3))
        assertEquals(5, WorkoutSettingsDefaults.clampHold(9))
        assertEquals(3, WorkoutSettingsDefaults.clampHold(3))
        assertEquals(PaceMotion.LINEAR, WorkoutSettingsDefaults.PACE_MOTION)
        // Holds above 5 act as 5; negative holds as 0
        assertEquals(14_000L, paceCycleMillis(2, 2, 99, 5))
        assertEquals(4_000L, paceCycleMillis(2, 2, -4, -1))
        assertEquals(1f, paceFill(2_000 + 4_999, 2, 2, 99, 0), eps)
    }
}
