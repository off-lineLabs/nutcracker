package com.offlinelabs.nutcracker.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.MapColumn
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.offlinelabs.nutcracker.data.model.MealCheckIn
import kotlinx.coroutines.flow.Flow

@Dao
interface MealCheckInDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealCheckIn(mealCheckIn: MealCheckIn): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateMealCheckIn(mealCheckIn: MealCheckIn)

    @Delete
    suspend fun deleteMealCheckIn(mealCheckIn: MealCheckIn)

    @Query("SELECT * FROM meal_check_ins WHERE checkInDate = :date ORDER BY checkInDateTime DESC")
    fun getCheckInsByDate(date: String): Flow<List<MealCheckIn>>

    @Query("SELECT * FROM meal_check_ins ORDER BY checkInDateTime DESC LIMIT :limit")
    fun getRecentCheckIns(limit: Int = 10): Flow<List<MealCheckIn>>

    @Query("DELETE FROM meal_check_ins WHERE checkInDate = :date")
    suspend fun deleteCheckInsByDate(date: String)

    @Query("DELETE FROM meal_check_ins")
    suspend fun deleteAllCheckIns()

    @Query("SELECT * FROM meal_check_ins ORDER BY id ASC")
    suspend fun getAllMealCheckInsSync(): List<MealCheckIn>
    
    @Query("SELECT * FROM meal_check_ins ORDER BY checkInDateTime DESC")
    fun getAllMealCheckIns(): Flow<List<MealCheckIn>>

    @Query("SELECT * FROM meal_check_ins WHERE mealId <= 0 ORDER BY id ASC")
    suspend fun getCheckInsWithInvalidMeal(): List<MealCheckIn>

    @Query("SELECT * FROM meal_check_ins WHERE mealId = :mealId AND checkInDate = :date")
    suspend fun getCheckInsForMealOnDate(mealId: Long, date: String): List<MealCheckIn>

    @Query("DELETE FROM meal_check_ins WHERE mealId = :mealId AND checkInDate = :date")
    suspend fun deleteCheckInsForMealOnDate(mealId: Long, date: String)

    // A check-in without a meal type counts for every meal type group, so it goes too
    @Query("SELECT * FROM meal_check_ins WHERE mealId = :mealId AND checkInDate = :date AND (mealCategoryId = :categoryId OR mealCategoryId IS NULL)")
    suspend fun getCheckInsForMealInCategoryOnDate(mealId: Long, date: String, categoryId: Long): List<MealCheckIn>

    @Query("DELETE FROM meal_check_ins WHERE mealId = :mealId AND checkInDate = :date AND (mealCategoryId = :categoryId OR mealCategoryId IS NULL)")
    suspend fun deleteCheckInsForMealInCategoryOnDate(mealId: Long, date: String, categoryId: Long)

    /**
     * Removes [mealId]'s check-ins of [date] and returns them (for undo). With [categoryId]: those
     * checked in under that meal type plus those without one (they show in every meal type
     * group); otherwise all of them.
     */
    @Transaction
    suspend fun removeCheckInsForMealOnDate(mealId: Long, date: String, categoryId: Long?): List<MealCheckIn> {
        return if (categoryId == null) {
            getCheckInsForMealOnDate(mealId, date).also { deleteCheckInsForMealOnDate(mealId, date) }
        } else {
            getCheckInsForMealInCategoryOnDate(mealId, date, categoryId)
                .also { deleteCheckInsForMealInCategoryOnDate(mealId, date, categoryId) }
        }
    }

    /** Meals that recipe check-ins (notes "recipe:<id>") point at: hidden nutrition snapshots. */
    @Query("SELECT DISTINCT mealId FROM meal_check_ins WHERE notes LIKE 'recipe:%'")
    fun getRecipeSnapshotMealIds(): Flow<List<Long>>

    /** Serving multiplier of each meal's most recent check-in (where the row's portion wheel starts). */
    @Query("""
        SELECT c.mealId AS mealId, c.servingSize AS servingSize FROM meal_check_ins c
        WHERE c.id = (SELECT id FROM meal_check_ins WHERE mealId = c.mealId ORDER BY checkInDateTime DESC, id DESC LIMIT 1)
    """)
    fun getLastServings(): Flow<Map<@MapColumn(columnName = "mealId") Long, @MapColumn(columnName = "servingSize") Double>>

    /**
     * Serving multiplier of the most recent check-in of each (meal, meal type) pair, so a row's
     * wheel can start from what was last logged under that meal type. [mealCategoryId] is null for
     * check-ins without a meal type, hence `IS` (plain `=` never matches NULL).
     */
    @Query("""
        SELECT c.mealId AS mealId, c.mealCategoryId AS mealCategoryId, c.servingSize AS servingSize FROM meal_check_ins c
        WHERE c.id = (
            SELECT id FROM meal_check_ins
            WHERE mealId = c.mealId AND mealCategoryId IS c.mealCategoryId
            ORDER BY checkInDateTime DESC, id DESC LIMIT 1
        )
    """)
    fun getLastServingsByCategory(): Flow<List<LastServingRow>>

    /** Writes [updated] and removes [deleted] in one transaction. */
    @Transaction
    suspend fun updateAndDelete(updated: MealCheckIn, deleted: List<MealCheckIn>) {
        updateMealCheckIn(updated)
        deleted.forEach { deleteMealCheckIn(it) }
    }

    // Complex query to get daily calorie consumption with meal details
    @Transaction
    @Query("""
        SELECT 
            mci.id as checkInId,
            mci.mealId,
            mci.checkInDate,
            mci.checkInDateTime,
            mci.servingSize,
            mci.notes,
            mci.mealCategoryId,
            m.name as mealName,
            m.brand as mealBrand,
            m.calories as mealCalories,
            m.carbohydrates_g as mealCarbs,
            m.protein_g as mealProtein,
            m.fat_g as mealFat,
            m.fiber_g as mealFiber,
            m.sodium_mg as mealSodium,
            m.saturatedFat_g as mealSaturatedFat,
            m.sugars_g as mealSugars,
            m.cholesterol_mg as mealCholesterol,
            m.vitaminC_mg as mealVitaminC,
            m.calcium_mg as mealCalcium,
            m.iron_mg as mealIron,
            m.imageUrl as mealImageUrl,
            m.localImagePath as mealLocalImagePath,
            m.novaClassification as mealNovaClassification,
            m.greenScore as mealGreenScore,
            m.nutriscore as mealNutriscore,
            m.source as mealSource,
            (m.calories * mci.servingSize) as totalCalories,
            (m.carbohydrates_g * mci.servingSize) as totalCarbs,
            (m.protein_g * mci.servingSize) as totalProtein,
            (m.fat_g * mci.servingSize) as totalFat,
            (m.fiber_g * mci.servingSize) as totalFiber,
            (m.sodium_mg * mci.servingSize) as totalSodium,
            (m.saturatedFat_g * mci.servingSize) as totalSaturatedFat,
            (m.sugars_g * mci.servingSize) as totalSugars,
            (m.cholesterol_mg * mci.servingSize) as totalCholesterol,
            (m.vitaminC_mg * mci.servingSize) as totalVitaminC,
            (m.calcium_mg * mci.servingSize) as totalCalcium,
            (m.iron_mg * mci.servingSize) as totalIron
        FROM meal_check_ins mci
        INNER JOIN meals m ON mci.mealId = m.id
        WHERE mci.checkInDate = :date
        ORDER BY mci.checkInDateTime DESC
    """)
    fun getDailyNutritionSummary(date: String): Flow<List<DailyNutritionEntry>>

    // Query to get total calories and nutrients for a specific date
    @Query("""
        SELECT 
            COALESCE(SUM(m.calories * mci.servingSize), 0.0) as totalCalories,
            COALESCE(SUM(m.carbohydrates_g * mci.servingSize), 0.0) as totalCarbohydrates,
            COALESCE(SUM(m.protein_g * mci.servingSize), 0.0) as totalProtein,
            COALESCE(SUM(m.fat_g * mci.servingSize), 0.0) as totalFat,
            COALESCE(SUM(m.fiber_g * mci.servingSize), 0.0) as totalFiber,
            COALESCE(SUM(m.sodium_mg * mci.servingSize), 0.0) as totalSodium,
            COALESCE(SUM(m.saturatedFat_g * mci.servingSize), 0.0) as totalSaturatedFat,
            COALESCE(SUM(m.sugars_g * mci.servingSize), 0.0) as totalSugars,
            COALESCE(SUM(m.cholesterol_mg * mci.servingSize), 0.0) as totalCholesterol,
            COALESCE(SUM(m.vitaminC_mg * mci.servingSize), 0.0) as totalVitaminC,
            COALESCE(SUM(m.calcium_mg * mci.servingSize), 0.0) as totalCalcium,
            COALESCE(SUM(m.iron_mg * mci.servingSize), 0.0) as totalIron
        FROM meal_check_ins mci
        INNER JOIN meals m ON mci.mealId = m.id
        WHERE mci.checkInDate = :date
    """)
    fun getDailyNutrientTotals(date: String): Flow<DailyTotals?>

    /**
     * Per-date food totals for [startDate]..[endDate] (inclusive, yyyy-MM-dd), one row per date
     * that has at least one check-in. Same maths as [getDailyNutrientTotals]. Deliberately does
     * not filter meals.isVisible: recipe check-ins point at hidden snapshot meals.
     */
    @Query("""
        SELECT
            mci.checkInDate as checkInDate,
            COALESCE(SUM(m.calories * mci.servingSize), 0.0) as totalCalories,
            COALESCE(SUM(m.carbohydrates_g * mci.servingSize), 0.0) as totalCarbohydrates,
            COALESCE(SUM(m.protein_g * mci.servingSize), 0.0) as totalProtein,
            COALESCE(SUM(m.fat_g * mci.servingSize), 0.0) as totalFat,
            COALESCE(SUM(m.fiber_g * mci.servingSize), 0.0) as totalFiber,
            COALESCE(SUM(m.sodium_mg * mci.servingSize), 0.0) as totalSaltMg,
            COUNT(mci.id) as checkInCount
        FROM meal_check_ins mci
        INNER JOIN meals m ON mci.mealId = m.id
        WHERE mci.checkInDate >= :startDate AND mci.checkInDate <= :endDate
        GROUP BY mci.checkInDate
        ORDER BY mci.checkInDate ASC
    """)
    fun getDailyFoodTotalsInRange(startDate: String, endDate: String): Flow<List<DailyFoodTotalsRow>>
}

