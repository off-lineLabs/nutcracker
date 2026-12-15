package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.workout.SetPrefill
import kotlin.math.ceil

/*
 * Immutable state of a running workout, rendered directly by the workout screen (G4) and the
 * notification (G5). Pure Kotlin: no Android, no coroutines, no DB. Times are epoch ms (UTC).
 */

/** What the workout is doing right now. */
enum class WorkoutPhaseKind {
    /** A set is being performed (the UI counts up from [WorkoutState.phaseStartedAt]). */
    ACTIVE,

    /** Resting (the UI counts down to [WorkoutState.restOverAt]; then "extra rest" counts up). */
    REST,

    /** Every exercise is done or skipped; the session stays open until Finish. */
    COMPLETE
}

/** The global, remembered workout settings the engine needs. */
data class WorkoutRuntimeSettings(
    val restSeconds: Int,
    val autoStart: Boolean
)

/**
 * A checked-in set. [completedAt] is epoch ms (from the DB's local "yyyy-MM-dd HH:mm:ss", so
 * second precision for restored sets); [setId] is the `exercise_sets` row (null until stored).
 */
data class DoneSet(
    val setIndex: Int,
    val reps: Int,
    val weight: Double,
    val completedAt: Long?,
    val setId: Long? = null
)

/** "Set [number] of [total]" for the current set. */
data class SetLabel(val number: Int, val total: Int)

/** Points at a done set: the one with [setIndex] in [exerciseId]'s [WorkoutItem.doneSets]. */
data class DoneRef(val exerciseId: Long, val setIndex: Int)

/**
 * The most recently done set, for "Done: [item] name · Set [number] of [total]" with editable values.
 * [set] holds the values as edited; for cardio its reps are minutes.
 */
data class LastDoneSet(val item: WorkoutItem, val set: DoneSet, val number: Int, val total: Int)

/** One exercise of the routine, in routine order. */
data class WorkoutItem(
    val exerciseId: Long,
    val name: String,
    val type: ExerciseType,
    val imagePaths: List<String> = emptyList(),
    val instructions: List<String> = emptyList(),
    /** kcal per set (strength), per rep (bodyweight) or per minute (cardio). */
    val kcalPerUnit: Double = 0.0,
    /** How many sets to walk through (cardio: 1). */
    val targetSets: Int,
    /** Prefill by set index (see [prefillFor]). For cardio, reps are minutes. */
    val prefills: List<SetPrefill> = emptyList(),
    /** Sets checked in today under the routine (including ones ticked before the workout), by setIndex. */
    val doneSets: List<DoneSet> = emptyList()
) {
    val doneCount: Int get() = doneSets.size
    val isDone: Boolean get() = doneCount >= targetSets
    val pendingCount: Int get() = (targetSets - doneCount).coerceAtLeast(0)

    /** The setIndex the next Done gets: the smallest one not used yet, so nothing is overwritten. */
    val nextSetIndex: Int
        get() {
            val used = doneSets.mapTo(HashSet()) { it.setIndex }
            var i = 0
            while (i in used) i++
            return i
        }

    /** Prefill of set [setIndex]; past the computed ones, the last one (as [com.offlinelabs.nutcracker.data.workout.prefillForSet] does). */
    fun prefillFor(setIndex: Int): SetPrefill =
        prefills.getOrNull(setIndex) ?: prefills.lastOrNull() ?: SetPrefill(0.0, 0)
}

