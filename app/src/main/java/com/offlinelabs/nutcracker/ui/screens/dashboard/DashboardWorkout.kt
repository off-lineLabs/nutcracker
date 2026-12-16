package com.offlinelabs.nutcracker.ui.screens.dashboard

import com.offlinelabs.nutcracker.ui.components.form.AppAlertDialog
import com.offlinelabs.nutcracker.ui.components.form.FormDialogStackedActions
import com.offlinelabs.nutcracker.ui.components.form.FormStackedAction
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.GymSelection
import com.offlinelabs.nutcracker.data.gymLabel
import com.offlinelabs.nutcracker.data.resolveGymSelection
import com.offlinelabs.nutcracker.data.workout.FreshnessLevel
import com.offlinelabs.nutcracker.data.workout.RoutineFreshness
import com.offlinelabs.nutcracker.data.workout.routineFreshness
import com.offlinelabs.nutcracker.ui.components.gym.GymDropdown
import com.offlinelabs.nutcracker.ui.components.gym.selectedGymOrNull
import com.offlinelabs.nutcracker.ui.components.routine.routinesForGym
import com.offlinelabs.nutcracker.ui.components.workout.RelativeDay
import com.offlinelabs.nutcracker.ui.components.workout.formatElapsed
import com.offlinelabs.nutcracker.ui.components.workout.groupRoutinesByGym
import com.offlinelabs.nutcracker.ui.components.workout.relativeDay
import com.offlinelabs.nutcracker.ui.theme.AppTheme
import com.offlinelabs.nutcracker.ui.theme.tabular
import com.offlinelabs.nutcracker.workout.WorkoutSessionController
import com.offlinelabs.nutcracker.workout.WorkoutStartResult
import com.offlinelabs.nutcracker.workout.WorkoutState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Play button on the Exercise tab; while a workout runs it becomes "Resume workout · mm:ss". */
@Composable
internal fun WorkoutFab(state: WorkoutState?, onStart: () -> Unit, onResume: () -> Unit) {
    // Brand-red container with a computed-contrast glyph; the M3 FAB shape (16 dp), not the 24 dp blob
    val container = AppTheme.extendedColors.exerciseFill
    val content = AppTheme.extendedColors.onExerciseFill
    val fabShape = MaterialTheme.shapes.medium
    if (state == null) {
        FloatingActionButton(onClick = onStart, containerColor = container, contentColor = content, shape = fabShape) {
            Icon(Icons.Filled.PlayArrow, contentDescription = stringResource(R.string.workout_start_fab_cd))
        }
    } else {
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(state.sessionStartedAt) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1000)
            }
        }
        ExtendedFloatingActionButton(
            onClick = onResume,
            containerColor = container,
            contentColor = content,
            shape = fabShape,
            icon = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
            text = {
                Text(
                    stringResource(R.string.workout_resume_fab, formatElapsed(state.workoutElapsedMillis(now))),
                    style = LocalTextStyle.current.tabular(),
                    maxLines = 1
                )
            }
        )
    }
}

