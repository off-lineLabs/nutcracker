package com.offlinelabs.nutcracker.ui.screens.exercise

import com.offlinelabs.nutcracker.data.model.ExternalExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseFlowEventsTest {
    private fun ex(id: String) =
        ExternalExercise(id, "Squat", null, "beginner", null, "barbell", listOf("quadriceps"), emptyList(), emptyList(), "strength", emptyList())

    @Test
    fun importsComeOutOldestFirstAndOnlyOnce() {
        val events = ExerciseFlowEvents()
        events.post(ExerciseFlowEvent.Import(ex("a")))
        events.post(ExerciseFlowEvent.Import(ex("b")))
        assertEquals(2, events.size)
        assertEquals(ExerciseFlowEvent.Import(ex("a")), events.poll())
        assertEquals(ExerciseFlowEvent.Import(ex("b")), events.poll())
        assertNull(events.poll())
        assertEquals(0, events.size)
    }

    @Test
    fun importIsRoutedByTheDraft() {
        val flow = ExerciseFlowController()
        assertEquals(ExerciseFlowEvent.Import(ex("a"), ImportTarget.ExerciseTab), flow.importEvent(ex("a")))
        flow.routineDraft = RoutineDraft(3L, "Legs", 7L, listOf(1L))
        assertEquals(ExerciseFlowEvent.Import(ex("a"), ImportTarget.Routine(7L)), flow.importEvent(ex("a")))
        flow.routineDraft = null
        assertEquals(ImportTarget.ExerciseTab, (flow.importEvent(ex("b")) as ExerciseFlowEvent.Import).target)
    }

    @Test
    fun draftAppendsInOrderWithoutDuplicates() {
        val d = RoutineDraft(null, "A", 1L, listOf(5L))
        assertEquals(listOf(5L, 9L), d.withExercise(9L).exerciseIds)
        assertEquals(d, d.withExercise(5L))
        assertEquals(ImportTarget.ExerciseTab, importTargetFor(RoutineDraft(null, "A", null, emptyList())))
    }
}
