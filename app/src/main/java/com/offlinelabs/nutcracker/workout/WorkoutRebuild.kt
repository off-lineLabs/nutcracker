package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.model.WorkoutSession
import com.offlinelabs.nutcracker.data.workout.prefillForSet
import com.offlinelabs.nutcracker.data.workout.targetSetCount
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Pure helpers that build the workout state from DB rows: a new session's items and the state of an
 * active session after process death. No Android, no DB.
 */

/** "yyyy-MM-dd HH:mm:ss", the format of ExerciseLog.logDateTime and ExerciseSet.completedAt. */
val WORKOUT_DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

/** Local "yyyy-MM-dd" of [epochMillis] in [zone]. */
fun localDateString(epochMillis: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate().toString()

/** Local "yyyy-MM-dd HH:mm:ss" of [epochMillis] in [zone]. */
fun localDateTimeString(epochMillis: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(epochMillis).atZone(zone).format(WORKOUT_DATE_TIME)

/** The session's local start date, from its own offset (stable across midnight and zone changes). */
fun sessionStartDate(session: WorkoutSession): String =
    Instant.ofEpochMilli(session.startedAt)
        .atOffset(ZoneOffset.ofTotalSeconds(session.zoneOffsetMinutes * 60))
        .toLocalDate().toString()

/** Parses a "yyyy-MM-dd HH:mm:ss" stamp in [zone]; null when absent or malformed. */
fun parseLocalDateTime(value: String?, zone: ZoneId): Long? = try {
    value?.let { LocalDateTime.parse(it, WORKOUT_DATE_TIME).atZone(zone).toInstant().toEpochMilli() }
} catch (_: Exception) {
    null
}

/**
 * One routine exercise as a workout item, without done sets: its type, how many sets to walk
 * through and per-set prefills from [lastSets] (the same set of the last session, else defaults).
 */
fun buildWorkoutItem(exercise: Exercise, lastSets: List<ExerciseSet>): WorkoutItem {
    val target = targetSetCount(lastSets, exercise)
    val lastIndex = lastSets.maxOfOrNull { it.setIndex } ?: -1
    val count = maxOf(target, lastIndex + 1, 1)
    return WorkoutItem(
        exerciseId = exercise.id,
        name = exercise.name,
        type = ExerciseCategoryMapper.getExerciseType(exercise.category),
        imagePaths = exercise.imagePaths,
        instructions = exercise.instructions,
        kcalPerUnit = exercise.kcalBurnedPerUnit ?: 0.0,
        targetSets = target,
        prefills = (0 until count).map { prefillForSet(it, lastSets, exercise) }
    )
}

/** [items] with the sets already checked in under the routine ([setsByExercise]) as done sets. */
fun attachDoneSets(items: List<WorkoutItem>, setsByExercise: Map<Long, List<ExerciseSet>>, zone: ZoneId): List<WorkoutItem> =
    items.map { item ->
        val sets = setsByExercise[item.exerciseId].orEmpty()
        item.copy(
            doneSets = sets.map { DoneSet(it.setIndex, it.reps, it.weight, parseLocalDateTime(it.completedAt, zone), it.id) }
                .sortedWith(DONE_SET_ORDER)
        )
    }

/**
 * The state of active [session] after process death, plus the effects that bring the DB in line:
 * - the done sets are [todaySetsByExercise] (the routine's sets of the session's day(s));
 * - the current exercise and skipped list come from the session row;
 * - the open phase gives the phase and its start; a REST past its restOverAt is timed out as the
 *   live engine would (auto-start at restOverAt, or extra rest) but without the alert;
 * - with no open phase: COMPLETE when nothing remains, otherwise ACTIVE from [now] (a phase row is opened).
 * [items] are built with [buildWorkoutItem] (no done sets).
 */
fun rebuildState(
    session: WorkoutSession,
    routineName: String,
    phases: List<WorkoutPhase>,
    items: List<WorkoutItem>,
    todaySetsByExercise: Map<Long, List<ExerciseSet>>,
    settings: WorkoutRuntimeSettings,
    now: Long,
    zone: ZoneId
): Transition {
    val withDone = attachDoneSets(items, todaySetsByExercise, zone)
    val itemIds = withDone.mapTo(HashSet()) { it.exerciseId }
    val skipped = session.skippedIds().filter { it in itemIds }.distinct()

    // Pauses: PAUSE rows sit beside the ACTIVE/REST rows; an open one means the workout is paused
    val pauses = phases.filter { it.type == WorkoutPhase.TYPE_PAUSE }
    val timed = phases.filter { it.type != WorkoutPhase.TYPE_PAUSE }
    val openPause = pauses.filter { it.endedAt == null }.maxWithOrNull(compareBy({ it.startedAt }, { it.id }))
    val closedPauses = pauses.filter { it.endedAt != null }
    /** Finished pause time since [from] (the running phase's share). */
    fun pausedSince(from: Long): Long =
        closedPauses.sumOf { (it.endedAt!! - maxOf(it.startedAt, from)).coerceAtLeast(0L) }

    // The set the last Done stored, still editable in the rest after it / once complete
    val lastClosed = timed.filter { it.endedAt != null }.maxWithOrNull(compareBy({ it.endedAt }, { it.id }))
    val lastDone = lastClosed?.takeIf { it.endReason == WorkoutPhase.END_DONE }?.setId?.let { setId ->
        withDone.firstNotNullOfOrNull { item ->
            item.doneSets.firstOrNull { it.setId == setId }?.let { DoneRef(item.exerciseId, it.setIndex) }
        }
    }

    val base = WorkoutState(
        sessionId = session.id,
        routineId = session.routineId,
        routineName = routineName,
        gymId = session.gymId,
        sessionStartedAt = session.startedAt,
        items = withDone,
        currentIndex = -1,
        phase = WorkoutPhaseKind.COMPLETE,
        phaseStartedAt = now,
        skippedIds = skipped,
        settings = settings,
        pausedAt = openPause?.startedAt,
        pausedMillis = closedPauses.sumOf { it.durationMillis(now) }
    )
    val open = timed.filter { it.endedAt == null }.maxWithOrNull(compareBy({ it.startedAt }, { it.id }))
    val pointer = withDone.indexOfFirst { it.exerciseId == session.currentExerciseId }
        .takeIf { it >= 0 }
        ?: open?.exerciseId?.let { id -> withDone.indexOfFirst { it.exerciseId == id } }?.takeIf { it >= 0 }
        ?: base.nextRemainingIndex(-1)

    if (open == null) {
        // COMPLETE (it started when the last phase closed), or ACTIVE from now when a write was
        // lost before the phase row: the session's pointer if it's pending, else the first remaining
        val p = pointer?.takeIf { !withDone[it].isDone && withDone[it].exerciseId !in skipped }
            ?: base.nextRemainingIndex(-1)
            ?: run {
                val completedAt = timed.mapNotNull { it.endedAt }.maxOrNull() ?: now
                return Transition(
                    base.copy(phaseStartedAt = completedAt, phasePausedMillis = pausedSince(completedAt), lastDone = lastDone)
                )
            }
        val item = withDone[p]
        // Paused: the new set starts (frozen) where the pause began
        val at = openPause?.startedAt?.coerceAtMost(now) ?: now
        return Transition(
            base.copy(currentIndex = p, phase = WorkoutPhaseKind.ACTIVE, phaseStartedAt = at),
            listOf(
                WorkoutEffect.UpdateSession(item.exerciseId, skipped),
                WorkoutEffect.OpenPhase(WorkoutPhase.TYPE_ACTIVE, item.exerciseId, item.nextSetIndex, at)
            )
        )
    }
    if (pointer == null) {
        // An open phase but no exercise left in the routine (it was emptied): complete
        return Transition(
            base.copy(phaseStartedAt = now),
            listOf(WorkoutEffect.ClosePhase(WorkoutPhase.END_FINISH, now), WorkoutEffect.UpdateSession(null, skipped))
        )
    }

    val phasePaused = pausedSince(open.startedAt)
    return when (open.type) {
        WorkoutPhase.TYPE_REST -> {
            val rest = base.copy(
                currentIndex = pointer,
                phase = WorkoutPhaseKind.REST,
                phaseStartedAt = open.startedAt,
                phasePausedMillis = phasePaused,
                restPlannedSeconds = open.plannedSeconds ?: settings.restSeconds,
                isExtraRest = false,
                lastDone = lastDone
            )
            val over = rest.restOverAt!!
            when {
                // Paused before the rest ran out: still counting down after Resume (no timer meanwhile)
                rest.isPaused && rest.effectiveNow(now) < over -> Transition(rest)
                // Paused after it ran out (auto-start off: extra rest; Pause times an over rest out first)
                rest.isPaused -> Transition(rest.copy(isExtraRest = true))
                now >= over -> {
                    val tr = WorkoutEngine.reduce(rest, WorkoutEvent.RestTimeout, now)
                    Transition(tr.state, tr.effects.filter { it != WorkoutEffect.PlayRestOverAlert })
                }
                else -> Transition(rest, listOf(WorkoutEffect.ScheduleRestTimeout(over)))
            }
        }
        else -> Transition(
            base.copy(
                currentIndex = pointer,
                phase = WorkoutPhaseKind.ACTIVE,
                phaseStartedAt = open.startedAt,
                phasePausedMillis = phasePaused
            )
        )
    }
}
