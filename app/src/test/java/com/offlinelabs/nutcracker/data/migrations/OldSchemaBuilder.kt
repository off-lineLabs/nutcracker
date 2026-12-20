package com.offlinelabs.nutcracker.data.migrations

import android.content.Context
import androidx.room.Room
import com.offlinelabs.nutcracker.data.AppDatabase
import org.junit.Assert.assertFalse

/**
 * Derives the CREATE statements of an older schema from Room's generated schema of the current
 * entities, minus the additions of later versions. Tables come first, then indices.
 */
object OldSchemaBuilder {

    /** Tables and indices added in v21 (routines). */
    val V21_TABLES = setOf("routines", "routine_exercises")
    val V21_INDICES = setOf("index_routine_exercises_exerciseId")

    /** Tables and indices added in v22 (meal categories, routine gym, sync group). */
    val V22_TABLES = setOf("meal_categories", "meal_category_meals")
    val V22_INDICES = setOf("index_meal_category_meals_mealId", "index_routines_gymId", "index_exercises_syncGroupId")

    /** Strips the v22 `syncGroupId` column from the exercises CREATE statement. */
    fun stripSyncGroup(sql: String): String =
        sql.replace(Regex(",\\s*`syncGroupId` TEXT"), "").also {
            assertFalse("syncGroupId must be stripped", it.contains("syncGroupId"))
        }

    /** The v21 routines table: no gymId column and no gym foreign key. */
    fun stripRoutineGym(sql: String): String =
        sql.replace(Regex(",\\s*`gymId` INTEGER NOT NULL"), "")
            .replace(Regex(",\\s*FOREIGN KEY\\(`gymId`\\)[^)]*\\)[^,)]*?ON DELETE CASCADE"), "")
            .also { assertFalse("gymId must be stripped from v21 routines", it.contains("gymId")) }

    /**
     * Strips the v23 check-in context columns: `routineId` from exercise_logs and `mealCategoryId`
     * from meal_check_ins. Every older schema lacks them, so [statements] applies this by default.
     */
    fun stripCheckInContext(table: String, sql: String): String = when (table) {
        "exercise_logs" -> sql.replace(Regex(",\\s*`routineId` INTEGER"), "").also {
            assertFalse("routineId must be stripped from exercise_logs", it.contains("routineId"))
        }
        "meal_check_ins" -> sql.replace(Regex(",\\s*`mealCategoryId` INTEGER"), "").also {
            assertFalse("mealCategoryId must be stripped from meal_check_ins", it.contains("mealCategoryId"))
        }
        else -> sql
    }

    /** Strips the v25 supplement columns (`iconKey`, `reminderMinutes`) from the pills CREATE statement. */
    fun stripPillAppearance(table: String, sql: String): String =
        if (table != "pills") sql else sql
            .replace(Regex(",\\s*`iconKey` TEXT"), "")
            .replace(Regex(",\\s*`reminderMinutes` INTEGER"), "")
            .also {
                assertFalse("iconKey must be stripped", it.contains("iconKey"))
                assertFalse("reminderMinutes must be stripped", it.contains("reminderMinutes"))
            }

    /**
     * Strips the v27 columns (exercise rest/RIR/alternative, log routineSlotExerciseId, session swaps).
     * Every schema older than v27 lacks them, so [statements] applies this by default.
     */
    fun stripV27Columns(table: String, sql: String): String = when (table) {
        "exercises" -> sql.replace(Regex(",\\s*`restSeconds` INTEGER"), "")
            .replace(Regex(",\\s*`rirTarget` INTEGER"), "")
            .replace(Regex(",\\s*`alternativeExerciseId` INTEGER"), "")
            .also { assertFalse("v27 columns must be stripped", it.contains("restSeconds") || it.contains("alternativeExerciseId")) }
        "exercise_logs" -> sql.replace(Regex(",\\s*`routineSlotExerciseId` INTEGER"), "")
            .also { assertFalse("routineSlotExerciseId must be stripped", it.contains("routineSlotExerciseId")) }
        "workout_sessions" -> sql.replace(Regex(",\\s*`swaps` TEXT NOT NULL DEFAULT ''"), "")
            .also { assertFalse("swaps must be stripped", it.contains("swaps")) }
        else -> sql
    }

    /** Strips the v21 `sortOrder` column from the meals/exercises CREATE statement. */
    fun stripSortOrder(sql: String): String =
        sql.replace(Regex(",\\s*`sortOrder` INTEGER NOT NULL DEFAULT 0"), "").also {
            assertFalse("sortOrder must be stripped", it.contains("sortOrder"))
        }

    fun statements(
        context: Context,
        dbName: String,
        skipTables: Set<String>,
        skipIndices: Set<String>,
        /** Keep the v23 check-in context columns (for a v23+ schema); older schemas strip them. */
        keepCheckInContext: Boolean = false,
        /** Keep the v24 exercise_sets table (for a v24+ schema); older schemas skip it. */
        keepExerciseSets: Boolean = false,
        /** Keep the v25 pill icon and reminder columns (for a v25+ schema); older schemas strip them. */
        keepPillAppearance: Boolean = false,
        /** Keep the v26 workout tables (for a v26+ schema); older schemas skip them. */
        keepWorkoutTables: Boolean = false,
        transformTable: (table: String, sql: String) -> String
    ): List<String> {
        val statements = mutableListOf<Pair<Int, String>>()
        val current = Room.databaseBuilder(context, AppDatabase::class.java, dbName).build()
        try {
            val sqlite = current.openHelper.writableDatabase
            sqlite.query("SELECT type, name, tbl_name, sql FROM sqlite_master WHERE sql IS NOT NULL").use { c ->
                while (c.moveToNext()) {
                    val type = c.getString(0)
                    val name = c.getString(1)
                    val table = c.getString(2)
                    val sql = c.getString(3)
                    if (table in skipTables || table == "room_master_table" || name.startsWith("sqlite_") ||
                        name == "android_metadata" || name in skipIndices ||
                        (!keepExerciseSets && table == "exercise_sets") ||
                        (!keepWorkoutTables && (table == "workout_sessions" || table == "workout_phases"))
                    ) continue
                    statements += if (type == "table") {
                        val old = if (keepCheckInContext) sql else stripCheckInContext(table, sql)
                        val older = if (keepPillAppearance) old else stripPillAppearance(table, old)
                        0 to transformTable(table, stripV27Columns(table, older))
                    } else {
                        1 to sql
                    }
                }
            }
        } finally {
            current.close()
            context.deleteDatabase(dbName)
        }
        return statements.sortedBy { it.first }.map { it.second }
    }
}
