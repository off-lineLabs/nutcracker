package com.offlinelabs.nutcracker.data.service

import android.content.Context
import com.offlinelabs.nutcracker.data.exercise.BundledExerciseRepository
import com.offlinelabs.nutcracker.data.exercise.ExerciseAssetPaths
import com.offlinelabs.nutcracker.data.model.ExternalExercise
import com.offlinelabs.nutcracker.util.logger.AppLogger

/** Exercise database. The list is bundled in the APK assets; only full-size images are remote. */
class ExternalExerciseService(context: Context) {
    private val imageBaseUrl = ExerciseAssetPaths.IMAGE_BASE_URL
    private val repository = BundledExerciseRepository(context.applicationContext)

    @Volatile
    private var cachedExercises: List<ExternalExercise>? = null

    suspend fun getAllExercises(): List<ExternalExercise> {
        return try {
            repository.getAll().also { cachedExercises = it }
        } catch (e: Exception) {
            AppLogger.e("ExternalExerciseService", "Failed to load bundled exercises", e)
            emptyList()
        }
    }

    fun thumbnailModel(id: String): String = ExerciseAssetPaths.thumbnailModel(id)

    fun fullImageUrls(id: String, imageCount: Int = 2): List<String> =
        ExerciseAssetPaths.fullImageUrls(id, imageCount)

    suspend fun findById(id: String): ExternalExercise? =
        getAllExercises().firstOrNull { it.id == id }

    /** Case-insensitive, trimmed lookup against the English names, whatever language is active. */
    suspend fun findByEnglishName(name: String): ExternalExercise? {
        val wanted = name.trim()
        if (wanted.isEmpty()) return null
        return try {
            repository.getAllEnglish().firstOrNull { it.name.trim().equals(wanted, ignoreCase = true) }
        } catch (e: Exception) {
            AppLogger.e("ExternalExerciseService", "Failed to look up exercise by name", e)
            null
        }
    }

    suspend fun searchExercises(
        query: String,
        equipment: String? = null,
        primaryMuscle: String? = null,
        category: String? = null
    ): List<ExternalExercise> {
        val allExercises = getAllExercises()
        
        return allExercises.filter { exercise ->
            val matchesQuery = query.isEmpty() || 
                exercise.name.contains(query, ignoreCase = true) ||
                exercise.primaryMuscles.any { it.contains(query, ignoreCase = true) } ||
                exercise.equipment?.contains(query, ignoreCase = true) == true ||
                exercise.secondaryMuscles.any { it.contains(query, ignoreCase = true) }
            
            val matchesEquipment = equipment.isNullOrEmpty() || 
                exercise.equipment?.equals(equipment, ignoreCase = true) == true
            
            val matchesMuscle = primaryMuscle.isNullOrEmpty() || 
                exercise.primaryMuscles.any { it.equals(primaryMuscle, ignoreCase = true) }
            
            val matchesCategory = category.isNullOrEmpty() || 
                exercise.category.equals(category, ignoreCase = true)
            
            matchesQuery && matchesEquipment && matchesMuscle && matchesCategory
        }
    }
    
    fun getImageUrl(imagePath: String): String {
        return "$imageBaseUrl$imagePath"
    }
    
    fun getAvailableEquipment(): List<String> {
        return listOf(
            "body only", "dumbbell", "barbell", "kettlebells", "machine", 
            "cable", "bands", "medicine ball", "exercise ball", "foam roll", 
            "e-z curl bar", "other"
        )
    }
    
    fun getAvailableMuscles(): List<String> {
        return listOf(
            "abdominals", "abductors", "adductors", "biceps", "calves", 
            "chest", "forearms", "glutes", "hamstrings", "lats", 
            "lower back", "middle back", "neck", "quadriceps", 
            "shoulders", "traps", "triceps"
        )
    }
    
    /**
     * Primary muscles of the exercise database: the bundled list of values merged with the
     * distinct values of the loaded exercises.
     */
    fun getKnownMuscles(): List<String> {
        val fromJson = cachedExercises.orEmpty().flatMap { it.primaryMuscles }
        return (getAvailableMuscles() + fromJson).distinct()
    }

    fun getAvailableCategories(): List<String> {
        return listOf(
            "strength", "stretching", "strongman", "plyometrics", 
            "cardio", "olympic weightlifting"
        )
    }
}
