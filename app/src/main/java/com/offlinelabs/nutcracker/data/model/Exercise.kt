package com.offlinelabs.nutcracker.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import androidx.room.TypeConverters

@Entity(
    tableName = "exercises",
    foreignKeys = [
        ForeignKey(
            entity = Gym::class,
            parentColumns = ["id"],
            childColumns = ["gymId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("gymId"), Index("syncGroupId")]
)
@TypeConverters(ExerciseTypeConverters::class)
data class Exercise(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val kcalBurnedPerUnit: Double? = null, // Kcal per unit (set for strength, minute for cardio, rep for bodyweight)
    val defaultWeight: Double = 0.0, // Default weight in kg
    val defaultReps: Int = 0, // Default number of reps
    val defaultSets: Int = 0, // Default number of sets
    val category: String = "strength", // Database category: powerlifting, strength, stretching, cardio, olympic weightlifting, strongman, plyometrics
    val equipment: String? = null, // Equipment used: medicine ball, dumbbell, body only, bands, kettlebells, foam roll, cable, machine, barbell, exercise ball, e-z curl bar, other
    val primaryMuscles: List<String> = emptyList(), // Primary muscles worked
    val secondaryMuscles: List<String> = emptyList(), // Secondary muscles worked
    val force: String? = null, // Force type: static, pull, push
    val level: String? = null, // Exercise level: beginner, intermediate, expert
    val mechanic: String? = null, // Exercise mechanic: compound, isolation
    val instructions: List<String> = emptyList(), // Exercise instructions
    val notes: String? = null, // Optional notes
    val imagePaths: List<String> = emptyList(), // Local paths to exercise images
    val isVisible: Boolean = true, // Soft delete field - true means visible in My Exercises
    val gymId: Long? = null, // Gym this exercise belongs to; null means shared across gyms
    /** Position in the user's custom order (ascending; ties fall back to name). */
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    /**
     * Copies at other gyms that stay in sync share this id (a UUID); saving one updates the others'
     * settings. Null when not synced.
     */
    val syncGroupId: String? = null,
    /** Seconds to rest after each set of this exercise; overrides the global workout rest setting. Null = use the global one. */
    val restSeconds: Int? = null,
    /** Target reps in reserve (0-5) for this exercise; null = not set. */
    val rirTarget: Int? = null,
    /**
     * One other exercise to do instead when this one is unavailable (one-way link). No foreign key:
     * integrity (hidden, own id, other gym) is handled in code; links are cleared when the target is hidden.
     */
    val alternativeExerciseId: Long? = null
)

// UI Exercise Types for user interface (mapped from database categories)
enum class ExerciseType {
    STRENGTH, // Weight training
    CARDIO,   // Running, cycling, etc.
    BODYWEIGHT // Push-ups, pull-ups, etc.
}

// Type converters for Room database
class ExerciseTypeConverters {
    // Use pipe (|) as delimiter since it's illegal in file paths on all platforms
    private val delimiter = "|"
    
    @TypeConverter
    fun fromStringList(value: List<String>): String {
        // Filter out empty strings to avoid issues when reading back
        val filtered = value.filter { it.isNotBlank() }
        val result = filtered.joinToString(delimiter)
        com.offlinelabs.nutcracker.util.logger.AppLogger.i("ExerciseTypeConverter", "fromStringList: ${filtered.size} paths -> '$result'")
        filtered.forEachIndexed { index, path ->
            com.offlinelabs.nutcracker.util.logger.AppLogger.i("ExerciseTypeConverter", "  Input path $index: $path")
        }
        return result
    }

    @TypeConverter
    fun toStringList(value: String): List<String> {
        val result = if (value.isEmpty()) {
            emptyList()
        } else {
            value.split(delimiter).filter { it.isNotBlank() }
        }
        com.offlinelabs.nutcracker.util.logger.AppLogger.i("ExerciseTypeConverter", "toStringList: '$value' -> ${result.size} paths")
        result.forEachIndexed { index, path ->
            com.offlinelabs.nutcracker.util.logger.AppLogger.i("ExerciseTypeConverter", "  Output path $index: $path")
        }
        return result
    }
}

// Utility functions for category mapping
object ExerciseCategoryMapper {
    // Map database category to UI exercise type
    fun getExerciseType(category: String): ExerciseType {
        return when (category.lowercase()) {
            "powerlifting", "olympic weightlifting", "strongman", "strength" -> ExerciseType.STRENGTH
            "cardio", "plyometrics" -> ExerciseType.CARDIO
            "stretching" -> ExerciseType.BODYWEIGHT
            else -> ExerciseType.STRENGTH // Default fallback
        }
    }

    // Map UI exercise type to database category
    fun getCategory(exerciseType: ExerciseType): String {
        return when (exerciseType) {
            ExerciseType.STRENGTH -> "strength"
            ExerciseType.CARDIO -> "cardio"
            ExerciseType.BODYWEIGHT -> "stretching"
        }
    }

    // Get all valid database categories
    fun getAllCategories(): List<String> {
        return listOf(
            "powerlifting", "strength", "stretching", "cardio", 
            "olympic weightlifting", "strongman", "plyometrics"
        )
    }

    // Get all valid equipment types
    fun getAllEquipment(): List<String> {
        return listOf(
            "medicine ball", "dumbbell", "body only", "bands", "kettlebells", 
            "foam roll", "cable", "machine", "barbell", "exercise ball", 
            "e-z curl bar", "other"
        )
    }

    // Get all valid muscle groups
    fun getAllMuscles(): List<String> {
        return listOf(
            "abdominals", "abductors", "adductors", "biceps", "calves", "chest", 
            "forearms", "glutes", "hamstrings", "lats", "lower back", "middle back", 
            "neck", "quadriceps", "shoulders", "traps", "triceps"
        )
    }

    // Get all valid force types
    fun getAllForceTypes(): List<String> {
        return listOf("static", "pull", "push")
    }
}
