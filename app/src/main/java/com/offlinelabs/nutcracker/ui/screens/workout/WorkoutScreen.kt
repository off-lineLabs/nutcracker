package com.offlinelabs.nutcracker.ui.screens.workout

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.service.ExerciseImageService
import com.offlinelabs.nutcracker.ui.components.exercise.ExerciseImageSlideshow
import com.offlinelabs.nutcracker.ui.components.exercise.InstructionsCard
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.form.FormDialog
import com.offlinelabs.nutcracker.ui.components.form.FormDialogActions
import com.offlinelabs.nutcracker.ui.components.form.NumericInputRow
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import com.offlinelabs.nutcracker.ui.components.workout.PhaseCue
import com.offlinelabs.nutcracker.ui.components.workout.REST_STEP_SECONDS
import com.offlinelabs.nutcracker.ui.components.workout.formatCountdown
import com.offlinelabs.nutcracker.ui.components.workout.formatElapsed
import com.offlinelabs.nutcracker.ui.components.workout.formatExtraRest
import com.offlinelabs.nutcracker.ui.components.workout.formatRestSetting
import com.offlinelabs.nutcracker.ui.components.workout.millisToNextSecond
import com.offlinelabs.nutcracker.ui.components.workout.parseWeight
import com.offlinelabs.nutcracker.ui.components.workout.parseWholeNumber
import com.offlinelabs.nutcracker.ui.components.workout.phaseCue
import com.offlinelabs.nutcracker.ui.components.workout.restProgress
import com.offlinelabs.nutcracker.ui.components.workout.WEIGHT_STEP_KG
import com.offlinelabs.nutcracker.ui.components.workout.validateWeight
import com.offlinelabs.nutcracker.ui.components.workout.validateWholeNumber
import com.offlinelabs.nutcracker.workout.WorkoutState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the screen can ask of the workout (the controller in the app). */
class WorkoutActions(
    val onDone: () -> Unit,
    val onStartNow: () -> Unit,
    val onRestNow: () -> Unit,
    val onAdjustRest: (Int) -> Unit,
    /** null = keep (reps, or minutes for cardio / weight in kg). */
    val onEdit: (Int?, Double?) -> Unit,
    /** Stepper taps: deltas applied by the controller to the then-current values. */
    val onAdjust: (Int, Double) -> Unit,
    /** Finishes the workout and leaves the screen. */
    val onFinish: () -> Unit
)

// Which value the edit dialog is open for (saved across rotation as an int).
private const val EDIT_NONE = -1
private const val EDIT_REPS = 0
private const val EDIT_WEIGHT = 1
private const val EDIT_MINUTES = 2

private val CardShapeGap = 12.dp

/**
 * The workout tracking screen, bound to the app's workout controller. Back (handled by the caller)
 * leaves the workout running. It leaves by itself once there is no workout, but only after the
 * controller has restored (after process death `state` is null until then).
 *
 * @param topBarActions slot in the top bar, before "Finish" (settings / exercise list buttons).
 */
@Composable
fun WorkoutScreen(
    onNavigateBack: () -> Unit,
    topBarActions: @Composable RowScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as FoodLogApplication
    val controller = remember(app) { app.workoutSessionController }
    val state by controller.state.collectAsStateWithLifecycle()
    val restored by controller.restored.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // The workout ended (finished here or elsewhere): nothing left to show. Not before restore().
    LaunchedEffect(state == null, restored) {
        if (restored && state == null) onNavigateBack()
    }

    val current = state
    if (current == null) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (!restored) CircularProgressIndicator()
            }
        }
        return
    }

    val actions = remember(controller, onNavigateBack) {
        WorkoutActions(
            onDone = controller::done,
            onStartNow = controller::startNow,
            onRestNow = controller::restNow,
            onAdjustRest = controller::adjustRest,
            onEdit = controller::editCurrent,
            onAdjust = { reps, weight -> controller.adjustCurrent(reps, weight) },
            onFinish = { scope.launch { controller.finish(); onNavigateBack() } }
        )
    }
    WorkoutContent(
        state = current,
        exerciseImageService = app.exerciseImageService,
        actions = actions,
        onBack = onNavigateBack,
        topBarActions = topBarActions
    )
}

