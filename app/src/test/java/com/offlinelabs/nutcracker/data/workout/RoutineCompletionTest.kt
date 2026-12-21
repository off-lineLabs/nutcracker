package com.offlinelabs.nutcracker.data.workout

import com.offlinelabs.nutcracker.data.dao.RoutineDayCompletion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineCompletionTest {

    private fun day(routine: Long, date: String, done: Int, size: Int, time: String = "09:00:00") =
        RoutineDayCompletion(routine, "R$routine", 1, "Gym", null, date, done, size, "$date $time")

    @Test
    fun threshold_exactlyHalf_oddSizes_sizeZero() {
        assertTrue(isRoutineDone(5, 10))
        assertFalse(isRoutineDone(4, 10))
        assertTrue(isRoutineDone(2, 3))
        assertFalse(isRoutineDone(1, 3))
        assertTrue(isRoutineDone(1, 1))
        assertFalse(isRoutineDone(0, 0))
        assertFalse(isRoutineDone(3, 0))
    }

    @Test
    fun strayTick_doesNotWinBannerNorToday() {
        val days = listOf(day(1, "2026-12-20", 10, 10, "09:00:00"), day(2, "2026-12-20", 1, 8, "10:00:00"))
        assertEquals(1L, lastWorkoutOfDays(days)!!.routineId)
        val last = routineLastDoneCheckIns(days)
        assertEquals(listOf(1L), last.map { it.routineId })
    }

    @Test
    fun routineNeverReachingHalf_hasNoLastDone_butFallsBackToEarlierQualifyingDay() {
        val days = listOf(day(2, "2026-12-10", 4, 8), day(2, "2026-12-20", 1, 8), day(3, "2026-12-19", 1, 8))
        val last = routineLastDoneCheckIns(days).associate { it.routineId to it.lastCheckIn }
        assertEquals("2026-12-10 09:00:00", last[2L])
        assertNull(last[3L])
    }

    @Test
    fun banner_ties_moreSlotsThenLaterTime() {
        val a = day(1, "2026-12-20", 2, 4, "08:00:00")
        val b = day(2, "2026-12-20", 4, 8, "07:00:00")
        assertEquals(2L, lastWorkoutOfDays(listOf(a, b))!!.routineId) // same share, more slots
        val c = day(3, "2026-12-20", 4, 8, "12:00:00")
        assertEquals(3L, lastWorkoutOfDays(listOf(b, c))!!.routineId) // same slots, later time
        assertEquals("2026-12-20 12:00:00", lastWorkoutOfDays(listOf(b, c))!!.logDateTime)
    }

    @Test
    fun banner_latestDayWins_evenIfEarlierWasMoreComplete() {
        val days = listOf(day(1, "2026-12-18", 10, 10), day(2, "2026-12-19", 1, 8))
        assertEquals(2L, lastWorkoutOfDays(days)!!.routineId)
    }

    @Test
    fun banner_ignoresEmptyRoutines_andEmptyInput() {
        assertNull(lastWorkoutOfDays(emptyList()))
        assertNull(lastWorkoutOfDays(listOf(day(1, "2026-12-20", 0, 0))))
        assertEquals(2L, lastWorkoutOfDays(listOf(day(1, "2026-12-20", 3, 0), day(2, "2026-12-20", 1, 8)))!!.routineId)
    }

    @Test
    fun lastDone_picksLatestQualifyingDay() {
        val days = listOf(day(1, "2026-12-01", 5, 10, "08:00:00"), day(1, "2026-12-05", 9, 10, "18:30:00"))
        assertEquals("2026-12-05 18:30:00", routineLastDoneCheckIns(days).single().lastCheckIn)
    }
}
