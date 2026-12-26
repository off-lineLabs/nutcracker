package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AlternativeRowLogicTest {

    private fun ex(id: Long, gym: Long? = null, alt: Long? = null, visible: Boolean = true) =
        Exercise(id = id, name = "E$id", gymId = gym, alternativeExerciseId = alt, isVisible = visible)

    private fun byId(vararg e: Exercise) = e.associateBy { it.id }

    private val bench = ex(1, alt = 2)
    private val dumbbell = ex(2)
    private val all = byId(bench, dumbbell, ex(3))

    private fun resolve(original: Exercise, routine: Long?, logs: List<DayLog>, override: Boolean?, gym: Long? = null) =
        resolveRowExercise(original, routine, logs, all, gym, override)

    @Test fun noAlternative_noBadgeNoSwitch() {
        val row = resolve(dumbbell, null, emptyList(), override = true)
        assertFalse(row.hasAlternative)
        assertFalse(row.canSwitch)
        assertFalse(row.flipped)
        assertEquals(2L, row.shown.id)
    }

    @Test fun invalidAlternative_noBadge() {
        val hidden = byId(ex(1, alt = 2), ex(2, visible = false))
        val row = resolveRowExercise(hidden.getValue(1), null, emptyList(), hidden, null, true)
        assertFalse(row.hasAlternative)
        assertFalse(row.canSwitch)
        val otherGym = byId(ex(1, gym = 1, alt = 2), ex(2, gym = 2))
        assertFalse(resolveRowExercise(otherGym.getValue(1), null, emptyList(), otherGym, 1, null).hasAlternative)
    }

    @Test fun unflippedByDefault_flipsOnOverride() {
        val plain = resolve(bench, null, emptyList(), null)
        assertTrue(plain.hasAlternative && plain.canSwitch)
        assertFalse(plain.flipped)
        assertEquals(1L, plain.shown.id)
        val flipped = resolve(bench, null, emptyList(), true)
        assertTrue(flipped.flipped)
        assertEquals(2L, flipped.shown.id)
        assertEquals(1L, flipped.original.id)
    }

    @Test fun standIn_autoFlipsInItsRoutineOnly() {
        val logs = listOf(DayLog(10, exerciseId = 2, routineId = 7, logDateTime = "2026-12-21 10:00:00", routineSlotExerciseId = 1))
        assertEquals(2L, resolve(bench, 7, logs, null).shown.id)
        assertEquals(1L, resolve(bench, 8, logs, null).shown.id)
        assertEquals(1L, resolve(bench, null, logs, null).shown.id)
    }

    @Test fun standIn_canBeSwitchedBack() {
        val logs = listOf(DayLog(10, 2, 7, "2026-12-21 10:00:00", 1))
        val row = resolve(bench, 7, logs, override = false)
        assertFalse(row.flipped)
        assertEquals(1L, row.shown.id)
        assertTrue(row.canSwitch)
    }

    @Test fun standIn_byAnotherExerciseThanTheAlternative_isShown() {
        val logs = listOf(DayLog(10, 3, 7, "2026-12-21 10:00:00", 1))
        val row = resolve(bench, 7, logs, null)
        assertEquals(3L, row.shown.id)
        // A row with no alternative of its own still flips to what was done
        val noAlt = resolve(ex(1), 7, logs, null)
        assertEquals(3L, noAlt.shown.id)
    }

    @Test fun latestStandInWins() {
        val logs = listOf(
            DayLog(10, 2, 7, "2026-12-21 09:00:00", 1),
            DayLog(11, 3, 7, "2026-12-21 11:00:00", 1)
        )
        assertEquals(3L, resolve(bench, 7, logs, null).shown.id)
    }

    @Test fun slotKeys_standInCountsForItsSlot() {
        val logs = listOf(
            DayLog(1, 2, 7, "t", 1),
            DayLog(2, 5, 7, "t"),
            DayLog(3, 6, null, "t")
        )
        assertEquals(setOf(1L to 7L, 5L to 7L), daySlotKeys(logs))
    }

    @Test fun rowChecked_inRoutine_usesSlot() {
        val slotKeys = setOf(1L to 7L)
        val row = resolve(bench, 7, emptyList(), true)
        assertTrue(rowChecked(row, 7, emptySet(), slotKeys))
        assertFalse(rowChecked(row, 8, emptySet(), slotKeys))
    }

    @Test fun rowChecked_checkInWithoutARoutine_ticksNoRoutine() {
        val slotKeys = daySlotKeys(listOf(DayLog(1, 1, null, "t")))
        val row = resolve(bench, 7, emptyList(), null)
        assertFalse(rowChecked(row, 7, setOf(1L), slotKeys))
        assertTrue(rowChecked(row, null, setOf(1L), slotKeys))
    }

    @Test fun rowChecked_outsideRoutine_usesShownExercise() {
        val flipped = resolve(bench, null, emptyList(), true)
        assertTrue(rowChecked(flipped, null, setOf(2L), emptySet()))
        assertFalse(rowChecked(flipped, null, setOf(1L), emptySet()))
        val plain = resolve(bench, null, emptyList(), null)
        assertTrue(rowChecked(plain, null, setOf(1L), emptySet()))
    }

    @Test fun slotExerciseId_onlyForFlippedRoutineRows() {
        val flipped = resolve(bench, 7, emptyList(), true)
        assertEquals(1L, rowSlotExerciseId(flipped, 7))
        assertNull(rowSlotExerciseId(flipped, null))
        assertNull(rowSlotExerciseId(resolve(bench, 7, emptyList(), null), 7))
    }

    private fun dialogLog(target: ExerciseDialogTarget) =
        target.applyTo(ExerciseLog.create(target.exercise.id, 40.0, 8, 3, 0.0))

    @Test fun dialogCheckIn_fromRoutineRow_recordsTheRoutine() {
        val log = dialogLog(rowDialogTarget(resolve(bench, 7, emptyList(), null), 7))
        assertEquals(1L, log.exerciseId)
        assertEquals(7L, log.routineId)
        assertNull(log.routineSlotExerciseId)
    }

    @Test fun dialogCheckIn_fromFlippedRoutineRow_recordsTheSlot() {
        val log = dialogLog(rowDialogTarget(resolve(bench, 7, emptyList(), true), 7))
        assertEquals(2L, log.exerciseId)
        assertEquals(7L, log.routineId)
        assertEquals(1L, log.routineSlotExerciseId)
    }

    @Test fun dialogCheckIn_outsideRoutines_recordsNoRoutine() {
        val log = dialogLog(rowDialogTarget(resolve(bench, null, emptyList(), true), null))
        assertEquals(2L, log.exerciseId)
        assertNull(log.routineId)
        assertNull(log.routineSlotExerciseId)
    }

    @Test fun standInLogIds_onlyTheAlternativesLogsOfThatSlot() {
        val logs = listOf(
            DayLog(1, 2, 7, "t", 1),
            DayLog(2, 1, 7, "t"),
            DayLog(3, 2, 7, "t", 9),
            DayLog(4, 2, 8, "t", 1),
            DayLog(5, 2, null, "t")
        )
        assertEquals(listOf(1L), standInLogIds(logs, 2, 7, 1))
    }

    @Test fun slotLogIds_unflippedRowWithStandIn_removesTheStandIn() {
        val logs = listOf(DayLog(1, 2, 7, "t", 1), DayLog(2, 2, 8, "t", 1), DayLog(3, 5, 7, "t"))
        assertEquals(listOf(1L), slotLogIds(logs, 1, 7))
    }

    @Test fun slotLogIds_flippedRowWithOriginalAlsoLogged_removesBoth() {
        val logs = listOf(
            DayLog(1, 2, 7, "t", 1),
            DayLog(2, 1, 7, "t"),
            DayLog(3, 1, null, "t"),
            DayLog(4, 1, 8, "t"),
            DayLog(5, 3, 7, "t", 1)
        )
        // Log 3 has no routine, so it stays
        assertEquals(listOf(1L, 2L, 5L), slotLogIds(logs, 1, 7))
    }

    @Test fun slotLogIds_keepsLogsWhereTheOriginalStoodInForAnotherSlot() {
        val logs = listOf(
            DayLog(1, 1, 7, "t"),
            DayLog(2, 1, 7, "t", 5),
            DayLog(3, 1, null, "t", 5)
        )
        assertEquals(listOf(1L), slotLogIds(logs, 1, 7))
    }

    @Test fun sessionLog_ofStandIn_ignoresOtherSlots() {
        val logs = listOf(
            DayLog(1, 2, 7, "2026-12-21 09:00:00", 1),
            DayLog(2, 2, 7, "2026-12-21 10:00:00", 9)
        )
        assertEquals(1L, sessionLog(logs, 2, 7, slotExerciseId = 1)?.logId)
        // The alternative's own row (slot = itself) doesn't count a log that stood in for slot 1
        assertNull(sessionLog(logs, 2, 7))
    }
}
