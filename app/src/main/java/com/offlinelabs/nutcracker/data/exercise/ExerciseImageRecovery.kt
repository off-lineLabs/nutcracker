package com.offlinelabs.nutcracker.data.exercise

import com.offlinelabs.nutcracker.data.service.ExerciseImageService
import com.offlinelabs.nutcracker.data.service.ExternalExerciseService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Restores the images of imported exercises whose local files are gone (e.g. after a cloud-backup
 * restore, which doesn't include images). The exercise is matched to the bundled database by its
 * English name; the bundled thumbnail shows meanwhile, and the full images are downloaded once per
 * app session to the same stored paths (so the database needs no update). Downloads go through
 * [ExerciseImageService].
 */
class ExerciseImageRecovery(
    private val externalExerciseService: ExternalExerciseService,
    private val imageService: ExerciseImageService,
    private val scope: CoroutineScope
) {
    private val attempted: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    private val _version = MutableStateFlow(0)

    /** Bumped whenever a re-download finished, so screens look at the files again. */
    val version: StateFlow<Int> = _version

    /**
     * The bundled thumbnail model to show for the exercise's missing image files, or null when all
     * files exist, there's no name match, or no images are stored. Starts the one-time background
     * re-download as a side effect.
     */
    suspend fun thumbnailFor(exerciseId: Long, name: String, imagePaths: List<String>): String? {
        if (imagePaths.isEmpty()) return null
        val decision = withContext(Dispatchers.IO) {
            val missing = ExerciseImageLogic.missingIndices(imagePaths) { File(it).exists() }
            if (missing.isEmpty()) return@withContext ExerciseImageLogic.RecoveryDecision(null, emptyList())
            val matched = externalExerciseService.findByEnglishName(name)
            ExerciseImageLogic.decideRecovery(
                imagePaths, { File(it).exists() }, matched?.id, imageService::isManagedPath
            )
        }
        val id = decision.thumbnailId ?: return null
        if (decision.downloadIndices.isNotEmpty() && attempted.add(exerciseId)) {
            val urls = externalExerciseService.fullImageUrls(id, MAX_REMOTE_IMAGES)
            val downloads = decision.downloadIndices.mapNotNull { position ->
                val path = imagePaths[position]
                urls.getOrNull(ExerciseImageLogic.urlIndexOf(path, position))?.let { it to path }
            }
            scope.launch(Dispatchers.IO) {
                if (imageService.redownloadImages(downloads).isNotEmpty()) _version.value += 1
            }
        }
        return externalExerciseService.thumbnailModel(id)
    }

    private companion object {
        const val MAX_REMOTE_IMAGES = 2
    }
}
