package com.offlinelabs.nutcracker.data.workout

import com.offlinelabs.nutcracker.data.dao.DailyExerciseEntry
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog

/**
 * [exercise]'s alternative, or null when it has none or it can't be used: it doesn't exist in
 * [exercisesById], is hidden, is the exercise itself, or belongs to a gym other than the one the
 * exercise is used at. [gymId] is the gym being viewed or trained at (null = all gyms); a shared
 * exercise is used at [gymId], a gym-bound one at its own gym.
 */
fun resolveAlternative(exercise: Exercise, exercisesById: Map<Long, Exercise>, gymId: Long?): Exercise? {
    val altId = exercise.alternativeExerciseId ?: return null
    if (altId == exercise.id) return null
    val alt = exercisesById[altId] ?: return null
    if (!alt.isVisible) return null
    val usedAt = exercise.gymId ?: gymId
    // Used at no particular gym (shared exercise, all gyms): any alternative counts as available
    return alt.takeIf { it.gymId == null || usedAt == null || it.gymId == usedAt }
}

/**
 * `(slotExerciseId, routineId)` of every routine check-in among [logs]: the slot is the routine
 * exercise the log stood in for, or the logged exercise itself. [routineId], [exerciseId] and
 * [slotExerciseId] read those fields from a log of any type.
 */
fun <T> routineSlotDoneKeys(
    logs: List<T>,
    routineId: (T) -> Long?,
    exerciseId: (T) -> Long,
    slotExerciseId: (T) -> Long?
): Set<Pair<Long, Long>> = logs.mapNotNull { log ->
    routineId(log)?.let { (slotExerciseId(log) ?: exerciseId(log)) to it }
}.toSet()

@JvmName("routineSlotDoneKeysOfLogs")
fun routineSlotDoneKeys(logs: List<ExerciseLog>): Set<Pair<Long, Long>> =
    routineSlotDoneKeys(logs, { it.routineId }, { it.exerciseId }, { it.routineSlotExerciseId })

@JvmName("routineSlotDoneKeysOfEntries")
fun routineSlotDoneKeysOfEntries(logs: List<DailyExerciseEntry>): Set<Pair<Long, Long>> =
    routineSlotDoneKeys(logs, { it.routineId }, { it.exerciseId }, { it.routineSlotExerciseId })
