package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.workout.SetPrefill
import com.offlinelabs.nutcracker.data.workout.WorkoutSettingsDefaults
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

/**
 * Points at a done set: the one with [setIndex] in the [WorkoutItem.doneSets] of the item filling
 * routine slot [slotExerciseId], as long as that item is still doing [exerciseId] (a swap away
 * leaves the reference dangling: [WorkoutState.lastDoneSet] is then null).
 */
data class DoneRef(val slotExerciseId: Long, val setIndex: Int, val exerciseId: Long = slotExerciseId)

/**
 * The most recently done set, for "Done: [item] name · Set [number] of [total]" with editable values.
 * [set] holds the values as edited; for cardio its reps are minutes.
 */
data class LastDoneSet(val item: WorkoutItem, val set: DoneSet, val number: Int, val total: Int)

/**
 * One slot of the routine, in routine order, and the exercise done in it this session.
 *
 * Identity: [slotExerciseId] is the routine exercise the item fills; navigation (the current
 * pointer, jumps, skips, the session row) uses it, so it stays stable across swaps. [exerciseId] is
 * the exercise actually being done (the slot's own, or a stand-in swapped in for this session): logs,
 * prefill, history, media, name and kcal are its.
 */
data class WorkoutItem(
    /** The exercise actually being done (see the class KDoc). */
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
    /**
     * Sets of [exerciseId] checked in today under the routine for this slot (including ones ticked
     * before the workout), by setIndex.
     */
    val doneSets: List<DoneSet> = emptyList(),
    /** The routine exercise this item fills (see the class KDoc); [exerciseId] unless swapped. */
    val slotExerciseId: Long = exerciseId,
    /** Name of the slot's routine exercise (for "swap back"); [name] unless swapped. */
    val slotName: String = name,
    /** The exercise's own rest after each of its sets (seconds); null = the global rest setting. */
    val restSeconds: Int? = null,
    /** The exercise's reps-in-reserve target; null = none. */
    val rirTarget: Int? = null,
    /** The exercise's notes. */
    val notes: String? = null,
    /**
     * The usable alternative of the slot's routine exercise (visible, available at the gym), before
     * this session's conflicts are taken into account; see [alternativeExerciseId].
     */
    val slotAlternativeId: Long? = null,
    val slotAlternativeName: String? = null,
    /**
     * The alternative the UI offers to swap to: [slotAlternativeId] while the item isn't swapped and
     * no item of the session uses it already (as slot or exercise); null otherwise. Kept up to date by
     * [withSessionAlternatives].
     */
    val alternativeExerciseId: Long? = null
) {
    /** Whether a stand-in is done in this slot this session ([slotName] is the original). */
    val isSwapped: Boolean get() = exerciseId != slotExerciseId

    /** Name of [alternativeExerciseId]; null when there is none. */
    val alternativeName: String? get() = if (alternativeExerciseId != null) slotAlternativeName else null

    /** This item's slot fields set to [other]'s (the item replaces [other] in its slot). */
    fun inSlotOf(other: WorkoutItem): WorkoutItem = copy(
        slotExerciseId = other.slotExerciseId,
        slotName = other.slotName,
        slotAlternativeId = other.slotAlternativeId,
        slotAlternativeName = other.slotAlternativeName
    )

    /** The most recently completed done set (by [DoneSet.completedAt], then setIndex); null when none. */
    val lastCompletedSet: DoneSet?
        get() = doneSets.maxWithOrNull(compareBy<DoneSet>({ it.completedAt ?: Long.MIN_VALUE }, { it.setIndex }))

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
    /** Skipped slots ([WorkoutItem.slotExerciseId]), in skip order. */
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
    val lastDone: DoneRef? = null,
    /**
     * REST only: the running rest is the just-finished exercise's own rest time
     * ([WorkoutItem.restSeconds]), so the rest controls change only this rest, never the global setting.
     */
    val ownRest: Boolean = false
) {
    val isPaused: Boolean get() = pausedAt != null

    /** This session's swaps: slot (routine exercise id) to the exercise done in its place. */
    val swaps: Map<Long, Long>
        get() = items.filter { it.isSwapped }.associate { it.slotExerciseId to it.exerciseId }

    /** Every exercise id the session uses, as a slot or as the exercise done. */
    val usedExerciseIds: Set<Long>
        get() = items.flatMapTo(HashSet()) { listOf(it.slotExerciseId, it.exerciseId) }

    /** Index of the item filling slot [slotExerciseId]; -1 when none. */
    fun indexOfSlot(slotExerciseId: Long): Int = items.indexOfFirst { it.slotExerciseId == slotExerciseId }

    /**
     * Whether the rest controls act on an exercise's own rest rather than the global setting: the
     * running own rest (REST), or the current exercise's own rest that will follow its sets (ACTIVE).
     */
    val usesOwnRest: Boolean
        get() = when (phase) {
            WorkoutPhaseKind.REST -> ownRest
            WorkoutPhaseKind.ACTIVE -> currentItem?.restSeconds != null
            WorkoutPhaseKind.COMPLETE -> false
        }

    /** The rest time the rest controls show: the own rest when [usesOwnRest], else the global setting. */
    val shownRestSeconds: Int
        get() = when {
            phase == WorkoutPhaseKind.REST && ownRest -> restPlannedSeconds
            phase == WorkoutPhaseKind.ACTIVE -> currentItem?.restSeconds ?: settings.restSeconds
            else -> settings.restSeconds
        }

    /** The rest a Done of [item] starts: its own rest time, else the global setting. */
    fun restAfter(item: WorkoutItem): Int =
        item.restSeconds?.let { WorkoutSettingsDefaults.clampRest(it) } ?: settings.restSeconds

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
            val item = items.firstOrNull { it.slotExerciseId == ref.slotExerciseId && it.exerciseId == ref.exerciseId }
                ?: return null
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

    /**
     * Weight shown for the current set, and checked in by Done (0 unless strength): the edit, else
     * the weight of the item's most recently completed set (so each set starts where the last one
     * ended, edits of it included), else the prefill.
     */
    val currentWeight: Double
        get() {
            val item = currentItem ?: return 0.0
            if (item.type != ExerciseType.STRENGTH) return 0.0
            return editWeight ?: item.lastCompletedSet?.weight ?: currentPrefill?.weight ?: 0.0
        }

    /** Unpaused elapsed time of the running ACTIVE phase (0 otherwise; frozen while paused). */
    fun activeElapsedMillis(now: Long): Long =
        if (phase == WorkoutPhaseKind.ACTIVE) phaseElapsedMillis(now) else 0L

    /** Minutes a cardio Done stores: the edit, else ceil(elapsed active / 60 s), at least 1. */
    fun currentMinutes(now: Long): Int = editReps ?: cardioMinutes(activeElapsedMillis(now) / 1000L)

    /** Countdown left (0 when not resting or over; frozen while paused). */
    fun remainingRestMillis(now: Long): Long = restOverAt?.let { (it - effectiveNow(now)).coerceAtLeast(0L) } ?: 0L

    /** Rest beyond the planned time (0 when not resting or not over yet; frozen while paused). */
    fun extraRestMillis(now: Long): Long = restOverAt?.let { (effectiveNow(now) - it).coerceAtLeast(0L) } ?: 0L

    /** Whether slot [slotExerciseId] ([WorkoutItem.slotExerciseId]) is skipped. */
    fun isSkipped(slotExerciseId: Long): Boolean = slotExerciseId in skippedIds

    fun isSkipped(item: WorkoutItem): Boolean = item.slotExerciseId in skippedIds

    /** Indices of items that are neither done nor skipped. */
    fun remainingIndices(): List<Int> =
        items.indices.filter { !items[it].isDone && items[it].slotExerciseId !in skippedIds }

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
            if (!item.isDone && item.slotExerciseId !in skippedIds) return i
        }
        return null
    }

    /**
     * Records the stored row of a Done set in slot [slotExerciseId]: the set the engine added at
     * [engineSetIndex] gets [setId] and, if the store had to move it to avoid overwriting, [storedSetIndex].
     */
    fun withCheckedInSet(slotExerciseId: Long, engineSetIndex: Int, storedSetIndex: Int, setId: Long?): WorkoutState {
        val items2 = items.map { item ->
            if (item.slotExerciseId != slotExerciseId) return@map item
            var patched = false
            val sets = item.doneSets.map { set ->
                if (!patched && set.setId == null && set.setIndex == engineSetIndex) {
                    patched = true
                    set.copy(setIndex = storedSetIndex, setId = setId)
                } else set
            }
            item.copy(doneSets = sets.sortedWith(DONE_SET_ORDER))
        }
        val ref = lastDone?.takeIf { it.slotExerciseId == slotExerciseId && it.setIndex == engineSetIndex }
            ?.copy(setIndex = storedSetIndex) ?: lastDone
        return copy(items = items2, lastDone = ref)
    }
}

