package com.offlinelabs.nutcracker.data.exercise

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class BundledExerciseParserTest {
    private val coreJson = """[
        {"id":"3_4_Sit-Up","category":"strength","level":"beginner","force":"pull","mechanic":"compound","equipment":"body only","primaryMuscles":["abdominals"],"secondaryMuscles":[],"imageCount":2},
        {"id":"Bench","category":"strength","level":"expert","force":null,"mechanic":null,"equipment":null,"primaryMuscles":["chest"],"secondaryMuscles":["triceps"],"imageCount":1}
    ]"""
    private val enJson = """{"3_4_Sit-Up":{"name":"3/4 Sit-Up","instructions":["a","b"]},"Bench":{"name":"Bench","instructions":["x"]}}"""
    private val esJson = """{"3_4_Sit-Up":{"name":"Abdominal 3/4"},"Bench":{"name":"","instructions":[]}}"""

    @Test fun parsesManifest() {
        val m = BundledExerciseParser.parseManifest("""{"schemaVersion":1,"dataVersion":"abc","languages":["en","es"],"exerciseCount":2}""")
        assertEquals(1, m.schemaVersion); assertEquals("abc", m.dataVersion)
        assertEquals(listOf("en", "es"), m.languages); assertEquals(2, m.exerciseCount)
    }

    @Test fun parsesCoreWithNulls() {
        val c = BundledExerciseParser.parseCore(coreJson)
        assertEquals(2, c.size)
        assertEquals("pull", c[0].force); assertNull(c[1].force); assertNull(c[1].equipment)
        assertEquals(listOf("triceps"), c[1].secondaryMuscles); assertEquals(1, c[1].imageCount)
    }

    @Test fun parsesTranslations() {
        val t = BundledExerciseParser.parseTranslations(enJson)
        assertEquals("3/4 Sit-Up", t["3_4_Sit-Up"]?.name); assertEquals(listOf("a", "b"), t["3_4_Sit-Up"]?.instructions)
        assertNull(BundledExerciseParser.parseTranslations(esJson)["3_4_Sit-Up"]?.instructions)
    }

    @Test fun buildsEnglish() {
        val en = BundledExerciseParser.parseTranslations(enJson)
        val list = BundledExerciseParser.build(BundledExerciseParser.parseCore(coreJson), en, en)
        assertEquals("3/4 Sit-Up", list[0].name)
        assertEquals(listOf("3_4_Sit-Up/images/0.jpg", "3_4_Sit-Up/images/1.jpg"), list[0].images)
        assertEquals(listOf("Bench/images/0.jpg"), list[1].images)
    }

    @Test fun fallsBackPerFieldAndId() {
        val en = BundledExerciseParser.parseTranslations(enJson)
        val es = BundledExerciseParser.parseTranslations(esJson)
        val list = BundledExerciseParser.build(BundledExerciseParser.parseCore(coreJson), es, en)
        assertEquals("Abdominal 3/4", list[0].name)
        assertEquals(listOf("a", "b"), list[0].instructions) // missing instructions -> en
        assertEquals("Bench", list[1].name) // blank name -> en
        assertEquals(listOf("x"), list[1].instructions) // empty instructions -> en
    }

    @Test fun missingLanguageFileFallsBackToEnglishAndMissingIdToIdName() {
        val en = BundledExerciseParser.parseTranslations(enJson)
        val none = BundledExerciseParser.build(BundledExerciseParser.parseCore(coreJson), emptyMap(), en)
        assertEquals("Bench", none[1].name)
        val noEn = BundledExerciseParser.build(BundledExerciseParser.parseCore(coreJson), emptyMap(), emptyMap())
        assertEquals("Bench", noEn[1].name); assertTrue(noEn[1].instructions.isEmpty())
    }

    @Test fun pathDerivation() {
        assertEquals("exercises/thumbs/3_4_Sit-Up.webp", ExerciseAssetPaths.thumbAssetPath("3_4_Sit-Up"))
        assertEquals("file:///android_asset/exercises/thumbs/X.webp", ExerciseAssetPaths.thumbnailModel("X"))
        assertEquals(listOf("X/images/0.jpg", "X/images/1.jpg"), ExerciseAssetPaths.imagePaths("X", 2))
        assertEquals(
            listOf(
                "https://raw.githubusercontent.com/off-lineLabs/exercises.json/master/exercises/X/images/0.jpg",
                "https://raw.githubusercontent.com/off-lineLabs/exercises.json/master/exercises/X/images/1.jpg"
            ),
            ExerciseAssetPaths.fullImageUrls("X")
        )
    }

    @Test fun realBundledAssets() {
        val dir = File("src/main/assets/exercises")
        val m = BundledExerciseParser.parseManifest(File(dir, "manifest.json").inputStream())
        val core = BundledExerciseParser.parseCore(File(dir, "core.json").inputStream())
        val en = BundledExerciseParser.parseTranslations(File(dir, "i18n/en.json").inputStream())
        assertEquals(873, core.size); assertEquals(873, m.exerciseCount)
        assertTrue("en" in m.languages)
        for (c in core) {
            assertTrue("name ${c.id}", !en[c.id]?.name.isNullOrBlank())
            assertEquals(c.id, 2, c.imageCount)
            assertTrue("thumb ${c.id}", File(dir, "thumbs/${c.id}.webp").isFile)
        }
        assertEquals(873, BundledExerciseParser.build(core, en, en).size)
    }
}
