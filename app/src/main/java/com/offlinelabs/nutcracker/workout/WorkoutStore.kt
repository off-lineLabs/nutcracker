package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.SettingsManager
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.LoggedSession
import com.offlinelabs.nutcracker.data.model.Routine
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.model.WorkoutSession
import com.offlinelabs.nutcracker.data.repo.FoodLogRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/** The DB operations [WorkoutSessionController] needs (a fake in tests, the repository in the app). */
interface WorkoutStore {
    suspend fun getActiveSession(): WorkoutSession?
    fun observeActiveSession(): Flow<WorkoutSession?>
    suspend fun startSession(routineId: Long, gymId: Long?, startedAt: Long, zoneOffsetMinutes: Int, currentExerciseId: Long?): WorkoutSession
    suspend fun updateSessionPointer(sessionId: Long, currentExerciseId: Long?, skippedIds: List<Long>)
    /** Stores the session's swaps (slot exercise id to the exercise done instead). */
    suspend fun updateSessionSwaps(sessionId: Long, swaps: Map<Long, Long>)
    suspend fun finishSession(sessionId: Long, endedAt: Long)
    suspend fun getPhases(sessionId: Long): List<WorkoutPhase>
    suspend fun insertPhase(phase: WorkoutPhase): Long
    /** Closes the open ACTIVE/REST phase (an open PAUSE row stays open). */
    suspend fun closeOpenPhase(sessionId: Long, endedAt: Long, reason: String, setId: Long?)
    /** Closes the open PAUSE row. */
    suspend fun closeOpenPause(sessionId: Long, endedAt: Long, reason: String)
    suspend fun setOpenRestPlanned(sessionId: Long, plannedSeconds: Int)
    suspend fun getRoutine(routineId: Long): Routine?
    suspend fun getRoutineExercises(routineId: Long): List<Exercise>
    /** An exercise by id, hidden ones included. */
    suspend fun getExercise(exerciseId: Long): Exercise?
    /** Every visible exercise (any gym). */
    suspend fun getVisibleExercises(): List<Exercise>
    /** Every visible exercise (any gym), emitting again whenever one is added, edited or hidden. */
    fun observeExercises(): Flow<List<Exercise>>
    suspend fun getLastSessionSets(exerciseId: Long, beforeDate: String): List<ExerciseSet>
    suspend fun getRoutineLogs(routineId: Long, dates: List<String>): List<LoggedSession>
    suspend fun checkInSets(sessionLogId: Long?, newLog: ExerciseLog, sets: List<ExerciseSet>, kcalPerSet: Double): Long
    suspend fun getSetsForLog(logId: Long): List<ExerciseSet>
    suspend fun getSet(setId: Long): ExerciseSet?
    /** Changes a stored set's reps/weight in place; its log's summary and kcal ([kcalPerSet] each) follow. */
    suspend fun updateSet(setId: Long, reps: Int, weight: Double, kcalPerSet: Double)
}

/** The remembered workout settings the controller reads and writes. */
interface WorkoutPrefs {
    var restSeconds: Int
    var autoStart: Boolean
}

class RepositoryWorkoutStore(private val repo: FoodLogRepository) : WorkoutStore {
    override suspend fun getActiveSession() = repo.getActiveWorkoutSession()
    override fun observeActiveSession() = repo.observeActiveWorkoutSession()
    override suspend fun startSession(routineId: Long, gymId: Long?, startedAt: Long, zoneOffsetMinutes: Int, currentExerciseId: Long?) =
        repo.startWorkoutSession(routineId, gymId, startedAt, zoneOffsetMinutes, currentExerciseId)
    override suspend fun updateSessionPointer(sessionId: Long, currentExerciseId: Long?, skippedIds: List<Long>) =
        repo.updateWorkoutSessionPointer(sessionId, currentExerciseId, skippedIds)
    override suspend fun updateSessionSwaps(sessionId: Long, swaps: Map<Long, Long>) =
        repo.updateWorkoutSessionSwaps(sessionId, swaps)
    override suspend fun finishSession(sessionId: Long, endedAt: Long) = repo.finishWorkoutSession(sessionId, endedAt)
    override suspend fun getPhases(sessionId: Long) = repo.getWorkoutPhases(sessionId)
    override suspend fun insertPhase(phase: WorkoutPhase) = repo.insertWorkoutPhase(phase)
    override suspend fun closeOpenPhase(sessionId: Long, endedAt: Long, reason: String, setId: Long?) =
        repo.closeOpenWorkoutPhase(sessionId, endedAt, reason, setId)
    override suspend fun closeOpenPause(sessionId: Long, endedAt: Long, reason: String) =
        repo.closeOpenWorkoutPause(sessionId, endedAt, reason)
    override suspend fun setOpenRestPlanned(sessionId: Long, plannedSeconds: Int) =
        repo.setOpenWorkoutRestPlanned(sessionId, plannedSeconds)
    override suspend fun getRoutine(routineId: Long) = repo.getRoutineById(routineId)
    override suspend fun getRoutineExercises(routineId: Long) = repo.getWorkoutRoutineExercises(routineId)
    override suspend fun getExercise(exerciseId: Long) = repo.getExerciseById(exerciseId).first()
    override suspend fun getVisibleExercises() = repo.getAllExercises().first()
    override fun observeExercises() = repo.getAllExercises()
    override suspend fun getLastSessionSets(exerciseId: Long, beforeDate: String) = repo.getLastSessionSets(exerciseId, beforeDate)
    override suspend fun getRoutineLogs(routineId: Long, dates: List<String>) = repo.getRoutineLogsWithSets(routineId, dates)
    override suspend fun checkInSets(sessionLogId: Long?, newLog: ExerciseLog, sets: List<ExerciseSet>, kcalPerSet: Double) =
        repo.checkInSets(sessionLogId, newLog, sets, kcalPerSet)
    override suspend fun getSetsForLog(logId: Long) = repo.getSetsForLog(logId)
    override suspend fun getSet(setId: Long) = repo.getSetById(setId)
    override suspend fun updateSet(setId: Long, reps: Int, weight: Double, kcalPerSet: Double) =
        repo.updateExerciseSet(setId, reps, weight, kcalPerSet)
}

class SettingsWorkoutPrefs(private val settings: SettingsManager) : WorkoutPrefs {
    override var restSeconds: Int
        get() = settings.workoutRestSeconds
        set(value) { settings.workoutRestSeconds = value }
    override var autoStart: Boolean
        get() = settings.workoutAutoStart
        set(value) { settings.workoutAutoStart = value }
}
