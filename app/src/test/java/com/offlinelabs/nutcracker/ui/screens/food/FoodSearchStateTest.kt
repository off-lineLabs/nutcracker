package com.offlinelabs.nutcracker.ui.screens.food

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSearchStateTest {
    private fun rotate(state: FoodSearchState): FoodSearchState {
        val saved = with(FoodSearchState.Saver) { SaverScope { true }.save(state) }!!
        return FoodSearchState.Saver.restore(saved)!!
    }

    private fun typed(text: String) = FoodSearchState().apply { onQueryChange(text) }

    @Test fun typingSubmitsNothing() {
        val state = typed("leche entera")
        assertNull(state.submittedQuery)
        assertFalse(state.needsRequest)
    }

    @Test fun shortQueriesAreNotSubmitted() = assertFalse(typed("ab").submit("ab"))

    @Test fun pressingSearchAgainWhileLoadingDoesNothing() {
        val state = typed("leche")
        state.submit("leche")
        state.submit("Leche ")
        assertEquals(1, state.submitId)
        state.submit("pan integral")
        assertEquals(2, state.submitId)
    }

    @Test fun editingKeepsTheSubmittedQueryAndClearingDropsIt() {
        val state = typed("leche")
        state.submit("leche")
        state.onQueryChange("lech")
        assertEquals("leche", state.submittedQuery)
        state.onQueryChange("")
        assertNull(state.submittedQuery)
        assertFalse(state.isLoading)
    }

    @Test fun rotationKeepsTheSearchAndOnlyARunningOneAsksAgain() {
        val state = typed("leche")
        state.submit("leche")
        assertTrue(rotate(state).needsRequest)
        state.needsRequest = false // the answer arrived
        val restored = rotate(state)
        assertEquals("leche", restored.submittedQuery)
        assertFalse(restored.needsRequest)
        assertFalse(restored.isLoading)
    }

    @Test fun countdownRoundsUp() {
        assertEquals(4, countdownSeconds(4_000))
        assertEquals(1, countdownSeconds(1))
        assertEquals(0, countdownSeconds(0))
    }
}
