package com.offlinelabs.nutcracker.ui.screens.dashboard

/** Pager position of the tab highlight: current page plus the swipe fraction, clamped to the pages. */
internal fun tabHighlightPosition(currentPage: Int, offsetFraction: Float, pageCount: Int = 3): Float =
    (currentPage + offsetFraction).coerceIn(0f, (pageCount - 1).toFloat())

/** Splits a position into the lower neighbouring tab and the fraction (0..1) towards the next one. */
internal fun tabSegment(position: Float, count: Int = 3): Pair<Int, Float> {
    val p = position.coerceIn(0f, (count - 1).toFloat())
    val lower = p.toInt().coerceAtMost(count - 2)
    return lower to (p - lower)
}

/** Linearly interpolates [values] (one per tab) at [position]. */
internal fun interpolateTabValue(position: Float, values: FloatArray): Float {
    val (lower, fraction) = tabSegment(position, values.size)
    return values[lower] + (values[lower + 1] - values[lower]) * fraction
}
