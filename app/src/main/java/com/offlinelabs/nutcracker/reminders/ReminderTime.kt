package com.offlinelabs.nutcracker.reminders

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Epoch millis of the next occurrence of [reminderMinutes] (minute of day, 0..1439) in [zone]:
 * today if that moment is strictly in the future, otherwise tomorrow. Local times that fall into a
 * DST gap are moved forward by the gap length (java.time resolution), so the result is always valid.
 */
fun nextTriggerMillis(reminderMinutes: Int, nowMillis: Long, zone: ZoneId): Long {
    val minutes = reminderMinutes.coerceIn(0, 24 * 60 - 1)
    val time = LocalTime.of(minutes / 60, minutes % 60)
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    val todayTrigger = today.atTime(time).atZone(zone).toInstant().toEpochMilli()
    if (todayTrigger > nowMillis) return todayTrigger
    return today.plusDays(1).atTime(time).atZone(zone).toInstant().toEpochMilli()
}
