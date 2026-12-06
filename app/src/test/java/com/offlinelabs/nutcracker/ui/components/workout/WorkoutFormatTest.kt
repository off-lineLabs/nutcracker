package com.offlinelabs.nutcracker.ui.components.workout

import com.offlinelabs.nutcracker.data.model.Gym
import com.offlinelabs.nutcracker.data.model.Routine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutFormatTest {
    @Test
    fun elapsedUnderAnHourIsMinutesAndSeconds() {
        assertEquals("00:00", formatElapsed(0))
        assertEquals("00:59", formatElapsed(59_999))
        assertEquals("12:34", formatElapsed((12 * 60 + 34) * 1000L))
        assertEquals("59:59", formatElapsed(3_599_000))
    }

    @Test
    fun elapsedFromAnHourShowsHours() {
        assertEquals("1:00:00", formatElapsed(3_600_000))
        assertEquals("2:05:09", formatElapsed((2 * 3600 + 5 * 60 + 9) * 1000L))
    }

    @Test
    fun negativeElapsedCountsAsZero() {
        assertEquals("00:00", formatElapsed(-5_000))
    }

    @Test
    fun relativeDayWording() {
        assertEquals(RelativeDay.Never, relativeDay(null))
        assertEquals(RelativeDay.Today, relativeDay(0))
        assertEquals(RelativeDay.Yesterday, relativeDay(1))
        assertEquals(RelativeDay.DaysAgo(3), relativeDay(3))
        assertEquals(RelativeDay.DaysAgo(40), relativeDay(40))
    }

    @Test
    fun routinesGroupUnderTheirGymInGymOrder() {
        val gyms = listOf(Gym(id = 1, name = "A"), Gym(id = 2, name = "B"), Gym(id = 3, name = "C"))
        val routines = listOf(
            Routine(id = 10, name = "Push", gymId = 2),
            Routine(id = 11, name = "Pull", gymId = 1),
            Routine(id = 12, name = "Legs", gymId = 2),
            Routine(id = 13, name = "Lost", gymId = 99)
        )
        val groups = groupRoutinesByGym(routines, gyms)
        assertEquals(3, groups.size)
        assertEquals(1L, groups[0].gym?.id)
        assertEquals(listOf(10L, 12L), groups[1].routines.map { it.id })
        assertNull(groups[2].gym)
        assertEquals(listOf(13L), groups[2].routines.map { it.id })
    }

    @Test
    fun noRoutinesGiveNoGroups() {
        assertEquals(emptyList<RoutineGymGroup>(), groupRoutinesByGym(emptyList(), listOf(Gym(id = 1, name = "A"))))
    }
}
