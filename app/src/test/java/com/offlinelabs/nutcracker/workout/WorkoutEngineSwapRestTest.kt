package com.offlinelabs.nutcracker.workout

import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.WorkoutPhase
import com.offlinelabs.nutcracker.data.workout.SetPrefill
import com.offlinelabs.nutcracker.workout.WorkoutEffect.CheckInSet
import com.offlinelabs.nutcracker.workout.WorkoutEffect.ClosePhase
import com.offlinelabs.nutcracker.workout.WorkoutEffect.OpenPhase
import com.offlinelabs.nutcracker.workout.WorkoutEffect.PersistRestSeconds
import com.offlinelabs.nutcracker.workout.WorkoutEffect.ScheduleRestTimeout
import com.offlinelabs.nutcracker.workout.WorkoutEffect.UpdateRestPlanned
import com.offlinelabs.nutcracker.workout.WorkoutEffect.UpdateSession
import com.offlinelabs.nutcracker.workout.WorkoutEffect.UpdateSwaps
import com.offlinelabs.nutcracker.workout.WorkoutEvent.AdjustRest
import com.offlinelabs.nutcracker.workout.WorkoutEvent.Done
import com.offlinelabs.nutcracker.workout.WorkoutEvent.EditCurrent
import com.offlinelabs.nutcracker.workout.WorkoutEvent.EditLastDone
import com.offlinelabs.nutcracker.workout.WorkoutEvent.Pause
import com.offlinelabs.nutcracker.workout.WorkoutEvent.ReplaceCurrent
import com.offlinelabs.nutcracker.workout.WorkoutEvent.SetRest
import com.offlinelabs.nutcracker.workout.WorkoutEvent.StartNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Per-exercise rest, weight carry-over and session swaps (2.3.1) in the pure engine. */
class WorkoutEngineSwapRestTest {

    private val t0 = 1_700_000_000_000L
    private fun sec(s: Long) = t0 + s * 1000

    private fun item(
        id: Long,
        type: ExerciseType = ExerciseType.STRENGTH,
        target: Int = 3,
        prefills: List<SetPrefill> = List(target) { SetPrefill(50.0, 8) },
        rest: Int? = null,
        slotAlternativeId: Long? = null
    ) = WorkoutItem(
        id, "Ex $id", type, kcalPerUnit = 5.0, targetSets = target, prefills = prefills,
        restSeconds = rest, slotAlternativeId = slotAlternativeId, slotAlternativeName = slotAlternativeId?.let { "Ex $it" }
    )

    private fun begin(vararg items: WorkoutItem, rest: Int = 90): WorkoutState {
        val base = WorkoutState(
            sessionId = 1, routineId = 10, routineName = "Push", gymId = null, sessionStartedAt = t0,
            items = withSessionAlternatives(items.toList()), currentIndex = -1, phase = WorkoutPhaseKind.COMPLETE,
            phaseStartedAt = t0, settings = WorkoutRuntimeSettings(rest, false)
        )
        return WorkoutEngine.begin(base, t0).state
    }

    private fun WorkoutState.on(event: WorkoutEvent, now: Long) = WorkoutEngine.reduce(this, event, now)

    // ----- Per-exercise rest -----

    @Test
    fun ownRest_drivesEveryRestOfTheExercise_includingTheOneAfterItsLastSet() {
        var s = begin(item(1, target = 2, rest = 60), item(2, target = 2))
        val first = s.on(Done, sec(10))
        assertEquals(60, first.state.restPlannedSeconds)
        assertTrue(first.state.ownRest)
        assertTrue(OpenPhase(WorkoutPhase.TYPE_REST, 1, 1, sec(10), 60) in first.effects)
        assertTrue(ScheduleRestTimeout(sec(70)) in first.effects)
        s = first.state.on(StartNow, sec(30)).state
        assertFalse(s.ownRest)
        // The last set of exercise 1: the rest before exercise 2 is still exercise 1's
        val last = s.on(Done, sec(40))
        assertEquals(1, last.state.currentIndex)
        assertEquals(60, last.state.restPlannedSeconds)
        assertTrue(OpenPhase(WorkoutPhase.TYPE_REST, 2, 0, sec(40), 60) in last.effects)
        // Exercise 2 has none: the global setting
        s = last.state.on(StartNow, sec(50)).state
        val global = s.on(Done, sec(60)).state
        assertEquals(90, global.restPlannedSeconds)
        assertFalse(global.ownRest)
    }

