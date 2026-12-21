package com.offlinelabs.nutcracker.ui.screens.exercise

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import com.offlinelabs.nutcracker.data.model.ExternalExercise

/** Where an exercise picked in the database goes once it is saved. */
sealed interface ImportTarget {
    /** The Exercise tab: the form offers saving and checking in. */
    data object ExerciseTab : ImportTarget

    /** The routine editor left open at [gymId]: only a plain save, then it joins that routine. */
    data class Routine(val gymId: Long) : ImportTarget
}

/** A routine editor's state, kept while the user picks from the exercise database. */
data class RoutineDraft(val routineId: Long?, val name: String, val gymId: Long?, val exerciseIds: List<Long>) {
    /** This draft with [exerciseId] added at the end (unchanged if already there). */
    fun withExercise(exerciseId: Long): RoutineDraft =
        if (exerciseId in exerciseIds) this else copy(exerciseIds = exerciseIds + exerciseId)
}

/** Where a database pick goes: the draft's routine gym while a draft is open, else the Exercise tab. */
fun importTargetFor(draft: RoutineDraft?): ImportTarget =
    draft?.gymId?.let { ImportTarget.Routine(it) } ?: ImportTarget.ExerciseTab

/** Something the exercise search screen hands back to the dashboard. */
sealed interface ExerciseFlowEvent {
    /**
     * The user picked [exercise] in the exercise database: the dashboard opens its "Add exercise"
     * form pre-filled with it. Saving and checking in happen there, on the day the dashboard shows.
     * [target] says whether it was asked for by the Exercise tab or by a routine editor.
     */
    data class Import(
        val exercise: ExternalExercise,
        val target: ImportTarget = ImportTarget.ExerciseTab
    ) : ExerciseFlowEvent
}

/**
 * Events waiting for the dashboard (same idea as the food flow's queue: the search screen is popped
 * right after the pick, so the result is queued instead of returned through a callback). Only
 * compose state, so a screen reading [size] recomposes on a new event.
 */
class ExerciseFlowEvents {
    private val queue = mutableStateListOf<ExerciseFlowEvent>()

    val size: Int get() = queue.size

    fun post(event: ExerciseFlowEvent) {
        queue.add(event)
    }

    /** Removes and returns the oldest event, or null. */
    fun poll(): ExerciseFlowEvent? = if (queue.isEmpty()) null else queue.removeAt(0)
}

/** Owned by `AppNavigation`; the search screen posts to [events], the dashboard collects them. */
class ExerciseFlowController {
    val events = ExerciseFlowEvents()

    /**
     * The routine editor left open while the exercise database is shown (the dashboard, and the
     * editor's own state with it, is disposed meanwhile). The dashboard reopens the editor from it;
     * it is cleared when that editor is saved, cancelled or deleted. While set, a pick is routed
     * to the routine.
     */
    var routineDraft by mutableStateOf<RoutineDraft?>(null)

    /** The event for a pick of [exercise] in the search screen, tagged with where it goes. */
    fun importEvent(exercise: ExternalExercise): ExerciseFlowEvent =
        ExerciseFlowEvent.Import(exercise, importTargetFor(routineDraft))
}

/** Provided by `AppNavigation`; null in previews and tests. */
val LocalExerciseFlow = compositionLocalOf<ExerciseFlowController?> { null }
