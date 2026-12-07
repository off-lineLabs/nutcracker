package com.offlinelabs.nutcracker.ui.components.workout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaceAndRestInputTest {
    @Test
    fun cycleIsUpPlusDown() {
        assertEquals(4_000L, paceCycleMillis(2, 2))
        assertEquals(5_000L, paceCycleMillis(3, 2))
    }

    @Test
    fun fillRisesThenFallsOverTwoPlusTwo() {
        assertEquals(0f, paceFill(0, 2, 2), 1e-4f)
        assertEquals(0.5f, paceFill(1_000, 2, 2), 1e-4f)
        assertEquals(1f, paceFill(2_000, 2, 2), 1e-4f)
        assertEquals(0.5f, paceFill(3_000, 2, 2), 1e-4f)
        // The cycle boundary starts the next rep from empty
        assertEquals(0f, paceFill(4_000, 2, 2), 1e-4f)
        assertEquals(0.25f, paceFill(4_500, 2, 2), 1e-4f)
    }

    @Test
    fun fillWithUnevenTempo() {
        // up 1 s, down 3 s
        assertEquals(1f, paceFill(1_000, 1, 3), 1e-4f)
        assertEquals(0.5f, paceFill(2_500, 1, 3), 1e-4f)
        assertEquals(0f, paceFill(4_000, 1, 3), 1e-4f)
    }

    @Test
    fun fillIgnoresNegativeElapsedAndClampsTempo() {
        assertEquals(0f, paceFill(-500, 2, 2), 1e-4f)
        // tempo 0 is clamped to 1, 99 to 10
        assertEquals(1f, paceFill(1_000, 0, 99), 1e-4f)
    }

    @Test
    fun repsAreFullCyclesElapsed() {
        assertEquals(0, paceReps(0, 2, 2))
        assertEquals(0, paceReps(3_999, 2, 2))
        assertEquals(1, paceReps(4_000, 2, 2))
        assertEquals(2, paceReps(8_001, 2, 2))
        assertEquals(0, paceReps(-100, 2, 2))
        assertEquals(1, paceReps(5_000, 3, 2))
    }

    @Test
    fun restInputParsesSecondsAndMinutesSeconds() {
        assertEquals(90, parseRestInput("90"))
        assertEquals(90, parseRestInput(" 90 "))
        assertEquals(90, parseRestInput("1:30"))
        assertEquals(125, parseRestInput("2:05"))
        assertEquals(60, parseRestInput("1:0"))
        assertNull(parseRestInput(""))
        assertNull(parseRestInput("abc"))
        assertNull(parseRestInput("1:60"))
        assertNull(parseRestInput("1:"))
        assertNull(parseRestInput("-5"))
        assertNull(parseRestInput("1.5"))
        assertNull(parseRestInput("1:2:3"))
    }

    @Test
    fun restInputRangeIsFiveToThreeThousandSixHundred() {
        assertNull(validateRestInput("5"))
        assertNull(validateRestInput("3600"))
        assertNull(validateRestInput("60:00"))
        assertEquals(RestInputError.OUT_OF_RANGE, validateRestInput("4"))
        assertEquals(RestInputError.OUT_OF_RANGE, validateRestInput("0"))
        assertEquals(RestInputError.OUT_OF_RANGE, validateRestInput("3601"))
        assertEquals(RestInputError.OUT_OF_RANGE, validateRestInput("999999"))
        assertEquals(RestInputError.INVALID, validateRestInput(""))
        assertEquals(RestInputError.INVALID, validateRestInput("x"))
    }

    @Test
    fun restSecondsOrNullOnlyForValidInput() {
        assertEquals(90, restSecondsOrNull("1:30"))
        assertNull(restSecondsOrNull("2"))
        assertNull(restSecondsOrNull("nope"))
    }
}
