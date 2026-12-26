package com.offlinelabs.nutcracker.ui.components

import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.workout.WorkoutItem
import com.offlinelabs.nutcracker.workout.WorkoutState
import com.offlinelabs.nutcracker.workout.isLogOfItem
import com.offlinelabs.nutcracker.workout.localDateString
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

/** What the notes card of an exercise shows: its own fixed notes, or the notes of its sessions. */
enum class ExerciseNotesTab { NOTES, JOURNAL }

/** One note in the journal; [showDate] is false for a second note of the same day. */
data class JournalEntry(val logId: Long, val logDate: String, val text: String, val showDate: Boolean)

/** The notes of [logs] (one exercise's check-ins), oldest first. Check-ins without a note are left out. */
fun journalEntries(logs: List<ExerciseLog>): List<JournalEntry> {
    var previousDate: String? = null
    return logs
        .filter { !it.notes.isNullOrBlank() }
        .sortedWith(compareBy({ it.logDate }, { it.logDateTime }, { it.id }))
        .map { log ->
            JournalEntry(log.id, log.logDate, log.notes.orEmpty().trim(), showDate = log.logDate != previousDate)
                .also { previousDate = log.logDate }
        }
}

/** The check-in a new note goes to outside a workout: the exercise's latest one. */
fun latestLog(logs: List<ExerciseLog>): ExerciseLog? =
    logs.maxWithOrNull(compareBy({ it.logDate }, { it.logDateTime }, { it.id }))

/** The check-in [item] has in the running workout [state]; null until its first set is done. */
fun workoutLogOf(
    logs: List<ExerciseLog>,
    state: WorkoutState,
    item: WorkoutItem,
    zone: ZoneId = ZoneId.systemDefault()
): ExerciseLog? {
    val startDate = localDateString(state.sessionStartedAt, zone)
    return latestLog(logs.filter { it.routineId == state.routineId && it.logDate >= startDate && isLogOfItem(it, item) })
}

/** The locale's short numeric date with the full year (22/12/2026, 12/22/2026). */
fun formatJournalDate(logDate: String, locale: Locale = Locale.getDefault()): String {
    val date = try {
        LocalDate.parse(logDate)
    } catch (_: DateTimeParseException) {
        return logDate
    }
    val pattern = DateTimeFormatterBuilder
        .getLocalizedDateTimePattern(FormatStyle.SHORT, null, IsoChronology.INSTANCE, locale)
        .replace(Regex("y+"), "yyyy")
    return DateTimeFormatter.ofPattern(pattern, locale).format(date)
}
