package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.MealCheckIn

/*
 * Pure logic behind a Food tab row's amount box: the day's logs of a food in one meal group, and
 * the per-meal-type starting amount of the wheel. Free of Compose so it can be unit tested.
 */

/**
 * Multiplier the wheel starts from for [mealId] in the group [categoryId]: the last one logged
 * under that meal type, else the last one anywhere, else null (pass it to [portionWheelStart]).
 * Outside meal-type groups (null) it is the last one anywhere.
 */
fun wheelStartMultiplier(
    mealId: Long,
    categoryId: Long?,
    byCategory: Map<Pair<Long, Long?>, Double>,
    anywhere: Map<Long, Double>
): Double? =
    if (categoryId != null) byCategory[mealId to categoryId] ?: anywhere[mealId]
    else anywhere[mealId]

/** A food's logs of the day within one meal group. [count] 0 means not logged. */
data class GroupDayLogs(
    val totalMultiplier: Double,
    val count: Int,
    val latest: MealCheckIn?,
    val others: List<MealCheckIn>
)

/**
 * The check-ins of [mealId] in [dayCheckIns] that count for the group [categoryId]: in a meal type
 * group those of that type plus those without a type; outside one (null) all of them. [latest]
 * is the newest by (checkInDateTime, id).
 */
fun groupDayLogs(dayCheckIns: List<MealCheckIn>, mealId: Long, categoryId: Long?): GroupDayLogs {
    val matching = dayCheckIns.filter {
        it.mealId == mealId && (categoryId == null || it.mealCategoryId == null || it.mealCategoryId == categoryId)
    }
    val latest = matching.maxWithOrNull(compareBy<MealCheckIn>({ it.checkInDateTime }, { it.id }))
    return GroupDayLogs(
        totalMultiplier = matching.sumOf { it.servingSize },
        count = matching.size,
        latest = latest,
        others = matching.filter { it !== latest }
    )
}

/** The group's logs oldest first, as the expanded row lists them. */
fun GroupDayLogs.inOrder(): List<MealCheckIn> =
    (others + listOfNotNull(latest)).sortedWith(compareBy<MealCheckIn>({ it.checkInDateTime }, { it.id }))

/** What to write so a group's total changes: [updated] is saved, [deleted] are removed. */
data class UpdatePlan(val updated: MealCheckIn, val deleted: List<MealCheckIn>)

/** The check-in behind a row of the day's nutrition summary (same id, so it can be updated or deleted). */
fun com.offlinelabs.nutcracker.data.dao.DailyNutritionEntry.toMealCheckIn(): MealCheckIn = MealCheckIn(
    id = checkInId,
    mealId = mealId,
    checkInDate = checkInDate,
    checkInDateTime = checkInDateTime,
    servingSize = servingSize,
    notes = notes,
    mealCategoryId = mealCategoryId
)

/**
 * A group's logged total in the food's unit, rounded like the portion wheel so it is one of
 * [portionWheelValues] built from it; never zero (the wheel's values are all above zero).
 */
fun loggedAmount(totalMultiplier: Double, meal: Meal): Double =
    roundPortion(totalMultiplier * baseServing(meal), meal.servingSize_unit)
        .takeIf { it > 0 } ?: portionStep(meal.servingSize_unit)

/** Serving multiplier to store for a wheel [amount], never below [MIN_SERVING_MULTIPLIER]. */
fun amountToLogMultiplier(amount: Double, meal: Meal): Double =
    maxOf(MIN_SERVING_MULTIPLIER, portionMultiplier(amount, meal))

/**
 * New serving multiplier for [log] from its amount wheel, or null when the wheel still shows the
 * log's amount ([loggedAmount]): nothing to write, so a rounded amount (33.3 g shown as 33) isn't changed.
 */
fun logUpdateMultiplier(wheelAmount: Double, log: MealCheckIn, meal: Meal): Double? =
    if (kotlin.math.abs(wheelAmount - loggedAmount(log.servingSize, meal)) < 1e-6) null
    else amountToLogMultiplier(wheelAmount, meal)

/** "HH:mm" of a check-in (checkInDateTime is "yyyy-MM-dd HH:mm:ss"), or "" if malformed. */
fun logTime(checkIn: MealCheckIn): String =
    checkIn.checkInDateTime.takeIf { it.length >= 16 }?.substring(11, 16).orEmpty()
