package com.offlinelabs.nutcracker.ui.components.lists

/**
 * The list with the item at [index] moved [delta] places (-1 = up, +1 = down), or null when that
 * would leave the list. The same result a drag of one place gives; used by the "Move up/down"
 * accessibility actions (WCAG 2.5.7).
 */
fun <T> List<T>.movedBy(index: Int, delta: Int): List<T>? {
    val target = index + delta
    if (index !in indices || target !in indices) return null
    return toMutableList().apply { add(target, removeAt(index)) }
}
