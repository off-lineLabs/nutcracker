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
}
