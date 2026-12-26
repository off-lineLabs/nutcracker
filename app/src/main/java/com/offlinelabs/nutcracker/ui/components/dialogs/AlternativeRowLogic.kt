package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.workout.resolveAlternative
import com.offlinelabs.nutcracker.data.workout.routineSlotDoneKeys

/*
 * Pure logic of the Exercise tab's "switch to the alternative" rows, kept free of Compose so it can
 * be unit tested.
 */

/**
 * What a row shows. [shown] is the exercise displayed and checked in (the row's own exercise, or its
 * alternative when [flipped]); [hasAlternative] says the row's exercise has a usable alternative
 * (the badge); [canSwitch] says a Switch / Switch back action is offered.
 */
data class RowExercise(
    val original: Exercise,
    val shown: Exercise,
    val flipped: Boolean,
    val hasAlternative: Boolean,
    val canSwitch: Boolean
)

/**
 * The exercise a row shows. [override] is the user's choice for the day (true = alternative, false =
 * original, null = none yet). Without a choice, a routine row flips to the stand-in already checked
 * in under that routine for its slot (the latest one), so the user sees what was done.
 */
fun resolveRowExercise(
    original: Exercise,
    routineId: Long?,
    dayLogs: List<DayLog>,
    exercisesById: Map<Long, Exercise>,
    gymId: Long?,
    override: Boolean?
): RowExercise {
    val alternative = resolveAlternative(original, exercisesById, gymId)
    val standIn = if (routineId == null) null else {
        dayLogs.filter { it.routineId == routineId && it.routineSlotExerciseId == original.id && it.exerciseId != original.id }
            .maxWithOrNull(compareBy({ it.logDateTime }, { it.logId }))
            ?.let { exercisesById[it.exerciseId] }
    }
    val target = standIn ?: alternative
    val flipped = target != null && (override ?: (standIn != null))
    return RowExercise(
        original = original,
        shown = if (flipped) target!! else original,
        flipped = flipped,
        hasAlternative = alternative != null,
        canSwitch = target != null
    )
}

/**
 * Whether a non-strength row shows ticked. In a routine group ([routineId] set) that is when the
 * row's slot is done ([slotKeys], see `routineSlotDoneKeys`); elsewhere when the shown exercise has
 * a check-in on the day.
 */
fun rowChecked(
    row: RowExercise,
    routineId: Long?,
    checkedInIds: Set<Long>,
    slotKeys: Set<Pair<Long, Long>>
): Boolean = if (routineId != null) {
    (row.original.id to routineId) in slotKeys
} else {
    row.shown.id in checkedInIds
}

/** The slot a check-in from this row stands in for: only a flipped row inside a routine group. */
fun rowSlotExerciseId(row: RowExercise, routineId: Long?): Long? =
    if (row.flipped && routineId != null) row.original.id else null

/**
 * The exercise a details or check-in dialog is open for, with the routine context of the row it was
 * opened from (both ids null outside routine groups), so a check-in made there counts for that row.
 */
data class ExerciseDialogTarget(val exercise: Exercise, val routineId: Long?, val slotExerciseId: Long?) {
    /** A new check-in made from the dialog, recorded as the row's quick check-in would be. */
    fun applyTo(log: ExerciseLog): ExerciseLog = log.copy(routineId = routineId, routineSlotExerciseId = slotExerciseId)
}

fun rowDialogTarget(row: RowExercise, routineId: Long?): ExerciseDialogTarget =
    ExerciseDialogTarget(row.shown, routineId, rowSlotExerciseId(row, routineId))

/** Slot keys of the day's logs (`routineSlotDoneKeys` over [DayLog]s). */
fun daySlotKeys(dayLogs: List<DayLog>): Set<Pair<Long, Long>> =
    routineSlotDoneKeys(dayLogs, { it.routineId }, { it.exerciseId }, { it.routineSlotExerciseId })

/**
 * Ids of the logs that unticking a row in routine group [routineId] removes: everything that makes
 * the slot of [originalId] done, i.e. the original's own logs under that routine (not those where it
 * stood in for another slot) and every log (of any exercise) that stood in for it under that routine.
 * Logs without a routine stay. Mirrors
 * `ExerciseLogDao.removeSlotLogsOnDate`.
 */
fun slotLogIds(dayLogs: List<DayLog>, originalId: Long, routineId: Long): List<Long> =
    dayLogs.filter {
        it.routineId == routineId && (
            (it.exerciseId == originalId && it.routineSlotExerciseId == null) || it.routineSlotExerciseId == originalId
        )
    }.map { it.logId }

/**
 * Ids of the logs that unticking a flipped row removes: the shown (alternative) exercise's logs of
 * the day under [routineId] that stood in for [slotExerciseId]. The original's logs stay.
 */
fun standInLogIds(dayLogs: List<DayLog>, exerciseId: Long, routineId: Long, slotExerciseId: Long): List<Long> =
    dayLogs.filter { it.exerciseId == exerciseId && it.routineId == routineId && it.routineSlotExerciseId == slotExerciseId }
        .map { it.logId }
