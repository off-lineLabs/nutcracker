package com.offlinelabs.nutcracker.data.workout

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.model.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class WorkoutLogicTest {

    private val today = LocalDate.of(2026, 12, 10)

    private fun fresh(daysAgo: Long) =
        routineFreshness("${today.minusDays(daysAgo)} 18:30:00", today)

    @Test
    fun freshness_levelsAtBoundaries() {
        assertEquals(FreshnessLevel.TODAY, fresh(0).level)
        assertEquals(FreshnessLevel.RECENT, fresh(1).level)
        assertEquals(FreshnessLevel.RECENT, fresh(2).level)
        assertEquals(FreshnessLevel.DUE, fresh(3).level)
        assertEquals(FreshnessLevel.DUE, fresh(6).level)
        assertEquals(FreshnessLevel.OVERDUE, fresh(7).level)
        assertEquals(FreshnessLevel.OVERDUE, fresh(30).level)
    }

    @Test
    fun freshness_daysAndRing() {
        assertEquals(0, fresh(0).daysSince)
        assertEquals(0f, fresh(0).ringFraction, 0f)
        assertEquals(3 / 7f, fresh(3).ringFraction, 0.0001f)
        assertEquals(1f, fresh(7).ringFraction, 0f)
        assertEquals(30, fresh(30).daysSince)
        assertEquals(1f, fresh(30).ringFraction, 0f)
    }

    @Test
    fun freshness_nullAndGarbageAreNever() {
        for (value in listOf(null, "", "garbage", "2026-13-45 10:00:00")) {
            val f = routineFreshness(value, today)
            assertNull(f.daysSince)
            assertEquals(FreshnessLevel.NEVER, f.level)
            assertEquals(1f, f.ringFraction, 0f)
        }
    }

    @Test
    fun freshness_futureCountsAsToday() {
        val f = routineFreshness("2027-01-01 10:00:00", today)
        assertEquals(0, f.daysSince)
        assertEquals(FreshnessLevel.TODAY, f.level)
        assertEquals(0f, f.ringFraction, 0f)
    }

    private val bench = Exercise(id = 1, name = "Bench", defaultWeight = 40.0, defaultReps = 10, defaultSets = 3)

    private fun set(index: Int, weight: Double, reps: Int) =
        ExerciseSet(logId = 1, setIndex = index, weight = weight, reps = reps)

    @Test
    fun prefill_sameIndex() {
        val last = listOf(set(0, 50.0, 8), set(1, 55.0, 6))
        assertEquals(SetPrefill(55.0, 6), prefillForSet(1, last, bench))
        assertEquals(SetPrefill(50.0, 8), prefillForSet(0, last, bench))
    }

    @Test
    fun prefill_indexPastLastSet_usesLastSet() {
        val last = listOf(set(1, 55.0, 6), set(0, 50.0, 8))
        assertEquals(SetPrefill(55.0, 6), prefillForSet(4, last, bench))
    }

    @Test
    fun prefill_emptyHistory_usesDefaults() {
        assertEquals(SetPrefill(40.0, 10), prefillForSet(0, emptyList(), bench))
    }

    @Test
    fun targetSetCount_cases() {
        assertEquals(3, targetSetCount(emptyList(), bench))
        assertEquals(1, targetSetCount(emptyList(), bench.copy(defaultSets = 0)))
        assertEquals(4, targetSetCount(List(4) { set(it, 1.0, 1) }, bench))
        assertEquals(3, targetSetCount(List(2) { set(it, 1.0, 1) }, bench))
    }

    @Test
    fun targetSetCount_cardioIsOne() {
        val run = Exercise(id = 2, name = "Run", category = "cardio", defaultSets = 3, defaultReps = 20)
        assertEquals(1, targetSetCount(List(3) { set(it, 0.0, 20) }, run))
        assertEquals(1, targetSetCount(emptyList(), run))
    }

    @Test
    fun settingsDefaultsAndClamps() {
        assertEquals(90, WorkoutSettingsDefaults.REST_SECONDS)
        assertEquals(false, WorkoutSettingsDefaults.AUTO_START)
        assertEquals(true, WorkoutSettingsDefaults.SOUND)
        assertEquals(true, WorkoutSettingsDefaults.VIBRATE)
        assertEquals(true, WorkoutSettingsDefaults.KEEP_SCREEN_ON)
        assertEquals(2, WorkoutSettingsDefaults.TEMPO_SECONDS)
        assertEquals(5, WorkoutSettingsDefaults.clampRest(0))
        assertEquals(5, WorkoutSettingsDefaults.clampRest(-10))
        assertEquals(90, WorkoutSettingsDefaults.clampRest(90))
        assertEquals(3600, WorkoutSettingsDefaults.clampRest(99999))
        assertEquals(1, WorkoutSettingsDefaults.clampTempo(0))
        assertEquals(10, WorkoutSettingsDefaults.clampTempo(11))
        assertEquals(4, WorkoutSettingsDefaults.clampTempo(4))
    }

    @Test
    fun skippedIds_encodeDecode() {
        assertEquals("", WorkoutSession.encodeSkippedIds(emptyList()))
        assertEquals(emptyList<Long>(), WorkoutSession.decodeSkippedIds(""))
        assertEquals("3,7", WorkoutSession.encodeSkippedIds(listOf(3L, 7L, 3L)))
        assertEquals(listOf(3L, 7L), WorkoutSession.decodeSkippedIds("3,7"))
        assertEquals(listOf(3L, 7L), WorkoutSession.decodeSkippedIds(" 3, x,7,"))
        val s = WorkoutSession(routineId = 1, startedAt = 0, skippedExerciseIds = "5,6")
        assertEquals(listOf(5L, 6L), s.skippedIds())
    }

    @Test
    fun phase_durationAndExtraRest() {
        val rest = WorkoutPhase(sessionId = 1, type = WorkoutPhase.TYPE_REST, startedAt = 1_000, endedAt = 121_000, plannedSeconds = 90)
        assertEquals(120_000L, rest.durationMillis(999_999))
        assertEquals(30_000L, rest.extraRestMillis(999_999))
        val short = rest.copy(endedAt = 31_000)
        assertEquals(0L, short.extraRestMillis(0))
        val open = rest.copy(endedAt = null)
        assertEquals(10_000L, open.durationMillis(11_000))
        val active = WorkoutPhase(sessionId = 1, type = WorkoutPhase.TYPE_ACTIVE, startedAt = 0, endedAt = 5_000)
        assertEquals(0L, active.extraRestMillis(0))
    }
}
