package com.offlinelabs.nutcracker.data.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.offlinelabs.nutcracker.data.model.Gym
import kotlinx.coroutines.flow.Flow

@Dao
interface GymDao {
    /**
     * Insert or update; returns the row id (-1 on update, so callers should use gym.id then).
     * Uses @Upsert, not REPLACE: REPLACE would delete the row and SET_NULL the exercises' gymId.
     */
    @Upsert
    suspend fun upsertGym(gym: Gym): Long

    @Query("SELECT * FROM gyms WHERE isVisible = 1 ORDER BY name COLLATE NOCASE ASC")
    fun getVisibleGyms(): Flow<List<Gym>>

    /** Includes hidden gyms. */
    @Query("SELECT * FROM gyms WHERE id = :id")
    suspend fun getGymById(id: Long): Gym?

    /** One-shot list of every gym including hidden ones (used by export). */
    @Query("SELECT * FROM gyms ORDER BY id ASC")
    suspend fun getAllGymsIncludingHiddenSync(): List<Gym>

    @Query("UPDATE gyms SET isVisible = 0 WHERE id = :id")
    suspend fun hideGym(id: Long)

    @Query("UPDATE exercises SET gymId = NULL WHERE gymId = :gymId")
    suspend fun makeExercisesShared(gymId: Long)

    /** Clears alternative links that point to an exercise of [gymId] (run before hiding them). */
    @Query("UPDATE exercises SET alternativeExerciseId = NULL WHERE alternativeExerciseId IN (SELECT id FROM exercises WHERE gymId = :gymId)")
    suspend fun clearAlternativeLinksToGym(gymId: Long)

    @Query("UPDATE exercises SET isVisible = 0 WHERE gymId = :gymId")
    suspend fun hideExercisesOfGym(gymId: Long)

    @Query("UPDATE routines SET isVisible = 0 WHERE gymId = :gymId")
    suspend fun hideRoutinesOfGym(gymId: Long)

    /**
     * Soft-deletes the gym and its routines (a routine always needs its gym). If [removeExercises],
     * its exercises are hidden (gymId kept, logs untouched); otherwise they become shared.
     */
    @Transaction
    suspend fun deleteGym(gymId: Long, removeExercises: Boolean) {
        if (removeExercises) {
            clearAlternativeLinksToGym(gymId)
            hideExercisesOfGym(gymId)
        } else makeExercisesShared(gymId)
        hideRoutinesOfGym(gymId)
        hideGym(gymId)
    }

    @Query("DELETE FROM gyms")
    suspend fun deleteAllGyms()
}
