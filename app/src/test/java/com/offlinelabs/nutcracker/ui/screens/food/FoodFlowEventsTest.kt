package com.offlinelabs.nutcracker.ui.screens.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FoodFlowEventsTest {
    @Test
    fun eventsComeOutOldestFirst() {
        val events = FoodFlowEvents()
        events.post(FoodFlowEvent.Message("a"))
        events.post(FoodFlowEvent.CheckInLogged("b"))
        assertEquals(2, events.size)
        assertEquals(FoodFlowEvent.Message("a"), events.poll())
        assertEquals(FoodFlowEvent.CheckInLogged("b"), events.poll())
        assertNull(events.poll())
        assertEquals(0, events.size)
    }

    @Test
    fun pollWithFilterLeavesOtherEventsForTheDashboard() {
        val events = FoodFlowEvents()
        events.post(FoodFlowEvent.CheckInLogged("logged"))
        events.post(FoodFlowEvent.Message("saved"))
        assertEquals(FoodFlowEvent.Message("saved"), events.poll { it is FoodFlowEvent.Message })
        assertNull(events.poll { it is FoodFlowEvent.Message })
        assertEquals(FoodFlowEvent.CheckInLogged("logged"), events.poll())
    }
}
