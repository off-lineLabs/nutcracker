package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.ExerciseSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetsLogicTest {

    @Test
    fun sessionLog_isTheLatestOfTheDay_inTheRoutineOnly() {
        val logs = listOf(
            DayLog(1, exerciseId = 7, routineId = null, logDateTime = "2026-11-23 09:00:00"),
            DayLog(2, exerciseId = 7, routineId = 4, logDateTime = "2026-11-23 10:00:00"),
            DayLog(3, exerciseId = 7, routineId = 5, logDateTime = "2026-11-23 11:00:00"),
            DayLog(4, exerciseId = 8, routineId = 4, logDateTime = "2026-11-23 12:00:00")
        )
        assertEquals(3L, sessionLog(logs, 7, routineId = null)?.logId)
        assertEquals(2L, sessionLog(logs, 7, routineId = 4)?.logId)
        assertNull(sessionLog(logs, 7, routineId = 9))
        assertNull(sessionLog(logs, 99, routineId = null))
    }

    @Test
    fun checkInWithoutARoutine_countsInNoRoutine_butOutsideRoutines() {
        val logs = listOf(DayLog(1, 7, null, "2026-11-23 09:00:00"))
        val sets = mapOf(1L to listOf(ExerciseSet(logId = 1, setIndex = 0, weight = 50.0, reps = 5)))
        assertNull(sessionLog(logs, 7, routineId = 4))
        assertNull(exerciseDayTime(logs, sets, 7, 4))
        assertEquals(1L, sessionLog(logs, 7, routineId = null)?.logId)
        assertEquals("09:00", exerciseDayTime(logs, sets, 7, null))
    }

    @Test
    fun checkInUnderOneRoutine_countsInThatRoutineOnly() {
        val logs = listOf(DayLog(1, 7, 4, "2026-11-23 09:00:00"))
        assertEquals(1L, sessionLog(logs, 7, routineId = 4)?.logId)
        assertNull(sessionLog(logs, 7, routineId = 5))
        assertNull(exerciseDayTime(logs, emptyMap(), 7, 5))
    }

    @Test
    fun plannedSetCount_coversDefaultsDoneSetsAndAddedOnes() {
        assertEquals(3, plannedSetCount(3, emptyList(), 0))
        assertEquals(1, plannedSetCount(0, emptyList(), 0))
        assertEquals(5, plannedSetCount(3, listOf(0, 4), 0))
        assertEquals(4, plannedSetCount(3, listOf(0), 1))
        // Regression: an added set, then all four done, is all done (it used to plan a fifth,
        // and ticking the row's box kept adding sets)
        assertEquals(4, plannedSetCount(3, listOf(0, 1, 2, 3), 1))
        assertEquals(SetsTick.ALL, setsTick(4, plannedSetCount(3, listOf(0, 1, 2, 3), 1)))
    }

    @Test
    fun carriedSetValue_followsTheLatestEarlierChange() {
        val changes = mapOf(1 to 45.0, 3 to 50.0)
        assertEquals(40.0, carriedSetValue(0, changes, rowValue = 40.0), 0.0)
        assertEquals(45.0, carriedSetValue(1, changes, rowValue = 40.0), 0.0)
        assertEquals(45.0, carriedSetValue(2, changes, rowValue = 40.0), 0.0)
        assertEquals(50.0, carriedSetValue(4, changes, rowValue = 40.0), 0.0)
    }

    @Test
    fun setsTick_states() {
        assertEquals(SetsTick.NONE, setsTick(0, 3))
        assertEquals(SetsTick.PARTIAL, setsTick(2, 3))
        assertEquals(SetsTick.ALL, setsTick(3, 3))
        assertEquals(SetsTick.ALL, setsTick(4, 3))
    }

    @Test
    fun exerciseDayTime_firstTime_withEllipsisWhenSeveral() {
        val logs = listOf(
            DayLog(1, 7, null, "2026-11-23 10:05:00"),
            DayLog(2, 7, null, "2026-11-23 09:30:00"),
            DayLog(3, 8, null, "2026-11-23 08:00:00")
        )
        assertNull(exerciseDayTime(logs, emptyMap(), 99, null))
        assertEquals("08:00", exerciseDayTime(logs, emptyMap(), 8, null))
        assertEquals("09:30…", exerciseDayTime(logs, emptyMap(), 7, null))
    }

    @Test
    fun exerciseDayTime_setsInOneGoShareTheLogTime_tickedSetsUseTheirOwn() {
        val logs = listOf(DayLog(1, 7, null, "2026-11-23 10:00:00"))
        val together = mapOf(1L to listOf(ExerciseSet(logId = 1, setIndex = 0, weight = 50.0, reps = 5), ExerciseSet(logId = 1, setIndex = 1, weight = 50.0, reps = 5)))
        assertEquals("10:00", exerciseDayTime(logs, together, 7, null))
        val apart = mapOf(1L to listOf(
            ExerciseSet(logId = 1, setIndex = 0, weight = 50.0, reps = 5, completedAt = "2026-11-23 10:00:00"),
            ExerciseSet(logId = 1, setIndex = 1, weight = 50.0, reps = 5, completedAt = "2026-11-23 10:04:00")
        ))
        assertEquals("10:00…", exerciseDayTime(logs, apart, 7, null))
    }
}
