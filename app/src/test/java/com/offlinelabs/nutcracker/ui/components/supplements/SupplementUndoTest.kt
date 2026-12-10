package com.offlinelabs.nutcracker.ui.components.supplements

import com.offlinelabs.nutcracker.data.model.PillCheckIn
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class SupplementUndoTest {
    private val ts = LocalDateTime.of(2026, 1, 5, 8, 30)
    private val other = PillCheckIn(id = 9, pillId = 2, timestamp = ts)

    @Test
    fun undoOfMarkingTaken_restoresNotTaken() {
        val before = mapOf(2L to other)
        val taken = PillCheckIn(pillId = 1, timestamp = ts)
        val after = SupplementLogic.checkInsAfterToggle(before, 1L, taken)
        assertEquals(2, after.size)
        assertEquals(before, SupplementLogic.checkInsAfterUndo(after, 1L, null))
    }

    @Test
    fun undoOfMarkingNotTaken_restoresTheExactCheckIn() {
        val original = PillCheckIn(id = 5, pillId = 1, timestamp = ts)
        val before = mapOf(1L to original, 2L to other)
        val after = SupplementLogic.checkInsAfterToggle(before, 1L, null)
        assertEquals(mapOf(2L to other), after)
        assertEquals(before, SupplementLogic.checkInsAfterUndo(after, 1L, original))
    }
}
