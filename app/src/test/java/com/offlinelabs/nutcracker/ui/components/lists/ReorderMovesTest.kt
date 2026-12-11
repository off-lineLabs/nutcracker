package com.offlinelabs.nutcracker.ui.components.lists

import com.offlinelabs.nutcracker.data.ListGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReorderMovesTest {

    @Test
    fun movedBy_swapsWithNeighbour() {
        assertEquals(listOf(2, 1, 3), listOf(1, 2, 3).movedBy(1, -1))
        assertEquals(listOf(1, 3, 2), listOf(1, 2, 3).movedBy(1, 1))
    }

    @Test
    fun movedBy_atEndsOrOutOfRange_isNull() {
        assertNull(listOf(1, 2, 3).movedBy(0, -1))
        assertNull(listOf(1, 2, 3).movedBy(2, 1))
        assertNull(listOf(1, 2, 3).movedBy(5, -1))
        assertNull(emptyList<Int>().movedBy(0, 1))
    }

    private fun state(): GroupedReorderState<Long> = GroupedReorderState(
        listOf(ListGroup("a", null, listOf(10L, 11L, 12L)), ListGroup("b", null, listOf(20L, 21L))),
        prefix = "t"
    ) { it }

    @Test
    fun moveBy_matchesOnePlaceDrag() {
        val drag = state()
        val a11 = drag.itemKey("a", 11L)
        val a10 = drag.itemKey("a", 10L)
        drag.move(a11, a10)
        val button = state()
        val key = button.itemKey("a", 11L)
        val order = button.moveBy(key, -1)
        assertEquals(drag.groupOrder("a"), order)
        assertEquals(listOf(11L, 10L, 12L), button.groupOrder("a"))
        // Other groups untouched
        assertEquals(listOf(20L, 21L), button.groupOrder("b"))
    }

    @Test
    fun moveBy_andCanMoveBy_respectGroupEnds() {
        val s = state()
        val first = s.itemKey("a", 10L)
        val last = s.itemKey("b", 21L)
        assertFalse(s.canMoveBy(first, -1))
        assertTrue(s.canMoveBy(first, 1))
        assertFalse(s.canMoveBy(last, 1))
        assertNull(s.moveBy(first, -1))
        assertNull(s.moveBy(last, 1))
        assertEquals(listOf(10L, 11L, 12L), s.groupOrder("a"))
    }
}