/**
 * Layout (portrait, one scrolling column): top bar; stopwatch; phase card (label, big timer, rest
 * chips); current set; reps / weight / minutes steppers; main buttons; exercise media.
 * Landscape: left column = stopwatch, phase card, main buttons; right column = set, values, media.
 */
@Composable
fun WorkoutContent(
    state: WorkoutState,
    exerciseImageService: ExerciseImageService?,
    actions: WorkoutActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    topBarActions: @Composable RowScope.() -> Unit = {}
) {
    val now by rememberSecondClock(state)
    var showFinishConfirm by rememberSaveable { mutableStateOf(false) }
    var editTarget by rememberSaveable { mutableIntStateOf(EDIT_NONE) }
    var draft by rememberSaveable { mutableStateOf("") }
    val item = state.currentItem

    fun openEdit(target: Int) {
        draft = when (target) {
            EDIT_REPS -> state.currentReps.toString()
            EDIT_WEIGHT -> formatDecimal(state.currentWeight)
            else -> state.currentMinutes(now).toString()
        }
        editTarget = target
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val landscape = maxWidth > maxHeight
            Column(Modifier.fillMaxSize()) {
                WorkoutTopBar(
                    title = state.routineName,
                    onBack = onBack,
                    onFinish = { showFinishConfirm = true },
                    extraActions = topBarActions
                )
                if (landscape) {
                    Row(
                        Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Column(
                            Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(CardShapeGap)
                        ) {
                            Stopwatch(state, now)
                            PhaseCard(state, now, actions.onAdjustRest)
                        }
                        Column(
                            Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(CardShapeGap)
                        ) {
                            SetAndValues(state, now, actions, ::openEdit)
                            ExerciseMedia(state, exerciseImageService)
                        }
                    }
                } else {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(CardShapeGap)
                    ) {
                        Stopwatch(state, now)
                        PhaseCard(state, now, actions.onAdjustRest)
                        SetAndValues(state, now, actions, ::openEdit)
                        ExerciseMedia(state, exerciseImageService)
                    }
                }
                // Pinned: the phase action never needs scrolling to reach
                Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 3.dp, shadowElevation = 6.dp) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        MainButtons(state, actions)
                    }
                }
            }
        }
    }

    if (showFinishConfirm) {
        val colors = FormDefaults.colors()
        FormDialog(
            title = stringResource(R.string.workout_finish_confirm_title),
            onDismissRequest = { showFinishConfirm = false },
            actions = {
                FormDialogActions(
                    confirmText = stringResource(R.string.workout_finish),
                    onConfirm = { showFinishConfirm = false; actions.onFinish() },
                    onDismiss = { showFinishConfirm = false }
                )
            }
        ) {
            Text(
                text = stringResource(R.string.workout_finish_confirm_message),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.content
            )
        }
    }

    if (item != null && editTarget != EDIT_NONE) {
        val isWeight = editTarget == EDIT_WEIGHT
        val isMinutes = editTarget == EDIT_MINUTES
        val label = stringResource(
            when (editTarget) {
                EDIT_WEIGHT -> R.string.exercise_weight_label
                EDIT_MINUTES -> R.string.minutes
                else -> R.string.reps
            }
        )
        val unit = stringResource(
            when (editTarget) {
                EDIT_WEIGHT -> R.string.kg_unit
                EDIT_MINUTES -> R.string.min_unit
                else -> R.string.reps_unit
            }
        )
        val error = when {
            isWeight -> validateWeight(draft)
            else -> validateWholeNumber(draft, allowZero = !isMinutes)
        }
        val confirm = {
            if (isWeight) parseWeight(draft)?.let { actions.onEdit(null, it) }
            else parseWholeNumber(draft, allowZero = !isMinutes)?.let { actions.onEdit(it, null) }
            editTarget = EDIT_NONE
        }
        FormDialog(
            title = stringResource(R.string.workout_edit_value, label),
            onDismissRequest = { editTarget = EDIT_NONE },
            actions = {
                FormDialogActions(
                    confirmText = stringResource(R.string.save),
                    onConfirm = confirm,
                    onDismiss = { editTarget = EDIT_NONE },
                    confirmEnabled = error == null
                )
            }
        ) {
            NumericInputRow(
                label = label,
                value = draft,
                onValueChange = { draft = it },
                unit = unit,
                errorText = error?.let { stringResource(it.messageRes) },
                imeAction = ImeAction.Done,
                keyboardActions = KeyboardActions(onDone = { if (error == null) confirm() }),
                keyboardType = if (isWeight) KeyboardType.Decimal else KeyboardType.Number
            )
        }
    }
    // The set went away (workout complete) while the dialog was open
    LaunchedEffect(item == null) {
        if (item == null) editTarget = EDIT_NONE
    }
}

