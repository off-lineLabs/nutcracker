package com.offlinelabs.nutcracker.data.exercise

import java.io.File

/** Pure decisions about the local images of imported exercises (JVM-testable). */
object ExerciseImageLogic {

    /** File name of image [index] of the exercise with database id [exerciseId]. */
    fun imageFileName(exerciseId: String, index: Int): String = "${exerciseId}_$index.jpg"

    /**
     * On import, the bundled thumbnail becomes image 0 when image 0 wasn't downloaded
     * ([downloadedPaths] are the paths [ExerciseImageService] returned; failed images are absent).
     */
    fun needsThumbnailAsFirstImage(downloadedPaths: List<String>, exerciseId: String): Boolean {
        val first = imageFileName(exerciseId, 0)
        return downloadedPaths.none { File(it).name == first }
    }

    /** Image list stored for an import: the thumbnail path first when image 0 is missing. */
    fun withThumbnailFirst(downloadedPaths: List<String>, thumbnailPath: String?): List<String> =
        if (thumbnailPath == null) downloadedPaths else listOf(thumbnailPath) + downloadedPaths

    /** Index of the remote image a stored file stands for (`<dbId>_<n>.jpg` -> n), or [fallback]. */
    fun urlIndexOf(path: String, fallback: Int): Int =
        Regex("_(\\d+)\\.[A-Za-z0-9]+$").find(File(path).name)?.groupValues?.get(1)?.toIntOrNull() ?: fallback

    /**
     * What to do for an already-imported exercise whose stored image files may be gone.
     * @param thumbnailId id of the bundled exercise showing in the meantime (null: no match)
     * @param downloadIndices positions in the stored list to re-download to their own paths
     */
    data class RecoveryDecision(val thumbnailId: String?, val downloadIndices: List<Int>) {
        val isNoop: Boolean get() = thumbnailId == null && downloadIndices.isEmpty()
    }

    /** Positions of [paths] whose file is missing. */
    fun missingIndices(paths: List<String>, exists: (String) -> Boolean): List<Int> =
        paths.indices.filter { paths[it].isBlank() || !exists(paths[it]) }

    /**
     * Existing files win: nothing to do. Otherwise, with a name match ([matchedId]) show the
     * thumbnail and re-download the missing images that live in the app's own image folder
     * ([isRecoverablePath]); without a match there's nothing to show or fetch.
     */
    fun decideRecovery(
        paths: List<String>,
        exists: (String) -> Boolean,
        matchedId: String?,
        isRecoverablePath: (String) -> Boolean
    ): RecoveryDecision {
        val missing = missingIndices(paths, exists)
        if (missing.isEmpty() || matchedId == null) return RecoveryDecision(null, emptyList())
        return RecoveryDecision(matchedId, missing.filter { paths[it].isNotBlank() && isRecoverablePath(paths[it]) })
    }
}