data class WorkoutState(
    val sessionId: Long,
    val routineId: Long,
    val routineName: String,
    val gymId: Long?,
    val sessionStartedAt: Long,
    val items: List<WorkoutItem>,
    /** Index into [items]; -1 when [phase] is COMPLETE. */
    val currentIndex: Int,
    val phase: WorkoutPhaseKind,
    /** Start of the current phase (ACTIVE: count-up origin; REST: rest start; COMPLETE: when it completed). */
    val phaseStartedAt: Long,
    /** Planned rest of the current REST phase (seconds); 0 outside REST. */
    val restPlannedSeconds: Int = 0,
    /** REST only: the countdown reached 0 with auto-start off; the UI counts extra rest up from [restOverAt]. */
    val isExtraRest: Boolean = false,
    /** User edits of the current set (null = use the prefill / for cardio the elapsed minutes). Cleared when the set changes. */
    val editReps: Int? = null,
    val editWeight: Double? = null,
    /** Skipped exercise ids, in skip order. */
    val skippedIds: List<Long> = emptyList(),
    val settings: WorkoutRuntimeSettings,
    /**
     * When the running pause began; null when not paused. While paused every clock below is frozen
     * at this instant (see [effectiveNow]).
     */
    val pausedAt: Long? = null,
    /** Length of the session's finished pauses (the running one is not included). */
    val pausedMillis: Long = 0L,
    /** Length of the finished pauses since [phaseStartedAt] (reset when the phase changes). */
    val phasePausedMillis: Long = 0L,
    /**
     * The set the last Done checked in, while it can still be edited ([lastDoneSet]): set by Done,
     * cleared when the next phase starts (Start, auto-start, jump, skip). Kept through rest, extra
     * rest, COMPLETE and pauses.
     */
    val lastDone: DoneRef? = null
) {
    val isPaused: Boolean get() = pausedAt != null

    /** [now], or the instant the workout was paused: what every elapsed/remaining time is measured at. */
    fun effectiveNow(now: Long): Long = pausedAt ?: now

    /** Workout time: since the session started, without paused time (frozen while paused). */
    fun workoutElapsedMillis(now: Long): Long =
        (effectiveNow(now) - sessionStartedAt - pausedMillis).coerceAtLeast(0L)

    /**
     * Where a count-up of the current phase would start if it had never been paused:
     * `now - phaseClockOrigin` is the phase's unpaused elapsed time (for a system chronometer when not paused).
     */
    val phaseClockOrigin: Long get() = phaseStartedAt + phasePausedMillis

    /** Unpaused time spent in the current phase (any phase; frozen while paused). */
    fun phaseElapsedMillis(now: Long): Long = (effectiveNow(now) - phaseClockOrigin).coerceAtLeast(0L)

    /**
     * When the running rest's countdown reaches 0; null unless resting. Finished pauses push it back;
     * while paused it is not reached (compare with [effectiveNow], or use [remainingRestMillis]).
     */
    val restOverAt: Long?
        get() = if (phase == WorkoutPhaseKind.REST) phaseClockOrigin + restPlannedSeconds * 1000L else null

    val isComplete: Boolean get() = phase == WorkoutPhaseKind.COMPLETE

    /** The most recently done set while it can be edited (see [lastDone]); null otherwise. */
    val lastDoneSet: LastDoneSet?
        get() {
            val ref = lastDone ?: return null
            val item = items.firstOrNull { it.exerciseId == ref.exerciseId } ?: return null
            val position = item.doneSets.indexOfFirst { it.setIndex == ref.setIndex }
            if (position < 0) return null
            return LastDoneSet(item, item.doneSets[position], position + 1, maxOf(item.targetSets, item.doneCount))
        }

    /** The exercise being done (ACTIVE) or rested for (REST); null when COMPLETE. */
    val currentItem: WorkoutItem?
        get() = if (phase == WorkoutPhaseKind.COMPLETE) null else items.getOrNull(currentIndex)

    /** setIndex the current set will be stored with. */
    val currentSetIndex: Int get() = currentItem?.nextSetIndex ?: 0

    /** "Set n of m" for the current set (m grows when extra sets are done). */
    val setLabel: SetLabel?
        get() = currentItem?.let { SetLabel(it.doneCount + 1, maxOf(it.targetSets, it.doneCount + 1)) }

    private val currentPrefill: SetPrefill? get() = currentItem?.prefillFor(currentSetIndex)

    /** Reps shown for the current set (strength/bodyweight). */
    val currentReps: Int get() = editReps ?: currentPrefill?.reps ?: 0

    /** Weight shown for the current set (0 unless strength). */
    val currentWeight: Double
        get() = if (currentItem?.type == ExerciseType.STRENGTH) editWeight ?: currentPrefill?.weight ?: 0.0 else 0.0

    /** Unpaused elapsed time of the running ACTIVE phase (0 otherwise; frozen while paused). */
    fun activeElapsedMillis(now: Long): Long =
        if (phase == WorkoutPhaseKind.ACTIVE) phaseElapsedMillis(now) else 0L

    /** Minutes a cardio Done stores: the edit, else ceil(elapsed active / 60 s), at least 1. */
    fun currentMinutes(now: Long): Int = editReps ?: cardioMinutes(activeElapsedMillis(now) / 1000L)

    /** Countdown left (0 when not resting or over; frozen while paused). */
    fun remainingRestMillis(now: Long): Long = restOverAt?.let { (it - effectiveNow(now)).coerceAtLeast(0L) } ?: 0L

    /** Rest beyond the planned time (0 when not resting or not over yet; frozen while paused). */
    fun extraRestMillis(now: Long): Long = restOverAt?.let { (effectiveNow(now) - it).coerceAtLeast(0L) } ?: 0L

    fun isSkipped(exerciseId: Long): Boolean = exerciseId in skippedIds

    /** Indices of items that are neither done nor skipped. */
    fun remainingIndices(): List<Int> =
        items.indices.filter { !items[it].isDone && items[it].exerciseId !in skippedIds }

    /**
     * The first remaining item after [from] in routine order, wrapping around (so an exercise left
     * pending after a jump comes back); null when none remain.
     */
    fun nextRemainingIndex(from: Int): Int? {
        val n = items.size
        if (n == 0) return null
        for (offset in 1..n) {
            val i = Math.floorMod(from + offset, n)
            val item = items[i]
            if (!item.isDone && item.exerciseId !in skippedIds) return i
        }
        return null
    }

    /**
     * Records the stored row of a Done set: the set the engine added at [engineSetIndex] gets
     * [setId] and, if the store had to move it to avoid overwriting, [storedSetIndex].
     */
    fun withCheckedInSet(exerciseId: Long, engineSetIndex: Int, storedSetIndex: Int, setId: Long?): WorkoutState {
        val items2 = items.map { item ->
            if (item.exerciseId != exerciseId) return@map item
            var patched = false
            val sets = item.doneSets.map { set ->
                if (!patched && set.setId == null && set.setIndex == engineSetIndex) {
                    patched = true
                    set.copy(setIndex = storedSetIndex, setId = setId)
                } else set
            }
            item.copy(doneSets = sets.sortedWith(DONE_SET_ORDER))
        }
        val ref = lastDone?.takeIf { it.exerciseId == exerciseId && it.setIndex == engineSetIndex }
            ?.copy(setIndex = storedSetIndex) ?: lastDone
        return copy(items = items2, lastDone = ref)
    }
}

