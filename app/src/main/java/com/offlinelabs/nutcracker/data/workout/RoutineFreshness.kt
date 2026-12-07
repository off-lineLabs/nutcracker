package com.offlinelabs.nutcracker.data.workout

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class FreshnessLevel { TODAY, RECENT, DUE, OVERDUE, NEVER }

/** How long ago a routine was done: [daysSince] is null for NEVER; [ringFraction] is 0..1 (full at 7+ days). */
data class RoutineFreshness(val daysSince: Int?, val level: FreshnessLevel, val ringFraction: Float)

/**
 * Freshness of a routine last checked in at [lastCheckIn] ("yyyy-MM-dd HH:mm:ss"; only the date part
 * is used; null or unparseable counts as never). A future date counts as today.
 */
fun routineFreshness(lastCheckIn: String?, today: LocalDate): RoutineFreshness {
    val date = lastCheckIn?.let {
        runCatching { LocalDate.parse(it.trim().take(10)) }.getOrNull()
    } ?: return RoutineFreshness(null, FreshnessLevel.NEVER, 1f)
    val days = ChronoUnit.DAYS.between(date, today).toInt().coerceAtLeast(0)
    val level = when {
        days == 0 -> FreshnessLevel.TODAY
        days <= 2 -> FreshnessLevel.RECENT
        days <= 6 -> FreshnessLevel.DUE
        else -> FreshnessLevel.OVERDUE
    }
    return RoutineFreshness(days, level, minOf(days, 7) / 7f)
}
