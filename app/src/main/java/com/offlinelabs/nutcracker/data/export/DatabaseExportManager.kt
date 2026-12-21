package com.offlinelabs.nutcracker.data.export

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.offlinelabs.nutcracker.data.AppDatabase
import com.offlinelabs.nutcracker.data.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** What an export contained; shown to the user once it has been written. */
data class ExportSummary(
    val fileName: String,
    val checkIns: Int,
    val exerciseLogs: Int,
    val recipes: Int,
    val supplements: Int
)

/** Data rows of a TSV (non-blank lines minus the header). */
fun countTsvRows(tsv: String): Int = (tsv.lineSequence().count { it.isNotBlank() } - 1).coerceAtLeast(0)

/**
 * Modern database export manager using Room database and DocumentFile API
 * Exports all tables to CSV format in a ZIP file
 */
class DatabaseExportManager(
    private val context: Context,
    private val database: AppDatabase
) {
    
    companion object {
        private const val EXPORT_FILENAME_PREFIX = "nutcracker_export"
        private const val EXPORT_FILE_EXTENSION = ".zip"
        private const val TSV_EXTENSION = ".tsv"
        
        // Table names for TSV files
        private const val MEALS_TSV = "meals.tsv"
        private const val USER_GOALS_TSV = "user_goals.tsv"
        private const val MEAL_CHECK_INS_TSV = "meal_check_ins.tsv"
        private const val GYMS_TSV = "gyms.tsv"
        private const val EXERCISES_TSV = "exercises.tsv"
        private const val ROUTINES_TSV = "routines.tsv"
        private const val ROUTINE_EXERCISES_TSV = "routine_exercises.tsv"
        private const val MEAL_CATEGORIES_TSV = "meal_categories.tsv"
        private const val MEAL_CATEGORY_MEALS_TSV = "meal_category_meals.tsv"
        private const val EXERCISE_LOGS_TSV = "exercise_logs.tsv"
        private const val EXERCISE_SETS_TSV = "exercise_sets.tsv"
        private const val PILLS_TSV = "pills.tsv"
        private const val PILL_CHECK_INS_TSV = "pill_check_ins.tsv"
        private const val TAGS_TSV = "tags.tsv"
        private const val MEAL_TAGS_TSV = "meal_tags.tsv"
        private const val EXERCISE_TAGS_TSV = "exercise_tags.tsv"
        private const val RECIPES_TSV = "recipes.tsv"
        private const val RECIPE_INGREDIENTS_TSV = "recipe_ingredients.tsv"
        private const val EXPORT_INFO_TSV = "export_info.tsv"
        /** Data files written by [writeZip] besides [EXPORT_INFO_TSV]. */
        private const val EXPORTED_TABLE_COUNT = 18
    }
    
    /**
     * Export all database tables to CSV files in a ZIP archive
     * @param destinationUri The URI where the ZIP file should be saved
     * @return Result indicating success or failure with error message
     */
    suspend fun exportDatabase(destinationUri: Uri): Result<ExportSummary> = withContext(Dispatchers.IO) {
        try {
            val documentFile = DocumentFile.fromSingleUri(context, destinationUri)
                ?: return@withContext Result.failure(Exception("Invalid destination URI"))
            
            // Create ZIP output stream
            val outputStream = context.contentResolver.openOutputStream(destinationUri)
                ?: return@withContext Result.failure(Exception("Cannot create output stream"))
            
            val rows = writeZip(outputStream)
            
            val fileName = documentFile.name ?: "nutcracker_export.zip"
            Result.success(
                ExportSummary(
                    fileName = fileName,
                    checkIns = rows[MEAL_CHECK_INS_TSV] ?: 0,
                    exerciseLogs = rows[EXERCISE_LOGS_TSV] ?: 0,
                    recipes = rows[RECIPES_TSV] ?: 0,
                    supplements = rows[PILLS_TSV] ?: 0
                )
            )
            
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    /**
     * Export all tables to a ZIP file on local storage, overwriting it if it exists.
     * Used for the automatic backup taken before a destructive restore.
     */
    suspend fun exportToFile(file: java.io.File): Result<String> = withContext(Dispatchers.IO) {
        try {
            file.parentFile?.mkdirs()
            file.outputStream().use { writeZip(it) }
            Result.success(file.absolutePath)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Writes every table; returns the number of data rows per TSV file name. */
    private suspend fun writeZip(outputStream: java.io.OutputStream): Map<String, Int> {
        rowCounts.clear()
        ZipOutputStream(outputStream).use { zipOut ->
            exportTableToTsv(zipOut, MEALS_TSV) { exportMeals() }
            exportTableToTsv(zipOut, USER_GOALS_TSV) { exportUserGoals() }
            exportTableToTsv(zipOut, RECIPES_TSV) { exportRecipes() }
            exportTableToTsv(zipOut, RECIPE_INGREDIENTS_TSV) { exportRecipeIngredients() }
            exportTableToTsv(zipOut, MEAL_CHECK_INS_TSV) { exportMealCheckIns() }
            exportTableToTsv(zipOut, GYMS_TSV) { exportGyms() }
            exportTableToTsv(zipOut, EXERCISES_TSV) { exportExercises() }
            exportTableToTsv(zipOut, ROUTINES_TSV) { exportRoutines() }
            exportTableToTsv(zipOut, ROUTINE_EXERCISES_TSV) { exportRoutineExercises() }
            exportTableToTsv(zipOut, MEAL_CATEGORIES_TSV) { exportMealCategories() }
            exportTableToTsv(zipOut, MEAL_CATEGORY_MEALS_TSV) { exportMealCategoryMeals() }
            exportTableToTsv(zipOut, EXERCISE_LOGS_TSV) { exportExerciseLogs() }
            exportTableToTsv(zipOut, EXERCISE_SETS_TSV) { exportExerciseSets() }
            exportTableToTsv(zipOut, PILLS_TSV) { exportPills() }
            exportTableToTsv(zipOut, PILL_CHECK_INS_TSV) { exportPillCheckIns() }
            exportTableToTsv(zipOut, TAGS_TSV) { exportTags() }
            exportTableToTsv(zipOut, MEAL_TAGS_TSV) { exportMealTags() }
            exportTableToTsv(zipOut, EXERCISE_TAGS_TSV) { exportExerciseTags() }
            exportTableToTsv(zipOut, EXPORT_INFO_TSV) { exportMetadata() }
            exportImages(zipOut)
        }
        return rowCounts.toMap()
    }

    private val rowCounts = mutableMapOf<String, Int>()
    
    /**
     * Generate a filename with timestamp for the export
     */
    fun generateExportFilename(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date())
        return "${EXPORT_FILENAME_PREFIX}_$timestamp$EXPORT_FILE_EXTENSION"
    }
    
    /**
     * Export a table to TSV format within the ZIP file
     */
    private suspend fun exportTableToTsv(
        zipOut: ZipOutputStream,
        fileName: String,
        dataProvider: suspend () -> String
    ) {
        val entry = ZipEntry(fileName)
        zipOut.putNextEntry(entry)
        
        val tsvData = dataProvider()
        rowCounts[fileName] = countTsvRows(tsvData)
        zipOut.write(tsvData.toByteArray(Charsets.UTF_8))
        
        zipOut.closeEntry()
    }
    
    /**
     * Export meals table to CSV
     */
    private suspend fun exportMeals(): String = withContext(Dispatchers.IO) {
        // Include hidden rows: check-ins, snapshots and ingredients reference them
        val mealsList = database.mealDao().getAllMealsIncludingHiddenSync()
        
        val tsv = StringBuilder()
        tsv.appendLine("id\tname\tbrand\tcalories\tcarbohydrates_g\tprotein_g\tfat_g\tfiber_g\tsodium_mg\tservingSize_value\tservingSize_unit\tnotes\tisVisible\tsaturatedFat_g\tsugars_g\tcholesterol_mg\tvitaminC_mg\tcalcium_mg\tiron_mg\timageUrl\tlocalImagePath\tnovaClassification\tgreenScore\tnutriscore\tingredients\tquantity\tservingSize\tbarcode\tsource\tsortOrder")
        
        mealsList.forEach { meal: Meal ->
            tsv.appendLine("${meal.id}\t${escapeTsv(meal.name)}\t${escapeTsv(meal.brand ?: "")}\t${meal.calories}\t${meal.carbohydrates_g}\t${meal.protein_g}\t${meal.fat_g}\t${meal.fiber_g}\t${meal.sodium_mg}\t${meal.servingSize_value}\t${meal.servingSize_unit.abbreviation}\t${escapeTsv(meal.notes ?: "")}\t${meal.isVisible}\t${meal.saturatedFat_g ?: ""}\t${meal.sugars_g ?: ""}\t${meal.cholesterol_mg ?: ""}\t${meal.vitaminC_mg ?: ""}\t${meal.calcium_mg ?: ""}\t${meal.iron_mg ?: ""}\t${escapeTsv(meal.imageUrl ?: "")}\t${escapeTsv(meal.localImagePath ?: "")}\t${meal.novaClassification?.group ?: ""}\t${meal.greenScore?.grade ?: ""}\t${meal.nutriscore?.grade ?: ""}\t${escapeTsv(meal.ingredients ?: "")}\t${escapeTsv(meal.quantity ?: "")}\t${escapeTsv(meal.servingSize ?: "")}\t${escapeTsv(meal.barcode ?: "")}\t${meal.source}\t${meal.sortOrder}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export recipes table to TSV
     */
    private suspend fun exportRecipes(): String = withContext(Dispatchers.IO) {
        val recipesList = database.recipeDao().getAllRecipesIncludingHiddenSync()
        
        val tsv = StringBuilder()
        tsv.appendLine("id\tname\tdescription\timageUrl\tlocalImagePath\tisVisible\tcreatedDate")
        
        recipesList.forEach { recipe: Recipe ->
            tsv.appendLine("${recipe.id}\t${escapeTsv(recipe.name)}\t${escapeTsv(recipe.description ?: "")}\t${escapeTsv(recipe.imageUrl ?: "")}\t${escapeTsv(recipe.localImagePath ?: "")}\t${recipe.isVisible}\t${recipe.createdDate}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export recipe ingredients junction table to TSV
     */
    private suspend fun exportRecipeIngredients(): String = withContext(Dispatchers.IO) {
        // Ingredients of every recipe, hidden ones included
        val allIngredients = database.recipeIngredientDao().getAllIngredientsSync()
        
        val tsv = StringBuilder()
        tsv.appendLine("id\trecipeId\tmealId\tquantity\tunit\torder")
        
        allIngredients.forEach { ingredient: RecipeIngredient ->
            tsv.appendLine("${ingredient.id}\t${ingredient.recipeId}\t${ingredient.mealId}\t${ingredient.quantity}\t${ingredient.unit.abbreviation}\t${ingredient.order}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export user goals table to TSV
     */
    private suspend fun exportUserGoals(): String = withContext(Dispatchers.IO) {
        val goals = database.userGoalDao().getUserGoal()
        val goal = goals.first() // Get the current value from Flow
        
        val tsv = StringBuilder()
        tsv.appendLine("id\tcaloriesGoal\tcarbsGoal_g\tproteinGoal_g\tfatGoal_g\tfiberGoal_g\tsodiumGoal_mg")
        
        goal?.let { userGoal: UserGoal ->
            tsv.appendLine("${userGoal.id}\t${userGoal.caloriesGoal}\t${userGoal.carbsGoal_g}\t${userGoal.proteinGoal_g}\t${userGoal.fatGoal_g}\t${userGoal.fiberGoal_g}\t${userGoal.sodiumGoal_mg}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export meal check-ins table to TSV
     */
    private suspend fun exportMealCheckIns(): String = withContext(Dispatchers.IO) {
        val checkIns = database.mealCheckInDao().getAllMealCheckIns()
        val checkInsList = checkIns.first() // Get the current value from Flow
        
        val tsv = StringBuilder()
        // mealCategoryId (2.0) is the trailing column; older backups don't have it
        tsv.appendLine("id\tmealId\tcheckInDate\tcheckInDateTime\tservingSize\tnotes\tmealCategoryId")
        
        checkInsList.forEach { checkIn: MealCheckIn ->
            tsv.appendLine("${checkIn.id}\t${checkIn.mealId}\t${checkIn.checkInDate}\t${checkIn.checkInDateTime}\t${checkIn.servingSize}\t${escapeTsv(checkIn.notes ?: "")}\t${checkIn.mealCategoryId ?: ""}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export gyms table to TSV (hidden gyms included)
     */
    private suspend fun exportGyms(): String = withContext(Dispatchers.IO) {
        val tsv = StringBuilder()
        tsv.appendLine("id\tname\tunit\tmapsPlaceId\tmapsProvider\tisVisible")
        database.gymDao().getAllGymsIncludingHiddenSync().forEach { gym ->
            tsv.appendLine("${gym.id}\t${escapeTsv(gym.name)}\t${escapeTsv(gym.unit ?: "")}\t${escapeTsv(gym.mapsPlaceId ?: "")}\t${escapeTsv(gym.mapsProvider ?: "")}\t${gym.isVisible}")
        }
        tsv.toString()
    }

    /**
     * Export exercises table to CSV
     */
    private suspend fun exportExercises(): String = withContext(Dispatchers.IO) {
        val exercisesList = database.exerciseDao().getAllExercisesIncludingHiddenSync()
        
        val tsv = StringBuilder()
        tsv.appendLine("id\tname\tkcalBurnedPerUnit\tdefaultWeight\tdefaultReps\tdefaultSets\tcategory\tequipment\tprimaryMuscles\tsecondaryMuscles\tforce\tlevel\tmechanic\tinstructions\tnotes\timagePaths\tisVisible\tgymId\tsortOrder\tsyncGroupId\trestSeconds\trirTarget\talternativeExerciseId")
        
        exercisesList.forEach { exercise: Exercise ->
            tsv.appendLine("${exercise.id}\t${escapeTsv(exercise.name)}\t${exercise.kcalBurnedPerUnit}\t${exercise.defaultWeight}\t${exercise.defaultReps}\t${exercise.defaultSets}\t${exercise.category}\t${escapeTsv(exercise.equipment ?: "")}\t${exercise.primaryMuscles.joinToString(";")}\t${exercise.secondaryMuscles.joinToString(";")}\t${escapeTsv(exercise.force ?: "")}\t${escapeTsv(exercise.level ?: "")}\t${escapeTsv(exercise.mechanic ?: "")}\t${exercise.instructions.joinToString(";")}\t${escapeTsv(exercise.notes ?: "")}\t${exercise.imagePaths.joinToString(";")}\t${exercise.isVisible}\t${exercise.gymId ?: ""}\t${exercise.sortOrder}\t${exercise.syncGroupId ?: ""}\t${exercise.restSeconds ?: ""}\t${exercise.rirTarget ?: ""}\t${exercise.alternativeExerciseId ?: ""}")
        }
        
        tsv.toString()
    }
    
    /** Export routines table to TSV (hidden routines included). */
    private suspend fun exportRoutines(): String = withContext(Dispatchers.IO) {
        val tsv = StringBuilder()
        tsv.appendLine("id\tname\tgymId\tsortOrder\tisVisible")
        database.routineDao().getAllRoutinesIncludingHiddenSync().forEach { routine ->
            tsv.appendLine("${routine.id}\t${escapeTsv(routine.name)}\t${routine.gymId}\t${routine.sortOrder}\t${routine.isVisible}")
        }
        tsv.toString()
    }

    /** Export meal categories (hidden included). defaultKey marks the built-in, translated ones. */
    private suspend fun exportMealCategories(): String = withContext(Dispatchers.IO) {
        val tsv = StringBuilder()
        tsv.appendLine("id\tname\tdefaultKey\tsortOrder\tisVisible")
        database.mealCategoryDao().getAllCategoriesSync().forEach { c ->
            tsv.appendLine("${c.id}\t${escapeTsv(c.name)}\t${c.defaultKey ?: ""}\t${c.sortOrder}\t${c.isVisible}")
        }
        tsv.toString()
    }

    /** Export food-category memberships. */
    private suspend fun exportMealCategoryMeals(): String = withContext(Dispatchers.IO) {
        val tsv = StringBuilder()
        tsv.appendLine("categoryId\tmealId")
        database.mealCategoryDao().getAllLinksSync().forEach { l -> tsv.appendLine("${l.categoryId}\t${l.mealId}") }
        tsv.toString()
    }

    /** Export routine-exercise memberships to TSV. */
    private suspend fun exportRoutineExercises(): String = withContext(Dispatchers.IO) {
        val tsv = StringBuilder()
        tsv.appendLine("routineId\texerciseId\tposition")
        database.routineDao().getAllRoutineExercisesSync().forEach { re ->
            tsv.appendLine("${re.routineId}\t${re.exerciseId}\t${re.position}")
        }
        tsv.toString()
    }

    /**
     * Export exercise logs table to TSV
     */
    /** Export the sets of the exercise check-ins (2.0) to TSV. */
    private suspend fun exportExerciseSets(): String = withContext(Dispatchers.IO) {
        val tsv = StringBuilder()
        tsv.appendLine("id\tlogId\tsetIndex\tweight\treps\tcompletedAt")
        database.exerciseLogDao().getAllSetsSync().forEach { s ->
            tsv.appendLine("${s.id}\t${s.logId}\t${s.setIndex}\t${s.weight}\t${s.reps}\t${s.completedAt ?: ""}")
        }
        tsv.toString()
    }

    private suspend fun exportExerciseLogs(): String = withContext(Dispatchers.IO) {
        val logs = database.exerciseLogDao().getAllExerciseLogs()
        val logsList = logs.first() // Get the current value from Flow
        
        val tsv = StringBuilder()
        // routineId (2.0) is the trailing column; older backups don't have it
        tsv.appendLine("id\texerciseId\tlogDate\tlogDateTime\tweight\treps\tsets\tcaloriesBurned\tnotes\troutineId\troutineSlotExerciseId")
        
        logsList.forEach { log: ExerciseLog ->
            tsv.appendLine("${log.id}\t${log.exerciseId}\t${log.logDate}\t${log.logDateTime}\t${log.weight}\t${log.reps}\t${log.sets}\t${log.caloriesBurned}\t${escapeTsv(log.notes ?: "")}\t${log.routineId ?: ""}\t${log.routineSlotExerciseId ?: ""}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export pills table to TSV
     */
    private suspend fun exportPills(): String = withContext(Dispatchers.IO) {
        val pills = database.pillDao().getAllPills()
        val pillsList = pills.first() // Get the current value from Flow
        
        val tsv = StringBuilder()
        tsv.appendLine("id\tname\ticonKey\treminderMinutes")
        
        pillsList.forEach { pill: Pill ->
            tsv.appendLine(
                "${pill.id}\t${escapeTsv(pill.name)}\t${escapeTsv(pill.iconKey.orEmpty())}\t${pill.reminderMinutes?.toString().orEmpty()}"
            )
        }
        
        tsv.toString()
    }
    
    /**
     * Export pill check-ins table to TSV
     */
    private suspend fun exportPillCheckIns(): String = withContext(Dispatchers.IO) {
        val checkIns = database.pillCheckInDao().getAllPillCheckIns()
        val checkInsList = checkIns.first() // Get the current value from Flow
        
        val tsv = StringBuilder()
        tsv.appendLine("id\tpillId\ttimestamp")
        
        checkInsList.forEach { checkIn: PillCheckIn ->
            tsv.appendLine("${checkIn.id}\t${checkIn.pillId}\t${checkIn.timestamp}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export tags table to TSV
     */
    private suspend fun exportTags(): String = withContext(Dispatchers.IO) {
        val tags = database.tagDao().getAllTags()
        val tagsList = tags.first() // Get the current value from Flow
        
        val tsv = StringBuilder()
        tsv.appendLine("id\tname\tcolor\ttype")
        
        tagsList.forEach { tag: Tag ->
            tsv.appendLine("${tag.id}\t${escapeTsv(tag.name)}\t${tag.color}\t${tag.type.name}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export meal tags junction table to TSV
     */
    private suspend fun exportMealTags(): String = withContext(Dispatchers.IO) {
        val mealTags = database.mealTagDao().getAllMealTags()
        val mealTagsList = mealTags.first() // Get the current value from Flow
        
        val tsv = StringBuilder()
        tsv.appendLine("id\tmealId\ttagId")
        
        mealTagsList.forEach { mealTag: MealTag ->
            tsv.appendLine("${mealTag.id}\t${mealTag.mealId}\t${mealTag.tagId}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export exercise tags junction table to TSV
     */
    private suspend fun exportExerciseTags(): String = withContext(Dispatchers.IO) {
        val exerciseTags = database.exerciseTagDao().getAllExerciseTags()
        val exerciseTagsList = exerciseTags.first() // Get the current value from Flow
        
        val tsv = StringBuilder()
        tsv.appendLine("id\texerciseId\ttagId")
        
        exerciseTagsList.forEach { exerciseTag: ExerciseTag ->
            tsv.appendLine("${exerciseTag.id}\t${exerciseTag.exerciseId}\t${exerciseTag.tagId}")
        }
        
        tsv.toString()
    }
    
    /**
     * Export images to ZIP file
     */
    private suspend fun exportImages(zipOut: ZipOutputStream) = withContext(Dispatchers.IO) {
        try {
            // Get all meals with images
            val meals = database.mealDao().getAllMealsIncludingHiddenSync()
            val exercises = database.exerciseDao().getAllExercisesIncludingHiddenSync()
            val recipes = database.recipeDao().getAllRecipesIncludingHiddenSync()
            
            // Export meal images
            meals.forEach { meal ->
                meal.localImagePath?.let { imagePath ->
                    val file = java.io.File(imagePath)
                    if (file.exists()) {
                        val entry = ZipEntry("images/meals/${file.name}")
                        zipOut.putNextEntry(entry)
                        file.inputStream().use { inputStream ->
                            inputStream.copyTo(zipOut)
                        }
                        zipOut.closeEntry()
                    }
                }
            }
            
            // Export recipe images
            recipes.forEach { recipe ->
                recipe.localImagePath?.let { imagePath ->
                    val file = java.io.File(imagePath)
                    if (file.exists()) {
                        val entry = ZipEntry("images/recipes/${file.name}")
                        zipOut.putNextEntry(entry)
                        file.inputStream().use { inputStream ->
                            inputStream.copyTo(zipOut)
                        }
                        zipOut.closeEntry()
                    }
                }
            }
            
            // Export exercise images
            exercises.forEach { exercise ->
                exercise.imagePaths.forEach { imagePath ->
                    val file = java.io.File(imagePath)
                    if (file.exists()) {
                        val entry = ZipEntry("images/exercises/${file.name}")
                        zipOut.putNextEntry(entry)
                        file.inputStream().use { inputStream ->
                            inputStream.copyTo(zipOut)
                        }
                        zipOut.closeEntry()
                    }
                }
            }
        } catch (e: Exception) {
            // Log error but don't fail the entire export
            com.offlinelabs.nutcracker.util.logger.AppLogger.e("DatabaseExportManager", "Failed to export images", e)
        }
    }
    
    /**
     * Export metadata about the export
     */
    private suspend fun exportMetadata(): String {
        val tsv = StringBuilder()
        tsv.appendLine("export_type\texport_date\tapp_version\tdatabase_version\ttable_count")
        // Informational only (import doesn't read it); read live so it can't go stale
        val appVersion = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
        val dbVersion = runCatching { database.openHelper.readableDatabase.version }.getOrNull()?.toString() ?: ""
        tsv.appendLine("full_export\t${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())}\t$appVersion\t$dbVersion\t$EXPORTED_TABLE_COUNT")
        tsv.appendLine("")
        tsv.appendLine("table_name\tdescription")
        tsv.appendLine("meals\tFood items with nutritional information")
        tsv.appendLine("user_goals\tDaily nutritional goals")
        tsv.appendLine("recipes\tRecipe definitions")
        tsv.appendLine("recipe_ingredients\tRecipe-meal ingredient relationships")
        tsv.appendLine("meal_check_ins\tMeal consumption records")
        tsv.appendLine("gyms\tGym definitions (exercises reference them by gymId)")
        tsv.appendLine("exercises\tExercise definitions")
        tsv.appendLine("routines\tWorkout routine definitions")
        tsv.appendLine("routine_exercises\tRoutine-exercise relationships")
        tsv.appendLine("meal_categories\tMeal categories (breakfast, lunch...)")
        tsv.appendLine("meal_category_meals\tFood-category relationships")
        tsv.appendLine("exercise_logs\tExercise performance records")
        tsv.appendLine("exercise_sets\tSets of each exercise check-in")
        tsv.appendLine("pills\tMedication definitions")
        tsv.appendLine("pill_check_ins\tMedication consumption records")
        tsv.appendLine("tags\tTag definitions for meals and exercises")
        tsv.appendLine("meal_tags\tMeal-tag relationships")
        tsv.appendLine("exercise_tags\tExercise-tag relationships")
        
        return tsv.toString()
    }
    
    /**
     * Escape TSV values that contain tabs, newlines, or backslashes
     */
    private fun escapeTsv(value: String): String {
        return com.offlinelabs.nutcracker.data.import.TsvCodec.escape(value)
    }
    
    /**
     * Escape CSV values that contain commas, quotes, or newlines
     */
    private fun escapeCsv(value: String): String {
        return if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
