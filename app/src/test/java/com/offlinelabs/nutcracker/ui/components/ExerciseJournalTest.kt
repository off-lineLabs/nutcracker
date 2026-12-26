package com.offlinelabs.nutcracker.ui.components

import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.workout.WorkoutItem
import com.offlinelabs.nutcracker.workout.WorkoutPhaseKind
import com.offlinelabs.nutcracker.workout.WorkoutRuntimeSettings
import com.offlinelabs.nutcracker.workout.WorkoutState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneOffset
import java.util.Locale

class ExerciseJournalTest {

    private fun log(id: Long, date: String, notes: String?, time: String = "10:00:00") = ExerciseLog(
        id = id, exerciseId = 1, logDate = date, logDateTime = "$date $time",
        weight = 40.0, reps = 10, sets = 3, caloriesBurned = 0.0, notes = notes
    )

    @Test
    fun entries_areOldestFirst_withoutBlankNotes_andOneDatePerDay() {
        val entries = journalEntries(
            listOf(
                log(4, "2026-01-15", "evening", "20:00:00"),
                log(1, "2026-01-12", "first"),
                log(3, "2026-01-15", " morning \n", "08:00:00"),
                log(2, "2026-01-13", "  "),
                log(5, "2026-01-16", null)
            )
        )
        assertEquals(listOf("first", "morning", "evening"), entries.map { it.text })
        assertEquals(listOf(true, true, false), entries.map { it.showDate })
        assertEquals(listOf(1L, 3L, 4L), entries.map { it.logId })
    }

    @Test
    fun latestLog_isTheNewestCheckIn_withOrWithoutANote() {
        assertNull(latestLog(emptyList()))
        assertEquals(2L, latestLog(listOf(log(2, "2026-01-15", null), log(9, "2026-01-12", "x")))!!.id)
    }

    @Test
    fun workoutLog_isTheItemsOwnCheckInOfThisSession() {
        // 2026-01-15 09:00 UTC
        val item = WorkoutItem(exerciseId = 1, name = "Bench", type = ExerciseType.STRENGTH, targetSets = 3, doneSets = emptyList())
        val state = WorkoutState(
            sessionId = 1, routineId = 7, routineName = "R", gymId = null, sessionStartedAt = 1_768_467_600_000,
            items = listOf(item), currentIndex = 0, phase = WorkoutPhaseKind.ACTIVE, phaseStartedAt = 0,
            settings = WorkoutRuntimeSettings(90, false)
        )
        val old = log(1, "2026-01-12", null).copy(routineId = 7)
        val outside = log(2, "2026-01-15", null)
        val standIn = log(3, "2026-01-15", null).copy(routineId = 7, routineSlotExerciseId = 5)
        val mine = log(4, "2026-01-15", null).copy(routineId = 7)
        assertNull(workoutLogOf(listOf(old, outside, standIn), state, item, ZoneOffset.UTC))
        assertEquals(4L, workoutLogOf(listOf(old, outside, standIn, mine), state, item, ZoneOffset.UTC)!!.id)
        assertEquals(3L, workoutLogOf(listOf(standIn, mine), state, item.copy(slotExerciseId = 5), ZoneOffset.UTC)!!.id)
    }

    @Test
    fun date_followsTheLocale_withTheFullYear() {
        assertEquals("12/01/2026", formatJournalDate("2026-01-12", Locale.forLanguageTag("pt-BR")))
        assertEquals("12/1/2026", formatJournalDate("2026-01-12", Locale.forLanguageTag("es-ES")))
        assertEquals("1/12/2026", formatJournalDate("2026-01-12", Locale.US))
        assertEquals("not a date", formatJournalDate("not a date", Locale.US))
    }
}
