package com.offlinelabs.nutcracker.ui.components.supplements

import com.offlinelabs.nutcracker.data.model.PillCheckIn
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pure helpers for the supplement tiles and the add/edit dialog (kept out of composables for tests). */
object SupplementLogic {
    /** Reminder time a new reminder starts at: 08:00. */
    const val DEFAULT_REMINDER_MINUTES = 8 * 60

    /** Minimum tile width including spacing; the column count is derived from it. */
    const val TILE_MIN_WIDTH_DP = 76f

    const val MINUTES_PER_DAY = 24 * 60

    /** Number of tile columns for the given available width: at least 2. */
    fun columnCount(availableWidthDp: Float): Int =
        maxOf(2, (availableWidthDp / TILE_MIN_WIDTH_DP).toInt())

    /** Splits [items] into rows of [columns]; the last row may be shorter. */
    fun <T> chunkRows(items: List<T>, columns: Int): List<List<T>> =
        items.chunked(maxOf(1, columns))

    /** Clamps [minutes] into a valid minute of the day (0..1439). */
    fun clampMinutes(minutes: Int): Int = minutes.coerceIn(0, MINUTES_PER_DAY - 1)

    fun hourOf(minutes: Int): Int = clampMinutes(minutes) / 60
    fun minuteOf(minutes: Int): Int = clampMinutes(minutes) % 60
    fun toMinutes(hour: Int, minute: Int): Int = clampMinutes(hour * 60 + minute)

    /** "HH:mm" (24 h) or "h:mm a" (12 h, with [locale]) for a minute of the day. */
    fun formatMinutes(minutes: Int, is24Hour: Boolean, locale: Locale = Locale.getDefault()): String {
        val time = LocalTime.of(hourOf(minutes), minuteOf(minutes))
        val pattern = if (is24Hour) "HH:mm" else "h:mm a"
        return time.format(DateTimeFormatter.ofPattern(pattern, locale))
    }

    /** The map of today's check-ins after marking [pillId] taken with [checkIn], or not taken when null. */
    fun checkInsAfterToggle(
        current: Map<Long, PillCheckIn>, pillId: Long, checkIn: PillCheckIn?
    ): Map<Long, PillCheckIn> =
        if (checkIn == null) current - pillId else current + (pillId to checkIn)

    /**
     * The map after undoing a toggle: [previous] is the pill's check-in before the toggle (null when
     * it was not taken), so the exact earlier state, timestamp included, comes back.
     */
    fun checkInsAfterUndo(
        current: Map<Long, PillCheckIn>, pillId: Long, previous: PillCheckIn?
    ): Map<Long, PillCheckIn> = checkInsAfterToggle(current, pillId, previous)

    /** True when the edited values differ from the saved pill's (blank-trimmed name). */
    fun isChanged(
        savedName: String, savedIconKey: String?, savedReminder: Int?,
        name: String, iconKey: String?, reminder: Int?
    ): Boolean = name.trim() != savedName ||
        SupplementIcons.selectedKey(iconKey) != SupplementIcons.selectedKey(savedIconKey) ||
        reminder != savedReminder
}
