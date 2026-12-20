package com.offlinelabs.nutcracker.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One run of workout mode through a routine. Times are epoch milliseconds (UTC); [zoneOffsetMinutes]
 * is the device's offset when the session started, so local times can be rebuilt later.
 * [routineId] and [gymId] have no foreign key: routines and gyms are only soft-hidden, as with
 * [ExerciseLog.routineId].
 */
@Entity(
    tableName = "workout_sessions",
    indices = [Index("status")]
)
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val routineId: Long,
    val gymId: Long? = null,
    /** Epoch ms (UTC). */
    val startedAt: Long,
    /** Epoch ms (UTC); null while the session is active. */
    val endedAt: Long? = null,
    val zoneOffsetMinutes: Int = 0,
    /** [STATUS_ACTIVE] or [STATUS_FINISHED]. */
    val status: String = STATUS_ACTIVE,
    val currentExerciseId: Long? = null,
    /** Ids of exercises skipped in this session, comma-separated (see [skippedIds]). */
    val skippedExerciseIds: String = "",
    /** Session swaps as `slotExerciseId:replacementExerciseId` pairs, comma-separated (see [swapMap]). */
    @ColumnInfo(defaultValue = "")
    val swaps: String = ""
) {
    /** [skippedExerciseIds] decoded. */
    fun skippedIds(): List<Long> = decodeSkippedIds(skippedExerciseIds)

    /** [swaps] decoded: routine exercise id to the exercise done in its place this session. */
    fun swapMap(): Map<Long, Long> = decodeSwaps(swaps)

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_FINISHED = "FINISHED"

        fun encodeSkippedIds(ids: Collection<Long>): String = ids.distinct().joinToString(",")

        fun decodeSkippedIds(value: String): List<Long> =
            value.split(',').mapNotNull { it.trim().toLongOrNull() }

        fun encodeSwaps(swaps: Map<Long, Long>): String =
            swaps.entries.joinToString(",") { "${it.key}:${it.value}" }

        fun decodeSwaps(value: String): Map<Long, Long> {
            val result = LinkedHashMap<Long, Long>()
            value.split(',').forEach { pair ->
                val parts = pair.split(':')
                if (parts.size != 2) return@forEach
                val slot = parts[0].trim().toLongOrNull() ?: return@forEach
                val replacement = parts[1].trim().toLongOrNull() ?: return@forEach
                result[slot] = replacement
            }
            return result
        }
    }
}
