package com.offlinelabs.nutcracker.ui.screens.workout

import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.ui.components.ExerciseNotesCard
import com.offlinelabs.nutcracker.ui.components.ExerciseNotesTab
import com.offlinelabs.nutcracker.ui.components.SessionNoteDialog
import com.offlinelabs.nutcracker.ui.components.SessionNoteEdit
import com.offlinelabs.nutcracker.ui.components.workoutLogOf
import androidx.compose.material.icons.filled.EditNote
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.offlinelabs.nutcracker.workout.WorkoutTimerService
import com.offlinelabs.nutcracker.workout.shouldRequestNotificationPermission
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import com.offlinelabs.nutcracker.data.ScrollHand
import com.offlinelabs.nutcracker.data.workout.PaceMotion
import com.offlinelabs.nutcracker.data.workout.WorkoutSettingsDefaults
import com.offlinelabs.nutcracker.ui.components.form.CompactNumberField
import com.offlinelabs.nutcracker.ui.components.form.FieldErrorText
import com.offlinelabs.nutcracker.ui.components.workout.paceFill
import com.offlinelabs.nutcracker.ui.components.workout.paceReps
import com.offlinelabs.nutcracker.ui.components.workout.parseRestInput
import com.offlinelabs.nutcracker.ui.components.workout.restSecondsOrNull
import com.offlinelabs.nutcracker.ui.components.workout.validateRestInput
import com.offlinelabs.nutcracker.workout.WorkoutPhaseKind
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
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.AppTopBar
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.service.ExerciseImageService
import com.offlinelabs.nutcracker.ui.components.exercise.ExerciseImageSlideshow
import com.offlinelabs.nutcracker.ui.components.exercise.InstructionsCard
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.form.FormDialog
import com.offlinelabs.nutcracker.ui.components.form.FormDialogActions
import com.offlinelabs.nutcracker.ui.components.form.NumberEditDialog
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import com.offlinelabs.nutcracker.ui.components.workout.NextUp
import com.offlinelabs.nutcracker.ui.components.workout.PhaseCue
import com.offlinelabs.nutcracker.ui.components.workout.nextUp
import com.offlinelabs.nutcracker.ui.components.workout.showDoneRow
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
import com.offlinelabs.nutcracker.workout.WorkoutItem
import com.offlinelabs.nutcracker.workout.WorkoutState
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.Gym
import com.offlinelabs.nutcracker.ui.components.dialogs.SingleExercisePickerDialog
import com.offlinelabs.nutcracker.ui.components.dialogs.AddExerciseDialog
import com.offlinelabs.nutcracker.ui.navigation.LocalNavigator
import com.offlinelabs.nutcracker.ui.navigation.Screen
import com.offlinelabs.nutcracker.ui.screens.exercise.LocalExerciseFlow
import com.offlinelabs.nutcracker.ui.screens.exercise.WorkoutForm
import com.offlinelabs.nutcracker.ui.screens.exercise.WorkoutPick
import com.offlinelabs.nutcracker.ui.screens.exercise.insertExerciseWithExternalData
import com.offlinelabs.nutcracker.util.logger.AppLogger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the screen can ask of the workout (the controller in the app). */
class WorkoutActions(
    val onDone: () -> Unit,
    val onStartNow: () -> Unit,
    val onAdjustRest: (Int) -> Unit,
    /** null = keep (reps, or minutes for cardio / weight in kg). */
    val onEdit: (Int?, Double?) -> Unit,
    /** Stepper taps: deltas applied by the controller to the then-current values. */
    val onAdjust: (Int, Double) -> Unit,
    /** Finishes the workout and leaves the screen. */
    val onFinish: () -> Unit,
    /** Sets the global rest time (seconds; the controller clamps it). */
    val onSetRest: (Int) -> Unit = {},
    val onSetAutoStart: (Boolean) -> Unit = {},
    val onJump: (Long) -> Unit = {},
    val onSkip: () -> Unit = {},
    val onTempoUp: (Int) -> Unit = {},
    val onTempoDown: (Int) -> Unit = {},
    val onHoldTop: (Int) -> Unit = {},
    val onHoldBottom: (Int) -> Unit = {},
    val onPaceMotion: (PaceMotion) -> Unit = {},
    val onKeepScreenOn: (Boolean) -> Unit = {},
    val onSound: (Boolean) -> Unit = {},
    val onVibrate: (Boolean) -> Unit = {},
    val onPause: () -> Unit = {},
    val onResume: () -> Unit = {},
    /** Edits the last done set (null = keep; reps, or minutes for cardio / weight in kg). */
    val onEditLast: (Int?, Double?) -> Unit = { _, _ -> },
    /** Stepper taps on the last done set: deltas applied to its then-current values. */
    val onAdjustLast: (Int, Double) -> Unit = { _, _ -> },
    /** Swaps the current exercise to its alternative, or back to the slot's own exercise (this session only). */
    val onSwap: () -> Unit = {},
    /** Does the exercise with this id instead of the current one (this session only). */
    val onReplace: (Long) -> Unit = {},
    /** The exercises "Replace for this session" can offer (loaded when the picker opens). */
    val loadReplacementCandidates: suspend () -> List<Exercise> = { emptyList() },
    /** Gyms for the picker's gym labels. */
    val gyms: List<Gym> = emptyList(),
    /** "From exercise database" in the replace picker (null hides it). */
    val onReplaceFromDatabase: (() -> Unit)? = null,
    /** "New exercise" in the replace picker (null hides it). */
    val onReplaceWithNew: (() -> Unit)? = null
)

/** Workout settings kept outside [WorkoutState] (read from and written to the app settings). */
data class WorkoutUiPrefs(
    val tempoUpSeconds: Int = WorkoutSettingsDefaults.TEMPO_SECONDS,
    val tempoDownSeconds: Int = WorkoutSettingsDefaults.TEMPO_SECONDS,
    val holdTopSeconds: Int = WorkoutSettingsDefaults.HOLD_SECONDS,
    val holdBottomSeconds: Int = WorkoutSettingsDefaults.HOLD_SECONDS,
    val paceMotion: PaceMotion = WorkoutSettingsDefaults.PACE_MOTION,
    val keepScreenOn: Boolean = WorkoutSettingsDefaults.KEEP_SCREEN_ON,
    val sound: Boolean = WorkoutSettingsDefaults.SOUND,
    val vibrate: Boolean = WorkoutSettingsDefaults.VIBRATE
)

/** The journal shown in the workout: past and current check-ins of the exercises on screen. */
class WorkoutJournal(
    /** Check-ins of the current and the last done exercise; null while loading. */
    val logs: List<ExerciseLog>? = null,
    val tab: ExerciseNotesTab = ExerciseNotesTab.NOTES,
    val onTabChange: (ExerciseNotesTab) -> Unit = {},
    /** Saves the note of a check-in (null removes it). */
    val onSaveNote: (Long, String?) -> Unit = { _, _ -> }
)

