package com.offlinelabs.nutcracker.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One timed interval of a [WorkoutSession]: an active set (count-up), a rest (countdown) or a pause.
 * Every interval is stored as an event so any duration can be derived later:
 * the duration is `endedAt - startedAt` (see [durationMillis]) and the extra rest is that duration
 * minus [plannedSeconds] (see [extraRestMillis]). Times are epoch milliseconds (UTC).
 *
 * A [TYPE_PAUSE] row overlaps the ACTIVE/REST row that was open when the workout was paused (that
 * one stays open meanwhile), so at most two rows are open at once: one ACTIVE/REST and one PAUSE.
 * The time an ACTIVE/REST row really ran is its duration minus its overlap with PAUSE rows (see
 * [pausedOverlapMillis]); a session's workout time is its length minus all its PAUSE rows.
 */
@Entity(
    tableName = "workout_phases",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSession::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ExerciseSet::class,
            parentColumns = ["id"],
            childColumns = ["setId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("sessionId"), Index("setId"), Index("startedAt")]
)
data class WorkoutPhase(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sessionId: Long,
    /** [TYPE_ACTIVE], [TYPE_REST] or [TYPE_PAUSE]. */
    val type: String,
    val exerciseId: Long? = null,
    /** The checked-in set this phase produced (SET_NULL if the set is deleted). */
    val setId: Long? = null,
    val setIndex: Int = 0,
    /** Epoch ms (UTC). */
    val startedAt: Long,
    /** Epoch ms (UTC); null while the phase is open. */
    val endedAt: Long? = null,
    /** The rest target in seconds; null for active phases. */
    val plannedSeconds: Int? = null,
    /** One of the END_* constants; null while open. */
    val endReason: String? = null
) {
    /** `endedAt - startedAt`, using [now] for an open phase. */
    fun durationMillis(now: Long): Long = ((endedAt ?: now) - startedAt).coerceAtLeast(0L)

    /** Rest beyond the planned time (duration minus [plannedSeconds]); 0 when not a rest or under target. */
    fun extraRestMillis(now: Long): Long {
        val planned = plannedSeconds ?: return 0L
        return (durationMillis(now) - planned * 1000L).coerceAtLeast(0L)
    }

    /** How much of this row's interval (open: up to [now]) is covered by the PAUSE rows among [phases] (open: up to [now]). */
    fun pausedOverlapMillis(phases: List<WorkoutPhase>, now: Long): Long {
        val end = endedAt ?: now
        return phases.filter { it.type == TYPE_PAUSE && it !== this }.sumOf { p ->
            (minOf(end, p.endedAt ?: now) - maxOf(startedAt, p.startedAt)).coerceAtLeast(0L)
        }
    }

    companion object {
        const val TYPE_ACTIVE = "ACTIVE"
        const val TYPE_REST = "REST"

        /** The workout was paused (opened on Pause, closed with [END_RESUME] or [END_FINISH]). */
        const val TYPE_PAUSE = "PAUSE"

        const val END_DONE = "DONE"
        const val END_AUTO_START = "AUTO_START"
        const val END_MANUAL_START = "MANUAL_START"

        /** Legacy (before 2.3.0): "rest without checking in". No longer written; old rows may still have it. */
        const val END_REST_NOW = "REST_NOW"
        const val END_SKIP = "SKIP"
        const val END_JUMP = "JUMP"

        /** An ACTIVE set ended because its exercise was swapped for another one for the session. */
        const val END_SWAP = "SWAP"
        const val END_FINISH = "FINISH"

        /** A PAUSE row ended because the workout was resumed. */
        const val END_RESUME = "RESUME"

        /** Total length of the PAUSE rows among [phases] (an open one up to [now]). */
        fun totalPausedMillis(phases: List<WorkoutPhase>, now: Long): Long =
            phases.filter { it.type == TYPE_PAUSE }.sumOf { it.durationMillis(now) }
    }
}