/** Order of [WorkoutItem.doneSets]: by setIndex, then by stored id. */
val DONE_SET_ORDER: Comparator<DoneSet> = compareBy<DoneSet>({ it.setIndex }, { it.setId ?: Long.MAX_VALUE })

/** Minutes a cardio block of [elapsedActiveSeconds] counts as: ceil(seconds / 60), at least 1. */
fun cardioMinutes(elapsedActiveSeconds: Long): Int =
    ceil(elapsedActiveSeconds.coerceAtLeast(0L) / 60.0).toInt().coerceAtLeast(1)

/**
 * kcalPerSet to pass to `checkInSets` so the log's kcal (`sets.size * kcalPerSet`) is right:
 * strength is per set; bodyweight (per rep) and cardio (per minute) are per unit of reps, so it's
 * the average reps of [repsOfAllSetsInLog] times [kcalPerUnit].
 */
fun workoutKcalPerSet(type: ExerciseType, kcalPerUnit: Double, repsOfAllSetsInLog: List<Int>): Double = when (type) {
    ExerciseType.STRENGTH -> kcalPerUnit
    ExerciseType.BODYWEIGHT, ExerciseType.CARDIO ->
        if (repsOfAllSetsInLog.isEmpty()) 0.0
        else repsOfAllSetsInLog.sum().toDouble() / repsOfAllSetsInLog.size * kcalPerUnit
}
