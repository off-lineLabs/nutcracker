package com.offlinelabs.nutcracker.data.workout

import com.offlinelabs.nutcracker.data.applySyncedFields
import com.offlinelabs.nutcracker.data.dao.DailyExerciseEntry
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseAlternativesTest {

    private fun ex(id: Long, gym: Long? = null, alt: Long? = null, visible: Boolean = true) =
        Exercise(id = id, name = "E$id", gymId = gym, alternativeExerciseId = alt, isVisible = visible)

    private fun byId(vararg e: Exercise) = e.associateBy { it.id }

    @Test fun noAlternative_isNull() {
        val a = ex(1)
        assertNull(resolveAlternative(a, byId(a), null))
    }

    @Test fun missingTarget_isNull() {
        val a = ex(1, alt = 9)
        assertNull(resolveAlternative(a, byId(a), null))
    }

    @Test fun self_isNull() {
        val a = ex(1, alt = 1)
        assertNull(resolveAlternative(a, byId(a), null))
    }

    @Test fun hidden_isNull() {
        val a = ex(1, alt = 2)
        assertNull(resolveAlternative(a, byId(a, ex(2, visible = false)), null))
    }

    @Test fun shared_isResolved() {
        val a = ex(1, gym = 5, alt = 2)
        assertEquals(2L, resolveAlternative(a, byId(a, ex(2)), 5)?.id)
    }

    @Test fun sameGym_isResolved_otherGym_isNot() {
        val a = ex(1, gym = 5, alt = 2)
        assertEquals(2L, resolveAlternative(a, byId(a, ex(2, gym = 5)), null)?.id)
        assertNull(resolveAlternative(a, byId(a, ex(2, gym = 6)), 6))
    }

    @Test fun sharedExercise_usesViewedGym() {
        val a = ex(1, alt = 2)
        val alt = ex(2, gym = 5)
        assertEquals(2L, resolveAlternative(a, byId(a, alt), 5)?.id)
        assertNull(resolveAlternative(a, byId(a, alt), 6))
        // All gyms: a gym-bound alternative of a shared exercise counts as available
        assertEquals(2L, resolveAlternative(a, byId(a, alt), null)?.id)
    }

    @Test fun slotDoneKeys_ofLogs() {
        fun log(ex: Long, routine: Long?, slot: Long?) = ExerciseLog(
            exerciseId = ex, logDate = "d", logDateTime = "d t", weight = 1.0, reps = 1, sets = 1,
            caloriesBurned = 0.0, routineId = routine, routineSlotExerciseId = slot
        )
        val keys = routineSlotDoneKeys(listOf(log(1, 7, null), log(40, 7, 2), log(3, null, null), log(4, null, 9)))
        assertEquals(setOf(1L to 7L, 2L to 7L), keys)
    }

    @Test fun slotDoneKeys_ofEntries() {
        fun e(ex: Long, routine: Long?, slot: Long?) = DailyExerciseEntry(
            logId = 1, exerciseId = ex, logDate = "d", logDateTime = "d t", weight = 1.0, reps = 1, sets = 1,
            caloriesBurned = 0.0, notes = null, exerciseName = "n", exerciseType = "strength",
            routineId = routine, routineSlotExerciseId = slot
        )
        assertEquals(setOf(2L to 7L), routineSlotDoneKeysOfEntries(listOf(e(40, 7, 2), e(5, null, null))))
    }

    @Test fun swaps_roundTrip() {
        val m = linkedMapOf(12L to 40L, 15L to 41L)
        assertEquals("12:40,15:41", WorkoutSession.encodeSwaps(m))
        assertEquals(m, WorkoutSession.decodeSwaps("12:40,15:41"))
        assertEquals(m, WorkoutSession(routineId = 1, startedAt = 0, swaps = "12:40,15:41").swapMap())
        assertEquals("", WorkoutSession.encodeSwaps(emptyMap()))
    }

    @Test fun swaps_decodeIsTolerant() {
        assertEquals(emptyMap<Long, Long>(), WorkoutSession.decodeSwaps(""))
        assertEquals(mapOf(1L to 2L, 5L to 6L), WorkoutSession.decodeSwaps(" 1:2 ,x:3,4:,7,8:9:10,,5 : 6"))
    }

    @Test fun sync_sharesRestAndRir_butNotAlternative() {
        val source = Exercise(id = 1, name = "A", gymId = 1, restSeconds = 90, rirTarget = 2, alternativeExerciseId = 5)
        val target = Exercise(id = 2, name = "A", gymId = 2, restSeconds = null, rirTarget = null, alternativeExerciseId = 7)
        val result = applySyncedFields(target, source)
        assertEquals(90, result.restSeconds)
        assertEquals(2, result.rirTarget)
        assertEquals(7L, result.alternativeExerciseId)
    }
}
