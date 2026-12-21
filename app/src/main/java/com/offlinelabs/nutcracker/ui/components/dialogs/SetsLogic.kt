package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.ExerciseSet

/*
 * Pure logic behind a strength row's set list on the Exercise tab, kept free of Compose so it can
 * be unit tested.
 */

/** A set about to be ticked: its position and values. */
data class PlannedSet(val index: Int, val weight: Double, val reps: Int)

/** One of the day's check-ins, as far as the set list needs it. */
data class DayLog(
    val logId: Long,
    val exerciseId: Long,
    val routineId: Long?,
    val logDateTime: String,
    /** The routine exercise this log stood in for (an alternative), if any. */
    val routineSlotExerciseId: Long? = null
)

/**
 * Whether [log] counts for a row of [exerciseId] in a routine group ([routineId] set): made under
 * that routine for the row's own slot ([slotExerciseId], the row's original exercise) or without a
 * routine. Outside routine groups every log of the exercise counts.
 */
private fun DayLog.countsFor(exerciseId: Long, routineId: Long?, slotExerciseId: Long): Boolean =
    this.exerciseId == exerciseId && (
        routineId == null || this.routineId == null ||
            (this.routineId == routineId && (routineSlotExerciseId ?: slotExerciseId) == slotExerciseId)
        )

/**
 * The check-in that a row's sets go into: the exercise's latest of the day. In a routine group
 * ([routineId] set) only one made under that routine (for the row's [slotExerciseId]) or without a
 * routine counts.
 */
fun sessionLog(dayLogs: List<DayLog>, exerciseId: Long, routineId: Long?, slotExerciseId: Long = exerciseId): DayLog? =
    dayLogs.filter { it.countsFor(exerciseId, routineId, slotExerciseId) }
        .maxWithOrNull(compareBy({ it.logDateTime }, { it.logId }))

/**
 * How many set rows to show: the exercise's default sets (at least one) plus the ones added with
 * "+ set", or more when sets past that are already done. Added sets extend the plan, not the done
 * sets: counting them on top of the done ones made a fully done session look partly done, so the
 * row's box kept logging one more set.
 */
fun plannedSetCount(defaultSets: Int, doneIndices: Collection<Int>, added: Int): Int =
    maxOf(defaultSets.coerceAtLeast(1) + added, (doneIndices.maxOrNull() ?: -1) + 1)

/**
 * A set's value before it's done: the latest change at or before [index] carries over to the
 * following sets, so changing set 2 also changes 3, 4… until a set changed on its own; without
 * any, the row's own wheel ([rowValue]).
 */
fun <T> carriedSetValue(index: Int, changes: Map<Int, T>, rowValue: T): T =
    changes.filterKeys { it <= index }.maxByOrNull { it.key }?.value ?: rowValue

/** The row's check-in box: nothing done, some sets done, or all of them. */
enum class SetsTick { NONE, PARTIAL, ALL }

fun setsTick(doneCount: Int, planned: Int): SetsTick = when {
    doneCount <= 0 -> SetsTick.NONE
    doneCount < planned -> SetsTick.PARTIAL
    else -> SetsTick.ALL
}

/**
 * What the Exercise tab's box shows under it: the "HH:mm" of the exercise's first check-in of the
 * day (a set's own tick time when it has one), with "…" appended when check-ins or sets were done
 * at different times. Null when nothing is logged. In a routine group ([routineId] set) only
 * check-ins made under it or without a routine count, as for [sessionLog].
 */
fun exerciseDayTime(
    dayLogs: List<DayLog>,
    daySets: Map<Long, List<ExerciseSet>>,
    exerciseId: Long,
    routineId: Long?,
    slotExerciseId: Long = exerciseId
): String? {
    val logs = dayLogs.filter { it.countsFor(exerciseId, routineId, slotExerciseId) }
    val times = logs.flatMap { log ->
        val sets = daySets[log.logId].orEmpty()
        if (sets.isEmpty()) listOf(log.logDateTime) else sets.map { it.completedAt ?: log.logDateTime }
    }.mapNotNull { it.takeIf { t -> t.length >= 16 }?.substring(11, 16) }.distinct().sorted()
    val first = times.firstOrNull() ?: return null
    return if (times.size > 1) "$first…" else first
}
