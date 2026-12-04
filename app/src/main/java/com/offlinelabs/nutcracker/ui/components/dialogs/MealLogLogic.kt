package com.offlinelabs.nutcracker.ui.components.dialogs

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