/** One row of [MealCheckInDao.getDailyFoodTotalsInRange]. */
data class DailyFoodTotalsRow(
    val checkInDate: String,
    val totalCalories: Double,
    val totalCarbohydrates: Double,
    val totalProtein: Double,
    val totalFat: Double,
    val totalFiber: Double,
    val totalSaltMg: Double,
    val checkInCount: Int
)

// Data class for the complex query result
data class DailyNutritionEntry(
    val checkInId: Long,
    val mealId: Long,
    val checkInDate: String,
    val checkInDateTime: String,
    val servingSize: Double,
    val notes: String?,
    val mealName: String,
    val mealBrand: String?,
    val mealCalories: Int,
    val mealCarbs: Double,
    val mealProtein: Double,
    val mealFat: Double,
    val mealFiber: Double,
    val mealSodium: Double,
    val mealSaturatedFat: Double?,
    val mealSugars: Double?,
    val mealCholesterol: Double?,
    val mealVitaminC: Double?,
    val mealCalcium: Double?,
    val mealIron: Double?,
    val mealImageUrl: String?,
    val mealLocalImagePath: String?,
    val mealNovaClassification: String?,
    val mealGreenScore: String?,
    val mealNutriscore: String?,
    val mealSource: String,
    val totalCalories: Double,
    val totalCarbs: Double,
    val totalProtein: Double,
    val totalFat: Double,
    val totalFiber: Double,
    val totalSodium: Double,
    val totalSaturatedFat: Double?,
    val totalSugars: Double?,
    val totalCholesterol: Double?,
    val totalVitaminC: Double?,
    val totalCalcium: Double?,
    val totalIron: Double?,
    val mealCategoryId: Long? = null // Meal type it was checked in under, if any
)

/** Last serving multiplier of one (meal, meal type) pair; [mealCategoryId] null = no meal type. */
data class LastServingRow(
    val mealId: Long,
    val mealCategoryId: Long?,
    val servingSize: Double
)

// Data class for daily nutrient totals
data class DailyTotals(
    val totalCalories: Double,
    val totalCarbohydrates: Double,
    val totalProtein: Double,
    val totalFat: Double,
    val totalFiber: Double,
    val totalSodium: Double,
    val totalSaturatedFat: Double?,
    val totalSugars: Double?,
    val totalCholesterol: Double?,
    val totalVitaminC: Double?,
    val totalCalcium: Double?,
    val totalIron: Double?
)
