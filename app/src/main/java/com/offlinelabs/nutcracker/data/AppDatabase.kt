package com.offlinelabs.nutcracker.data // Placing it in the 'data' package

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.offlinelabs.nutcracker.data.dao.MealDao
import com.offlinelabs.nutcracker.data.dao.MealCheckInDao
import com.offlinelabs.nutcracker.data.dao.UserGoalDao
import com.offlinelabs.nutcracker.data.dao.ExerciseDao
import com.offlinelabs.nutcracker.data.dao.ExerciseLogDao
import com.offlinelabs.nutcracker.data.dao.PillDao
import com.offlinelabs.nutcracker.data.dao.PillCheckInDao
import com.offlinelabs.nutcracker.data.dao.TagDao
import com.offlinelabs.nutcracker.data.dao.MealTagDao
import com.offlinelabs.nutcracker.data.dao.ExerciseTagDao
import com.offlinelabs.nutcracker.data.dao.GymDao
import com.offlinelabs.nutcracker.data.dao.RecipeDao
import com.offlinelabs.nutcracker.data.dao.RecipeIngredientDao
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.MealCheckIn
import com.offlinelabs.nutcracker.data.model.UserGoal
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.ExerciseTypeConverters
import com.offlinelabs.nutcracker.data.model.Pill
import com.offlinelabs.nutcracker.data.model.PillCheckIn
import com.offlinelabs.nutcracker.data.model.DateTimeTypeConverters
import com.offlinelabs.nutcracker.data.model.Tag
import com.offlinelabs.nutcracker.data.model.MealTag
import com.offlinelabs.nutcracker.data.model.ExerciseTag
import com.offlinelabs.nutcracker.data.model.Gym
import com.offlinelabs.nutcracker.data.model.Routine
import com.offlinelabs.nutcracker.data.model.RoutineExercise
import com.offlinelabs.nutcracker.data.dao.RoutineDao
import com.offlinelabs.nutcracker.data.dao.MealCategoryDao
import com.offlinelabs.nutcracker.data.model.MealCategory
import com.offlinelabs.nutcracker.data.model.MealCategoryDefaults
import com.offlinelabs.nutcracker.data.model.MealCategoryMeal
import com.offlinelabs.nutcracker.data.model.Recipe
import com.offlinelabs.nutcracker.data.model.RecipeIngredient
import com.offlinelabs.nutcracker.data.migrations.DatabaseMigrations

@Database(
    entities = [
        Meal::class, 
        UserGoal::class, 
        MealCheckIn::class,
        Exercise::class,
        ExerciseLog::class,
        Pill::class,
        PillCheckIn::class,
        Tag::class,
        MealTag::class,
        ExerciseTag::class,
        Recipe::class,
        RecipeIngredient::class,
        Gym::class,
        Routine::class,
        RoutineExercise::class,
        MealCategory::class,
        MealCategoryMeal::class,
        com.offlinelabs.nutcracker.data.model.ExerciseSet::class,
        com.offlinelabs.nutcracker.data.model.WorkoutSession::class,
        com.offlinelabs.nutcracker.data.model.WorkoutPhase::class
    ], 
    version = 27, 
    exportSchema = false
)
@androidx.room.TypeConverters(ExerciseTypeConverters::class, DateTimeTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun mealDao(): MealDao
    abstract fun userGoalDao(): UserGoalDao
    abstract fun mealCheckInDao(): MealCheckInDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun exerciseLogDao(): ExerciseLogDao
    abstract fun pillDao(): PillDao
    abstract fun pillCheckInDao(): PillCheckInDao
    abstract fun tagDao(): TagDao
    abstract fun mealTagDao(): MealTagDao
    abstract fun exerciseTagDao(): ExerciseTagDao
    abstract fun recipeDao(): RecipeDao
    abstract fun recipeIngredientDao(): RecipeIngredientDao
    abstract fun gymDao(): GymDao
    abstract fun routineDao(): RoutineDao
    abstract fun mealCategoryDao(): MealCategoryDao
    abstract fun workoutDao(): com.offlinelabs.nutcracker.data.dao.WorkoutDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                try {
                    val instance = Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "food_log_database_v2"
                    )
                    .addMigrations(
                        DatabaseMigrations.MIGRATION_17_18,
                        DatabaseMigrations.MIGRATION_18_19,
                        DatabaseMigrations.MIGRATION_19_20,
                        DatabaseMigrations.MIGRATION_20_21,
                        DatabaseMigrations.MIGRATION_21_22,
                        DatabaseMigrations.MIGRATION_22_23,
                        DatabaseMigrations.MIGRATION_23_24,
                        DatabaseMigrations.MIGRATION_24_25,
                        DatabaseMigrations.MIGRATION_25_26,
                        DatabaseMigrations.MIGRATION_26_27
                        // Add more migrations here as needed
                        // IMPORTANT: When incrementing database version, you MUST create a proper migration
                        // in DatabaseMigrations.kt. Never use fallbackToDestructiveMigration() in production.
                    )
                    // A fresh install starts with Breakfast, Lunch, Dinner and Snack (upgrades get them in MIGRATION_21_22)
                    .addCallback(object : RoomDatabase.Callback() {
                        override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                            MealCategoryDefaults.insertStatements().forEach { db.execSQL(it) }
                        }
                    })
                    .build()
                    INSTANCE = instance
                    instance
                } catch (e: Exception) {
                    com.offlinelabs.nutcracker.util.logger.AppLogger.e("AppDatabase", "Database initialization failed", e)
                    throw e
                }
            }
        }
    }
}