    @Test
    fun ownRest_chipsChangeOnlyTheRunningRest_andNeverTheGlobalSetting() {
        val s = begin(item(1, rest = 60), item(2))
        // ACTIVE on an exercise with its own rest: nothing to change, the setting stays
        assertTrue(s.usesOwnRest)
        assertEquals(60, s.shownRestSeconds)
        assertEquals(Transition(s), s.on(AdjustRest(15), sec(1)))
        assertEquals(Transition(s), s.on(SetRest(30), sec(1)))

        val rest = s.on(Done, sec(10)).state
        val adjusted = rest.on(AdjustRest(15), sec(20))
        assertEquals(75, adjusted.state.restPlannedSeconds)
        assertEquals(90, adjusted.state.settings.restSeconds)
        assertTrue(adjusted.effects.none { it is PersistRestSeconds })
        assertEquals(listOf(UpdateRestPlanned(75), ScheduleRestTimeout(sec(85))), adjusted.effects)
        val set = adjusted.state.on(SetRest(30), sec(21))
        assertEquals(30, set.state.restPlannedSeconds)
        assertEquals(90, set.state.settings.restSeconds)
        assertTrue(set.effects.none { it is PersistRestSeconds })
        assertEquals(30, set.state.shownRestSeconds)
    }

    @Test
    fun withoutOwnRest_chipsKeepChangingAndPersistingTheGlobalSetting() {
        val s = begin(item(1), item(2, rest = 60))
        assertFalse(s.usesOwnRest)
        val active = s.on(AdjustRest(15), sec(1))
        assertEquals(listOf(PersistRestSeconds(105)), active.effects)
        val rest = active.state.on(Done, sec(10))
        assertEquals(105, rest.state.restPlannedSeconds)
        val adjusted = rest.state.on(AdjustRest(-15), sec(20))
        assertTrue(PersistRestSeconds(90) in adjusted.effects)
        assertEquals(90, adjusted.state.settings.restSeconds)
    }

    // ----- Weight carry-over -----

    @Test
    fun nextSetWeight_isTheLastDoneSetsWeight_upOrDown_andRepsKeepTheirPrefill() {
        val prefills = listOf(SetPrefill(50.0, 8), SetPrefill(55.0, 6), SetPrefill(60.0, 4), SetPrefill(60.0, 4))
        var s = begin(item(1, target = 4, prefills = prefills))
        s = s.on(EditCurrent(null, 62.5), sec(1)).state
        s = s.on(Done, sec(10)).state.on(StartNow, sec(20)).state
        assertEquals(62.5, s.currentWeight, 0.0) // up
        assertEquals(6, s.currentReps)
        s = s.on(EditCurrent(null, 45.0), sec(21)).state
        s = s.on(Done, sec(30)).state.on(StartNow, sec(40)).state
        assertEquals(45.0, s.currentWeight, 0.0) // down
        assertEquals(4, s.currentReps)
        // The shown value is what Done checks in
        val tr = s.on(Done, sec(50))
        assertEquals(CheckInSet(1, 2, 4, 45.0, sec(50)), tr.effects[0])
    }

    @Test
    fun nextSetWeight_followsAnEditOfTheLastDoneSet() {
        var s = begin(item(1)).on(Done, sec(10)).state
        assertEquals(50.0, s.currentWeight, 0.0)
        s = s.on(EditLastDone(null, 57.5), sec(15)).state
        assertEquals(57.5, s.currentWeight, 0.0)
        s = s.on(WorkoutEvent.AdjustLastDone(0, -2.5), sec(16)).state
        assertEquals(55.0, s.currentWeight, 0.0)
        s = s.on(StartNow, sec(20)).state
        assertEquals(55.0, (s.on(Done, sec(30)).effects[0] as CheckInSet).weight, 0.0)
    }

    @Test
    fun carryOver_onlyForStrength_andAnEditWins() {
        val body = begin(item(1, type = ExerciseType.BODYWEIGHT, prefills = List(3) { SetPrefill(0.0, 15) }))
        assertEquals(0.0, body.on(Done, sec(10)).state.currentWeight, 0.0)
        val s = begin(item(1)).on(Done, sec(10)).state.on(EditCurrent(null, 70.0), sec(11)).state
        assertEquals(70.0, s.currentWeight, 0.0)
    }

