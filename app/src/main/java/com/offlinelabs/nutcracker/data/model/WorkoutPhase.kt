package com.offlinelabs.nutcracker.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One timed interval of a [WorkoutSession]: an active set (count-up) or a rest (countdown).
 * Every interval is stored as an event so any duration can be derived later:
 * the duration is `endedAt - startedAt` (see [durationMillis]) and the extra rest is that duration
 * minus [plannedSeconds] (see [extraRestMillis]). Times are epoch milliseconds (UTC).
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
    /** [TYPE_ACTIVE] or [TYPE_REST]. */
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

    companion object {
        const val TYPE_ACTIVE = "ACTIVE"
        const val TYPE_REST = "REST"

        const val END_DONE = "DONE"
        const val END_AUTO_START = "AUTO_START"
        const val END_MANUAL_START = "MANUAL_START"
        const val END_REST_NOW = "REST_NOW"
        const val END_SKIP = "SKIP"
        const val END_JUMP = "JUMP"
        const val END_FINISH = "FINISH"
    }
}
