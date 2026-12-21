package com.offlinelabs.nutcracker.ui.screens.exercise

import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.data.exercise.ExerciseAssetPaths
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExternalExercise
import com.offlinelabs.nutcracker.data.model.toInternalExercise
import com.offlinelabs.nutcracker.util.logger.AppLogger

/**
 * Inserts [exercise] and, when it comes from the exercise database ([external]), overlays the
 * imported data (instructions, equipment, downloaded images...) with the user's values from the
 * form. The update happens even if the image downloads fail. Returns the new id.
 * @param keepFormMusclesAndVisibility also keep the form's muscles and visibility (the quick
 * save / check-in buttons); otherwise the imported ones are used.
 */
suspend fun insertExerciseWithExternalData(
    app: FoodLogApplication,
    exercise: Exercise,
    external: ExternalExercise?,
    keepFormMusclesAndVisibility: Boolean
): Long {
    val foodLogRepository = app.foodLogRepository
    val exerciseId = foodLogRepository.insertExercise(exercise)
    if (external != null) {
        val imagePaths = if (external.images.isNotEmpty()) {
            val urls = external.images.map { app.externalExerciseService.getImageUrl(it) }
            val downloaded = app.exerciseImageService.downloadAndStoreImages(urls, exerciseId.toString())
            // Image 0 failed (e.g. offline): the bundled thumbnail stands in, so the exercise keeps a picture
            app.exerciseImageService.ensureFirstImage(
                downloaded, exerciseId.toString(), ExerciseAssetPaths.thumbAssetPath(external.id)
            ).also { paths ->
                if (paths.isEmpty()) AppLogger.w("DashboardScreen", "No images stored for exercise ID: $exerciseId")
            }
        } else {
            emptyList()
        }
        val imported = external.toInternalExercise(imagePaths)
        foodLogRepository.updateExercise(
            imported.copy(
                id = exerciseId,
                gymId = exercise.gymId,
                primaryMuscles = if (keepFormMusclesAndVisibility) exercise.primaryMuscles else imported.primaryMuscles,
                kcalBurnedPerUnit = exercise.kcalBurnedPerUnit,
                defaultWeight = exercise.defaultWeight,
                defaultReps = exercise.defaultReps,
                defaultSets = exercise.defaultSets,
                // The user's personal notes stay separate from the imported instructions
                notes = exercise.notes,
                isVisible = if (keepFormMusclesAndVisibility) exercise.isVisible else imported.isVisible
            )
        )
    }
    return exerciseId
}