/**
 * New display/metadata of the item filling slot [slotExerciseId] with [exerciseId] (see
 * [WorkoutEvent.RefreshItems]). The slot fields ([slotName], [slotAlternativeId], [slotAlternativeName])
 * are applied only when [updatesSlot] is true (the slot's exercise is still visible); otherwise the
 * item keeps its own. Done sets, prefills and target sets are never part of it.
 */
data class ItemRefresh(
    val slotExerciseId: Long,
    val exerciseId: Long,
    val name: String,
    val imagePaths: List<String>,
    val instructions: List<String>,
    val kcalPerUnit: Double,
    val restSeconds: Int?,
    val rirTarget: Int?,
    val notes: String?,
    val updatesSlot: Boolean,
    val slotName: String,
    val slotAlternativeId: Long?,
    val slotAlternativeName: String?
) {
    fun applyTo(item: WorkoutItem): WorkoutItem {
        val base = item.copy(
            name = name, imagePaths = imagePaths, instructions = instructions, kcalPerUnit = kcalPerUnit,
            restSeconds = restSeconds, rirTarget = rirTarget, notes = notes
        )
        return if (updatesSlot) {
            base.copy(slotName = slotName, slotAlternativeId = slotAlternativeId, slotAlternativeName = slotAlternativeName)
        } else base
    }
}

/**
 * [items] with each [WorkoutItem.alternativeExerciseId] recomputed for this session: the slot's
 * alternative, unless the item is swapped or the alternative is used by any item (as slot or exercise).
 */
fun withSessionAlternatives(items: List<WorkoutItem>): List<WorkoutItem> {
    val used = items.flatMapTo(HashSet()) { listOf(it.slotExerciseId, it.exerciseId) }
    return items.map { item ->
        val alt = item.slotAlternativeId?.takeIf { !item.isSwapped && it !in used }
        if (alt == item.alternativeExerciseId) item else item.copy(alternativeExerciseId = alt)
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
