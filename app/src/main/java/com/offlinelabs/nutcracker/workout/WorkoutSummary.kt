package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.dao.ExerciseHistorySet
import com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.LoggedSession
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.model.uniformSets
import com.offlinelabs.nutcracker.data.repo.FoodLogRepository
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneOffset

/** One done set of the finished workout. Weights are in kg (as stored); reps are minutes for cardio. */
data class SummarySet(val weight: Double, val reps: Int)

/** What the finished workout did for one exercise. */
data class SummaryExerciseInput(
    val exerciseId: Long,
    val name: String,
    val type: ExerciseType,
    val sets: List<SummarySet>
)

/** The summary of one exercise; [newMaxWeight] / [newBestVolume] are personal-best flags. */
data class ExerciseSummary(
    val exerciseId: Long,
    val name: String,
    val sets: Int,
    val maxWeight: Double,
    val volume: Double,
    val newMaxWeight: Boolean,
    val newBestVolume: Boolean
) {
    val hasPersonalBest: Boolean get() = newMaxWeight || newBestVolume
}

/** Everything the summary screen shows. Volume is in kg. */
data class WorkoutSummary(
    val routineName: String,
    val durationMillis: Long,
    val exercisesDone: Int,
    val setsCompleted: Int,
    val totalVolume: Double,
    val kcal: Double,
    val exercises: List<ExerciseSummary>
) {
    val personalBests: List<ExerciseSummary> get() = exercises.filter { it.hasPersonalBest }
}

/** The best an exercise did before the session; absent when it has no earlier history. */
data class PreviousBest(val maxWeight: Double, val bestSessionVolume: Double)

/** Σ reps × weight of [sets]. Missing or zero weight (bodyweight) or reps contribute 0; cardio has no volume. */
fun volumeOf(type: ExerciseType, sets: List<SummarySet>): Double {
    if (type == ExerciseType.CARDIO) return 0.0
    return sets.sumOf { if (it.weight > 0.0 && it.reps > 0) it.weight * it.reps else 0.0 }
}

/**
 * The earlier history of each exercise from its [history] sets (already without the finished
 * session): the heaviest single set and the best volume of one day. Exercises without history are
 * absent from the result.
 */
fun previousBests(history: List<ExerciseHistorySet>): Map<Long, PreviousBest> =
    history.groupBy { it.exerciseId }.mapValues { (_, rows) ->
        val perDay = rows.groupBy { it.logDate }.values.map { day ->
            day.sumOf { if (it.weight > 0.0 && it.reps > 0) it.weight * it.reps else 0.0 }
        }
        PreviousBest(
            maxWeight = rows.maxOf { it.weight.coerceAtLeast(0.0) },
            bestSessionVolume = perDay.maxOrNull() ?: 0.0
        )
    }

/**
 * Builds the summary. A personal best is only claimed against earlier history ([previous]): the
 * first time an exercise is ever done claims nothing. A new max weight needs a strength set heavier
 * than every earlier one; a new best volume needs more volume than any earlier day (and above 0).
 */
fun buildWorkoutSummary(
    routineName: String,
    durationMillis: Long,
    kcal: Double,
    exercises: List<SummaryExerciseInput>,
    previous: Map<Long, PreviousBest>
): WorkoutSummary {
    val done = exercises.filter { it.sets.isNotEmpty() }
    val summaries = done.map { e ->
        val volume = volumeOf(e.type, e.sets)
        val maxWeight = if (e.type == ExerciseType.CARDIO) 0.0 else e.sets.maxOf { it.weight.coerceAtLeast(0.0) }
        val before = previous[e.exerciseId]
        ExerciseSummary(
            exerciseId = e.exerciseId,
            name = e.name,
            sets = e.sets.size,
            maxWeight = maxWeight,
            volume = volume,
            newMaxWeight = before != null && maxWeight > 0.0 && maxWeight > before.maxWeight,
            newBestVolume = before != null && volume > 0.0 && volume > before.bestSessionVolume
        )
    }
    return WorkoutSummary(
        routineName = routineName,
        durationMillis = durationMillis.coerceAtLeast(0L),
        exercisesDone = summaries.size,
        setsCompleted = summaries.sumOf { it.sets },
        totalVolume = summaries.sumOf { it.volume },
        kcal = kcal,
        exercises = summaries
    )
}

/**
 * Loads the finished session [sessionId] from the DB and builds its summary; null when the session
 * is unknown. The session's check-ins are the routine's logs on the days it ran (the same rule the
 * workout screen uses for done sets).
 */
suspend fun loadWorkoutSummary(repo: FoodLogRepository, sessionId: Long): WorkoutSummary? {
    val session = repo.getWorkoutSession(sessionId) ?: return null
    val offset = ZoneOffset.ofTotalSeconds(session.zoneOffsetMinutes * 60)
    val end = session.endedAt ?: session.startedAt
    val dates = listOf(session.startedAt, end).map {
        Instant.ofEpochMilli(it).atOffset(offset).toLocalDate().toString()
    }.distinct()
    val paused = WorkoutPhase.totalPausedMillis(repo.getWorkoutPhases(sessionId), end)
    val logs: List<LoggedSession> = repo.getRoutineLogsWithSets(session.routineId, dates)
    val routineName = repo.getRoutineById(session.routineId)?.name.orEmpty()
    val byExercise = logs.groupBy { it.log.exerciseId }
    val history = previousBests(
        repo.getExerciseHistorySets(byExercise.keys.toList(), logs.map { it.log.id })
    )
    val inputs = byExercise.mapNotNull { (exerciseId, sessions) ->
        val exercise = repo.getExerciseById(exerciseId).first() ?: return@mapNotNull null
        val sets: List<ExerciseSet> = sessions.flatMap { it.sets.ifEmpty { uniformSets(it.log) } }
        SummaryExerciseInput(exerciseId, exercise.name, ExerciseCategoryMapper.getExerciseType(exercise.category), sets.map { SummarySet(it.weight, it.reps) })
    }
    // Paused time isn't workout time
    return buildWorkoutSummary(routineName, end - session.startedAt - paused, logs.sumOf { it.log.caloriesBurned }, inputs, history)
}
