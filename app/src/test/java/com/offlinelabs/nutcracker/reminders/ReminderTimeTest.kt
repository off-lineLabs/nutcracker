package com.offlinelabs.nutcracker.reminders

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderTimeTest {

    private val lisbon = ZoneId.of("Europe/Lisbon")

    private fun millis(dateTime: String, zone: ZoneId = lisbon) =
        LocalDateTime.parse(dateTime).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun futureTimeTodayTriggersToday() {
        val now = millis("2026-06-10T08:00:00")
        assertEquals(millis("2026-06-10T09:30:00"), nextTriggerMillis(9 * 60 + 30, now, lisbon))
    }

    @Test
    fun pastTimeTriggersTomorrow() {
        val now = millis("2026-06-10T10:00:00")
        assertEquals(millis("2026-06-11T09:30:00"), nextTriggerMillis(9 * 60 + 30, now, lisbon))
    }

    @Test
    fun exactlyNowTriggersTomorrow() {
        val now = millis("2026-06-10T09:30:00")
        assertEquals(millis("2026-06-11T09:30:00"), nextTriggerMillis(9 * 60 + 30, now, lisbon))
    }

    @Test
    fun midnightAndLastMinute() {
        val now = millis("2026-06-10T12:00:00")
        assertEquals(millis("2026-06-11T00:00:00"), nextTriggerMillis(0, now, lisbon))
        assertEquals(millis("2026-06-10T23:59:00"), nextTriggerMillis(1439, now, lisbon))
    }

    @Test
    fun dstGapDayMovesForwardByGap() {
        // Lisbon springs forward on 2026-03-29: 01:00 -> 02:00, so 01:30 does not exist.
        val now = millis("2026-03-29T00:10:00")
        val expected = millis("2026-03-29T02:30:00")
        assertEquals(expected, nextTriggerMillis(90, now, lisbon))
    }

    @Test
    fun dayBeforeDstGapRollsOverIntoGapDay() {
        val now = millis("2026-03-28T23:00:00")
        // 01:30 tomorrow is in the gap; resolves to 02:30 local, i.e. 01:30 UTC
        val expected = millis("2026-03-29T02:30:00")
        assertEquals(expected, nextTriggerMillis(90, now, lisbon))
    }

    @Test
    fun dstFallBackDayUsesFirstOccurrence() {
        // Lisbon falls back on 2026-10-25 at 02:00 -> 01:00; 01:30 happens twice, java.time picks the earlier.
        val now = millis("2026-10-24T22:00:00")
        val trigger = nextTriggerMillis(90, now, lisbon)
        assertEquals(LocalDateTime.parse("2026-10-25T01:30:00").atZone(lisbon).toInstant().toEpochMilli(), trigger)
    }

    @Test
    fun otherZoneIsRespected() {
        val tokyo = ZoneId.of("Asia/Tokyo")
        val now = millis("2026-06-10T08:00:00", tokyo)
        assertEquals(millis("2026-06-10T09:00:00", tokyo), nextTriggerMillis(9 * 60, now, tokyo))
    }
}
