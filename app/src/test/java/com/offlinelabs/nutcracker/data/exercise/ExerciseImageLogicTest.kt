package com.offlinelabs.nutcracker.data.exercise

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseImageLogicTest {
    private val dir = "/data/files/exercise_images"

    @Test fun thumbnailIsNeededWhenImageZeroIsMissing() {
        assertTrue(ExerciseImageLogic.needsThumbnailAsFirstImage(emptyList(), "7"))
        assertTrue(ExerciseImageLogic.needsThumbnailAsFirstImage(listOf("$dir/7_1.jpg"), "7"))
        assertFalse(ExerciseImageLogic.needsThumbnailAsFirstImage(listOf("$dir/7_0.jpg", "$dir/7_1.jpg"), "7"))
        // another exercise's file with the same suffix doesn't count
        assertTrue(ExerciseImageLogic.needsThumbnailAsFirstImage(listOf("$dir/17_0.jpg"), "7"))
    }

    @Test fun thumbnailGoesFirstAndDownloadedImagesAreKept() {
        assertEquals(listOf("$dir/7_0.jpg", "$dir/7_1.jpg"), ExerciseImageLogic.withThumbnailFirst(listOf("$dir/7_1.jpg"), "$dir/7_0.jpg"))
        assertEquals(listOf("a"), ExerciseImageLogic.withThumbnailFirst(listOf("a"), null))
    }

    @Test fun urlIndexComesFromTheFileName() {
        assertEquals(1, ExerciseImageLogic.urlIndexOf("$dir/7_1.jpg", 0))
        assertEquals(0, ExerciseImageLogic.urlIndexOf("$dir/odd.jpg", 0))
    }

    private val paths = listOf("$dir/7_0.jpg", "$dir/7_1.jpg")
    private val managed = { p: String -> p.startsWith(dir) }

    @Test fun missingFileWithMatchShowsThumbnailAndDownloads() {
        val d = ExerciseImageLogic.decideRecovery(paths, { false }, "Bench_Press", managed)
        assertEquals("Bench_Press", d.thumbnailId)
        assertEquals(listOf(0, 1), d.downloadIndices)
    }

    @Test fun onlyMissingFilesAreDownloaded() {
        val d = ExerciseImageLogic.decideRecovery(paths, { it.endsWith("_0.jpg") }, "Bench_Press", managed)
        assertEquals(listOf(1), d.downloadIndices)
    }

    @Test fun existingFilesNeedNothing() {
        assertTrue(ExerciseImageLogic.decideRecovery(paths, { true }, "Bench_Press", managed).isNoop)
    }

    @Test fun missingFileWithoutMatchDoesNothing() {
        val d = ExerciseImageLogic.decideRecovery(paths, { false }, null, managed)
        assertNull(d.thumbnailId); assertTrue(d.isNoop)
    }

    @Test fun pathsOutsideTheImageFolderAreNotDownloaded() {
        val d = ExerciseImageLogic.decideRecovery(listOf("/sdcard/x.jpg"), { false }, "Bench_Press", managed)
        assertEquals("Bench_Press", d.thumbnailId)
        assertTrue(d.downloadIndices.isEmpty())
    }
}
