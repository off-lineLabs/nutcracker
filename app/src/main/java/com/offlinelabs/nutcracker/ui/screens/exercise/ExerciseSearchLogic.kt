package com.offlinelabs.nutcracker.ui.screens.exercise

import com.offlinelabs.nutcracker.data.model.ExternalExercise
import java.text.Collator

/** Filters of the exercise database search; null or empty means "any". */
data class ExerciseSearchFilters(
    val query: String = "",
    val equipment: String? = null,
    val muscle: String? = null,
    val category: String? = null
)

/** The database's exercises that match [filters] (the query looks at name, muscles and equipment). */
fun filterExternalExercises(all: List<ExternalExercise>, filters: ExerciseSearchFilters): List<ExternalExercise> =
    all.filter { exercise ->
        val query = filters.query
        val matchesQuery = query.isEmpty() ||
            exercise.name.contains(query, ignoreCase = true) ||
            exercise.primaryMuscles.any { it.contains(query, ignoreCase = true) } ||
            exercise.equipment?.contains(query, ignoreCase = true) == true ||
            exercise.secondaryMuscles.any { it.contains(query, ignoreCase = true) }
        val matchesEquipment = filters.equipment.isNullOrEmpty() ||
            exercise.equipment?.equals(filters.equipment, ignoreCase = true) == true
        val matchesMuscle = filters.muscle.isNullOrEmpty() ||
            exercise.primaryMuscles.any { it.equals(filters.muscle, ignoreCase = true) }
        val matchesCategory = filters.category.isNullOrEmpty() ||
            exercise.category.equals(filters.category, ignoreCase = true)
        matchesQuery && matchesEquipment && matchesMuscle && matchesCategory
    }

/** Above this many matches the screen shows "N exercises found" (once a query or filter is set). */
const val MANY_RESULTS = 30

/**
 * [exercises] ordered by name for the user's language ([Collator]: accents and case are handled the
 * way the locale expects). The sort is stable, so equal names keep their order.
 */
fun sortExercisesAlphabetically(
    exercises: List<ExternalExercise>,
    collator: Comparator<Any> = Collator.getInstance()
): List<ExternalExercise> = exercises.sortedWith { a, b -> collator.compare(a.name, b.name) }
