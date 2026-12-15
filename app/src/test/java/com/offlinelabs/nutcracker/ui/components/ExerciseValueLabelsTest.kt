package com.offlinelabs.nutcracker.ui.components

import com.offlinelabs.nutcracker.data.exercise.BundledExerciseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExerciseValueLabelsTest {
    private val core by lazy {
        val file = listOf("src/main/assets/exercises/core.json", "app/src/main/assets/exercises/core.json")
            .map(::File).first { it.exists() }
        BundledExerciseParser.parseCore(file.readText(Charsets.UTF_8))
    }

    private fun assertAllMapped(kind: String, values: Set<String>, res: (String) -> Int?) {
        assertTrue("bundled data has no $kind values", values.isNotEmpty())
        val unmapped = values.filter { res(it) == null }
        assertTrue("$kind values without a string resource: $unmapped", unmapped.isEmpty())
    }

    @Test fun everyBundledEquipmentIsTranslated() =
        assertAllMapped("equipment", core.mapNotNull { it.equipment }.toSet(), ::equipmentLabelRes)

    @Test fun everyBundledCategoryIsTranslated() =
        assertAllMapped("category", core.map { it.category }.toSet(), ::categoryLabelRes)

    @Test fun everyBundledLevelIsTranslated() =
        assertAllMapped("level", core.map { it.level }.toSet(), ::levelLabelRes)

    @Test fun everyBundledForceIsTranslated() =
        assertAllMapped("force", core.mapNotNull { it.force }.toSet(), ::forceLabelRes)

    @Test fun everyBundledMechanicIsTranslated() =
        assertAllMapped("mechanic", core.mapNotNull { it.mechanic }.toSet(), ::mechanicLabelRes)

    @Test fun lookupIgnoresCaseAndSpacesAndDistinctValuesGetDistinctResources() {
        assertNotNull(equipmentLabelRes("  Body Only "))
        val all = core.mapNotNull { it.equipment }.toSet().map { equipmentLabelRes(it) }
        assertEquals(all.size, all.toSet().size)
    }

    @Test fun unknownValuesFallBackToCapitalisedRaw() {
        assertNull(equipmentLabelRes("jetpack"))
        assertNull(categoryLabelRes(""))
        assertEquals("Jetpack", capitalizedRaw(" jetpack "))
    }
}
