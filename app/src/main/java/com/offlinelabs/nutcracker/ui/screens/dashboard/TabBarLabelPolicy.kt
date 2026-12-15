package com.offlinelabs.nutcracker.ui.screens.dashboard

/**
 * When the bottom tab bar shows its labels. The bar is icon-only by default; the labels appear
 * while the pager is moving, for a short time after a tab tap or page change, and for the whole
 * tutorial.
 */
object TabBarLabelPolicy {
    /** How long the labels stay after the last tap or page change settled. */
    const val RETRACT_DELAY_MS = 1500L

    /** Whether the labels are shown right now. */
    fun labelsVisible(tutorialActive: Boolean, pagerScrolling: Boolean, pulse: Boolean): Boolean =
        tutorialActive || pagerScrolling || pulse

    /** A tap or a moving pager (re)opens the pulse; it stays open until the retract timer ends. */
    fun pulseAfterEvent(pagerScrolling: Boolean, pulse: Boolean, tapped: Boolean): Boolean =
        pulse || pagerScrolling || tapped

    /** The retract timer runs only when the pulse is open and the pager is at rest. */
    fun shouldRunRetractTimer(pagerScrolling: Boolean, pulse: Boolean): Boolean =
        pulse && !pagerScrolling
}
