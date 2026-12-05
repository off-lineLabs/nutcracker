package com.offlinelabs.nutcracker.ui.screens.dashboard

import java.time.Instant
import java.time.ZoneId

/** How long the app may stay in the background before the dashboard returns to today. */
const val DATE_RESET_AFTER_MILLIS: Long = 30L * 60L * 1000L

/**
 * True when the dashboard's selected day should jump back to today: the app was left
 * ([leftAtMillis], null if never) at least [DATE_RESET_AFTER_MILLIS] ago, or the calendar day changed.
 */
fun shouldResetToToday(leftAtMillis: Long?, nowMillis: Long, zone: ZoneId): Boolean {
    if (leftAtMillis == null) return false
    if (nowMillis - leftAtMillis >= DATE_RESET_AFTER_MILLIS) return true
    val leftDay = Instant.ofEpochMilli(leftAtMillis).atZone(zone).toLocalDate()
    val nowDay = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    return leftDay != nowDay
}
