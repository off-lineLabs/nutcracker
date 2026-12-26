package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.ui.components.ExerciseNotesCard
import com.offlinelabs.nutcracker.ui.components.ExerciseNotesTab
import com.offlinelabs.nutcracker.ui.components.SessionNoteDialog
import com.offlinelabs.nutcracker.ui.components.SessionNoteEdit
import com.offlinelabs.nutcracker.ui.components.latestLog
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.exercise.ExerciseImageSlideshow
import com.offlinelabs.nutcracker.ui.components.exercise.InstructionsCard
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.Gym
import com.offlinelabs.nutcracker.data.gymLabel
import com.offlinelabs.nutcracker.ui.components.gym.GymPickerSheet
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import androidx.compose.foundation.BorderStroke
import com.offlinelabs.nutcracker.ui.components.gym.gymPickerOptions
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextOverflow
import com.offlinelabs.nutcracker.data.repo.FoodLogRepository
import com.offlinelabs.nutcracker.data.service.ExternalExerciseService
import com.offlinelabs.nutcracker.data.service.ExerciseImageService
import kotlinx.coroutines.delay
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.ui.theme.getContrastingTextColor
import com.offlinelabs.nutcracker.data.workout.resolveAlternative
import com.offlinelabs.nutcracker.ui.components.workout.formatRestMinSec
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.data.workout.WorkoutSettingsDefaults
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedExerciseDetailsDialog(
    exercise: Exercise,
    externalExerciseService: ExternalExerciseService? = null,
    exerciseImageService: ExerciseImageService? = null,
    foodLogRepository: FoodLogRepository? = null,
    /** The exercise's gym (may be a hidden one), for the header label. Null for shared exercises. */
    gym: Gym? = null,
    /** Visible gyms, the targets of "Copy to another gym". */
    gyms: List<Gym> = emptyList(),
    /**
     * Called with the target gym id (null = shared) and whether the copy stays in sync with this
     * exercise. When null the copy action is hidden.
     */
    onCopyToGym: ((Long?, Boolean) -> Unit)? = null,
    /** All exercises, to look up the alternative's name (see [resolveAlternative]). */
    exercises: List<Exercise> = emptyList(),
    /** Gym being viewed (null = all gyms), used to judge whether the alternative is available. */
    viewGymId: Long? = null,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onCheckIn: () -> Unit
) {
    val imagePaths = exercise.imagePaths
    val pagerState = rememberPagerState { imagePaths.size }
    val copyTargets = remember(gyms, exercise.gymId) {
        gymPickerOptions(gyms, excludeGymId = exercise.gymId, excludeShared = exercise.gymId == null)
    }
    var showCopyPicker by rememberSaveable { mutableStateOf(false) }
    // Target picked in the sheet, waiting for the "keep in sync?" answer
    var askSync by rememberSaveable { mutableStateOf(false) }
    var copyTarget by rememberSaveable { mutableStateOf<Long?>(null) }
    val app = LocalContext.current.applicationContext as? FoodLogApplication
    var notesTab by rememberSaveable { mutableStateOf(app?.settingsManager?.exerciseNotesTab ?: ExerciseNotesTab.NOTES) }
    var noteEdit by rememberSaveable(stateSaver = SessionNoteEdit.NullableSaver) { mutableStateOf<SessionNoteEdit?>(null) }
    val logs by produceState<List<ExerciseLog>?>(null, exercise.id, foodLogRepository) {
        foodLogRepository?.getLogsForExercises(listOf(exercise.id))?.collect { value = it }
    }
    
    // Auto-advance slideshow if there are multiple images
    LaunchedEffect(pagerState) {
        if (imagePaths.size > 1) {
            while (true) {
                delay(3000) // 3 seconds per image
                val nextPage = (pagerState.currentPage + 1) % imagePaths.size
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = exercise.name)
                    if (gym != null) {
                        Text(
                            text = gymLabel(gym.name, gym.unit),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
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
                if (imagePaths.isNotEmpty()) {
                    item {
                        ExerciseImageSlideshow(
                            imagePaths = imagePaths,
                            exerciseImageService = exerciseImageService,
                            wholeImages = true,
                            recoveryExerciseId = exercise.id,
                            recoveryName = exercise.name
                        )
                    }
                }
                
                // Personal Data card (moved from swipable content)
                item {
                    val alternativeName = remember(exercise, exercises, viewGymId) {
                        resolveAlternative(exercise, exercises.associateBy { it.id }, viewGymId)?.name
                    }
                    PersonalDataCard(
                        exercise = exercise,
                        foodLogRepository = foodLogRepository,
                        alternativeName = alternativeName,
                        onEdit = onEdit
                    )
                }
                
                item {
                    ExerciseNotesCard(
                        notes = exercise.notes,
                        logs = logs,
                        target = logs?.let(::latestLog),
                        tab = notesTab,
                        onTabChange = { notesTab = it; app?.settingsManager?.exerciseNotesTab = it },
                        onEditNote = { noteEdit = it },
                        noTargetText = stringResource(R.string.exercise_journal_no_check_in),
                        // Like the cards around it
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }

                if (onCopyToGym != null && copyTargets.isNotEmpty()) {
                    item {
                        // The theme's primary is navy on a navy surface in dark mode; the form
                        // accent is primary in light and a max-contrast shade in dark.
                        val copyColor = FormDefaults.colors().accent
                        OutlinedButton(
                            onClick = { showCopyPicker = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = copyColor),
                            border = BorderStroke(1.dp, copyColor.copy(alpha = 0.6f))
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.gym_copy_action))
                        }
                    }
                }

                // Exercise details
                item {
                    ExerciseDetailsCard(exercise = exercise)
                }
                
                // Instructions card (simplified from swipable content)
                item {
                    InstructionsCard(exercise.instructions)
                }
            }
        },
        confirmButton = {
            AppDialogConfirmButton(
                text = stringResource(R.string.check_in_exercise),
                onClick = onCheckIn,
                leadingIcon = Icons.Filled.CheckCircle
            )
        },
        dismissButton = {
            AppDialogDismissButton(onClick = onBack, text = stringResource(R.string.close))
        }
    )

    noteEdit?.let { edit ->
        SessionNoteDialog(
            edit = edit,
            // App scope: the note is saved even if the dialog closes right away
            onSave = { logId, note -> foodLogRepository?.let { repo -> app?.appScope?.launch { repo.updateExerciseLogNote(logId, note) } } },
            onDismiss = { noteEdit = null }
        )
    }

    if (showCopyPicker && onCopyToGym != null) {
        GymPickerSheet(
            title = stringResource(R.string.gym_copy_action),
            subtitle = stringResource(R.string.gym_copy_subtitle),
            options = copyTargets,
            onSelected = { target ->
                showCopyPicker = false
                copyTarget = target
                askSync = true
            },
            onDismiss = { showCopyPicker = false }
        )
    }

    if (askSync && onCopyToGym != null) {
        val target = copyTarget
        val targetName = gyms.firstOrNull { it.id == target }?.let { gymLabel(it.name, it.unit) }
            ?: stringResource(R.string.gym_all_gyms_shared)
        AppAlertDialog(
            onDismissRequest = { askSync = false },
            icon = { Icon(Icons.Filled.Sync, contentDescription = null) },
            title = { Text(stringResource(R.string.sync_dialog_title)) },
            text = { Text(stringResource(R.string.sync_dialog_message, targetName)) },
            confirmButton = {
                AppDialogConfirmButton(
                    text = stringResource(R.string.sync_keep),
                    onClick = { askSync = false; onCopyToGym(target, true) }
                )
            },
            dismissButton = {
                AppDialogDismissButton(
                    onClick = { askSync = false; onCopyToGym(target, false) },
                    text = stringResource(R.string.sync_independent)
                )
            }
        )
    }
}

