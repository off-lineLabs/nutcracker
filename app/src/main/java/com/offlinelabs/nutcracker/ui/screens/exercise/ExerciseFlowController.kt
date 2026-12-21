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

    /** The workout screen, replacing the current exercise for this session; [gymId] is the workout's gym. */
    data class Workout(val gymId: Long?) : ImportTarget
}

/** Where the workout screen is waiting for a database pick, and which gym its form offers. */
data class WorkoutPick(val gymId: Long?)

/** The workout's "Add exercise" form while it is open ([external] = prefilled from the database). */
data class WorkoutForm(val gymId: Long?, val external: ExternalExercise? = null)

/** A routine editor's state, kept while the user picks from the exercise database. */
data class RoutineDraft(val routineId: Long?, val name: String, val gymId: Long?, val exerciseIds: List<Long>) {
    /** This draft with [exerciseId] added at the end (unchanged if already there). */
    fun withExercise(exerciseId: Long): RoutineDraft =
        if (exerciseId in exerciseIds) this else copy(exerciseIds = exerciseIds + exerciseId)
}

/** Where a database pick goes: the draft's routine gym while a draft is open, else the Exercise tab. */
fun importTargetFor(draft: RoutineDraft?, workoutPick: WorkoutPick? = null): ImportTarget =
    if (workoutPick != null) ImportTarget.Workout(workoutPick.gymId)
    else draft?.gymId?.let { ImportTarget.Routine(it) } ?: ImportTarget.ExerciseTab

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

    /** Removes and returns the oldest event that is not meant for the workout screen, or null. */
    fun poll(): ExerciseFlowEvent? {
        val i = queue.indexOfFirst { !it.isForWorkout() }
        return if (i < 0) null else queue.removeAt(i)
    }

    /** Removes and returns every event meant for the workout screen, oldest first. */
    fun takeWorkoutEvents(): List<ExerciseFlowEvent> {
        val taken = queue.filter { it.isForWorkout() }
        if (taken.isNotEmpty()) queue.removeAll(taken)
        return taken
    }

    private fun ExerciseFlowEvent.isForWorkout() =
        this is ExerciseFlowEvent.Import && target is ImportTarget.Workout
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

    /** Set while the workout screen waits for a database pick; routes the next pick to it. */
    var workoutPick by mutableStateOf<WorkoutPick?>(null)

    /** The workout's "Add exercise" form while open; lives here so it survives the trip to the database. */
    var workoutForm by mutableStateOf<WorkoutForm?>(null)

    /**
     * Called by the workout screen when it appears: turns a pending workout pick into its open form,
     * and drops the wait (and any stray workout event) so nothing stale reaches another screen.
     */
    fun settleWorkoutPick() {
        val pick = workoutPick
        workoutPick = null
        val picked = events.takeWorkoutEvents().lastOrNull() as? ExerciseFlowEvent.Import
        if (pick != null && picked != null) workoutForm = WorkoutForm(pick.gymId, picked.exercise)
    }

    /** The event for a pick of [exercise] in the search screen, tagged with where it goes. */
    fun importEvent(exercise: ExternalExercise): ExerciseFlowEvent =
        ExerciseFlowEvent.Import(exercise, importTargetFor(routineDraft, workoutPick))
}

/** Provided by `AppNavigation`; null in previews and tests. */
val LocalExerciseFlow = compositionLocalOf<ExerciseFlowController?> { null }
