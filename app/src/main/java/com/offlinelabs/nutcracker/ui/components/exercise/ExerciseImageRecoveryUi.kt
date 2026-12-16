package com.offlinelabs.nutcracker.ui.components.exercise

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.offlinelabs.nutcracker.FoodLogApplication

/**
 * State of a saved exercise's images when some local files may be missing.
 * @property thumbnail Coil model of the bundled thumbnail to show where a file is missing (null: none)
 * @property version changes when full images were re-downloaded; use it as a key to look at the files again
 */
@Immutable
class RecoveredImages(val thumbnail: String?, val version: Int)

/**
 * Looks up the bundled thumbnail for an exercise whose image files are missing (and starts the
 * one-time background re-download of the full images; see `ExerciseImageRecovery`).
 */
@Composable
fun rememberRecoveredImages(exerciseId: Long, name: String, imagePaths: List<String>): RecoveredImages {
    val recovery = (LocalContext.current.applicationContext as FoodLogApplication).exerciseImageRecovery
    val version by recovery.version.collectAsState()
    val thumbnail by produceState<String?>(null, exerciseId, name, imagePaths, version) {
        value = recovery.thumbnailFor(exerciseId, name, imagePaths)
    }
    return RecoveredImages(thumbnail, version)
}