@Composable
private fun ExerciseDetailsCard(exercise: Exercise) {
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
            exercise.level?.let { DetailRow(stringResource(R.string.exercise_level), levelLabel(it), contrastingTextColor) }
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
private fun PersonalDataCard(
    exercise: Exercise,
    foodLogRepository: FoodLogRepository? = null,
    alternativeName: String? = null,
    onEdit: () -> Unit
) {
    val cardBackgroundColor = MaterialTheme.colorScheme.surfaceVariant
    val contrastingTextColor = getContrastingTextColor(cardBackgroundColor)
    
    val appContext = LocalContext.current.applicationContext
    val globalRestSeconds = remember(appContext) {
        (appContext as? FoodLogApplication)?.settingsManager?.workoutRestSeconds ?: WorkoutSettingsDefaults.REST_SECONDS
    }

    // Fetch maximum weight recorded
    var maxWeight by remember { mutableStateOf(0.0) }
    
    LaunchedEffect(exercise.id, foodLogRepository) {
        foodLogRepository?.getMaxWeightForExercise(exercise.id)?.collect { weight ->
            maxWeight = weight ?: 0.0
        }
    }
    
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row with centered title and edit button
            Box(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Centered title
                Text(
                    text = stringResource(R.string.personal_data),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contrastingTextColor,
                    modifier = Modifier.align(Alignment.Center)
                )
                // Edit button on the right
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .minimumInteractiveComponentSize()
                        .size(24.dp)
                ) {
                    Icon(
                        Icons.Filled.Edit, 
                        contentDescription = stringResource(R.string.edit_exercise),
                        modifier = Modifier.size(18.dp),
                        tint = contrastingTextColor
                    )
                }
            }
            
            PersonalDataRow(stringResource(R.string.default_weight), stringResource(R.string.kg_value_format, exercise.defaultWeight.toString()), contrastingTextColor)
            PersonalDataRow(stringResource(R.string.maximum_weight), stringResource(R.string.kg_value_format, maxWeight.toString()), contrastingTextColor)
            PersonalDataRow(stringResource(R.string.default_reps), exercise.defaultReps.toString(), contrastingTextColor)
            PersonalDataRow(stringResource(R.string.default_sets), exercise.defaultSets.toString(), contrastingTextColor)
            
            exercise.kcalBurnedPerUnit?.let { 
                val label = when (ExerciseCategoryMapper.getExerciseType(exercise.category)) {
                    ExerciseType.STRENGTH -> stringResource(R.string.kcal_per_set)
                    ExerciseType.CARDIO -> stringResource(R.string.kcal_per_minute)
                    ExerciseType.BODYWEIGHT -> stringResource(R.string.kcal_per_rep)
                }
                PersonalDataRow(label, it.toString(), contrastingTextColor)
            }

            // Always shown, so the fields are discoverable: the exercise's own value or what applies instead
            PersonalDataRow(
                stringResource(R.string.exercise_rest_label),
                exercise.restSeconds?.let { formatRestMinSec(it) }
                    ?: stringResource(R.string.exercise_rest_workout_setting, formatRestMinSec(globalRestSeconds)),
                contrastingTextColor
            )
            if (showsRirField(ExerciseCategoryMapper.getExerciseType(exercise.category))) {
                PersonalDataRow(
                    stringResource(R.string.exercise_rir_label),
                    exercise.rirTarget?.toString() ?: stringResource(R.string.exercise_rir_not_set),
                    contrastingTextColor
                )
            }
            alternativeName?.let {
                PersonalDataRow(stringResource(R.string.exercise_alt_label), it, contrastingTextColor, icon = Icons.Filled.AltRoute)
            }
        }
    }
}

@Composable
private fun PersonalDataRow(
    label: String,
    value: String,
    contrastingTextColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contrastingTextColor.copy(alpha = 0.7f), modifier = Modifier.padding(end = 6.dp).size(16.dp))
        }
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = contrastingTextColor.copy(alpha = 0.7f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = contrastingTextColor,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f).padding(start = 12.dp)
        )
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