private val PaceStripWidth = 28.dp

// Which value the edit dialog is open for (saved across rotation as an int).
private const val EDIT_NONE = -1
private const val EDIT_REPS = 0
private const val EDIT_WEIGHT = 1
private const val EDIT_MINUTES = 2
// The same values of the last done set (target - EDIT_LAST_OFFSET = the value kind)
private const val EDIT_LAST_OFFSET = 3
private const val EDIT_LAST_REPS = EDIT_REPS + EDIT_LAST_OFFSET
private const val EDIT_LAST_WEIGHT = EDIT_WEIGHT + EDIT_LAST_OFFSET
private const val EDIT_LAST_MINUTES = EDIT_MINUTES + EDIT_LAST_OFFSET

private const val PAUSED_DIM_ALPHA = 0.45f

private val CardShapeGap = 8.dp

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
    /** The workout was finished here; gets the finished session's id (default: just leave). */
    onFinished: (sessionId: Long) -> Unit = { onNavigateBack() },
    topBarActions: @Composable RowScope.() -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as FoodLogApplication
    val controller = remember(app) { app.workoutSessionController }
    val state by controller.state.collectAsStateWithLifecycle()
    val restored by controller.restored.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val settings = remember(app) { app.settingsManager }
    // Seeded from the settings and written back on change (the settings aren't observable)
    var tempoUp by rememberSaveable { mutableIntStateOf(settings.workoutTempoUpSeconds) }
    var tempoDown by rememberSaveable { mutableIntStateOf(settings.workoutTempoDownSeconds) }
    var holdTop by rememberSaveable { mutableIntStateOf(settings.workoutHoldTopSeconds) }
    var holdBottom by rememberSaveable { mutableIntStateOf(settings.workoutHoldBottomSeconds) }
    var paceMotion by rememberSaveable { mutableStateOf(settings.workoutPaceMotion) }
    var keepScreenOn by rememberSaveable { mutableStateOf(settings.workoutKeepScreenOn) }
    var sound by rememberSaveable { mutableStateOf(settings.workoutSound) }
    var vibrate by rememberSaveable { mutableStateOf(settings.workoutVibrate) }

    // The workout ended (finished here or elsewhere): nothing left to show. Not before restore().
    var finishing by remember { mutableStateOf(false) }
    val exerciseFlow = LocalExerciseFlow.current
    val navigator = LocalNavigator.current
    LaunchedEffect(state == null, restored) {
        // Finishing here navigates to the summary itself; don't also go back
        if (restored && state == null && !finishing) onNavigateBack()
        // Nothing left to replace into: drop a form left open
        if (restored && state == null) exerciseFlow?.workoutForm = null
    }
    // Back from the exercise database: a pick opens the prefilled form; a plain back drops the wait
    LaunchedEffect(Unit) { exerciseFlow?.settleWorkoutPick() }

    // Notifications permission (API 33+): asked once per install; a denial just hides the notification
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // The service's first post was blocked; starting it again re-posts the notification
        if (granted) WorkoutTimerService.ensureRunning(context)
    }
    // Keeps the workout alive in the background (timer notification, alert, wake lock); started from
    // the foreground only
    // Re-checked on every phase change, in case an earlier start didn't take
    LaunchedEffect(state != null, state?.phase) {
        if (state != null) {
            WorkoutTimerService.ensureRunning(context)
            val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (shouldRequestNotificationPermission(Build.VERSION.SDK_INT, granted, settings.workoutNotificationPermissionAsked)) {
                settings.workoutNotificationPermissionAsked = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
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

    val gyms by remember(app) { app.foodLogRepository.getVisibleGyms() }.collectAsStateWithLifecycle(emptyList())
    val maxWeights by remember(app) { app.foodLogRepository.getMaxWeights() }.collectAsStateWithLifecycle(emptyMap())
    val journalIds = setOfNotNull(current.currentItem?.exerciseId, current.lastDoneSet?.item?.exerciseId).sorted()
    val journalLogs by remember(app, journalIds) { app.foodLogRepository.getLogsForExercises(journalIds) }
        .collectAsStateWithLifecycle(null)
    var notesTab by rememberSaveable { mutableStateOf(settings.exerciseNotesTab) }
    val workoutGymId = current.gymId
    val actions = remember(controller, onNavigateBack, onFinished, gyms, exerciseFlow, workoutGymId) {
        WorkoutActions(
            onDone = controller::done,
            onStartNow = controller::startNow,
            onAdjustRest = controller::adjustRest,
            onEdit = controller::editCurrent,
            onAdjust = { reps, weight -> controller.adjustCurrent(reps, weight) },
            onFinish = {
                val sessionId = current.sessionId
                finishing = true
                scope.launch { controller.finish(); onFinished(sessionId) }
            },
            onSetRest = controller::setRest,
            onSetAutoStart = controller::setAutoStart,
            onJump = controller::jumpTo,
            onSkip = controller::skip,
            onTempoUp = {
                val v = WorkoutSettingsDefaults.clampTempo(it)
                tempoUp = v; settings.workoutTempoUpSeconds = v
            },
            onTempoDown = {
                val v = WorkoutSettingsDefaults.clampTempo(it)
                tempoDown = v; settings.workoutTempoDownSeconds = v
            },
            onHoldTop = {
                val v = WorkoutSettingsDefaults.clampHold(it)
                holdTop = v; settings.workoutHoldTopSeconds = v
            },
            onHoldBottom = {
                val v = WorkoutSettingsDefaults.clampHold(it)
                holdBottom = v; settings.workoutHoldBottomSeconds = v
            },
            onPaceMotion = { paceMotion = it; settings.workoutPaceMotion = it },
            onKeepScreenOn = { keepScreenOn = it; settings.workoutKeepScreenOn = it },
            onSound = { sound = it; settings.workoutSound = it },
            onVibrate = { vibrate = it; settings.workoutVibrate = it },
            onPause = controller::pause,
            onResume = controller::resume,
            onEditLast = controller::editLastDone,
            onAdjustLast = { reps, weight -> controller.adjustLastDone(reps, weight) },
            onSwap = controller::swapToAlternative,
            onReplace = controller::replaceCurrent,
            loadReplacementCandidates = controller::replacementCandidates,
            gyms = gyms,
            onReplaceFromDatabase = exerciseFlow?.let { flow ->
                {
                    flow.workoutPick = WorkoutPick(workoutGymId)
                    navigator.navigate(Screen.ExerciseSearch)
                }
            },
            onReplaceWithNew = exerciseFlow?.let { flow -> { flow.workoutForm = WorkoutForm(workoutGymId) } }
        )
    }
    exerciseFlow?.workoutForm?.let { form ->
        WorkoutAddExerciseDialog(form, app, controller, onClose = { exerciseFlow.workoutForm = null })
    }
    WorkoutContent(
        state = current,
        exerciseImageService = app.exerciseImageService,
        actions = actions,
        onBack = onNavigateBack,
        prefs = WorkoutUiPrefs(tempoUp, tempoDown, holdTop, holdBottom, paceMotion, keepScreenOn, sound, vibrate),
        paceOnRight = settings.scrollHand == ScrollHand.RIGHT,
        maxWeights = maxWeights,
        journal = WorkoutJournal(
            logs = journalLogs,
            tab = notesTab,
            onTabChange = { notesTab = it; settings.exerciseNotesTab = it },
            // App scope: the note is saved even if the screen is left right away
            onSaveNote = { logId, note -> app.appScope.launch { app.foodLogRepository.updateExerciseLogNote(logId, note) } }
        ),
        topBarActions = topBarActions
    )
}

/**
 * The "Add exercise" form for "Replace for this session" (new, or prefilled from the exercise
 * database): saving adds the exercise to the user's exercises and swaps it in. Only the workout's
 * gym (or shared) is offered; no check-in actions, no routines.
 */
@Composable
private fun WorkoutAddExerciseDialog(
    form: WorkoutForm,
    app: FoodLogApplication,
    controller: com.offlinelabs.nutcracker.workout.WorkoutSessionController,
    onClose: () -> Unit
) {
    val allGyms by remember(app) { app.foodLogRepository.getVisibleGyms() }.collectAsStateWithLifecycle(emptyList())
    val muscleChoices = remember(app) { app.externalExerciseService.getKnownMuscles() }
    AddExerciseDialog(
        externalExercise = form.external,
        gyms = if (form.gymId != null) allGyms.filter { it.id == form.gymId } else allGyms,
        defaultGymId = form.gymId,
        muscleChoices = muscleChoices,
        alternativeChoices = null,
        onDismiss = onClose,
        onAddExercise = { exercise ->
            onClose()
            // App scope: the save (and image download) finishes even if the screen is left
            app.appScope.launch {
                try {
                    val newId = insertExerciseWithExternalData(app, exercise, form.external, keepFormMusclesAndVisibility = false)
                    // Ignored by the engine if the workout was paused or ended meanwhile; the exercise stays saved
                    controller.replaceCurrent(newId)
                } catch (e: Exception) {
                    AppLogger.exception("WorkoutScreen", "Failed to add exercise for this session", e)
                }
            }
        }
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
    prefs: WorkoutUiPrefs = WorkoutUiPrefs(),
    /** Side of the screen the pace bar sits on (the scrolling thumb's side). */
    paceOnRight: Boolean = true,
    /** Heaviest logged weight (kg) per exercise id. */
    maxWeights: Map<Long, Double> = emptyMap(),
    journal: WorkoutJournal = WorkoutJournal(),
    topBarActions: @Composable RowScope.() -> Unit = {}
) {
    val now by rememberSecondClock(state)
    var showFinishConfirm by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showJumpList by rememberSaveable { mutableStateOf(false) }
    var showSkipConfirm by rememberSaveable { mutableStateOf(false) }
    var showRestEdit by rememberSaveable { mutableStateOf(false) }
    // Holds what it needs itself: the workout may move on to the next exercise while a note is written
    var noteEdit by rememberSaveable(stateSaver = SessionNoteEdit.NullableSaver) { mutableStateOf<SessionNoteEdit?>(null) }
    var restDraft by rememberSaveable { mutableStateOf("") }
    var showReplace by rememberSaveable { mutableStateOf(false) }

    // Caffeine: the display stays on while this screen is shown (no permission needed)
    val view = LocalView.current
    DisposableEffect(view, prefs.keepScreenOn) {
        view.keepScreenOn = prefs.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    val openRestEdit = {
        restDraft = state.shownRestSeconds.toString()
        showRestEdit = true
    }
    val skippedCount = state.items.count { state.isSkipped(it) }
    var editTarget by rememberSaveable { mutableIntStateOf(EDIT_NONE) }
    var draft by rememberSaveable { mutableStateOf("") }
    val item = state.currentItem

    fun openEdit(target: Int) {
        val last = state.lastDoneSet?.set
        draft = when (target) {
            EDIT_REPS -> state.currentReps.toString()
            EDIT_WEIGHT -> formatDecimal(state.currentWeight)
            EDIT_LAST_REPS, EDIT_LAST_MINUTES -> (last?.reps ?: 0).toString()
            EDIT_LAST_WEIGHT -> formatDecimal(last?.weight ?: 0.0)
            else -> state.currentMinutes(now).toString()
        }
        editTarget = target
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val landscape = maxWidth > maxHeight
            Row(Modifier.fillMaxSize()) {
            if (!paceOnRight) PaceStrip(state, prefs)
            Column(Modifier.weight(1f).fillMaxHeight()) {
                WorkoutTopBar(
                    title = state.routineName,
                    onBack = onBack,
                    onFinish = { showFinishConfirm = true },
                    caffeineOn = prefs.keepScreenOn,
                    onCaffeine = actions.onKeepScreenOn,
                    onJumpList = { showJumpList = true },
                    jumpEnabled = !state.isPaused,
                    onReplace = { showReplace = true },
                    replaceEnabled = !state.isPaused && state.currentItem != null,
                    onSettings = { showSettings = true },
                    extraActions = topBarActions
                )
                // Paused: the content is greyed out (value edits and rest settings still work)
                val dim = if (state.isPaused) Modifier.alpha(PAUSED_DIM_ALPHA) else Modifier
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
                            if (state.isPaused) PausedBanner()
                            Column(dim) {
                                PhaseCard(state, now, actions, openRestEdit, skippedCount) { showJumpList = true }
                            }
                        }
                        Column(
                            Modifier.weight(1f).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(CardShapeGap)
                        ) {
                            Column(dim, verticalArrangement = Arrangement.spacedBy(CardShapeGap)) {
                                DoneNextCard(state, actions, journal, ::openEdit) { noteEdit = it }
                                SetAndValues(state, now, maxWeights, actions, ::openEdit)
                                ExerciseMedia(state, exerciseImageService, journal) { noteEdit = it }
                            }
                        }
                    }
                } else {
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(CardShapeGap)
                    ) {
                        Stopwatch(state, now)
                        if (state.isPaused) PausedBanner()
                        Column(dim, verticalArrangement = Arrangement.spacedBy(CardShapeGap)) {
                            PhaseCard(state, now, actions, openRestEdit, skippedCount) { showJumpList = true }
                            DoneNextCard(state, actions, journal, ::openEdit) { noteEdit = it }
                            SetAndValues(state, now, maxWeights, actions, ::openEdit)
                            ExerciseMedia(state, exerciseImageService, journal) { noteEdit = it }
                        }
                    }
                }
                // Pinned: the phase action never needs scrolling to reach
                Surface(color = MaterialTheme.colorScheme.background, tonalElevation = 3.dp, shadowElevation = 6.dp) {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        MainButtons(state, actions)
                    }
                }
            }
            if (paceOnRight) PaceStrip(state, prefs)
            }
        }
    }

    noteEdit?.let { edit ->
        SessionNoteDialog(edit = edit, onSave = journal.onSaveNote, onDismiss = { noteEdit = null })
    }
    if (showSettings) {
        WorkoutSettingsSheet(
            state = state,
            prefs = prefs,
            actions = actions,
            onEditRest = openRestEdit,
            onDismiss = { showSettings = false }
        )
    }
    if (showJumpList) {
        WorkoutJumpSheet(
            state = state,
            onJump = { actions.onJump(it); showJumpList = false },
            onSkip = { showSkipConfirm = true },
            onDismiss = { showJumpList = false }
        )
    }
    if (showReplace) {
        // Loaded when the picker opens (and again after rotation); closes itself if the set went away
        val candidates by produceState<List<Exercise>?>(null) { value = actions.loadReplacementCandidates() }
        val loaded = candidates
        if (loaded != null && item != null && !state.isPaused) {
            SingleExercisePickerDialog(
                title = stringResource(R.string.workout_replace_session),
                candidates = loaded,
                gyms = actions.gyms,
                selectedId = null,
                onSelected = { showReplace = false; actions.onReplace(it) },
                onClear = {},
                onDismiss = { showReplace = false },
                onPickFromDatabase = actions.onReplaceFromDatabase?.let { go -> { showReplace = false; go() } },
                onNewExercise = actions.onReplaceWithNew?.let { go -> { showReplace = false; go() } }
            )
        }
    }
    if (showSkipConfirm) {
        val colors = FormDefaults.colors()
        FormDialog(
            title = stringResource(R.string.workout_skip_confirm_title),
            onDismissRequest = { showSkipConfirm = false },
            actions = {
                FormDialogActions(
                    confirmText = stringResource(R.string.workout_skip_confirm_action),
                    onConfirm = { showSkipConfirm = false; showJumpList = false; actions.onSkip() },
                    onDismiss = { showSkipConfirm = false }
                )
            }
        ) {
            Text(
                text = stringResource(R.string.workout_skip_confirm_message),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.content
            )
        }
    }
    if (showRestEdit) {
        RestEditDialog(
            draft = restDraft,
            onDraftChange = { restDraft = it },
            ownRest = state.usesOwnRest,
            onSave = { actions.onSetRest(it); showRestEdit = false },
            onDismiss = { showRestEdit = false }
        )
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

    val editsLast = editTarget >= EDIT_LAST_OFFSET
    val editKind = if (editsLast) editTarget - EDIT_LAST_OFFSET else editTarget
    if (editTarget != EDIT_NONE && (if (editsLast) state.lastDoneSet != null else item != null)) {
        val isWeight = editKind == EDIT_WEIGHT
        val isMinutes = editKind == EDIT_MINUTES
        val label = stringResource(
            when (editKind) {
                EDIT_WEIGHT -> R.string.exercise_weight_label
                EDIT_MINUTES -> R.string.minutes
                else -> R.string.reps
            }
        )
        val unit = stringResource(
            when (editKind) {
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
            val apply = if (editsLast) actions.onEditLast else actions.onEdit
            if (isWeight) parseWeight(draft)?.let { apply(null, it) }
            else parseWholeNumber(draft, allowZero = !isMinutes)?.let { apply(it, null) }
            editTarget = EDIT_NONE
        }
        NumberEditDialog(
            title = label,
            label = label,
            unit = unit,
            value = draft,
            onValueChange = { draft = it },
            error = error,
            keyboardType = if (isWeight) KeyboardType.Decimal else KeyboardType.Number,
            onConfirm = confirm,
            onDismiss = { editTarget = EDIT_NONE }
        )
    }
    // The set went away (workout complete) while the dialog was open
    LaunchedEffect(item == null, state.lastDoneSet == null) {
        if (editTarget != EDIT_NONE && (if (editTarget >= EDIT_LAST_OFFSET) state.lastDoneSet == null else item == null)) {
            editTarget = EDIT_NONE
        }
    }
}

/**
 * One clock for the whole screen: epoch ms, updated on every whole second while the screen is
 * started, and immediately when the phase changes (so a fresh phase never starts with a stale time).
 */
@Composable
private fun rememberSecondClock(state: WorkoutState): State<Long> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState(System.currentTimeMillis(), state.phase, state.phaseStartedAt, state.restPlannedSeconds, state.pausedAt) {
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
    caffeineOn: Boolean,
    onCaffeine: (Boolean) -> Unit,
    onJumpList: () -> Unit,
    jumpEnabled: Boolean,
    onReplace: () -> Unit,
    replaceEnabled: Boolean,
    onSettings: () -> Unit,
    extraActions: @Composable RowScope.() -> Unit
) {
    AppTopBar(
        title = title,
        onBack = onBack,
        // The screen already pads for the system bars (safeDrawingPadding)
        windowInsets = WindowInsets(0, 0, 0, 0),
        titleMaxLines = 2,
        actions = {
            extraActions()
            val accent = FormDefaults.colors().accent
            var menuOpen by remember { mutableStateOf(false) }
            // Actions sit 8 dp apart (S-042); settings and the keep-screen-on toggle share an overflow
            // menu so the title keeps room at 360 dp
            // Jumping and skipping are ignored by the engine while paused
            IconButton(onClick = onJumpList, enabled = jumpEnabled, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.FormatListBulleted,
                    contentDescription = stringResource(R.string.workout_jump_cd),
                    tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (jumpEnabled) 1f else 0.38f)
                )
            }
            Spacer(Modifier.width(8.dp))
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.workout_more_cd),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    val keepLabel = stringResource(R.string.workout_setting_keep_on)
                    val stateText = stringResource(if (caffeineOn) R.string.workout_state_on else R.string.workout_state_off)
                    DropdownMenuItem(
                        text = { Text(keepLabel) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.LightMode,
                                contentDescription = null,
                                tint = if (caffeineOn) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = { Switch(checked = caffeineOn, onCheckedChange = null) },
                        onClick = { onCaffeine(!caffeineOn) },
                        modifier = Modifier.semantics {
                            role = Role.Switch
                            stateDescription = stateText
                        }
                    )
                    // The engine ignores replacing while paused or when the routine is complete
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.workout_replace_session)) },
                        leadingIcon = { Icon(Icons.Filled.FindReplace, contentDescription = null) },
                        enabled = replaceEnabled,
                        onClick = { menuOpen = false; onReplace() }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.workout_settings_cd)) },
                        leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                        onClick = { menuOpen = false; onSettings() }
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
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
    )
}

