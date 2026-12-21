package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.ui.components.form.FieldError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class ExerciseFormLogicTest {

    @Test
    fun muscleOptions_mergesNormalizesAndSorts() {
        assertEquals(
            listOf("biceps", "chest", "rear delts"),
            muscleOptions(listOf("chest", "biceps"), listOf(" Chest ", "Rear  Delts"), listOf("", "biceps"))
        )
    }

    private val ptNames = mapOf("glutes" to "Glúteos", "chest" to "Peito", "lower back" to "Lombar")
    private val ptLabel: (String) -> String = { ptNames[it] ?: it }

    @Test
    fun muscleSuggestions_matchTranslatedNameIgnoringAccents_prefixFirst() {
        val options = listOf("chest", "glutes", "lower back")
        assertEquals(listOf("glutes"), muscleSuggestions(options, emptyList(), "glute", ptLabel)) // key match
        assertEquals(listOf("glutes"), muscleSuggestions(options, emptyList(), "GLUTEOS", ptLabel)) // accentless label
        // "l" starts "Lombar" (first) and is inside "Glúteos"; "Peito" has no l
        assertEquals(listOf("lower back", "glutes"), muscleSuggestions(options, emptyList(), "l", ptLabel))
        assertEquals(listOf("glutes", "lower back"), muscleSuggestions(options, listOf("chest"), "", ptLabel))
    }

    @Test
    fun resolveTypedMuscle_prefersKnownKey_elseCustom() {
        val options = listOf("chest", "glutes")
        assertEquals("glutes", resolveTypedMuscle(options, " glúteos ", ptLabel))
        assertEquals("rear delts", resolveTypedMuscle(options, "Rear  Delts", ptLabel))
        assertNull(resolveTypedMuscle(options, "  ", ptLabel))
    }

    @Test
    fun toggleMuscle_addsNormalizedAndRemoves() {
        assertEquals(listOf("chest", "lower back"), toggleMuscle(listOf("chest"), " Lower Back"))
        assertEquals(emptyList<String>(), toggleMuscle(listOf("chest"), "CHEST"))
        assertEquals(listOf("chest"), toggleMuscle(listOf("chest"), "  "))
    }

    @Test
    fun primaryMusclesSurviveEditRoundTrip() {
        val existing = Exercise(id = 4, name = "Bench", primaryMuscles = listOf("Chest", "triceps"), sortOrder = 7)
        val input = exerciseFormFrom(existing, Locale.US)
        assertEquals(listOf("chest", "triceps"), input.primaryMuscles)
        val saved = applyExerciseForm(existing, input.copy(primaryMuscles = toggleMuscle(input.primaryMuscles, "shoulders")))
        assertEquals(listOf("chest", "triceps", "shoulders"), saved.primaryMuscles)
        assertEquals(7, saved.sortOrder) // edits keep the custom position
    }
    private val pt = Locale.forLanguageTag("pt-BR")

    private fun strength(
        name: String = "Bench",
        kcal: String = "",
        weight: String = "",
        reps: String = "",
        sets: String = ""
    ) = ExerciseFormInput(name = name, type = ExerciseType.STRENGTH, kcal = kcal, weight = weight, reps = reps, sets = sets)

    private fun external(category: String) = com.offlinelabs.nutcracker.data.model.ExternalExercise(
        id = "x", name = "Ext", force = null, level = "beginner", mechanic = null, equipment = null,
        primaryMuscles = emptyList(), secondaryMuscles = emptyList(), instructions = emptyList(),
        category = category, images = emptyList()
    )

    @Test
    fun externalStrengthPrefillsKcalPerSet() {
        val form = exerciseFormFrom(external("strength"), Locale.US)
        assertEquals(ExerciseType.STRENGTH, form.type)
        assertEquals("5", form.kcal)
    }

    @Test
    fun externalBodyweightPrefillsKcal() {
        val form = exerciseFormFrom(external("stretching"), pt)
        assertEquals(ExerciseType.BODYWEIGHT, form.type)
        assertEquals("0,5", form.kcal)
    }

    @Test
    fun externalCardioPrefillsKcal() {
        val form = exerciseFormFrom(external("cardio"), Locale.US)
        assertEquals(ExerciseType.CARDIO, form.type)
        assertEquals("8", form.kcal)
    }

    @Test
    fun blankNumbersAreValid() {
        assertTrue(isExerciseFormValid(strength()))
    }

    @Test
    fun blankNameIsInvalid() {
        val errors = exerciseFormErrors(strength(name = "  "))
        assertEquals(mapOf(ExerciseFormField.NAME to FieldError.Required), errors)
    }

    @Test
    fun invalidNumbersAreReported() {
        val errors = exerciseFormErrors(strength(kcal = "abc", weight = "-1", reps = "1,5", sets = "-2"))
        assertEquals(FieldError.InvalidNumber, errors[ExerciseFormField.KCAL])
        assertEquals(FieldError.Negative, errors[ExerciseFormField.WEIGHT])
        assertEquals(FieldError.InvalidNumber, errors[ExerciseFormField.REPS])
        assertEquals(FieldError.Negative, errors[ExerciseFormField.SETS])
    }

    @Test
    fun commaDecimalsAreAccepted() {
        assertTrue(isExerciseFormValid(strength(kcal = "2,5", weight = "12,5", reps = "8", sets = "3")))
    }

    @Test
    fun hiddenFieldsAreNotValidated() {
        val cardio = ExerciseFormInput(
            name = "Run", type = ExerciseType.CARDIO, weight = "abc", reps = "x", sets = "y", bodyweightReps = "z"
        )
        assertTrue(isExerciseFormValid(cardio))
        assertFalse(isExerciseFormValid(cardio.copy(minutes = "1,5")))
    }

    @Test
    fun applyForm_strength() {
        val result = applyExerciseForm(
            Exercise(name = ""),
            strength(name = " Bench ", kcal = "2,5", weight = "12,5", reps = "8", sets = "3")
        )
        assertEquals("Bench", result.name)
        assertEquals("strength", result.category)
        assertEquals(2.5, result.kcalBurnedPerUnit!!, 0.0)
        assertEquals(12.5, result.defaultWeight, 0.0)
        assertEquals(8, result.defaultReps)
        assertEquals(3, result.defaultSets)
    }

    @Test
    fun applyForm_blankKcalIsNullAndOthersZero() {
        val result = applyExerciseForm(Exercise(name = ""), strength())
        assertNull(result.kcalBurnedPerUnit)
        assertEquals(0.0, result.defaultWeight, 0.0)
        assertEquals(0, result.defaultReps)
        assertEquals(0, result.defaultSets)
    }

    @Test
    fun applyForm_cardioUsesMinutesAndOneSet() {
        val result = applyExerciseForm(
            Exercise(name = ""),
            ExerciseFormInput(name = "Run", type = ExerciseType.CARDIO, kcal = "8,5", minutes = "30", reps = "99", sets = "9")
        )
        assertEquals("cardio", result.category)
        assertEquals(30, result.defaultReps)
        assertEquals(1, result.defaultSets)
    }

    @Test
    fun applyForm_bodyweightUsesBodyweightReps() {
        val result = applyExerciseForm(
            Exercise(name = ""),
            ExerciseFormInput(name = "Push-up", type = ExerciseType.BODYWEIGHT, bodyweightReps = "15", notes = "  ")
        )
        assertEquals("stretching", result.category)
        assertEquals(15, result.defaultReps)
        assertEquals(1, result.defaultSets)
        assertNull(result.notes)
    }

    @Test
    fun applyForm_keepsNonEditableFieldsOfExistingExercise() {
        val existing = Exercise(id = 7, name = "Old", equipment = "barbell", imagePaths = listOf("a.png"))
        val result = applyExerciseForm(existing, strength(name = "New"))
        assertEquals(7L, result.id)
        assertEquals("barbell", result.equipment)
        assertEquals(listOf("a.png"), result.imagePaths)
    }

    @Test
    fun prefill_formatsWithoutTrailingZeroAndWithLocale() {
        val existing = Exercise(
            name = "Squat", kcalBurnedPerUnit = 2.5, defaultWeight = 20.0, defaultReps = 8, defaultSets = 3,
            category = "strength", notes = "n"
        )
        val form = exerciseFormFrom(existing, pt)
        assertEquals("2,5", form.kcal)
        assertEquals("20", form.weight)
        assertEquals("8", form.reps)
        assertEquals("3", form.sets)
        assertEquals("n", form.notes)
    }

    @Test
    fun prefill_cardioPutsRepsIntoMinutes() {
        val existing = Exercise(name = "Run", category = "cardio", defaultReps = 30, defaultSets = 1)
        val form = exerciseFormFrom(existing, Locale.US)
        assertEquals(ExerciseType.CARDIO, form.type)
        assertEquals("30", form.minutes)
        assertEquals("", form.reps)
        assertEquals("", form.kcal)
    }

    @Test
    fun prefill_roundTripsThroughApply() {
        val existing = Exercise(
            name = "Squat", kcalBurnedPerUnit = 2.5, defaultWeight = 12.5, defaultReps = 8, defaultSets = 3,
            category = "strength"
        )
        assertEquals(existing, applyExerciseForm(existing, exerciseFormFrom(existing, pt)))
    }

    @Test
    fun editKeepsGymIdWhenOtherFieldsChange() {
        val existing = Exercise(name = "Leg press", category = "strength", gymId = 7L)
        val form = exerciseFormFrom(existing, pt)
        assertEquals(7L, form.gymId)
        val saved = applyExerciseForm(existing, form.copy(name = "Leg press 2", weight = "80"))
        assertEquals(7L, saved.gymId)
        assertEquals(existing.copy(name = "Leg press 2", defaultWeight = 80.0), saved)
    }

    @Test
    fun editCanMoveExerciseToAnotherGymOrToShared() {
        val existing = Exercise(name = "Leg press", category = "strength", gymId = 7L)
        val form = exerciseFormFrom(existing, pt)
        assertEquals(9L, applyExerciseForm(existing, form.copy(gymId = 9L)).gymId)
        assertNull(applyExerciseForm(existing, form.copy(gymId = null)).gymId)
    }

    @Test
    fun newExerciseCarriesPresetGymId() {
        assertEquals(3L, applyExerciseForm(Exercise(name = ""), ExerciseFormInput(name = "Curl", gymId = 3L)).gymId)
        assertNull(applyExerciseForm(Exercise(name = ""), ExerciseFormInput(name = "Curl")).gymId)
    }

    // ----- Rest, RIR and alternative -----

    @Test
    fun rest_acceptsSecondsAndMinSec_blankIsFine() {
        assertTrue(isExerciseFormValid(strength().copy(rest = "")))
        assertTrue(isExerciseFormValid(strength().copy(rest = "90")))
        assertTrue(isExerciseFormValid(strength().copy(rest = "1:30")))
        assertEquals(90, applyExerciseForm(Exercise(name = ""), strength().copy(rest = "90")).restSeconds)
        assertEquals(90, applyExerciseForm(Exercise(name = ""), strength().copy(rest = " 1:30 ")).restSeconds)
        assertNull(applyExerciseForm(Exercise(name = "", restSeconds = 60), strength().copy(rest = "  ")).restSeconds)
    }

    @Test
    fun rest_invalidAndOutOfRangeAreRejected() {
        assertEquals(com.offlinelabs.nutcracker.ui.components.workout.RestInputError.INVALID, validateExerciseRest("abc"))
        assertEquals(com.offlinelabs.nutcracker.ui.components.workout.RestInputError.INVALID, validateExerciseRest("1:75"))
        assertEquals(com.offlinelabs.nutcracker.ui.components.workout.RestInputError.OUT_OF_RANGE, validateExerciseRest("3"))
        assertEquals(com.offlinelabs.nutcracker.ui.components.workout.RestInputError.OUT_OF_RANGE, validateExerciseRest("61:00"))
        assertFalse(isExerciseFormValid(strength().copy(rest = "abc")))
        assertFalse(isExerciseFormValid(strength().copy(rest = "4")))
    }

    @Test
    fun rir_acceptsZeroToFive_blankIsNull() {
        assertNull(rirOrNull(""))
        assertEquals(0, rirOrNull("0"))
        assertEquals(5, rirOrNull(" 5 "))
        assertNull(rirOrNull("6"))
        assertNull(rirOrNull("-1"))
        assertNull(rirOrNull("1,5"))
        assertNull(validateRirInput(""))
        assertNull(validateRirInput("3"))
        assertEquals(RirInputError.INVALID, validateRirInput("6"))
        assertEquals(RirInputError.INVALID, validateRirInput("x"))
        assertFalse(isExerciseFormValid(strength().copy(rir = "7")))
        assertEquals(2, applyExerciseForm(Exercise(name = ""), strength().copy(rir = "2")).rirTarget)
        assertNull(applyExerciseForm(Exercise(name = "", rirTarget = 2), strength().copy(rir = "")).rirTarget)
    }

    @Test
    fun rir_isClearedAndIgnoredForCardio() {
        val cardio = ExerciseFormInput(name = "Run", type = ExerciseType.CARDIO, rir = "9")
        assertTrue(isExerciseFormValid(cardio)) // hidden, so not validated
        assertNull(applyExerciseForm(Exercise(name = "Run", rirTarget = 2), cardio.copy(rir = "2")).rirTarget)
        assertEquals("", exerciseFormFrom(Exercise(name = "Run", category = "cardio", rirTarget = 2), Locale.US).rir)
    }

    @Test
    fun restRirAndAlternativeRoundTrip() {
        val existing = Exercise(
            id = 5, name = "Squat", category = "strength", restSeconds = 90, rirTarget = 2, alternativeExerciseId = 8
        )
        val form = exerciseFormFrom(existing, pt)
        assertEquals("1:30", form.rest)
        assertEquals("2", form.rir)
        assertEquals(8L, form.alternativeId)
        assertEquals(existing, applyExerciseForm(existing, form))
        val cleared = applyExerciseForm(existing, form.copy(rest = "", rir = "", alternativeId = null))
        assertNull(cleared.restSeconds)
        assertNull(cleared.rirTarget)
        assertNull(cleared.alternativeExerciseId)
    }

    @Test
    fun alternative_neverLinksToItself() {
        val existing = Exercise(id = 5, name = "Squat")
        assertNull(applyExerciseForm(existing, ExerciseFormInput(name = "Squat", alternativeId = 5)).alternativeExerciseId)
    }

    @Test
    fun alternativeCandidates_followGymRuleAndExcludeSelfAndHidden() {
        val shared = Exercise(id = 1, name = "Shared")
        val atA = Exercise(id = 2, name = "at A", gymId = 10)
        val atB = Exercise(id = 3, name = "at B", gymId = 20)
        val hidden = Exercise(id = 4, name = "hidden", isVisible = false)
        val self = Exercise(id = 5, name = "Self", gymId = 10)
        val all = listOf(atB, hidden, self, atA, shared)
        assertEquals(listOf(2L, 1L), alternativeCandidates(all, 5, 10).map { it.id }.sortedByDescending { it == 2L })
        assertEquals(setOf(1L, 2L), alternativeCandidates(all, 5, 10).map { it.id }.toSet())
        // Shared form (no gym): every visible exercise but itself
        assertEquals(setOf(1L, 2L, 3L), alternativeCandidates(all, 5, null).map { it.id }.toSet())
        // Sorted by name, ignoring case and accents
        assertEquals(listOf("at A", "at B", "Shared"), alternativeCandidates(all, 5, null).map { it.name })
    }

    @Test
    fun validAlternativeId_dropsAnAlternativeNoLongerOffered() {
        val atA = Exercise(id = 2, name = "at A", gymId = 10)
        val atB = Exercise(id = 3, name = "at B", gymId = 20)
        val all = listOf(atA, atB)
        assertEquals(3L, validAlternativeId(3, alternativeCandidates(all, 9, null)))
        // The form's gym changed to A: B is no longer offered
        assertNull(validAlternativeId(3, alternativeCandidates(all, 9, 10)))
        assertNull(validAlternativeId(null, all))
    }

    @Test
    fun importPresetsGymId() {
        assertEquals(4L, exerciseFormFrom(external("strength"), pt, gymId = 4L).gymId)
        assertNull(exerciseFormFrom(external("strength"), pt).gymId)
    }
}
