package com.offlinelabs.nutcracker.ui.components.tutorial

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TooltipPlacementTest {
    // Screen 0..1000 px, band 16..984
    private val top = 16f
    private val bottom = 984f
    private val gap = 24f

    @Test
    fun maxHeight_noTarget_isWholeBand() {
        assertEquals(968f, TooltipPlacement.maxHeight(null, null, top, bottom, gap, 100f), 0.01f)
    }

    @Test
    fun maxHeight_takesLargerSide() {
        // target 700..800: above = 700-24-16 = 660, below = 984-824 = 160
        assertEquals(660f, TooltipPlacement.maxHeight(700f, 800f, top, bottom, gap, 100f), 0.01f)
    }

    @Test
    fun maxHeight_noRoomEitherSide_usesWholeBand() {
        assertEquals(968f, TooltipPlacement.maxHeight(60f, 950f, top, bottom, gap, 100f), 0.01f)
    }

    @Test
    fun top_prefersAbove_thenBelow() {
        assertEquals(700f - 24f - 200f, TooltipPlacement.top(200f, 700f, 800f, top, bottom, gap), 0.01f)
        // too tall for above (target near the top), fits below
        assertEquals(224f, TooltipPlacement.top(300f, 100f, 200f, top, bottom, gap), 0.01f)
    }

    @Test
    fun top_neverLeavesTheBand() {
        for (h in listOf(100f, 400f, 968f)) {
            val y = TooltipPlacement.top(h, 450f, 550f, top, bottom, gap)
            assertTrue(y >= top && y + h <= bottom + 0.01f)
            val y2 = TooltipPlacement.top(h, null, null, top, bottom, gap)
            assertTrue(y2 >= top && y2 + h <= bottom + 0.01f)
        }
    }

    @Test
    fun left_isCentredOnTargetButClamped() {
        assertEquals(40f, TooltipPlacement.left(100f, 90f, 16f, 384f), 0.01f)
        assertEquals(16f, TooltipPlacement.left(100f, 0f, 16f, 384f), 0.01f)
        assertEquals(284f, TooltipPlacement.left(100f, 400f, 16f, 384f), 0.01f)
    }

    @Test
    fun back_stepsBackExceptOnFirstStep() {
        assertEquals(TutorialBack.CLOSE, tutorialBackAction(0))
        assertEquals(TutorialBack.PREVIOUS_STEP, tutorialBackAction(3))
    }

    @Test
    fun tutorialState_previousStepStopsAtFirst() {
        val s = TutorialState()
        s.startTutorial(listOf(TutorialStep("a", "A", ""), TutorialStep("b", "B", "")))
        s.nextStep()
        assertEquals(1, s.currentStepIndex)
        s.previousStep(); s.previousStep()
        assertEquals(0, s.currentStepIndex)
    }
}
