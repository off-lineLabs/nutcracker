package com.offlinelabs.nutcracker.ui.components.exercise

import android.graphics.BitmapFactory
import android.media.ExifInterface
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.service.ExerciseImageService
import com.offlinelabs.nutcracker.ui.theme.getContrastingTextColor
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Width ÷ height of most exercise pictures; used until the real one is known. */
private const val DefaultAspectRatio = 1.5f

/** Width ÷ height of the picture in [file] as shown (its EXIF rotation applied), or null if unreadable. */
internal fun imageAspectRatio(file: File): Float? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val orientation = runCatching {
        ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
    val ratio = bounds.outWidth.toFloat() / bounds.outHeight
    return if (orientation >= ExifInterface.ORIENTATION_TRANSPOSE) 1 / ratio else ratio
}

/**
 * Swipeable image area of an exercise (local files via [exerciseImageService]) with page dots.
 *
 * @param height fixed height of the card (200 dp in the details dialog).
 * @param wholeImages shows the images uncropped over the full width, as tall as the tallest of them
 *   needs ([height] is ignored).
 * @param autoAdvanceMillis when set and there are several images, flips to the next one this often.
 */
@Composable
fun ExerciseImageSlideshow(
    imagePaths: List<String>,
    exerciseImageService: ExerciseImageService?,
    modifier: Modifier = Modifier,
    height: Dp = 200.dp,
    wholeImages: Boolean = false,
    autoAdvanceMillis: Long? = null,
    recoveryExerciseId: Long = 0L,
    recoveryName: String? = null
) {
    val pagerState = rememberPagerState { imagePaths.size }
    // Saved files can be gone (backup restore): show the bundled thumbnail and restore them
    val recovered = if (recoveryName != null) rememberRecoveredImages(recoveryExerciseId, recoveryName, imagePaths) else null

    val aspectRatio by produceState(DefaultAspectRatio, wholeImages, imagePaths, recovered?.version) {
        if (wholeImages) {
            value = withContext(Dispatchers.IO) {
                imagePaths.mapNotNull { path -> exerciseImageService?.getImageFile(path)?.let(::imageAspectRatio) }
            }.minOrNull() ?: DefaultAspectRatio
        }
    }
    val contentScale = if (wholeImages) ContentScale.Fit else ContentScale.Crop

    if (autoAdvanceMillis != null && imagePaths.size > 1) {
        LaunchedEffect(imagePaths, autoAdvanceMillis) {
            while (true) {
                delay(autoAdvanceMillis)
                pagerState.animateScrollToPage((pagerState.currentPage + 1) % imagePaths.size)
            }
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .then(if (wholeImages) Modifier.aspectRatio(aspectRatio) else Modifier.height(height)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val imageFile = remember(recovered?.version, imagePaths[page]) {
                    exerciseImageService?.getImageFile(imagePaths[page])
                }
                if (imageFile == null && recovered?.thumbnail != null) {
                    AsyncImage(
                        model = recovered.thumbnail,
                        contentDescription = stringResource(R.string.exercise_image_numbered, page + 1),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = contentScale
                    )
                } else if (imageFile != null) {
                    AsyncImage(
                        model = imageFile,
                        contentDescription = stringResource(R.string.exercise_image_numbered, page + 1),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = contentScale
                    )
                } else {
                    // Fallback to a placeholder or icon
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FitnessCenter,
                            contentDescription = stringResource(R.string.exercise_image),
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Page indicators
            if (imagePaths.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(imagePaths.size) { index ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (index == pagerState.currentPage) Color.White else Color.White.copy(alpha = 0.5f),
                                    CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

/** Numbered instructions in a card, titled "Instructions". */
@Composable
fun InstructionsCard(
    instructions: List<String>,
    modifier: Modifier = Modifier
) {
    val cardBackgroundColor = MaterialTheme.colorScheme.surfaceVariant
    val contrastingTextColor = getContrastingTextColor(cardBackgroundColor)

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = cardBackgroundColor
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.instructions),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contrastingTextColor
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (instructions.isNotEmpty()) {
                    instructions.forEachIndexed { index, instruction ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = contrastingTextColor,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = instruction,
                                style = MaterialTheme.typography.bodyMedium,
                                color = contrastingTextColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.no_instructions_available),
                        style = MaterialTheme.typography.bodyMedium,
                        color = contrastingTextColor.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}