    // ----- Swaps -----

    @Test
    fun replaceCurrent_inActive_startsANewSetOfTheNewExercise_inTheSameSlot() {
        val s = begin(item(1), item(2)).on(EditCurrent(5, 70.0), sec(1)).state
        val tr = s.on(ReplaceCurrent(item(5)), sec(20))
        val st = tr.state
        val swapped = st.items[0]
        assertEquals(5L, swapped.exerciseId)
        assertEquals(1L, swapped.slotExerciseId)
        assertEquals("Ex 1", swapped.slotName)
        assertEquals("Ex 5", swapped.name)
        assertTrue(swapped.isSwapped)
        assertEquals(mapOf(1L to 5L), st.swaps)
        assertNull(st.editReps)
        assertNull(st.editWeight)
        assertEquals(sec(20), st.phaseStartedAt)
        assertEquals(
            listOf(
                UpdateSwaps(mapOf(1L to 5L)),
                ClosePhase(WorkoutPhase.END_SWAP, sec(20)),
                OpenPhase(WorkoutPhase.TYPE_ACTIVE, 5, 0, sec(20))
            ),
            tr.effects
        )
        // Done checks the new exercise in, in slot 1
        val done = st.on(Done, sec(40))
        assertEquals(CheckInSet(5, 0, 8, 50.0, sec(40), slotExerciseId = 1), done.effects[0])
        assertEquals(DoneRef(1, 0, 5), done.state.lastDone)
        assertEquals(5L, done.state.lastDoneSet!!.item.exerciseId)

        // Swap back: the slot's own exercise again
        val back = done.state.on(StartNow, sec(50)).state.on(ReplaceCurrent(item(1)), sec(60))
        assertFalse(back.state.items[0].isSwapped)
        assertEquals(UpdateSwaps(emptyMap()), back.effects[0])
        assertTrue(back.state.swaps.isEmpty())
    }

    @Test
    fun replaceCurrent_inRest_letsTheRestGoOn_andTheNextSetIsTheNewExercise() {
        val rest = begin(item(1), item(2)).on(Done, sec(10)).state
        val tr = rest.on(ReplaceCurrent(item(5)), sec(20))
        assertEquals(listOf(UpdateSwaps(mapOf(1L to 5L))), tr.effects)
        assertEquals(WorkoutPhaseKind.REST, tr.state.phase)
        assertEquals(rest.restOverAt, tr.state.restOverAt)
        // The done set was exercise 1's: no longer editable here
        assertNull(tr.state.lastDoneSet)
        val active = tr.state.on(StartNow, sec(30))
        assertTrue(OpenPhase(WorkoutPhase.TYPE_ACTIVE, 5, 0, sec(30)) in active.effects)
        assertEquals("Ex 5", active.state.currentItem!!.name)
        assertEquals(WorkoutPhaseKind.ACTIVE, rest.on(ReplaceCurrent(item(1)), sec(20)).state.on(StartNow, sec(30)).state.phase)
    }

    @Test
    fun replaceCurrent_isIgnored_forAnExerciseTheSessionUses_whilePaused_andWhenComplete() {
        val s = begin(item(1), item(2))
        assertTrue(s.on(ReplaceCurrent(item(2)), sec(5)).effects.isEmpty())       // another slot
        assertTrue(s.on(ReplaceCurrent(item(1)), sec(5)).effects.isEmpty())       // already done here
        assertTrue(s.on(Pause, sec(5)).state.on(ReplaceCurrent(item(5)), sec(6)).effects.isEmpty())
        // Slot 1 does 5: slot 2 can't do 5 too
        val swapped = s.on(ReplaceCurrent(item(5)), sec(5)).state
        val onTwo = swapped.on(WorkoutEvent.JumpTo(2), sec(6)).state
        assertTrue(onTwo.on(ReplaceCurrent(item(5)), sec(7)).effects.isEmpty())
        // ... nor slot 1's own exercise
        assertTrue(onTwo.on(ReplaceCurrent(item(1)), sec(7)).effects.isEmpty())
        val complete = begin(item(1, target = 1)).on(Done, sec(10)).state
        assertTrue(complete.isComplete)
        assertTrue(complete.on(ReplaceCurrent(item(5)), sec(11)).effects.isEmpty())
    }