/**
 * One clock for the whole screen: epoch ms, updated on every whole second while the screen is
 * started, and immediately when the phase changes (so a fresh phase never starts with a stale time).
 */
@Composable
private fun rememberSecondClock(state: WorkoutState): State<Long> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(System.currentTimeMillis(), state.phase, state.phaseStartedAt, state.restPlannedSeconds) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val t = System.currentTimeMillis()
                value = t
                delay(millisToNextSecond(t))
            }
        }
    }
}

@Composable
private fun WorkoutTopBar(
    title: String,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    extraActions: @Composable RowScope.() -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            modifier = Modifier.weight(1f)
        )
        extraActions()
        TextButton(
            onClick = onFinish,
            colors = ButtonDefaults.textButtonColors(contentColor = FormDefaults.colors().accent)
        ) {
            Text(
                stringResource(R.string.workout_finish_short),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun Stopwatch(state: WorkoutState, now: Long) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.workout_total_time),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatElapsed(now - state.sessionStartedAt),
            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** 0..1 breathing value while [enabled], 0 otherwise. */
@Composable
private fun rememberPulse(enabled: Boolean): Float {
    if (!enabled) return 0f
    val transition = rememberInfiniteTransition(label = "extraRestPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "extraRestPulseValue"
    )
    return pulse
}

@Composable
private fun PhaseCard(state: WorkoutState, now: Long, onAdjustRest: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val cue = phaseCue(state)
    val pulse = rememberPulse(cue == PhaseCue.EXTRA_REST)
    val container: Color
    val content: Color
    when (cue) {
        PhaseCue.ACTIVE, PhaseCue.COMPLETE -> { container = scheme.primaryContainer; content = scheme.onPrimaryContainer }
        PhaseCue.REST -> { container = scheme.tertiaryContainer; content = scheme.onTertiaryContainer }
        PhaseCue.EXTRA_REST -> {
            // The error container is faint in light mode, so the cue is the pulsing thick border
            container = lerp(scheme.errorContainer, scheme.error.copy(alpha = 0.35f), pulse)
            content = scheme.onErrorContainer
        }
    }
    val label = stringResource(
        when (cue) {
            PhaseCue.ACTIVE -> R.string.workout_status_active
            PhaseCue.REST -> R.string.workout_status_rest
            PhaseCue.EXTRA_REST -> R.string.workout_status_extra_rest
            PhaseCue.COMPLETE -> R.string.workout_routine_complete
        }
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        border = if (cue == PhaseCue.EXTRA_REST) {
            BorderStroke(5.dp, scheme.error.copy(alpha = 0.3f + 0.7f * pulse))
        } else null
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (cue) {
                    PhaseCue.EXTRA_REST -> Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(28.dp))
                    PhaseCue.COMPLETE -> Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(28.dp))
                    else -> Unit
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
            val time = when (cue) {
                PhaseCue.ACTIVE -> formatElapsed(state.activeElapsedMillis(now))
                PhaseCue.REST -> formatCountdown(state.remainingRestMillis(now))
                PhaseCue.EXTRA_REST -> formatExtraRest(state.extraRestMillis(now))
                PhaseCue.COMPLETE -> null
            }
            if (time != null) {
                ShrinkText(
                    text = time,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 72.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = content,
                    minSize = 28.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (cue == PhaseCue.REST) {
                LinearProgressIndicator(
                    progress = { restProgress(state.restPlannedSeconds, state.remainingRestMillis(now)) },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    color = content,
                    trackColor = content.copy(alpha = 0.25f)
                )
            }
            RestChips(state.settings.restSeconds, content, onAdjustRest)
        }
    }
}

@Composable
private fun RestChips(restSeconds: Int, content: Color, onAdjustRest: (Int) -> Unit) {
    val chipColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = content.copy(alpha = 0.16f),
        contentColor = content
    )
    val padding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    val restDescription = stringResource(R.string.workout_rest_time, formatRestSetting(restSeconds))
    val minusDescription = stringResource(R.string.workout_rest_minus_cd)
    val plusDescription = stringResource(R.string.workout_rest_plus_cd)
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(
            onClick = { onAdjustRest(-REST_STEP_SECONDS) },
            modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = minusDescription },
            colors = chipColors,
            contentPadding = padding
        ) {
            ShrinkText(stringResource(R.string.workout_rest_minus), MaterialTheme.typography.titleMedium, content, minSize = 11.sp, modifier = Modifier.fillMaxWidth())
        }
        Row(
            Modifier.weight(1.2f).clearAndSetSemantics { contentDescription = restDescription },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(4.dp))
            ShrinkText(
                text = formatRestSetting(restSeconds),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = content,
                minSize = 12.sp,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
        FilledTonalButton(
            onClick = { onAdjustRest(REST_STEP_SECONDS) },
            modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = plusDescription },
            colors = chipColors,
            contentPadding = padding
        ) {
            ShrinkText(stringResource(R.string.workout_rest_plus), MaterialTheme.typography.titleMedium, content, minSize = 11.sp, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SetAndValues(
    state: WorkoutState,
    now: Long,
    actions: WorkoutActions,
    onEdit: (Int) -> Unit
) {
    val item = state.currentItem
    if (item == null) {
        Text(
            text = stringResource(R.string.workout_all_done),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        return
    }
    val setLabel = state.setLabel
    val line = if (setLabel != null) {
        stringResource(
            R.string.workout_set_with_name,
            stringResource(R.string.workout_set_label, setLabel.number, setLabel.total),
            item.name
        )
    } else item.name
    Text(
        text = if (state.phase == com.offlinelabs.nutcracker.workout.WorkoutPhaseKind.REST) stringResource(R.string.workout_up_next, line) else line,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )
    when (item.type) {
        ExerciseType.STRENGTH -> {
            val reps = state.currentReps
            ValueStepper(
                label = stringResource(R.string.reps),
                value = reps.toString(),
                unit = stringResource(R.string.reps_unit),
                onMinus = { actions.onAdjust(-1, 0.0) },
                onPlus = { actions.onAdjust(1, 0.0) },
                onEdit = { onEdit(EDIT_REPS) }
            )
            val weight = state.currentWeight
            ValueStepper(
                label = stringResource(R.string.exercise_weight_label),
                value = formatDecimal(weight),
                unit = stringResource(R.string.kg_unit),
                onMinus = { actions.onAdjust(0, -WEIGHT_STEP_KG) },
                onPlus = { actions.onAdjust(0, WEIGHT_STEP_KG) },
                onEdit = { onEdit(EDIT_WEIGHT) }
            )
        }
        ExerciseType.BODYWEIGHT -> {
            val reps = state.currentReps
            ValueStepper(
                label = stringResource(R.string.reps),
                value = reps.toString(),
                unit = stringResource(R.string.reps_unit),
                onMinus = { actions.onAdjust(-1, 0.0) },
                onPlus = { actions.onAdjust(1, 0.0) },
                onEdit = { onEdit(EDIT_REPS) }
            )
        }
        ExerciseType.CARDIO -> {
            val minutes = state.currentMinutes(now)
            ValueStepper(
                label = stringResource(R.string.minutes),
                value = minutes.toString(),
                unit = stringResource(R.string.min_unit),
                onMinus = { actions.onAdjust(-1, 0.0) },
                onPlus = { actions.onAdjust(1, 0.0) },
                onEdit = { onEdit(EDIT_MINUTES) }
            )
        }
    }
}

@Composable
private fun ValueStepper(
    label: String,
    value: String,
    unit: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onEdit: () -> Unit
) {
    val accent = FormDefaults.colors()
    val buttonColors = IconButtonDefaults.filledIconButtonColors(containerColor = accent.accent, contentColor = accent.onAccent)
    Card(
        modifier = Modifier.fillMaxWidth(),
        // Form-kit pair: readable text on its card in both themes
        colors = CardDefaults.cardColors(containerColor = accent.section)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = accent.contentSecondary
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(onClick = onMinus, modifier = Modifier.size(64.dp), colors = buttonColors) {
                    Icon(
                        Icons.Filled.Remove,
                        contentDescription = stringResource(R.string.workout_decrease_cd, label),
                        modifier = Modifier.size(32.dp)
                    )
                }
                Row(
                    Modifier
                        .weight(1f)
                        .clickable(onClickLabel = stringResource(R.string.workout_edit_value, label), onClick = onEdit)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    ShrinkText(
                        text = value,
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = 52.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = accent.content,
                        minSize = 24.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.titleMedium,
                        color = accent.contentSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                FilledIconButton(onClick = onPlus, modifier = Modifier.size(64.dp), colors = buttonColors) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(R.string.workout_increase_cd, label),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

/** Done + Rest while exercising, Start while resting, Finish when complete. */
@Composable
private fun MainButtons(state: WorkoutState, actions: WorkoutActions) {
    val colors = FormDefaults.colors()
    val primary = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
    val labelStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
    val buttonModifier = Modifier.height(72.dp)
    when (phaseCue(state)) {
        PhaseCue.ACTIVE -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = actions.onDone,
                modifier = buttonModifier.weight(3f),
                colors = primary,
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                ShrinkText(stringResource(R.string.workout_done), labelStyle, colors.onAccent, modifier = Modifier.fillMaxWidth())
            }
            OutlinedButton(
                onClick = actions.onRestNow,
                modifier = buttonModifier.weight(2f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent),
                border = BorderStroke(2.dp, colors.accent),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                ShrinkText(stringResource(R.string.workout_rest_now), MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold), colors.accent, modifier = Modifier.fillMaxWidth())
            }
        }
        PhaseCue.REST, PhaseCue.EXTRA_REST -> Button(
            onClick = actions.onStartNow,
            modifier = buttonModifier.fillMaxWidth(),
            colors = primary
        ) {
            ShrinkText(stringResource(R.string.workout_start_set), labelStyle, colors.onAccent, modifier = Modifier.fillMaxWidth())
        }
        PhaseCue.COMPLETE -> Button(
            onClick = actions.onFinish,
            modifier = buttonModifier.fillMaxWidth(),
            colors = primary
        ) {
            ShrinkText(stringResource(R.string.workout_finish), labelStyle, colors.onAccent, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Images and instructions of the current exercise; each is skipped when the exercise has none. */
@Composable
private fun ExerciseMedia(state: WorkoutState, exerciseImageService: ExerciseImageService?) {
    val item = state.currentItem ?: return
    androidx.compose.runtime.key(item.exerciseId) {
        if (item.imagePaths.isNotEmpty()) {
            ExerciseImageSlideshow(
                imagePaths = item.imagePaths,
                exerciseImageService = exerciseImageService,
                height = 180.dp,
                autoAdvanceMillis = 4_000L
            )
        }
        if (item.instructions.isNotEmpty()) {
            InstructionsCard(instructions = item.instructions, maxListHeight = 96.dp)
        }
    }
}

/** One-line text that shrinks (never wraps or breaks a word) to fit its width. */
@Composable
private fun ShrinkText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    minSize: TextUnit = 12.sp
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color, textAlign = TextAlign.Center, lineHeight = TextUnit.Unspecified),
        maxLines = 1,
        softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = minSize, maxFontSize = style.fontSize, stepSize = 0.5.sp)
    )
}
