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

    @Test
    fun workoutPickIsRoutedToTheWorkoutAndNotTheDashboard() {
        val flow = ExerciseFlowController()
        flow.workoutPick = WorkoutPick(4L)
        val event = flow.importEvent(ex("a"))
        assertEquals(ExerciseFlowEvent.Import(ex("a"), ImportTarget.Workout(4L)), event)
        flow.events.post(event)
        // The dashboard's poll never sees it
        assertNull(flow.events.poll())
        assertEquals(1, flow.events.size)
        flow.settleWorkoutPick()
        assertEquals(WorkoutForm(4L, ex("a")), flow.workoutForm)
        assertNull(flow.workoutPick)
        assertEquals(0, flow.events.size)
        // Later picks go to the Exercise tab again
        assertEquals(ImportTarget.ExerciseTab, (flow.importEvent(ex("b")) as ExerciseFlowEvent.Import).target)
    }

    @Test
    fun backingOutOfTheSearchLeavesNothingBehind() {
        val flow = ExerciseFlowController()
        flow.workoutPick = WorkoutPick(null)
        flow.settleWorkoutPick()
        assertNull(flow.workoutPick)
        assertNull(flow.workoutForm)
        assertEquals(ImportTarget.ExerciseTab, (flow.importEvent(ex("a")) as ExerciseFlowEvent.Import).target)
    }

    @Test
    fun aStrayWorkoutEventIsDroppedWithoutOpeningAForm() {
        val flow = ExerciseFlowController()
        flow.events.post(ExerciseFlowEvent.Import(ex("a"), ImportTarget.Workout(1L)))
        flow.settleWorkoutPick()
        assertNull(flow.workoutForm)
        assertEquals(0, flow.events.size)
    }

    @Test
    fun routineAndTabImportsKeepTheirTargets() {
        val flow = ExerciseFlowController()
        flow.routineDraft = RoutineDraft(null, "A", 2L, emptyList())
        assertEquals(ImportTarget.Routine(2L), (flow.importEvent(ex("a")) as ExerciseFlowEvent.Import).target)
        flow.events.post(flow.importEvent(ex("a")))
        flow.settleWorkoutPick()
        assertEquals(1, flow.events.size)
        assertEquals(ImportTarget.Routine(2L), (flow.events.poll() as ExerciseFlowEvent.Import).target)
    }
}
