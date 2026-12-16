package com.offlinelabs.nutcracker.ui.screens.exercise

import com.offlinelabs.nutcracker.data.model.ExternalExercise
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseSearchLogicTest {

    private fun ex(id: String, name: String, equipment: String?, primary: List<String>, secondary: List<String> = emptyList(), category: String = "strength") =
        ExternalExercise(id, name, null, "beginner", null, equipment, primary, secondary, emptyList(), category, emptyList())

    private val all = listOf(
        ex("1", "Barbell Curl", "barbell", listOf("biceps")),
        ex("2", "Dumbbell Fly", "dumbbell", listOf("chest"), listOf("shoulders")),
        ex("3", "Treadmill", "machine", listOf("quadriceps"), category = "cardio")
    )

    @Test
    fun queryMatchesNameMusclesAndEquipment() {
        fun ids(q: String) = filterExternalExercises(all, ExerciseSearchFilters(query = q)).map { it.id }
        assertEquals(listOf("1"), ids("curl"))
        assertEquals(listOf("2"), ids("CHEST"))
        assertEquals(listOf("2"), ids("shoulders")) // secondary muscle
        assertEquals(listOf("3"), ids("machine"))
        assertEquals(listOf("1", "2", "3"), ids(""))
    }

    @Test
    fun filtersCombineAndIgnoreCase() {
        assertEquals(listOf("2"), filterExternalExercises(all, ExerciseSearchFilters(equipment = "Dumbbell")).map { it.id })
        assertEquals(listOf("1"), filterExternalExercises(all, ExerciseSearchFilters(muscle = "biceps")).map { it.id })
        assertEquals(listOf("3"), filterExternalExercises(all, ExerciseSearchFilters(category = "CARDIO")).map { it.id })
        assertTrue(filterExternalExercises(all, ExerciseSearchFilters(equipment = "barbell", muscle = "chest")).isEmpty())
    }

    @Test
    fun sortsAlphabeticallyIgnoringCaseAndAccents() {
        val list = listOf(ex("1", "zottman curl", null, emptyList()), ex("2", "Ábaco", null, emptyList()), ex("3", "Bench", null, emptyList()), ex("4", "abdominal", null, emptyList()))
        val collator = java.text.Collator.getInstance(java.util.Locale.ENGLISH)
        assertEquals(listOf("Ábaco", "abdominal", "Bench", "zottman curl"), sortExercisesAlphabetically(list, collator).map { it.name })
    }
}
