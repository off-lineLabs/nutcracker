package com.offlinelabs.nutcracker.ui.components.dialogs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GoalMacroTypingTest {
    private val start = Triple(250, 100, 65)

    @Test
    fun typedGrams_acceptDotAndComma_andRoundLikeTheDrag() {
        assertEquals(120, typedMacroGrams("120"))
        assertEquals(121, typedMacroGrams("120.6"))
        assertEquals(121, typedMacroGrams("120,6"))
        // Same function the bar's drag uses for its raw grams
        assertEquals(wholeMacroGrams(120.6), typedMacroGrams("120,6"))
    }

    @Test
    fun zeroBlankAndNegative() {
        assertEquals(0, typedMacroGrams("0"))
        assertEquals(0, typedMacroGrams(""))
        assertEquals(0, typedMacroGrams("-5"))
        assertNull(typedMacroGrams("abc"))
        assertNull(typedMacroGrams("1.2.3"))
    }

    @Test
    fun typingChangesOnlyThatMacro() {
        assertEquals(Triple(300, 100, 65), macrosAfterTyping(start, MACRO_CARBS, "300"))
        assertEquals(Triple(250, 90, 65), macrosAfterTyping(start, MACRO_PROTEIN, "90,4"))
        assertEquals(Triple(250, 100, 0), macrosAfterTyping(start, MACRO_FAT, "0"))
    }

    @Test
    fun invalidText_changesNothing() {
        assertNull(macrosAfterTyping(start, MACRO_CARBS, "x"))
    }

    @Test
    fun lockedMacro_cannotBeTyped() {
        assertNull(macrosAfterTyping(start, MACRO_FAT, "10", locked = setOf(MACRO_FAT)))
        assertEquals(Triple(300, 100, 65), macrosAfterTyping(start, MACRO_CARBS, "300", locked = setOf(MACRO_FAT)))
    }

    @Test
    fun typedMacros_giveTheSameGoalAsTheDrag() {
        // Drag stores wholeMacroGrams(raw); typing "180" must save the same value
        val dragged = Triple(wholeMacroGrams(180.2), 100, 65)
        val typed = macrosAfterTyping(start, MACRO_CARBS, "180")!!
        assertEquals(dragged, typed)
        val goal = buildUserGoal(1, "2000", typed.first, typed.second, typed.third, "30", "2300")!!
        assertEquals(180, goal.carbsGoal_g)
        assertEquals(actualKcalFromMacros(180, 100, 65, false), actualKcalFromMacros(typed.first, typed.second, typed.third, false))
    }

    @Test
    fun lockToggle_allowsAtMostTwo() {
        var locked = emptySet<String>()
        locked = toggleMacroLock(locked, MACRO_CARBS)
        locked = toggleMacroLock(locked, MACRO_FAT)
        assertEquals(setOf(MACRO_CARBS, MACRO_FAT), toggleMacroLock(locked, MACRO_PROTEIN))
        assertEquals(setOf(MACRO_FAT), toggleMacroLock(locked, MACRO_CARBS))
    }
}
