package com.offlinelabs.nutcracker.ui.screens.exercise

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import com.offlinelabs.nutcracker.data.model.ExternalExercise

/** Something the exercise search screen hands back to the dashboard. */
sealed interface ExerciseFlowEvent {
    /**
     * The user picked [exercise] in the exercise database: the dashboard opens its "Add exercise"
     * form pre-filled with it. Saving and checking in happen there, on the day the dashboard shows.
     */
    data class Import(val exercise: ExternalExercise) : ExerciseFlowEvent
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
}

/** Provided by `AppNavigation`; null in previews and tests. */
val LocalExerciseFlow = compositionLocalOf<ExerciseFlowController?> { null }
