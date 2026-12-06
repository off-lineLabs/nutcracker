package com.offlinelabs.nutcracker.data.workout

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.ExerciseType

/** Weight and reps a set starts with (reps are minutes for cardio). */
data class SetPrefill(val weight: Double, val reps: Int)

/**
 * Prefill for set [setIndex]: the same set of the last session; the last set of that session when
 * this one has more sets; the exercise's defaults when there's no history.
 */
fun prefillForSet(setIndex: Int, lastSets: List<ExerciseSet>, exercise: Exercise): SetPrefill {
    val sorted = lastSets.sortedBy { it.setIndex }
    val source = sorted.firstOrNull { it.setIndex == setIndex } ?: sorted.lastOrNull()
    return if (source != null) SetPrefill(source.weight, source.reps)
    else SetPrefill(exercise.defaultWeight, exercise.defaultReps)
}

/** How many sets to walk through: cardio is always 1; otherwise the larger of last time and the default. */
fun targetSetCount(lastSets: List<ExerciseSet>, exercise: Exercise): Int {
    if (ExerciseCategoryMapper.getExerciseType(exercise.category) == ExerciseType.CARDIO) return 1
    return maxOf(lastSets.size, exercise.defaultSets, 1)
}
