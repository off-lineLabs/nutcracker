package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.ui.components.categoryLabel
import com.offlinelabs.nutcracker.ui.components.equipmentLabel
import com.offlinelabs.nutcracker.ui.components.forceLabel
import com.offlinelabs.nutcracker.ui.components.levelLabel
import com.offlinelabs.nutcracker.ui.components.mechanicLabel
import com.offlinelabs.nutcracker.ui.components.form.AppAlertDialog
import com.offlinelabs.nutcracker.ui.components.form.AppDialogConfirmButton
import com.offlinelabs.nutcracker.ui.components.form.AppDialogDismissButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.offlinelabs.nutcracker.data.model.ExternalExercise
import com.offlinelabs.nutcracker.data.service.ExternalExerciseService
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.theme.getContrastingTextColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExternalExerciseDetailsDialog(
    exercise: ExternalExercise,
    externalExerciseService: ExternalExerciseService,
    onBack: () -> Unit,
    onImport: () -> Unit
) {
    var currentImageIndex by remember { mutableIntStateOf(0) }
    val pagerState = rememberPagerState { exercise.images.size }
    
    // Auto-advance slideshow
    LaunchedEffect(pagerState) {
        if (exercise.images.size > 1) {
            while (true) {
                delay(3000) // 3 seconds per image
                val nextPage = (pagerState.currentPage + 1) % exercise.images.size
                pagerState.animateScrollToPage(nextPage)
            }
        }
    }
    
    AppAlertDialog(
        onDismissRequest = onBack,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
                Text(
                    text = exercise.name,
                    modifier = Modifier.weight(1f)
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Exercise images slideshow
                if (exercise.images.isNotEmpty()) {
                    item {
                        ExerciseImageSlideshow(
                            images = exercise.images,
                            thumbnail = externalExerciseService.thumbnailModel(exercise.id),
                            externalExerciseService = externalExerciseService,
                            pagerState = pagerState
                        )
                    }
                }
                
                // Exercise details
                item {
                    ExerciseDetailsCard(exercise = exercise)
                }
                
                // Instructions
                if (exercise.instructions.isNotEmpty()) {
                    item {
                        InstructionsCard(instructions = exercise.instructions)
                    }
                }
            }
        },
        confirmButton = {
            AppDialogConfirmButton(
                text = stringResource(R.string.select),
                onClick = onImport,
                leadingIcon = Icons.Filled.Check
            )
        },
        dismissButton = {
            AppDialogDismissButton(onClick = onBack)
        }
    )
}

@Composable
private fun ExerciseImageSlideshow(
    images: List<String>,
    thumbnail: String,
    externalExerciseService: ExternalExerciseService,
    pagerState: androidx.compose.foundation.pager.PagerState
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                // The bundled thumbnail shows at once; the full image fades in over it when it
                // loads. If it can't be fetched (offline) the thumbnail stays, with a small note.
                var fullFailed by remember(page) { mutableStateOf(false) }
                val context = LocalContext.current
                val fullRequest = remember(images[page]) {
                    ImageRequest.Builder(context)
                        .data(externalExerciseService.getImageUrl(images[page]))
                        .crossfade(true)
                        .build()
                }
                Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))) {
                    AsyncImage(
                        model = thumbnail,
                        contentDescription = stringResource(R.string.exercise_image_numbered, page + 1),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    AsyncImage(
                        model = fullRequest,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onSuccess = { fullFailed = false },
                        onError = { fullFailed = true }
                    )
                    if (fullFailed) {
                        Text(
                            text = stringResource(R.string.exercise_preview_offline_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 2,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(8.dp)
                                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            
            // Page indicators
            if (images.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(images.size) { index ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (index == pagerState.currentPage) 
                                        Color.White 
                                    else 
                                        Color.White.copy(alpha = 0.5f),
                                    CircleShape
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseDetailsCard(exercise: ExternalExercise) {
    val cardBackgroundColor = MaterialTheme.colorScheme.surfaceVariant
    val contrastingTextColor = getContrastingTextColor(cardBackgroundColor)
    
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                text = stringResource(R.string.exercise_details),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contrastingTextColor
            )
            
            DetailRow(stringResource(R.string.category), categoryLabel(exercise.category), contrastingTextColor)
            exercise.equipment?.let { DetailRow(stringResource(R.string.equipment), equipmentLabel(it), contrastingTextColor) }
            exercise.force?.let { DetailRow(stringResource(R.string.exercise_force), forceLabel(it), contrastingTextColor) }
            DetailRow(stringResource(R.string.exercise_level), levelLabel(exercise.level), contrastingTextColor)
            exercise.mechanic?.let { DetailRow(stringResource(R.string.exercise_mechanic), mechanicLabel(it), contrastingTextColor) }
            
            val muscleName = com.offlinelabs.nutcracker.ui.components.rememberMuscleLabeler()
            if (exercise.primaryMuscles.isNotEmpty()) {
                DetailRow(stringResource(R.string.primary_muscles), exercise.primaryMuscles.joinToString(", ", transform = muscleName), contrastingTextColor)
            }
            
            if (exercise.secondaryMuscles.isNotEmpty()) {
                DetailRow(stringResource(R.string.secondary_muscles), exercise.secondaryMuscles.joinToString(", ", transform = muscleName), contrastingTextColor)
            }
        }
    }
}

@Composable
private fun InstructionsCard(instructions: List<String>) {
    val cardBackgroundColor = MaterialTheme.colorScheme.surfaceVariant
    val contrastingTextColor = getContrastingTextColor(cardBackgroundColor)
    
    Card(
        modifier = Modifier.fillMaxWidth(),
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
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, contrastingTextColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = contrastingTextColor.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = contrastingTextColor
        )
    }
}

