package com.offlinelabs.nutcracker.ui.components.routine

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.Routine

/** Exercises a routine at [gymId] can contain: that gym's own and the shared ones. */
fun exercisesAvailableAtGym(exercises: List<Exercise>, gymId: Long): List<Exercise> =
    exercises.filter { it.gymId == null || it.gymId == gymId }

/** [current] followed by the [added] ids in order, skipping ids already there (and repeats in [added]). */
fun appendExerciseIds(current: List<Long>, added: List<Long>): List<Long> =
    (current + added).distinct()

/** Whether an exercise at [exerciseGymId] (null = shared) may join a routine at [routineGymId]. */
fun fitsRoutineGym(exerciseGymId: Long?, routineGymId: Long): Boolean =
    exerciseGymId == null || exerciseGymId == routineGymId

/** Routines of [gymId] in their order, or every routine when [gymId] is null (All gyms). */
fun routinesForGym(routines: List<Routine>, gymId: Long?): List<Routine> =
    routines.filter { gymId == null || it.gymId == gymId }.sortedWith(compareBy({ it.sortOrder }, { it.id }))
