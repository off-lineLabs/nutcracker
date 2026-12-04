package com.offlinelabs.nutcracker.data

import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.repair.LegacyRecipeRepair

/** Name and brand compared ignoring case and surrounding spaces. */
private fun foodKey(meal: Meal): Pair<String, String> =
    meal.name.trim().lowercase() to (meal.brand ?: "").trim().lowercase()

/**
 * The hidden foods the Food tab's "Hidden" group offers to restore.
 *
 * - Recipe snapshots are never listed: meals that a recipe check-in points at ([snapshotIds]) or
 *   whose own notes are the "recipe:<id>" link.
 * - A hidden food with the same name and brand as a visible one is left out: it is already listed.
 * - Duplicates (each "just check in" makes a new hidden row) are merged, keeping the newest (highest id).
 * - Sorted by [nameComparator].
 */
fun hiddenFoodsToShow(
    hidden: List<Meal>,
    visible: List<Meal>,
    snapshotIds: Set<Long>,
    nameComparator: Comparator<String> = String.CASE_INSENSITIVE_ORDER
): List<Meal> {
    val visibleKeys = visible.mapTo(HashSet()) { foodKey(it) }
    return hidden
        .filter { !it.isVisible }
        .filter { it.id !in snapshotIds && LegacyRecipeRepair.parseRecipeId(it.notes) == null }
        .filter { foodKey(it) !in visibleKeys }
        .groupBy { foodKey(it) }
        .values
        .map { duplicates -> duplicates.maxBy { it.id } }
        .sortedWith(compareBy(nameComparator) { it.name.trim() })
}
