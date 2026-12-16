package com.offlinelabs.nutcracker.reminders

import org.junit.Assert.assertEquals
import org.junit.Test

class SnoozeLogicTest {

    @Test
    fun triggerIsThirtyMinutesLater() {
        assertEquals(1_000L + 30 * 60_000L, snoozeTriggerMillis(1_000L))
    }

    @Test
    fun futureSnoozeKeepsItsTime() {
        assertEquals(SnoozeRearm.At(5_000L), decideSnoozeRearm(5_000L, 1_000L))
    }

    @Test
    fun recentlyMissedSnoozeFiresPromptly() {
        val now = 10_000_000L
        assertEquals(
            SnoozeRearm.At(now + SNOOZE_PROMPT_DELAY_MILLIS),
            decideSnoozeRearm(now - 10 * 60_000L, now)
        )
        assertEquals(
            SnoozeRearm.At(now + SNOOZE_PROMPT_DELAY_MILLIS),
            decideSnoozeRearm(now - SNOOZE_GRACE_MILLIS, now)
        )
    }

    @Test
    fun oldSnoozeIsDropped() {
        val now = 100_000_000L
        assertEquals(SnoozeRearm.Drop, decideSnoozeRearm(now - SNOOZE_GRACE_MILLIS - 1, now))
    }

    @Test
    fun encodeDecodeRoundTrip() {
        val map = mapOf(3L to 1_700_000_000_000L, 42L to 5L)
        assertEquals(map, decodeSnoozes(encodeSnoozes(map)))
    }

    @Test
    fun decodeIgnoresMalformedEntries() {
        assertEquals(mapOf(1L to 2L), decodeSnoozes(setOf("1:2", "x:3", "4", "5:6:7", "8:y")))
    }
}
