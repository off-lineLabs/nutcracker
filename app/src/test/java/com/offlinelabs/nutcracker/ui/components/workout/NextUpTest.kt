package com.offlinelabs.nutcracker.ui.components.workout

import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.workout.DoneRef
import com.offlinelabs.nutcracker.workout.DoneSet
import com.offlinelabs.nutcracker.workout.WorkoutItem
import com.offlinelabs.nutcracker.workout.WorkoutPhaseKind
import com.offlinelabs.nutcracker.workout.WorkoutRuntimeSettings
import com.offlinelabs.nutcracker.workout.WorkoutState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextUpTest {

    private fun item(id: Long, name: String, targetSets: Int, done: Int) = WorkoutItem(
        exerciseId = id, name = name, type = ExerciseType.STRENGTH, targetSets = targetSets,
        doneSets = (0 until done).map { DoneSet(it, 10, 20.0, 1_000L + it, setId = 100L + it) }
    )

    private fun state(
        phase: WorkoutPhaseKind,
        items: List<WorkoutItem>,
        index: Int,
        lastDone: DoneRef? = null
    ) = WorkoutState(
        sessionId = 1, routineId = 1, routineName = "R", gymId = null, sessionStartedAt = 0,
        items = items, currentIndex = index, phase = phase, phaseStartedAt = 0,
        settings = WorkoutRuntimeSettings(90, false), lastDone = lastDone
    )

    @Test
    fun restInSameExercise_nextIsTheNextSet() {
        val s = state(WorkoutPhaseKind.REST, listOf(item(1, "A", 3, 1)), 0, DoneRef(1, 0))
        assertEquals(NextUp.NextSet(2, 3), nextUp(s))
        assertTrue(showDoneRow(s))
    }

    @Test
    fun restBeforeAnotherExercise_nextIsThatExercise() {
        val items = listOf(item(1, "A", 1, 1), item(2, "B", 3, 0))
        val s = state(WorkoutPhaseKind.REST, items, 1, DoneRef(1, 0))
        assertEquals(NextUp.NextExercise("B"), nextUp(s))
    }

    @Test
    fun noNextWhileActiveOrComplete() {
        val items = listOf(item(1, "A", 3, 1))
        assertNull(nextUp(state(WorkoutPhaseKind.ACTIVE, items, 0)))
        assertNull(nextUp(state(WorkoutPhaseKind.COMPLETE, items, -1, DoneRef(1, 0))))
    }

    @Test
    fun doneRow_onlyWithALastDoneSetOutsideActive() {
        val items = listOf(item(1, "A", 1, 1))
        assertTrue(showDoneRow(state(WorkoutPhaseKind.COMPLETE, items, -1, DoneRef(1, 0))))
        assertFalse(showDoneRow(state(WorkoutPhaseKind.REST, items, 0, null)))
        assertFalse(showDoneRow(state(WorkoutPhaseKind.ACTIVE, items, 0, DoneRef(1, 0))))
    }
}
