package com.offlinelabs.nutcracker.workout

import android.app.NotificationManager
import android.media.AudioManager
import android.os.Build
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.workout.SetPrefill
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutNotificationsTest {

    private val strings = WorkoutNotificationStrings(
        setTitle = { n, total, name -> "Set $n of $total · $name" },
        resting = { "Resting · up next: $it" },
        extraRest = "Extra rest",
        complete = "Routine complete",
        completeShort = "Done",
        reps = { "$it reps" },
        minutes = { "$it min" },
        kg = { "$it kg" },
        join = { a, b -> "$a · $b" },
        paused = "Paused"
    )

    private val t0 = 1_000_000L

    private fun item(type: ExerciseType, name: String = "Bench press", done: Int = 1) = WorkoutItem(
        exerciseId = 1, name = name, type = type, targetSets = 4,
        prefills = List(4) { SetPrefill(62.5, 8) },
        doneSets = List(done) { DoneSet(it, 8, 62.5, t0) }
    )

    private fun state(
        phase: WorkoutPhaseKind,
        type: ExerciseType = ExerciseType.STRENGTH,
        extra: Boolean = false,
        editReps: Int? = null
    ) = WorkoutState(
        sessionId = 1, routineId = 1, routineName = "Push day", gymId = null, sessionStartedAt = t0,
        items = listOf(item(type)), currentIndex = if (phase == WorkoutPhaseKind.COMPLETE) -1 else 0,
        phase = phase, phaseStartedAt = t0 + 5_000,
        restPlannedSeconds = if (phase == WorkoutPhaseKind.REST) 90 else 0,
        isExtraRest = extra, editReps = editReps,
        settings = WorkoutRuntimeSettings(90, false)
    )

    @Test
    fun activeStrengthShowsValuesAndCountsUp() {
        val c = WorkoutNotifications.content(state(WorkoutPhaseKind.ACTIVE), t0 + 8_000, strings)
        assertEquals("Set 2 of 4 · Bench press", c.title)
        assertEquals("8 reps · ${formatDecimal(62.5)} kg", c.text)
        assertEquals("Push day", c.subText)
        assertEquals(t0 + 5_000, c.chronometerWhen)
        assertFalse(c.countDown)
        assertEquals(listOf(WorkoutNotificationAction.DONE, WorkoutNotificationAction.PAUSE), c.actions)
        assertEquals(WorkoutNotificationTone.ACTIVE, c.tone)
    }

    @Test
    fun activeBodyweightShowsRepsOnly() {
        val c = WorkoutNotifications.content(state(WorkoutPhaseKind.ACTIVE, ExerciseType.BODYWEIGHT), t0, strings)
        assertEquals("8 reps", c.text)
    }

    @Test
    fun activeCardioShowsElapsedMinutes() {
        // 5 s phase start, 130 s later: 125 s elapsed -> 3 minutes
        val c = WorkoutNotifications.content(state(WorkoutPhaseKind.ACTIVE, ExerciseType.CARDIO), t0 + 130_000, strings)
        assertEquals("3 min", c.text)
        val edited = WorkoutNotifications.content(
            state(WorkoutPhaseKind.ACTIVE, ExerciseType.CARDIO, editReps = 20), t0 + 130_000, strings
        )
        assertEquals("20 min", edited.text)
    }

    @Test
    fun restCountsDownToRestOverWithStartAndPlus15() {
        val s = state(WorkoutPhaseKind.REST)
        val c = WorkoutNotifications.content(s, t0 + 10_000, strings)
        assertEquals("Resting · up next: Set 2 of 4 · Bench press", c.title)
        assertEquals("8 reps · ${formatDecimal(62.5)} kg", c.text)
        assertEquals(s.restOverAt, c.chronometerWhen)
        assertEquals(t0 + 5_000 + 90_000, c.chronometerWhen)
        assertTrue(c.countDown)
        assertEquals(
            listOf(WorkoutNotificationAction.START, WorkoutNotificationAction.ADD_15, WorkoutNotificationAction.PAUSE),
            c.actions
        )
        assertEquals(WorkoutNotificationTone.REST, c.tone)
    }

    @Test
    fun extraRestCountsUpFromRestOver() {
        val s = state(WorkoutPhaseKind.REST, extra = true)
        val c = WorkoutNotifications.content(s, t0 + 200_000, strings)
        assertEquals("Extra rest", c.title)
        assertEquals(s.restOverAt, c.chronometerWhen)
        assertFalse(c.countDown)
        assertEquals(listOf(WorkoutNotificationAction.START, WorkoutNotificationAction.PAUSE), c.actions)
        assertEquals(WorkoutNotificationTone.EXTRA_REST, c.tone)
    }

    @Test
    fun pausedHasNoChronometer_saysPaused_andOffersResume() {
        val rest = state(WorkoutPhaseKind.REST).copy(pausedAt = t0 + 20_000)
        val c = WorkoutNotifications.content(rest, t0 + 500_000, strings)
        assertEquals("Paused", c.title)
        assertEquals("Resting · up next: Set 2 of 4 · Bench press", c.text)
        assertNull(c.chronometerWhen)
        assertEquals(listOf(WorkoutNotificationAction.RESUME), c.actions)
        assertEquals(WorkoutNotificationTone.PAUSED, c.tone)
        assertEquals("Paused", c.criticalText)

        val active = WorkoutNotifications.content(state(WorkoutPhaseKind.ACTIVE).copy(pausedAt = t0 + 8_000), t0 + 99_000, strings)
        assertEquals("Set 2 of 4 · Bench press · 8 reps · ${formatDecimal(62.5)} kg", active.text)
        assertNull(active.chronometerWhen)

        val complete = WorkoutNotifications.content(state(WorkoutPhaseKind.COMPLETE).copy(pausedAt = t0), t0, strings)
        assertEquals("Routine complete", complete.text)
        assertEquals(listOf(WorkoutNotificationAction.RESUME), complete.actions)
    }

    @Test
    fun activeChronometerSkipsFinishedPauses() {
        val s = state(WorkoutPhaseKind.ACTIVE).copy(phasePausedMillis = 30_000)
        assertEquals(t0 + 35_000, WorkoutNotifications.content(s, t0 + 60_000, strings).chronometerWhen)
        val rest = state(WorkoutPhaseKind.REST).copy(phasePausedMillis = 30_000)
        assertEquals(t0 + 5_000 + 30_000 + 90_000, WorkoutNotifications.content(rest, t0 + 60_000, strings).chronometerWhen)
    }

    @Test
    fun completeHasNoChronometerOrActions() {
        val c = WorkoutNotifications.content(state(WorkoutPhaseKind.COMPLETE), t0, strings)
        assertEquals("Routine complete", c.title)
        assertNull(c.chronometerWhen)
        assertNull(c.text)
        assertTrue(c.actions.isEmpty())
        assertEquals("Push day", c.subText)
    }

    @Test
    fun soundOnlyWithSettingNormalRingerAndNoDnd() {
        val normal = AudioManager.RINGER_MODE_NORMAL
        val all = NotificationManager.INTERRUPTION_FILTER_ALL
        assertTrue(WorkoutAlerts.shouldPlaySound(normal, all, true))
        assertFalse(WorkoutAlerts.shouldPlaySound(normal, all, false))
        assertFalse(WorkoutAlerts.shouldPlaySound(AudioManager.RINGER_MODE_SILENT, all, true))
        assertFalse(WorkoutAlerts.shouldPlaySound(AudioManager.RINGER_MODE_VIBRATE, all, true))
        assertFalse(WorkoutAlerts.shouldPlaySound(normal, NotificationManager.INTERRUPTION_FILTER_NONE, true))
        assertFalse(WorkoutAlerts.shouldPlaySound(normal, NotificationManager.INTERRUPTION_FILTER_PRIORITY, true))
        assertFalse(WorkoutAlerts.shouldPlaySound(normal, NotificationManager.INTERRUPTION_FILTER_ALARMS, true))
        assertTrue(WorkoutAlerts.shouldPlaySound(normal, NotificationManager.INTERRUPTION_FILTER_UNKNOWN, true))
    }

    @Test
    fun headphonesBeepEvenInSilentOrDndButNotWithSettingOff() {
        val silent = AudioManager.RINGER_MODE_SILENT
        val none = NotificationManager.INTERRUPTION_FILTER_NONE
        assertTrue(WorkoutAlerts.shouldPlaySound(silent, none, true, headphones = true))
        assertTrue(WorkoutAlerts.shouldPlaySound(AudioManager.RINGER_MODE_VIBRATE, NotificationManager.INTERRUPTION_FILTER_ALL, true, headphones = true))
        assertFalse(WorkoutAlerts.shouldPlaySound(AudioManager.RINGER_MODE_NORMAL, NotificationManager.INTERRUPTION_FILTER_ALL, false, headphones = true))
    }

    @Test
    fun beepPcmStartsSilentThenHasTwoBeeps() {
        val rate = 8000
        val pcm = WorkoutAlerts.beepPcm(rate)
        val lead = rate * WorkoutAlerts.BEEP_LEAD_SILENCE_MS / 1000
        val tone = rate * WorkoutAlerts.BEEP_TONE_MS / 1000
        val gap = rate * WorkoutAlerts.BEEP_GAP_MS / 1000
        assertEquals(lead + tone + gap + tone, pcm.size)
        assertTrue((0 until lead).all { pcm[it].toInt() == 0 })
        assertTrue((lead until lead + tone).any { pcm[it] > 10000 })
        assertTrue((lead + tone until lead + tone + gap).all { pcm[it].toInt() == 0 })
        assertTrue((lead + tone + gap until pcm.size).any { pcm[it] > 10000 })
    }

    @Test
    fun swappedExercise_showsTheStandInsName_andItsCarriedOverWeight() {
        val standIn = item(ExerciseType.STRENGTH, name = "Dips").copy(
            exerciseId = 5, slotExerciseId = 1, slotName = "Bench press",
            doneSets = listOf(DoneSet(0, 8, 70.0, t0))
        )
        val s = state(WorkoutPhaseKind.ACTIVE).copy(items = listOf(standIn))
        val c = WorkoutNotifications.content(s, t0 + 8_000, strings)
        assertEquals("Set 2 of 4 · Dips", c.title)
        assertEquals("8 reps · ${formatDecimal(70.0)} kg", c.text)
    }

    @Test
    fun notificationPermissionAskedOnceOnApi33Plus() {
        val t = Build.VERSION_CODES.TIRAMISU
        assertTrue(shouldRequestNotificationPermission(t, granted = false, alreadyAsked = false))
        assertFalse(shouldRequestNotificationPermission(t, granted = true, alreadyAsked = false))
        assertFalse(shouldRequestNotificationPermission(t, granted = false, alreadyAsked = true))
        assertFalse(shouldRequestNotificationPermission(t - 1, granted = false, alreadyAsked = false))
    }
}