    @Test
    fun jumpAndSkip_useTheSlot_acrossSwaps() {
        val swapped = begin(item(1), item(2), item(3)).on(ReplaceCurrent(item(5)), sec(5)).state
        val skipped = swapped.on(WorkoutEvent.Skip, sec(10))
        assertEquals(listOf(1L), skipped.state.skippedIds)
        assertTrue(skipped.state.isSkipped(skipped.state.items[0]))
        assertTrue(UpdateSession(2, listOf(1L)) in skipped.effects)
        // Jump back by slot id: unskipped, still doing 5
        val back = skipped.state.on(WorkoutEvent.JumpTo(1), sec(20))
        assertEquals(0, back.state.currentIndex)
        assertTrue(back.state.skippedIds.isEmpty())
        assertTrue(UpdateSession(1, emptyList()) in back.effects)
        assertTrue(OpenPhase(WorkoutPhase.TYPE_ACTIVE, 5, 0, sec(20)) in back.effects)
        // The exercise done in a slot finds it too
        val viaActual = skipped.state.on(WorkoutEvent.JumpTo(5), sec(20))
        assertEquals(0, viaActual.state.currentIndex)
        assertTrue(UpdateSession(1, emptyList()) in viaActual.effects)
        // Finishing slot 1's stand-in moves to the next slot and the pointer is a slot id
        var s = back.state
        repeat(2) { s = s.on(Done, sec(30L + it * 20)).state.on(StartNow, sec(40L + it * 20)).state }
        val toNext = s.on(Done, sec(100))
        assertEquals(1, toNext.state.currentIndex)
        assertTrue(UpdateSession(2, emptyList()) in toNext.effects)
        assertTrue(toNext.state.items[0].isDone)
    }

    @Test
    fun replaceCurrent_withTheSetsAlreadyDoneInTheSlot_movesOn() {
        // Swapping back to an exercise whose sets were all done in this slot already
        val doneHere = item(5, target = 1).copy(doneSets = listOf(DoneSet(0, 8, 50.0, sec(1), 9)))
        val tr = begin(item(1), item(2)).on(ReplaceCurrent(doneHere), sec(10))
        assertEquals(1, tr.state.currentIndex)
        assertTrue(tr.state.items[0].isDone)
        assertTrue(UpdateSession(2, emptyList()) in tr.effects)
        assertTrue(OpenPhase(WorkoutPhase.TYPE_ACTIVE, 2, 0, sec(10)) in tr.effects)
    }

    @Test
    fun alternative_isOfferedUnlessSwappedOrUsedBySession() {
        // Slot 1's alternative is 7; slot 2's is slot 1 (used by the session)
        val s = begin(item(1, slotAlternativeId = 7), item(2, slotAlternativeId = 1), item(3, slotAlternativeId = 7))
        assertEquals(7L, s.items[0].alternativeExerciseId)
        assertEquals("Ex 7", s.items[0].alternativeName)
        assertNull(s.items[1].alternativeExerciseId)
        assertNull(s.items[1].alternativeName)
        // Slot 1 swapped to 7: no alternative while swapped, and 7 is now used, so slot 3 loses it too
        val swapped = s.on(ReplaceCurrent(item(7)), sec(5)).state
        assertNull(swapped.items[0].alternativeExerciseId)
        assertEquals(7L, swapped.items[0].slotAlternativeId)
        assertNull(swapped.items[2].alternativeExerciseId)
        // Back: offered again
        val back = swapped.on(ReplaceCurrent(item(1)), sec(6)).state
        assertEquals(7L, back.items[0].alternativeExerciseId)
        assertEquals(7L, back.items[2].alternativeExerciseId)
        assertEquals(setOf(1L, 2L, 3L, 7L), swapped.usedExerciseIds)
    }

    @Test
    fun begin_withASwappedSlot_storesTheSwapsFirst() {
        val standIn = item(5).inSlotOf(item(1))
        val base = WorkoutState(
            sessionId = 1, routineId = 10, routineName = "Push", gymId = null, sessionStartedAt = t0,
            items = listOf(standIn, item(2)), currentIndex = -1, phase = WorkoutPhaseKind.COMPLETE,
            phaseStartedAt = t0, settings = WorkoutRuntimeSettings(90, false)
        )
        val tr = WorkoutEngine.begin(base, t0)
        assertEquals(
            listOf(UpdateSwaps(mapOf(1L to 5L)), UpdateSession(1, emptyList()), OpenPhase(WorkoutPhase.TYPE_ACTIVE, 5, 0, t0)),
            tr.effects
        )
    }

