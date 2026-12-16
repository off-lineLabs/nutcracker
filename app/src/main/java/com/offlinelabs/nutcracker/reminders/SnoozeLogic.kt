package com.offlinelabs.nutcracker.reminders

/** Pure helpers for "Remind me in 30 min" snoozes (kept free of Android types so they are unit-testable). */

const val SNOOZE_DELAY_MILLIS = 30 * 60_000L

/** A snoozed reminder that fired more than this long ago is dropped after a restart; younger ones fire promptly. */
const val SNOOZE_GRACE_MILLIS = 2 * 60 * 60_000L

/** Delay used to fire an overdue-but-within-grace snooze shortly after boot. */
const val SNOOZE_PROMPT_DELAY_MILLIS = 60_000L

fun snoozeTriggerMillis(nowMillis: Long): Long = nowMillis + SNOOZE_DELAY_MILLIS

sealed interface SnoozeRearm {
    data class At(val triggerAtMillis: Long) : SnoozeRearm
    data object Drop : SnoozeRearm
}

/** Future snoozes keep their time; recently-missed ones fire in ~1 min; older ones are dropped. */
fun decideSnoozeRearm(triggerAtMillis: Long, nowMillis: Long): SnoozeRearm = when {
    triggerAtMillis >= nowMillis -> SnoozeRearm.At(triggerAtMillis)
    nowMillis - triggerAtMillis <= SNOOZE_GRACE_MILLIS -> SnoozeRearm.At(nowMillis + SNOOZE_PROMPT_DELAY_MILLIS)
    else -> SnoozeRearm.Drop
}

/** Persistence format: one "pillId:triggerAtMillis" entry per pending snooze. */
fun encodeSnoozes(snoozes: Map<Long, Long>): Set<String> =
    snoozes.map { (id, at) -> "$id:$at" }.toSet()

fun decodeSnoozes(entries: Set<String>): Map<Long, Long> =
    entries.mapNotNull { entry ->
        val parts = entry.split(':')
        val id = parts.getOrNull(0)?.toLongOrNull()
        val at = parts.getOrNull(1)?.toLongOrNull()
        if (parts.size == 2 && id != null && at != null) id to at else null
    }.toMap()
