package com.offlinelabs.nutcracker.ui.components.tutorial

/**
 * Pure placement maths for the tutorial tooltip, in pixels. [bandTop]..[bandBottom] is the usable
 * vertical band (screen minus system bars and margins); the spotlight spans [targetTop]..[targetBottom],
 * or is null for steps without a target.
 */
internal object TooltipPlacement {

    /**
     * The tallest the tooltip may be: the larger free side of the spotlight (the content scrolls if
     * it needs more). With no target, or when neither side has [minUsable] px, the whole band.
     */
    fun maxHeight(
        targetTop: Float?,
        targetBottom: Float?,
        bandTop: Float,
        bandBottom: Float,
        spacing: Float,
        minUsable: Float
    ): Float {
        val whole = (bandBottom - bandTop).coerceAtLeast(0f)
        if (targetTop == null || targetBottom == null) return whole
        val above = targetTop - spacing - bandTop
        val below = bandBottom - (targetBottom + spacing)
        val best = maxOf(above, below)
        return if (best >= minUsable) minOf(best, whole) else whole
    }

    /** Top edge of a tooltip of measured [height]: above the spotlight if it fits, else below, else centred. */
    fun top(
        height: Float,
        targetTop: Float?,
        targetBottom: Float?,
        bandTop: Float,
        bandBottom: Float,
        spacing: Float
    ): Float {
        if (targetTop == null || targetBottom == null) {
            // Upper third, but never past the bottom of the band
            return ((bandTop + (bandBottom - bandTop) / 3f)).coerceAtMost(bandBottom - height).coerceAtLeast(bandTop)
        }
        val above = targetTop - spacing - height
        if (above >= bandTop) return above
        val below = targetBottom + spacing
        if (below + height <= bandBottom) return below
        return (bandTop + (bandBottom - bandTop - height) / 2f).coerceAtLeast(bandTop)
    }

    /** Left edge: centred on [targetCenterX] (or the screen), kept inside [minX]..[maxX]. */
    fun left(width: Float, targetCenterX: Float?, minX: Float, maxX: Float): Float {
        val centre = targetCenterX ?: ((minX + maxX) / 2f)
        val wanted = centre - width / 2f
        val upper = (maxX - width).coerceAtLeast(minX)
        return wanted.coerceIn(minX, upper)
    }
}

/** What system Back does on tutorial step [stepIndex]: step back, or close like Skip on the first. */
enum class TutorialBack { PREVIOUS_STEP, CLOSE }

fun tutorialBackAction(stepIndex: Int): TutorialBack =
    if (stepIndex > 0) TutorialBack.PREVIOUS_STEP else TutorialBack.CLOSE