/**
 * Bottom sheet that starts a workout: a gym switch (local to the sheet, preselected by the caller),
 * the last workout at any gym, and the routines with how long ago each was done.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DashboardState.WorkoutPickerSheet(
    controller: WorkoutSessionController,
    activeState: WorkoutState?,
    pickerGymId: Long?,
    onPickerGymChange: (Long?) -> Unit,
    onDismiss: () -> Unit,
    onOpenWorkout: () -> Unit
) {
    val repo = foodLogRepository
    val lastByRoutine by remember(repo) {
        repo.observeRoutineLastCheckIns().map { list -> list.associate { it.routineId to it.lastCheckIn } }
    }.collectAsStateWithLifecycle(emptyMap())
    val lastAny by remember(repo) { repo.observeLastRoutineCheckIn() }.collectAsStateWithLifecycle(null)
    val today = remember { LocalDate.now() }
    val dateFormat = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }

    val selection = resolveGymSelection(pickerGymId, gyms)
    val localGymId = (selection as? GymSelection.Specific)?.gymId
    val listed = routinesForGym(routines, localGymId)
    val groups = if (localGymId == null) groupRoutinesByGym(listed, gyms) else null

    var starting by remember { mutableStateOf(false) }
    var conflictRoutineId by rememberSaveable { mutableStateOf<Long?>(null) }
    var noExercisesRoutineId by rememberSaveable { mutableStateOf<Long?>(null) }

    fun attemptStart(routineId: Long, replaceActive: Boolean) {
        if (starting) return
        starting = true
        noExercisesRoutineId = null
        coroutineScope.launch {
            try {
                if (replaceActive) {
                    // Don't end the running workout for a routine that can't start
                    if (!controller.canStart(routineId)) {
                        noExercisesRoutineId = routineId
                        return@launch
                    }
                    controller.finish()
                }
                when (val result = controller.start(routineId)) {
                    is WorkoutStartResult.Started -> {
                        onDismiss()
                        onOpenWorkout()
                    }
                    is WorkoutStartResult.AlreadyActive -> {
                        if (result.state.routineId == routineId) {
                            onDismiss()
                            onOpenWorkout()
                        } else {
                            conflictRoutineId = routineId
                        }
                    }
                    is WorkoutStartResult.Failed -> {
                        if (result.reason == WorkoutStartResult.Failed.Reason.NO_EXERCISES) {
                            noExercisesRoutineId = routineId
                        } else {
                            onDismiss()
                            snackbarHostState.showSnackbar(context.getString(R.string.workout_start_failed))
                        }
                    }
                }
            } finally {
                starting = false
            }
        }
    }

    val rowContent: @Composable (com.offlinelabs.nutcracker.data.model.Routine) -> Unit = { routine ->
        val lastCheckIn = lastByRoutine[routine.id]
        val freshness = routineFreshness(lastCheckIn, today)
        RoutineRow(
            name = routine.name,
            freshness = freshness,
            date = lastCheckIn?.let { runCatching { LocalDate.parse(it.trim().take(10)).format(dateFormat) }.getOrNull() },
            onClick = { attemptStart(routine.id, replaceActive = false) }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item(key = "title") {
                Text(
                    text = stringResource(R.string.workout_picker_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            item(key = "gym") {
                GymDropdown(
                    selectedGym = selectedGymOrNull(selection, gyms),
                    gyms = gyms,
                    onSelectAll = { onPickerGymChange(null) },
                    onSelectGym = { onPickerGymChange(it) },
                    onAddGym = {
                        onDismiss()
                        gymDialogsState.showAdd = true
                    },
                    onManageGyms = {
                        onDismiss()
                        gymDialogsState.showManage = true
                    }
                )
            }
            lastAny?.let { last ->
                item(key = "last") {
                    val whenText = relativeDayText(
                        relativeDay(routineFreshness(last.logDateTime, today).daysSince)
                    )
                    val gymName = last.gymName?.let { gymLabel(it, last.gymUnit) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (gymName != null) {
                                stringResource(R.string.workout_last_banner, last.routineName, gymName, whenText)
                            } else {
                                stringResource(R.string.workout_last_banner_no_gym, last.routineName, whenText)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            if (noExercisesRoutineId != null) {
                item(key = "no_exercises") {
                    Text(
                        text = stringResource(R.string.workout_routine_no_exercises),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
            if (listed.isEmpty()) {
                item(key = "empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(
                                if (localGymId == null) R.string.workout_picker_empty_all else R.string.workout_picker_empty
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = {
                            onDismiss()
                            showRoutines = true
                        }) {
                            Text(stringResource(R.string.workout_picker_open_routines))
                        }
                    }
                }
            } else if (groups != null) {
                groups.forEach { group ->
                    if (group.gym != null) {
                        item(key = "gym_${group.gym.id}") {
                            Text(
                                text = gymLabel(group.gym.name, group.gym.unit),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)
                            )
                        }
                    }
                    items(group.routines.size, key = { "r_${group.routines[it].id}" }) { rowContent(group.routines[it]) }
                }
            } else {
                items(listed.size, key = { "r_${listed[it].id}" }) { rowContent(listed[it]) }
            }
        }
    }

    val conflictId = conflictRoutineId
    val conflictRoutine = conflictId?.let { id -> routines.firstOrNull { it.id == id } }
    if (conflictRoutine != null && activeState != null) {
        AppAlertDialog(
            onDismissRequest = { conflictRoutineId = null },
            title = { Text(stringResource(R.string.workout_active_title)) },
            text = { Text(stringResource(R.string.workout_active_message, activeState.routineName)) },
            scrollable = true,
            confirmButton = {
                FormDialogStackedActions(
                    primaryText = stringResource(R.string.workout_resume),
                    onPrimary = {
                        conflictRoutineId = null
                        onDismiss()
                        onOpenWorkout()
                    },
                    secondary = listOf(
                        FormStackedAction(stringResource(R.string.workout_finish_and_start, conflictRoutine.name)) {
                            conflictRoutineId = null
                            attemptStart(conflictRoutine.id, replaceActive = true)
                        }
                    ),
                    onDismiss = { conflictRoutineId = null }
                )
            }
        )
    }
}

@Composable
private fun RoutineRow(name: String, freshness: RoutineFreshness, date: String?, onClick: () -> Unit) {
    val whenText = relativeDayText(relativeDay(freshness.daysSince))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FreshnessRing(freshness)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2
            )
            Text(
                text = if (date != null) stringResource(R.string.workout_last_done_format, whenText, date) else whenText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** An arc filled by how long ago the routine was done, coloured by its freshness level. */
@Composable
private fun FreshnessRing(freshness: RoutineFreshness) {
    val colors = MaterialTheme.colorScheme
    val color = when (freshness.level) {
        FreshnessLevel.TODAY -> AppTheme.extendedColors.success
        FreshnessLevel.RECENT -> colors.outline
        FreshnessLevel.DUE -> colors.tertiary
        FreshnessLevel.OVERDUE -> colors.error
        FreshnessLevel.NEVER -> colors.outline
    }
    val track = colors.outlineVariant
    Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            val topLeft = Offset(stroke / 2, stroke / 2)
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            drawArc(
                color, -90f, 360f * freshness.ringFraction, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        if (freshness.level == FreshnessLevel.TODAY) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun relativeDayText(day: RelativeDay): String = when (day) {
    RelativeDay.Never -> stringResource(R.string.workout_when_never)
    RelativeDay.Today -> stringResource(R.string.workout_when_today)
    RelativeDay.Yesterday -> stringResource(R.string.workout_when_yesterday)
    is RelativeDay.DaysAgo -> pluralStringResource(R.plurals.workout_when_days_ago, day.days, day.days)
}