/** Slow blink (1 -> 0.3 -> 1) while [enabled], 1 otherwise: the stopped workout clock. */
@Composable
private fun rememberBlink(enabled: Boolean): Float {
    if (!enabled) return 1f
    val transition = rememberInfiniteTransition(label = "pausedBlink")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pausedBlinkValue"
    )
    return alpha
}

/** Big "Paused" label shown above the greyed-out content while the workout is paused. */
@Composable
private fun PausedBanner() {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = scheme.secondaryContainer, contentColor = scheme.onSecondaryContainer)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.workout_paused),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}

@Composable
private fun Stopwatch(state: WorkoutState, now: Long) {
    // The workout clock blinks while paused, so a stopped clock can't be mistaken for a running one
    val blink = rememberBlink(state.isPaused)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.workout_total_time),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = formatElapsed(state.workoutElapsedMillis(now)),
            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.alpha(blink)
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
private fun PhaseCard(
    state: WorkoutState,
    now: Long,
    actions: WorkoutActions,
    onEditRest: () -> Unit,
    skippedCount: Int,
    onReviewSkipped: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val cue = phaseCue(state)
    val pulse = rememberPulse(cue == PhaseCue.EXTRA_REST && !state.isPaused)
    val container: Color
    val content: Color
    when (cue) {
        PhaseCue.ACTIVE, PhaseCue.COMPLETE -> { container = scheme.primaryContainer; content = scheme.onPrimaryContainer }
        PhaseCue.REST -> { container = scheme.tertiaryContainer; content = scheme.onTertiaryContainer }
        PhaseCue.EXTRA_REST -> {
            // The error container is faint in light mode, so the cue is the pulsing thick border
            container = lerp(scheme.errorContainer, lerp(scheme.errorContainer, scheme.error, 0.35f), pulse)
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
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (cue) {
                    PhaseCue.EXTRA_REST -> Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(28.dp))
                    PhaseCue.COMPLETE -> Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(28.dp))
                    else -> Unit
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleLarge,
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
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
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
            if (cue == PhaseCue.COMPLETE && skippedCount > 0) {
                TextButton(
                    onClick = onReviewSkipped,
                    colors = ButtonDefaults.textButtonColors(contentColor = content)
                ) {
                    Text(
                        stringResource(R.string.workout_skipped_review, skippedCount),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
            // While exercising, an exercise's own rest can't be changed (the engine ignores it)
            val restEditable = !(state.usesOwnRest && state.phase != WorkoutPhaseKind.REST)
            RestChips(state.shownRestSeconds, state.usesOwnRest, restEditable, content, actions.onAdjustRest, onEditRest)
            if (cue == PhaseCue.REST || cue == PhaseCue.EXTRA_REST) {
                FilterChip(
                    selected = state.settings.autoStart,
                    onClick = { actions.onSetAutoStart(!state.settings.autoStart) },
                    label = {
                        Text(
                            stringResource(R.string.workout_auto_start_chip),
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 2
                        )
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = content.copy(alpha = 0.08f),
                        labelColor = content,
                        selectedContainerColor = content.copy(alpha = 0.22f),
                        selectedLabelColor = content,
                        selectedLeadingIconColor = content
                    )
                )
            }
        }
    }
}

@Composable
private fun RestChips(
    restSeconds: Int,
    ownRest: Boolean,
    editable: Boolean,
    content: Color,
    onAdjustRest: (Int) -> Unit,
    onEditRest: () -> Unit
) {
    val editRestLabel = stringResource(R.string.workout_rest_dialog_title)
    val chipColors = ButtonDefaults.filledTonalButtonColors(
        containerColor = content.copy(alpha = 0.12f),
        contentColor = content
    )
    val padding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    val restDescription = stringResource(R.string.workout_rest_time, formatRestSetting(restSeconds))
    val minusDescription = stringResource(R.string.workout_rest_minus_cd)
    val plusDescription = stringResource(R.string.workout_rest_plus_cd)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    if (ownRest) {
        Text(
            text = stringResource(R.string.workout_exercise_rest_hint),
            style = MaterialTheme.typography.labelLarge,
            color = content,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalButton(
            onClick = { onAdjustRest(-REST_STEP_SECONDS) },
            enabled = editable,
            modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = minusDescription },
            colors = chipColors,
            contentPadding = padding
        ) {
            ShrinkText(stringResource(R.string.workout_rest_minus), MaterialTheme.typography.titleMedium, content, minSize = 11.sp, modifier = Modifier.fillMaxWidth())
        }
        Row(
            Modifier.weight(1.2f).heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(content.copy(alpha = 0.08f))
                .clickable(enabled = editable, onClick = onEditRest)
                .clearAndSetSemantics {
                    contentDescription = restDescription
                    if (editable) {
                        role = Role.Button
                        onClick(label = editRestLabel) { onEditRest(); true }
                    }
                },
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
            enabled = editable,
            modifier = Modifier.weight(1f).height(48.dp).semantics { contentDescription = plusDescription },
            colors = chipColors,
            contentPadding = padding
        ) {
            ShrinkText(stringResource(R.string.workout_rest_plus), MaterialTheme.typography.titleMedium, content, minSize = 11.sp, modifier = Modifier.fillMaxWidth())
        }
    }
    }
}

@Composable
private fun SetAndValues(
    state: WorkoutState,
    now: Long,
    maxWeights: Map<Long, Double>,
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
    // The "Next:" row of the Done/Next card says this while resting
    val showName = nextUp(state) == null
    val canSwap = item.alternativeExerciseId != null || item.isSwapped
    // While resting, the RIR sits beside the "Next:" row of the Done/Next card instead
    val showRir = showName && hasRir(item)
    if (showName || canSwap || showRir || item.isSwapped) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f).align(Alignment.CenterVertically)) {
                if (showName) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 4
                    )
                }
                if (item.isSwapped) {
                    Text(
                        text = stringResource(R.string.instead_of_format, item.slotName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
                if (showRir) RirLabel(item, MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (canSwap) {
                val swapDescription = if (item.isSwapped) {
                    stringResource(R.string.workout_swap_back_cd, item.slotName)
                } else {
                    stringResource(R.string.workout_swap_to_cd, item.alternativeName.orEmpty())
                }
                // A slot already done (e.g. revisited for an extra set) keeps the exercise it was done with
                IconButton(onClick = actions.onSwap, enabled = !state.isPaused && !item.isDone, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Filled.AltRoute,
                        contentDescription = swapDescription,
                        tint = if (state.isPaused) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f) else FormDefaults.colors().accent
                    )
                }
            }
        }
    }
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
                onEdit = { onEdit(EDIT_WEIGHT) },
                note = maxWeights[item.exerciseId]?.takeIf { it > 0 }?.let { stringResource(R.string.max_weight_display, formatDecimal(it)) },
                buttonSize = 48.dp,
                valueSize = 36.sp,
                minValueSize = 18.sp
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

