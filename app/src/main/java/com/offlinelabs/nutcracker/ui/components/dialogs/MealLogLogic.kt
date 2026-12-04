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

/** What to write so a group's total changes: [updated] is saved, [deleted] are removed. */
data class UpdatePlan(val updated: MealCheckIn, val deleted: List<MealCheckIn>)

/**
 * Plan that makes the group's total [newTotalMultiplier]. The latest log takes the difference
 * (newTotal minus the others); if that would fall below [MIN_SERVING_MULTIPLIER] the logs are
 * merged instead: the latest gets the whole total and the others are deleted. Null when [logs]
 * has no log.
 */
fun planSetGroupTotal(logs: GroupDayLogs, newTotalMultiplier: Double): UpdatePlan? {
    val latest = logs.latest ?: return null
    val remainder = newTotalMultiplier - logs.others.sumOf { it.servingSize }
    return if (remainder >= MIN_SERVING_MULTIPLIER - 1e-9) {
        UpdatePlan(latest.copy(servingSize = remainder), emptyList())
    } else {
        UpdatePlan(latest.copy(servingSize = newTotalMultiplier), logs.others)
    }
}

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

/** The buttons under a row's amount wheel. */
enum class AmountAction { LOG, UPDATE, LOG_AGAIN, REMOVE }

/** Not logged: only Log. Logged: Update, Log again and Remove. */
fun amountActions(logged: Boolean): List<AmountAction> =
    if (logged) listOf(AmountAction.UPDATE, AmountAction.LOG_AGAIN, AmountAction.REMOVE) else listOf(AmountAction.LOG)

/**
 * New total multiplier for Update, or null when the wheel still shows the logged amount
 * ([loggedAmount]): nothing to write, so a rounded total (e.g. 33.3 g shown as 33) isn't changed.
 */
fun updateTargetMultiplier(wheelAmount: Double, logs: GroupDayLogs, meal: Meal): Double? =
    if (logs.count == 0 || kotlin.math.abs(wheelAmount - loggedAmount(logs.totalMultiplier, meal)) < 1e-6) null
    else amountToLogMultiplier(wheelAmount, meal)

/** Which content description the amount box uses. */
enum class AmountDescriptionKind { NOT_LOGGED, LOGGED, LOGGED_SEVERAL }

fun amountDescriptionKind(count: Int): AmountDescriptionKind = when {
    count <= 0 -> AmountDescriptionKind.NOT_LOGGED
    count == 1 -> AmountDescriptionKind.LOGGED
    else -> AmountDescriptionKind.LOGGED_SEVERAL
}

/** The ×N badge shows from two logs on. */
fun showsCountBadge(count: Int): Boolean = count >= 2
