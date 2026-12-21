package com.offlinelabs.nutcracker.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.model.WorkoutSession
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {
    @Insert
    suspend fun insertSession(session: WorkoutSession): Long

    @Update
    suspend fun updateSession(session: WorkoutSession)

    @Insert
    suspend fun insertPhase(phase: WorkoutPhase): Long

    @Update
    suspend fun updatePhase(phase: WorkoutPhase)

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    suspend fun getSession(id: Long): WorkoutSession?

    @Query("SELECT * FROM workout_sessions WHERE status = 'ACTIVE' ORDER BY startedAt DESC, id DESC LIMIT 1")
    suspend fun getActiveSession(): WorkoutSession?

    @Query("SELECT * FROM workout_sessions WHERE status = 'ACTIVE' ORDER BY startedAt DESC, id DESC LIMIT 1")
    fun observeActiveSession(): Flow<WorkoutSession?>

    /** The open ACTIVE/REST phase of [sessionId] (an open PAUSE row is not one). */
    @Query("SELECT * FROM workout_phases WHERE sessionId = :sessionId AND endedAt IS NULL AND type != 'PAUSE' ORDER BY startedAt DESC, id DESC LIMIT 1")
    suspend fun getOpenPhase(sessionId: Long): WorkoutPhase?

    @Query("SELECT * FROM workout_phases WHERE sessionId = :sessionId ORDER BY startedAt, id")
    suspend fun getPhases(sessionId: Long): List<WorkoutPhase>

    @Query("UPDATE workout_phases SET endedAt = :endedAt, endReason = :endReason WHERE id = :id")
    suspend fun closePhase(id: Long, endedAt: Long, endReason: String)

    @Query("UPDATE workout_phases SET endedAt = :endedAt, endReason = 'FINISH' WHERE sessionId = :sessionId AND endedAt IS NULL")
    suspend fun closeOpenPhases(sessionId: Long, endedAt: Long)

    @Query("UPDATE workout_sessions SET status = 'FINISHED', endedAt = :endedAt WHERE id = :id")
    suspend fun markSessionFinished(id: Long, endedAt: Long)

    /**
     * Closes session [sessionId]'s open ACTIVE/REST phase(s) with [endReason]; [setId] (when given) is
     * the set it produced. An open PAUSE row is left alone (see [closeOpenPause]).
     */
    @Query("""
        UPDATE workout_phases SET endedAt = :endedAt, endReason = :endReason, setId = COALESCE(:setId, setId)
        WHERE sessionId = :sessionId AND endedAt IS NULL AND type != 'PAUSE'
    """)
    suspend fun closeOpenPhase(sessionId: Long, endedAt: Long, endReason: String, setId: Long?)

    /** Closes session [sessionId]'s open PAUSE row(s) with [endReason]. */
    @Query("UPDATE workout_phases SET endedAt = :endedAt, endReason = :endReason WHERE sessionId = :sessionId AND endedAt IS NULL AND type = 'PAUSE'")
    suspend fun closeOpenPause(sessionId: Long, endedAt: Long, endReason: String)

    /** The open rest of session [sessionId] gets [plannedSeconds] (rest time changed mid-rest). */
    @Query("UPDATE workout_phases SET plannedSeconds = :plannedSeconds WHERE sessionId = :sessionId AND endedAt IS NULL AND type = 'REST'")
    suspend fun setOpenRestPlanned(sessionId: Long, plannedSeconds: Int)

    @Query("UPDATE workout_sessions SET currentExerciseId = :currentExerciseId, skippedExerciseIds = :skippedExerciseIds WHERE id = :id")
    suspend fun updateSessionPointer(id: Long, currentExerciseId: Long?, skippedExerciseIds: String)

    /** Stores session [id]'s swaps (see [WorkoutSession.swaps]). */
    @Query("UPDATE workout_sessions SET swaps = :swaps WHERE id = :id")
    suspend fun updateSessionSwaps(id: Long, swaps: String)

    /** Visible exercises of routine [routineId], in routine order (what a workout walks through). */
    @Query("""
        SELECT e.* FROM exercises e INNER JOIN routine_exercises re ON re.exerciseId = e.id
        WHERE re.routineId = :routineId AND e.isVisible = 1
        ORDER BY re.position, e.id
    """)
    suspend fun getVisibleExercisesOfRoutine(routineId: Long): List<Exercise>

    /** Logs checked in under routine [routineId] on [date] ("yyyy-MM-dd"). */
    @Query("SELECT * FROM exercise_logs WHERE routineId = :routineId AND logDate = :date ORDER BY logDateTime, id")
    suspend fun getRoutineLogsOnDate(routineId: Long, date: String): List<ExerciseLog>

    @Query("DELETE FROM workout_phases")
    suspend fun deleteAllPhases()

    @Query("DELETE FROM workout_sessions")
    suspend fun deleteAllSessions()

    /** Finishes session [id] and closes its open phase (if any) with reason FINISH. */
    @Transaction
    suspend fun finishSession(id: Long, endedAt: Long) {
        closeOpenPhases(id, endedAt)
        markSessionFinished(id, endedAt)
    }

    // ----- Routine "last done" (from exercise_logs, so check-ins made before workout mode count) -----

    /**
     * One row per (routine, training day): how many of the routine's current exercises (slots) were
     * logged that day. A stand-in counts for its slot (`COALESCE(routineSlotExerciseId, exerciseId)`);
     * logs for exercises no longer in the routine are ignored. Like the routine editor and workout
     * mode, only visible (not deleted) exercises make up the routine. Hidden routines and gyms are included.
     * The ranking and threshold live in `RoutineCompletion.kt`.
     */
    @Query("""
        SELECT l.routineId AS routineId, r.name AS routineName, r.gymId AS gymId,
               g.name AS gymName, g.unit AS gymUnit, l.logDate AS logDate,
               COUNT(DISTINCT re.exerciseId) AS slotsDone,
               (SELECT COUNT(*) FROM routine_exercises x INNER JOIN exercises xe ON xe.id = x.exerciseId
                WHERE x.routineId = l.routineId AND xe.isVisible = 1) AS size,
               MAX(l.logDateTime) AS lastDateTime
        FROM exercise_logs l
        INNER JOIN routines r ON r.id = l.routineId
        INNER JOIN routine_exercises re
            ON re.routineId = l.routineId AND re.exerciseId = COALESCE(l.routineSlotExerciseId, l.exerciseId)
        INNER JOIN exercises se ON se.id = re.exerciseId AND se.isVisible = 1
        LEFT JOIN gyms g ON g.id = r.gymId
        WHERE l.routineId IS NOT NULL
        GROUP BY l.routineId, l.logDate
    """)
    fun observeRoutineDayCompletions(): Flow<List<RoutineDayCompletion>>
}

/** A routine's completion on one training day (see [WorkoutDao.observeRoutineDayCompletions]). */
data class RoutineDayCompletion(
    val routineId: Long,
    val routineName: String,
    val gymId: Long?,
    val gymName: String?,
    val gymUnit: String?,
    val logDate: String,
    val slotsDone: Int,
    val size: Int,
    /** MAX(logDateTime) of that day's counted logs, "yyyy-MM-dd HH:mm:ss". */
    val lastDateTime: String
)

/** The last check-in of a routine ([lastCheckIn] is "yyyy-MM-dd HH:mm:ss"). */
data class RoutineLastCheckIn(
    val routineId: Long,
    val lastCheckIn: String
)

/** The newest routine check-in at any gym. The gym fields are null if the gym row is missing. */
data class LastRoutineCheckIn(
    val routineId: Long,
    val routineName: String,
    val gymId: Long?,
    val gymName: String?,
    val gymUnit: String?,
    val logDateTime: String
)