/** Whether [item] shows its RIR target (not for cardio, and only when set). */
private fun hasRir(item: WorkoutItem) = item.type != ExerciseType.CARDIO && item.rirTarget != null

/** The discreet "RIR n" label of [item] (call only when [hasRir]). */
@Composable
private fun RirLabel(item: WorkoutItem, color: Color, modifier: Modifier = Modifier) {
    val target = item.rirTarget ?: return
    val description = stringResource(R.string.workout_rir_cd, target)
    Text(
        text = stringResource(R.string.workout_rir_label, target),
        style = MaterialTheme.typography.labelLarge,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.semantics { contentDescription = description }
    )
}

@Composable
private fun ValueStepper(
    label: String,
    value: String,
    unit: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onEdit: () -> Unit,
    /** A discreet extra at the end of the title line. */
    note: String? = null,
    buttonSize: Dp = 52.dp,
    valueSize: TextUnit = 40.sp,
    minValueSize: TextUnit = 20.sp
) {
    val accent = FormDefaults.colors()
    val buttonColors = IconButtonDefaults.filledIconButtonColors(containerColor = accent.accent, contentColor = accent.onAccent)
    val iconSize = buttonSize / 2
    Card(
        modifier = Modifier.fillMaxWidth(),
        // Form-kit pair: readable text on its card in both themes
        colors = CardDefaults.cardColors(containerColor = accent.section)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
            // Equal space on both sides keeps the title centred with or without a note
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                Text(text = label, style = MaterialTheme.typography.titleSmall, color = accent.contentSecondary)
                Text(
                    text = note.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent.contentSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                    modifier = Modifier.weight(1f).padding(start = 8.dp)
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                FilledIconButton(onClick = onMinus, modifier = Modifier.size(buttonSize), colors = buttonColors) {
                    Icon(
                        Icons.Filled.Remove,
                        contentDescription = stringResource(R.string.workout_decrease_cd, label),
                        modifier = Modifier.size(iconSize)
                    )
                }
                Row(
                    Modifier
                        .weight(1f)
                        .clickable(onClickLabel = stringResource(R.string.workout_edit_value, label), onClick = onEdit)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center
                ) {
                    ShrinkText(
                        text = value,
                        style = MaterialTheme.typography.displayMedium.copy(fontSize = valueSize, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = accent.content,
                        minSize = minValueSize,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.titleMedium,
                        color = accent.contentSecondary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                FilledIconButton(onClick = onPlus, modifier = Modifier.size(buttonSize), colors = buttonColors) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(R.string.workout_increase_cd, label),
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
        }
    }
}

/**
 * "Done: [exercise] · Set x of y" with compact steppers for the values of the set that was just
 * checked in, and "Next: ..." for what Start begins. Each row is left out when it doesn't apply.
 */
@Composable
private fun DoneNextCard(
    state: WorkoutState,
    actions: WorkoutActions,
    journal: WorkoutJournal,
    onEdit: (Int) -> Unit,
    onEditNote: (SessionNoteEdit) -> Unit
) {
    val last = if (showDoneRow(state)) state.lastDoneSet else null
    val next = nextUp(state)
    if (last == null && next == null) return
    val colors = FormDefaults.colors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.section)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (last != null) {
                val setText = stringResource(R.string.workout_set_label, last.number, last.total)
                // Its session note: the card below already belongs to the next exercise after the last set
                val doneLog = journal.logs?.let { workoutLogOf(it, state, last.item) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(
                            R.string.workout_last_done_row,
                            stringResource(R.string.workout_set_with_name, last.item.name, setText)
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.content,
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    if (doneLog != null) {
                        IconButton(onClick = { onEditNote(SessionNoteEdit.of(doneLog)) }) {
                            Icon(
                                Icons.Filled.EditNote,
                                contentDescription = stringResource(R.string.exercise_journal_note_for, last.item.name),
                                tint = if (doneLog.notes.isNullOrBlank()) colors.contentSecondary else colors.accent
                            )
                        }
                    }
                }
                when (last.item.type) {
                    ExerciseType.STRENGTH -> {
                        CompactStepper(
                            label = stringResource(R.string.reps),
                            value = last.set.reps.toString(),
                            unit = stringResource(R.string.reps_unit),
                            onMinus = { actions.onAdjustLast(-1, 0.0) },
                            onPlus = { actions.onAdjustLast(1, 0.0) },
                            onEdit = { onEdit(EDIT_LAST_REPS) }
                        )
                        CompactStepper(
                            label = stringResource(R.string.exercise_weight_label),
                            value = formatDecimal(last.set.weight),
                            unit = stringResource(R.string.kg_unit),
                            onMinus = { actions.onAdjustLast(0, -WEIGHT_STEP_KG) },
                            onPlus = { actions.onAdjustLast(0, WEIGHT_STEP_KG) },
                            onEdit = { onEdit(EDIT_LAST_WEIGHT) }
                        )
                    }
                    ExerciseType.BODYWEIGHT -> CompactStepper(
                        label = stringResource(R.string.reps),
                        value = last.set.reps.toString(),
                        unit = stringResource(R.string.reps_unit),
                        onMinus = { actions.onAdjustLast(-1, 0.0) },
                        onPlus = { actions.onAdjustLast(1, 0.0) },
                        onEdit = { onEdit(EDIT_LAST_REPS) }
                    )
                    ExerciseType.CARDIO -> CompactStepper(
                        label = stringResource(R.string.minutes),
                        value = last.set.reps.toString(),
                        unit = stringResource(R.string.min_unit),
                        onMinus = { actions.onAdjustLast(-1, 0.0) },
                        onPlus = { actions.onAdjustLast(1, 0.0) },
                        onEdit = { onEdit(EDIT_LAST_MINUTES) }
                    )
                }
            }
            if (last != null && next != null) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colors.contentSecondary.copy(alpha = 0.3f))
            }
            if (next != null) {
                val what = when (next) {
                    is NextUp.NextSet -> stringResource(R.string.workout_set_label, next.number, next.total)
                    is NextUp.NextExercise -> next.name
                }
                val upcoming = state.currentItem?.takeIf { hasRir(it) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.workout_next_row, what),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.content,
                        maxLines = 3,
                        modifier = Modifier.weight(1f)
                    )
                    // The upcoming set's RIR target
                    if (upcoming != null) {
                        Spacer(Modifier.width(8.dp))
                        RirLabel(upcoming, colors.contentSecondary)
                    }
                }
            }
        }
    }
}

