package com.offlinelabs.nutcracker.ui.components.workout

import com.offlinelabs.nutcracker.ui.components.form.FieldError
import com.offlinelabs.nutcracker.workout.WorkoutPhaseKind
import com.offlinelabs.nutcracker.workout.WorkoutRuntimeSettings
import com.offlinelabs.nutcracker.workout.WorkoutState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutScreenLogicTest {

    private fun state(phase: WorkoutPhaseKind, extra: Boolean = false) = WorkoutState(
        sessionId = 1, routineId = 1, routineName = "R", gymId = null, sessionStartedAt = 0,
        items = emptyList(), currentIndex = -1, phase = phase, phaseStartedAt = 0,
        isExtraRest = extra, settings = WorkoutRuntimeSettings(90, false)
    )

    @Test
    fun phaseCue_mapsEachPhase() {
        assertEquals(PhaseCue.ACTIVE, phaseCue(state(WorkoutPhaseKind.ACTIVE)))
        assertEquals(PhaseCue.REST, phaseCue(state(WorkoutPhaseKind.REST)))
        assertEquals(PhaseCue.EXTRA_REST, phaseCue(state(WorkoutPhaseKind.REST, extra = true)))
        assertEquals(PhaseCue.COMPLETE, phaseCue(state(WorkoutPhaseKind.COMPLETE)))
    }

    @Test
    fun millisToNextSecond_isBetween1And1000() {
        assertEquals(1000L, millisToNextSecond(5_000))
        assertEquals(1L, millisToNextSecond(5_999))
        assertEquals(250L, millisToNextSecond(1_700_000_000_750))
    }

    @Test
    fun countdown_roundsUp_andExtraRestHasAPlus() {
        assertEquals("01:30", formatCountdown(90_000))
        assertEquals("01:30", formatCountdown(89_001))
        assertEquals("00:01", formatCountdown(1))
        assertEquals("00:00", formatCountdown(0))
        assertEquals("00:00", formatCountdown(-5))
        assertEquals("+00:42", formatExtraRest(42_900))
        assertEquals("+1:00:00", formatExtraRest(3_600_000))
        assertEquals("02:00", formatRestSetting(120))
    }

    @Test
    fun restProgress_isElapsedOverPlanned() {
        assertEquals(0f, restProgress(60, 60_000), 1e-6f)
        assertEquals(0.5f, restProgress(60, 30_000), 1e-6f)
        assertEquals(1f, restProgress(60, 0), 1e-6f)
        assertEquals(0f, restProgress(60, 90_000), 1e-6f) // clock slightly behind
        assertEquals(1f, restProgress(0, 0), 1e-6f)
    }

    @Test
    fun steppers_clamp() {
        assertEquals(0, stepReps(0, -1))
        assertEquals(9, stepReps(8, 1))
        assertEquals(0.0, stepWeight(1.0, -1), 0.0)
        assertEquals(42.5, stepWeight(40.0, 1), 0.0)
        assertEquals(2.5, stepWeight(5.0, -1), 0.0)
        assertEquals(1, stepMinutes(1, -1))
        assertEquals(21, stepMinutes(20, 1))
    }

    @Test
    fun typedValues_areValidated() {
        assertEquals(10, parseWholeNumber("10", allowZero = true))
        assertEquals(0, parseWholeNumber("0", allowZero = true))
        assertNull(parseWholeNumber("0", allowZero = false))
        assertEquals(FieldError.MustBePositive, validateWholeNumber("0", allowZero = false))
        assertEquals(FieldError.InvalidNumber, validateWholeNumber("8.5", allowZero = true))
        assertEquals(FieldError.InvalidNumber, validateWholeNumber("99999", allowZero = true))
        assertEquals(FieldError.Required, validateWholeNumber("", allowZero = true))
        assertEquals(FieldError.Negative, validateWholeNumber("-3", allowZero = true))

        assertEquals(42.5, parseWeight("42,5")!!, 0.0)
        assertEquals(42.5, parseWeight("42.5")!!, 0.0)
        assertNull(parseWeight("abc"))
        assertEquals(FieldError.Negative, validateWeight("-1"))
        assertEquals(FieldError.InvalidNumber, validateWeight("100000"))
    }
}