    // ----- Refreshing items after an exercise edit -----

    private fun refresh(
        item: WorkoutItem,
        rest: Int? = item.restSeconds,
        rir: Int? = item.rirTarget,
        notes: String? = item.notes,
        name: String = item.name,
        altId: Long? = item.slotAlternativeId,
        updatesSlot: Boolean = true
    ) = ItemRefresh(
        item.slotExerciseId, item.exerciseId, name, item.imagePaths, item.instructions, item.kcalPerUnit,
        rest, rir, notes, updatesSlot, item.slotName, altId, altId?.let { "Ex $it" }
    )

    @Test
    fun refreshItems_updatesDisplayFields_butKeepsDoneSetsPrefillsAndTimers() {
        val s0 = begin(item(1, target = 3), item(2))
        val s1 = s0.on(EditCurrent(12, 55.0), sec(5)).state
        val done = s1.on(Done, sec(10)).state // REST
        val before = done.items[0]
        val t = done.on(WorkoutEvent.RefreshItems(listOf(refresh(before, rest = 45, rir = 2, notes = "Slow", name = "Bench!"))), sec(12))
        assertTrue(t.effects.isEmpty())
        val after = t.state.items[0]
        assertEquals("Bench!", after.name)
        assertEquals(2, after.rirTarget)
        assertEquals("Slow", after.notes)
        assertEquals(45, after.restSeconds)
        assertEquals(before.doneSets, after.doneSets)
        assertEquals(before.prefills, after.prefills)
        assertEquals(before.targetSets, after.targetSets)
        // The running rest keeps its planned seconds and flags
        assertEquals(done.restPlannedSeconds, t.state.restPlannedSeconds)
        assertEquals(done.ownRest, t.state.ownRest)
        assertEquals(done.phase, t.state.phase)
        assertEquals(done.phaseStartedAt, t.state.phaseStartedAt)
        assertEquals(done.shownRestSeconds, t.state.shownRestSeconds)
    }

    @Test
    fun refreshItems_newRestAppliesFromTheNextRest() {
        val s = begin(item(1, target = 2), item(2))
        val r = s.on(WorkoutEvent.RefreshItems(listOf(refresh(s.items[0], rest = 30))), sec(1)).state
        assertEquals(30, r.shownRestSeconds)
        assertTrue(r.usesOwnRest)
        assertEquals(30, r.on(Done, sec(10)).state.restPlannedSeconds)
    }

    @Test
    fun refreshItems_recomputesTheAlternative_skippingOnesTheSessionUses() {
        val s = begin(item(1), item(2))
        assertNull(s.items[0].alternativeExerciseId)
        val withAlt = s.on(WorkoutEvent.RefreshItems(listOf(refresh(s.items[0], altId = 9))), sec(1)).state
        assertEquals(9L, withAlt.items[0].alternativeExerciseId)
        assertEquals("Ex 9", withAlt.items[0].alternativeName)
        // An alternative the session already uses is not offered
        val used = withAlt.on(WorkoutEvent.RefreshItems(listOf(refresh(withAlt.items[0], altId = 2))), sec(2)).state
        assertNull(used.items[0].alternativeExerciseId)
        // Removed again
        val gone = withAlt.on(WorkoutEvent.RefreshItems(listOf(refresh(withAlt.items[0], altId = null))), sec(2)).state
        assertNull(gone.items[0].alternativeExerciseId)
    }

    @Test
    fun refreshItems_ignoresUnknownItems_andKeepsSlotFieldsWhenTheSlotIsGone() {
        val s = begin(item(1, slotAlternativeId = 7), item(2))
        val unknown = ItemRefresh(99, 99, "X", emptyList(), emptyList(), 0.0, null, null, null, true, "X", null, null)
        assertEquals(s, s.on(WorkoutEvent.RefreshItems(listOf(unknown)), sec(1)).state)
        val noSlot = s.on(WorkoutEvent.RefreshItems(listOf(refresh(s.items[0], altId = null, updatesSlot = false, rir = 3))), sec(1)).state
        assertEquals(3, noSlot.items[0].rirTarget)
        assertEquals(7L, noSlot.items[0].slotAlternativeId)
    }
}