/** A small −/+ stepper (40 dp buttons) for the done set; tap the number to type it. */
@Composable
private fun CompactStepper(
    label: String,
    value: String,
    unit: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = FormDefaults.colors()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // 40 dp circle inside a 48 dp touch target
        IconButton(onClick = onMinus, modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(40.dp).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Filled.Remove,
                    contentDescription = stringResource(R.string.workout_decrease_cd, label),
                    tint = colors.onAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Row(
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clickable(onClickLabel = stringResource(R.string.workout_edit_value, label), onClick = onEdit)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            ShrinkText(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                color = colors.content,
                minSize = 14.sp,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.titleMedium,
                color = colors.contentSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
        // 40 dp circle inside a 48 dp touch target
        IconButton(onClick = onPlus, modifier = Modifier.size(48.dp)) {
            Box(Modifier.size(40.dp).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(R.string.workout_increase_cd, label),
                    tint = colors.onAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Done while exercising, Start while resting, Finish when complete; next to it Pause (icon), which
 * becomes a big Resume while paused (Done / Start are then disabled: the engine ignores them).
 */
@Composable
private fun MainButtons(state: WorkoutState, actions: WorkoutActions) {
    val colors = FormDefaults.colors()
    val primary = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
    val labelStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
    val buttonModifier = Modifier.height(60.dp)
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val cue = phaseCue(state)
    val paused = state.isPaused
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val mainWeight = if (paused) 0.8f else 1f
        when (cue) {
            PhaseCue.ACTIVE -> Button(
                onClick = {
                    // Set completed (S-026); follows the system touch-feedback setting
                    haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                    actions.onDone()
                },
                enabled = !paused,
                modifier = buttonModifier.weight(mainWeight),
                colors = primary,
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                ShrinkText(stringResource(R.string.workout_done), labelStyle, LocalContentColor.current, modifier = Modifier.fillMaxWidth())
            }
            PhaseCue.REST, PhaseCue.EXTRA_REST -> Button(
                onClick = actions.onStartNow,
                enabled = !paused,
                modifier = buttonModifier.weight(mainWeight),
                colors = primary,
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                ShrinkText(stringResource(R.string.workout_start_set), labelStyle, LocalContentColor.current, modifier = Modifier.fillMaxWidth())
            }
            PhaseCue.COMPLETE -> Button(
                onClick = actions.onFinish,
                modifier = buttonModifier.weight(1f),
                colors = primary,
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                ShrinkText(stringResource(R.string.workout_finish), labelStyle, LocalContentColor.current, modifier = Modifier.fillMaxWidth())
            }
        }
        if (paused) {
            Button(
                onClick = actions.onResume,
                modifier = buttonModifier.weight(1.2f),
                colors = primary,
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(6.dp))
                ShrinkText(stringResource(R.string.workout_resume), labelStyle, LocalContentColor.current, modifier = Modifier.weight(1f))
            }
        } else if (cue != PhaseCue.COMPLETE) {
            FilledTonalButton(
                onClick = actions.onPause,
                modifier = Modifier.size(60.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Icon(
                    Icons.Filled.Pause,
                    contentDescription = stringResource(R.string.workout_pause),
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

/** Notes or journal, images and instructions of the current exercise; the last two are skipped when it has none. */
@Composable
private fun ExerciseMedia(
    state: WorkoutState,
    exerciseImageService: ExerciseImageService?,
    journal: WorkoutJournal,
    onEditNote: (SessionNoteEdit) -> Unit
) {
    val item = state.currentItem ?: return
    androidx.compose.runtime.key(item.exerciseId) {
        ExerciseNotesCard(
            notes = item.notes,
            logs = journal.logs?.filter { it.exerciseId == item.exerciseId },
            target = journal.logs?.let { workoutLogOf(it, state, item) },
            tab = journal.tab,
            onTabChange = journal.onTabChange,
            onEditNote = onEditNote,
            noTargetText = stringResource(R.string.exercise_journal_no_set),
            collapseNotes = true
        )
        if (item.imagePaths.isNotEmpty()) {
            ExerciseImageSlideshow(
                imagePaths = item.imagePaths,
                exerciseImageService = exerciseImageService,
                wholeImages = true,
                autoAdvanceMillis = 4_000L,
                recoveryExerciseId = item.exerciseId,
                recoveryName = item.name
            )
        }
        if (item.instructions.isNotEmpty()) {
            InstructionsCard(instructions = item.instructions)
        }
    }
}

/**
 * Slim vertical bar at the screen edge that fills over the tempo's up seconds and empties over its
 * down seconds, anchored to the start of the ACTIVE phase. It runs only while exercising a
 * non-cardio item (a dim track while resting); its space is always reserved so nothing jumps.
 * The small number is a hint of the reps the pace has run; Done uses what the user confirms.
 */
@Composable
private fun PaceStrip(state: WorkoutState, prefs: WorkoutUiPrefs) {
    val item = state.currentItem
    val tracked = item != null && item.type != ExerciseType.CARDIO && state.phase != WorkoutPhaseKind.COMPLETE
    // Frozen while paused; after a pause it goes on from the unpaused elapsed time
    val running = tracked && state.phase == WorkoutPhaseKind.ACTIVE && !state.isPaused
    val startedAt = state.phaseClockOrigin
    // Frame-driven, so the bar moves smoothly (the screen's 1 s clock would make it jump)
    val elapsed = produceState(0L, running, startedAt) {
        if (!running) {
            value = 0L
            return@produceState
        }
        while (true) {
            withFrameMillis { value = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L) }
        }
    }
    val reps by remember(prefs.tempoUpSeconds, prefs.tempoDownSeconds, prefs.holdTopSeconds, prefs.holdBottomSeconds) {
        derivedStateOf {
            paceReps(elapsed.value, prefs.tempoUpSeconds, prefs.tempoDownSeconds, prefs.holdTopSeconds, prefs.holdBottomSeconds)
        }
    }
    val accent = FormDefaults.colors().accent
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val description = stringResource(R.string.workout_pace_cd, reps)
    Column(
        Modifier
            .width(PaceStripWidth)
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .then(if (running) Modifier.semantics { contentDescription = description } else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.height(20.dp), contentAlignment = Alignment.Center) {
            if (running) {
                Text(
                    text = reps.toString(),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = accent,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        if (tracked) {
            Box(
                Modifier
                    .width(14.dp)
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(track)
                    .drawBehind {
                        if (running) {
                            val fraction = paceFill(
                                elapsed.value, prefs.tempoUpSeconds, prefs.tempoDownSeconds,
                                prefs.holdTopSeconds, prefs.holdBottomSeconds, prefs.paceMotion
                            )
                            drawRect(
                                color = accent,
                                topLeft = Offset(0f, size.height * (1f - fraction)),
                                size = Size(size.width, size.height * fraction)
                            )
                        }
                    }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutSettingsSheet(
    state: WorkoutState,
    prefs: WorkoutUiPrefs,
    actions: WorkoutActions,
    onEditRest: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val editLabel = stringResource(R.string.workout_rest_dialog_title)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.workout_settings_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !state.usesOwnRest, onClickLabel = editLabel, onClick = onEditRest),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.workout_setting_rest),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    // The rest controls act on the exercise's own rest now; the setting can't be edited from here
                    if (state.usesOwnRest) {
                        Text(
                            stringResource(R.string.workout_setting_rest_own_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = formatRestSetting(state.settings.restSeconds),
                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            HorizontalDivider()
            Text(
                text = stringResource(R.string.workout_setting_tempo),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
            TempoRow(stringResource(R.string.workout_tempo_up), prefs.tempoUpSeconds, actions.onTempoUp)
            TempoRow(stringResource(R.string.workout_tempo_down), prefs.tempoDownSeconds, actions.onTempoDown)
            TempoRow(
                stringResource(R.string.workout_tempo_hold_top), prefs.holdTopSeconds, actions.onHoldTop,
                WorkoutSettingsDefaults.HOLD_RANGE
            )
            TempoRow(
                stringResource(R.string.workout_tempo_hold_bottom), prefs.holdBottomSeconds, actions.onHoldBottom,
                WorkoutSettingsDefaults.HOLD_RANGE
            )
            PaceMotionChoice(prefs.paceMotion, actions.onPaceMotion)
            HorizontalDivider()
            SwitchRow(
                label = stringResource(R.string.workout_setting_auto_start),
                hint = stringResource(R.string.workout_auto_start_hint),
                checked = state.settings.autoStart,
                onCheckedChange = actions.onSetAutoStart
            )
            SwitchRow(stringResource(R.string.workout_setting_keep_on), null, prefs.keepScreenOn, actions.onKeepScreenOn)
            SwitchRow(stringResource(R.string.workout_setting_sound), null, prefs.sound, actions.onSound)
            SwitchRow(stringResource(R.string.workout_setting_vibrate), null, prefs.vibrate, actions.onVibrate)
        }
    }
}

@Composable
private fun TempoRow(
    label: String,
    seconds: Int,
    onChange: (Int) -> Unit,
    range: IntRange = WorkoutSettingsDefaults.TEMPO_RANGE
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(
            onClick = { onChange(seconds - 1) },
            enabled = seconds > range.first
        ) {
            Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.workout_decrease_cd, label))
        }
        Text(
            text = stringResource(R.string.workout_tempo_seconds, seconds),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.Center,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.widthIn(min = 56.dp)
        )
        IconButton(
            onClick = { onChange(seconds + 1) },
            enabled = seconds < range.last
        ) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.workout_increase_cd, label))
        }
    }
}

/** Linear / Smooth choice of how the pace bar moves. */
@Composable
private fun PaceMotionChoice(selected: PaceMotion, onSelect: (PaceMotion) -> Unit) {
    val colors = FormDefaults.colors()
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.workout_tempo_motion), style = MaterialTheme.typography.bodyLarge)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PaceMotion.entries.forEach { motion ->
                FilterChip(
                    selected = motion == selected,
                    onClick = { onSelect(motion) },
                    label = {
                        Text(
                            stringResource(
                                if (motion == PaceMotion.LINEAR) R.string.workout_tempo_motion_linear
                                else R.string.workout_tempo_motion_smooth
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accent,
                        selectedLabelColor = colors.onAccent
                    ),
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, hint: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = FormDefaults.colors()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (hint != null) {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onAccent,
                checkedTrackColor = colors.accent
            )
        )
    }
}

/** The routine's exercises in order with their status; tap one to jump to it, or skip the current one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutJumpSheet(
    state: WorkoutState,
    onJump: (Long) -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = FormDefaults.colors().accent
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = stringResource(R.string.workout_jump_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            state.items.forEachIndexed { index, item ->
                val current = index == state.currentIndex
                val skipped = state.isSkipped(item)
                val status = when {
                    current -> R.string.workout_jump_current
                    skipped -> R.string.workout_jump_skipped
                    item.isDone -> R.string.workout_jump_done
                    else -> null
                }
                val setsText = stringResource(R.string.workout_jump_sets, item.doneCount, item.targetSets)
                val detail = if (status != null) stringResource(R.string.pair_dot_format, setsText, stringResource(status)) else setsText
                val textColor = if (current) scheme.onPrimaryContainer else scheme.onSurface
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (current) scheme.primaryContainer else Color.Transparent)
                        .clickable { onJump(item.slotExerciseId) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                            color = textColor,
                            maxLines = 2
                        )
                        if (item.isSwapped) {
                            Text(
                                stringResource(R.string.instead_of_format, item.slotName),
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.8f),
                                maxLines = 2
                            )
                        }
                        Text(detail, style = MaterialTheme.typography.bodyMedium, color = textColor)
                    }
                    val icon = when {
                        current -> Icons.Filled.PlayArrow
                        skipped -> Icons.Filled.SkipNext
                        item.isDone -> Icons.Filled.CheckCircle
                        else -> null
                    }
                    if (icon != null) {
                        Spacer(Modifier.width(8.dp))
                        Icon(icon, contentDescription = null, tint = if (current) textColor else accent)
                    }
                }
            }
            OutlinedButton(
                onClick = onSkip,
                enabled = state.currentItem != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = accent)
            ) {
                Text(
                    stringResource(R.string.workout_skip_exercise),
                    maxLines = 2,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Presets plus a custom value (seconds or m:ss, 0:05 to 60:00); Save applies it to the running and future rests. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestEditDialog(
    draft: String,
    onDraftChange: (String) -> Unit,
    ownRest: Boolean,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = FormDefaults.colors()
    val error = validateRestInput(draft)
    val seconds = restSecondsOrNull(draft)
    val confirm = { if (seconds != null) onSave(seconds) }
    val fieldLabel = stringResource(R.string.workout_rest_field_label)
    FormDialog(
        title = stringResource(R.string.workout_rest_dialog_title),
        onDismissRequest = onDismiss,
        actions = {
            FormDialogActions(
                confirmText = stringResource(R.string.save),
                onConfirm = confirm,
                onDismiss = onDismiss,
                confirmEnabled = error == null
            )
        }
    ) {
        if (ownRest) {
            Text(
                stringResource(R.string.workout_own_rest_dialog_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.contentSecondary
            )
            Spacer(Modifier.height(12.dp))
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            REST_PRESET_SECONDS.forEach { preset ->
                FilterChip(
                    selected = parseRestInput(draft) == preset,
                    onClick = { onDraftChange(preset.toString()) },
                    label = { Text(formatRestSetting(preset), style = MaterialTheme.typography.titleMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accent,
                        selectedLabelColor = colors.onAccent
                    )
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(fieldLabel, style = MaterialTheme.typography.bodyMedium, color = colors.contentSecondary)
        Spacer(Modifier.height(4.dp))
        CompactNumberField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier.fillMaxWidth(),
            accessibilityLabel = fieldLabel,
            isError = error != null,
            errorText = error?.let { stringResource(it.messageRes) },
            placeholder = "90",
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { confirm() }),
            keyboardType = KeyboardType.Text,
            textAlign = TextAlign.Start,
            colors = colors
        )
        if (error != null) {
            FieldErrorText(stringResource(error.messageRes), Modifier, colors)
        }
    }
}

private val REST_PRESET_SECONDS = listOf(30, 60, 90, 120, 180)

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
