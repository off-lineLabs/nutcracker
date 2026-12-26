package com.offlinelabs.nutcracker.ui.components.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.workout.resolveAlternative
import androidx.compose.ui.state.ToggleableState
import com.offlinelabs.nutcracker.ui.components.ExerciseImageIcon
import androidx.compose.runtime.saveable.rememberSaveable
import com.offlinelabs.nutcracker.ui.components.AddAction
import com.offlinelabs.nutcracker.ui.components.AddActionButton
import com.offlinelabs.nutcracker.ui.components.AddActionSheet
import com.offlinelabs.nutcracker.ui.components.EmptyState
import com.offlinelabs.nutcracker.ui.theme.AppTheme
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.offlinelabs.nutcracker.ui.components.LocalValueEditing
import com.offlinelabs.nutcracker.ui.components.ValueEdit
import com.offlinelabs.nutcracker.ui.components.ValueInputKind
import com.offlinelabs.nutcracker.ui.components.ValuePicker
import com.offlinelabs.nutcracker.ui.components.rememberEditedRowKeeper
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import com.offlinelabs.nutcracker.ui.components.formatWheelValue
import com.offlinelabs.nutcracker.ui.components.lists.QuickCheckRow
import com.offlinelabs.nutcracker.ui.components.lists.QuickControls
import com.offlinelabs.nutcracker.ui.components.lists.QuickTouchSize
import com.offlinelabs.nutcracker.ui.components.lists.SwipeAction
import com.offlinelabs.nutcracker.ui.components.lists.listSidePadding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import com.offlinelabs.nutcracker.data.ListGroup
import com.offlinelabs.nutcracker.ui.components.lists.DraggableListRow
import com.offlinelabs.nutcracker.ui.components.lists.GroupedReorderState
import com.offlinelabs.nutcracker.ui.components.lists.stickyGroupHeader
import com.offlinelabs.nutcracker.ui.components.lists.stickyGroupHeaderHeight
import com.offlinelabs.nutcracker.ui.components.lists.groupTitleText
import com.offlinelabs.nutcracker.ui.components.lists.rememberGroupedReorderState
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.offlinelabs.nutcracker.ui.components.lists.ReorderSwipeAction
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Inline exercise picker shown on the dashboard's Exercise tab. It fills the space it is given and
 * has no dialog chrome. The external-database search is a screen of its own ([onSearchExternal]);
 * [header] is rendered above the "Add exercise" button and the list (scrolls with them).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExercisePickerContent(
    exercises: List<Exercise>,
    onAddExercise: () -> Unit,
    /** Opens the exercise database search (a screen of its own). */
    onSearchExternal: () -> Unit,
    onSelectExercise: (ExerciseDialogTarget) -> Unit,
    onEditExercise: (Exercise) -> Unit,
    modifier: Modifier = Modifier,
    /** Extra space under the last row (e.g. so a floating button never covers it). */
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    header: @Composable () -> Unit = {},
    /** Shown above the list when it has no exercise of the selected gym (null = nothing). */
    emptyHint: String? = null,
    /** [exercises] sorted and grouped for display (default: ungrouped). */
    groups: List<ListGroup<Exercise>> = listOf(ListGroup("all", null, exercises)),
    /** Whether rows of a group can be dragged (e.g. custom order, or a routine's own order). */
    canReorder: (ListGroup<Exercise>) -> Boolean = { false },
    /** New order of a dragged group's exercise ids, called with the group key when a row is dropped. */
    onReorder: (groupKey: String, ids: List<Long>) -> Unit = { _, _ -> },
    /** Sort/group controls shown above the list. */
    arrangementBar: @Composable () -> Unit = {},
    /** Rows put their controls (wheels, check-in box) on the left, away from a scrolling right thumb. */
    controlsFirst: Boolean = false,
    /** Exercises with a check-in on the day shown (ticked outside routine groups). */
    checkedInIds: Set<Long> = emptySet(),
    /** Heaviest logged weight per exercise id (shown on the row and where the weight wheel starts). */
    maxWeights: Map<Long, Double> = emptyMap(),
    /** Reps of each exercise's last check-in (where a strength row's reps wheel starts). */
    lastReps: Map<Long, Int> = emptyMap(),
    /**
     * Checks the exercise in with the main wheel's value (weight, minutes or reps), the reps wheel
     * (strength) and the routine of the group it was ticked in (null outside routine groups).
     */
    onQuickCheckIn: (exercise: Exercise, value: Double, reps: Int, routineId: Long?, slotExerciseId: Long?) -> Unit = { _, _, _, _, _ -> },
    /**
     * Removes the exercise's check-ins of the day shown (only those of [routineId] when given; with
     * [slotExerciseId], only those that stood in for that routine exercise).
     */
    onRemoveCheckIns: (exercise: Exercise, routineId: Long?, slotExerciseId: Long?) -> Unit = { _, _, _ -> },
    /** The day's check-ins and their sets by check-in id (a strength row's box and set list). */
    dayLogs: List<DayLog> = emptyList(),
    daySets: Map<Long, List<ExerciseSet>> = emptyMap(),
    /**
     * Ticks sets of a strength exercise, each with its own values: into the day's session
     * [sessionLogId], or a new check-in under the group's routine when null.
     */
    onCheckInSets: (exercise: Exercise, sessionLogId: Long?, sets: List<PlannedSet>, routineId: Long?, slotExerciseId: Long?) -> Unit = { _, _, _, _, _ -> },
    /** Unticks one set of a strength exercise's session. */
    onUncheckSet: (exercise: Exercise, logId: Long, setIndex: Int) -> Unit = { _, _, _ -> },
    /** Delete from the row's swipe panel (the caller confirms). */
    onDeleteExercise: (Exercise) -> Unit = {},
    /** All exercises by id, to find a row's alternative (none known: no row has one). */
    exercisesById: Map<Long, Exercise> = emptyMap(),
    /** The gym selected in the tab's dropdown (null = all gyms): an alternative must fit it. */
    viewGymId: Long? = null,
    /**
     * The user's Switch choice of a row for the day shown (true = alternative, false = original,
     * null = none), by (routine id of the group or null, original exercise id).
     */
    flipOverride: (routineId: Long?, exerciseId: Long) -> Boolean? = { _, _ -> null },
    onFlipChange: (routineId: Long?, exerciseId: Long, flipped: Boolean) -> Unit = { _, _, _ -> }
) {
    MainExerciseSelectionContent(
        exercises = exercises,
        onAddExercise = onAddExercise,
        onSelectExercise = onSelectExercise,
        onEditExercise = onEditExercise,
        onSearchExternal = onSearchExternal,
        modifier = modifier,
        header = header,
        bottomContentPadding = bottomContentPadding,
        emptyHint = emptyHint,
        groups = groups,
        canReorder = canReorder,
        onReorder = onReorder,
        arrangementBar = arrangementBar,
        controlsFirst = controlsFirst,
        checkedInIds = checkedInIds,
        maxWeights = maxWeights,
        lastReps = lastReps,
        onQuickCheckIn = onQuickCheckIn,
        onRemoveCheckIns = onRemoveCheckIns,
        dayLogs = dayLogs,
        daySets = daySets,
        onCheckInSets = onCheckInSets,
        onUncheckSet = onUncheckSet,
        onDeleteExercise = onDeleteExercise,
        exercisesById = exercisesById,
        viewGymId = viewGymId,
        flipOverride = flipOverride,
        onFlipChange = onFlipChange
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainExerciseSelectionContent(
    exercises: List<Exercise>,
    onAddExercise: () -> Unit,
    onSelectExercise: (ExerciseDialogTarget) -> Unit,
    onEditExercise: (Exercise) -> Unit,
    onSearchExternal: () -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: androidx.compose.ui.unit.Dp = 0.dp,
    header: @Composable () -> Unit = {},
    emptyHint: String? = null,
    groups: List<ListGroup<Exercise>>,
    canReorder: (ListGroup<Exercise>) -> Boolean,
    onReorder: (groupKey: String, ids: List<Long>) -> Unit,
    arrangementBar: @Composable () -> Unit,
    controlsFirst: Boolean,
    checkedInIds: Set<Long>,
    maxWeights: Map<Long, Double>,
    lastReps: Map<Long, Int>,
    onQuickCheckIn: (Exercise, Double, Int, Long?, Long?) -> Unit,
    onRemoveCheckIns: (Exercise, Long?, Long?) -> Unit,
    dayLogs: List<DayLog>,
    daySets: Map<Long, List<ExerciseSet>>,
    onCheckInSets: (Exercise, Long?, List<PlannedSet>, Long?, Long?) -> Unit,
    onUncheckSet: (Exercise, Long, Int) -> Unit,
    onDeleteExercise: (Exercise) -> Unit,
    exercisesById: Map<Long, Exercise>,
    viewGymId: Long?,
    flipOverride: (Long?, Long) -> Boolean?,
    onFlipChange: (Long?, Long, Boolean) -> Unit
) {
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    if (showAddSheet) {
        AddActionSheet(
            actions = listOf(
                AddAction(Icons.Filled.Search, stringResource(R.string.search_exercise_database), onSearchExternal),
                AddAction(Icons.Filled.Edit, stringResource(R.string.create_new_exercise), onAddExercise)
            ),
            onDismiss = { showAddSheet = false }
        )
    }
    val reorder = rememberGroupedReorderState(groups, prefix = "exercise") { it.id }
    // (slot exercise, routine) of the day's routine check-ins, a stand-in counting for its slot
    val slotKeys = remember(dayLogs) { daySlotKeys(dayLogs) }
    // Only one row's swipe panel is open at a time
    var openRowKey by remember { mutableStateOf<String?>(null) }
    // Wheel values survive rows scrolling out of view (reset when the tab leaves composition)
    val wheelValues = remember { mutableStateMapOf<Long, Double>() }
    val repsValues = remember { mutableStateMapOf<Long, Int>() }
    // Set lists: one open at a time; per exercise, the sets changed on their own and the added ones
    var expandedRowKey by rememberSaveable { mutableStateOf<String?>(null) }
    val weightChanges = remember { mutableStateMapOf<Long, Map<Int, Double>>() }
    val repsChanges = remember { mutableStateMapOf<Long, Map<Int, Int>>() }
    val addedSets = remember { mutableStateMapOf<Long, Int>() }
    val lazyListState = rememberLazyListState()
    val editedRow = rememberEditedRowKeeper(lazyListState)
    // A drag auto-scrolls from below a stuck group heading
    val stuckHeight = if (reorder.groups.any { it.title != null }) stickyGroupHeaderHeight() else 0.dp
    val reorderableState = rememberReorderableLazyListState(
        lazyListState,
        scrollThresholdPadding = PaddingValues(top = stuckHeight)
    ) { from, to ->
        reorder.move(from.key, to.key) // moves across groups are ignored
    }

    // Rows span the full width; the other items keep the screen's side padding
    LazyColumn(
        state = lazyListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 20.dp, bottom = 20.dp + bottomContentPadding)
    ) {
        item(key = "header") { Box(Modifier.listSidePadding()) { header() } }
        // An empty list offers the same action in its empty state instead (S-081)
        if (exercises.isNotEmpty()) item(key = "add_exercise") {
            AddActionButton(
                label = stringResource(R.string.add_exercise_action),
                containerColor = AppTheme.extendedColors.exerciseFill,
                contentColor = AppTheme.extendedColors.onExerciseFill,
                onClick = { showAddSheet = true },
                icon = Icons.Filled.Add,
                modifier = Modifier.listSidePadding().padding(top = 8.dp)
            )
        }

        // Existing exercises list
        if (exercises.isEmpty()) {
            item(key = "no_exercises") {
                if (emptyHint != null) {
                    Text(
                        text = emptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.listSidePadding().padding(top = 16.dp)
                    )
                } else {
                    EmptyState(
                        icon = Icons.Filled.FitnessCenter,
                        title = stringResource(R.string.exercise_list_empty_title),
                        message = stringResource(R.string.exercise_list_empty_message),
                        actionLabel = stringResource(R.string.add_exercise_action),
                        onAction = { showAddSheet = true },
                        modifier = Modifier.listSidePadding()
                    )
                }
            }
        } else {
            item(key = "arrangement_bar") {
                Column(modifier = Modifier.listSidePadding().padding(top = 16.dp, bottom = 8.dp)) {
                    arrangementBar()
                }
            }
            if (emptyHint != null) {
                item(key = "empty_hint") {
                    Text(
                        text = emptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.listSidePadding()
                    )
                }
            }
            reorder.groups.forEach { group ->
                // An empty routine still shows (with a hint), so a newly created one is visible
                if (group.items.isEmpty() && group.routineId == null) return@forEach
                group.title?.let { title ->
                    stickyGroupHeader("exercise_header_${group.key}") { groupTitleText(title) }
                }
                if (group.items.isEmpty()) {
                    item(key = "exercise_empty_${group.key}") {
                        Text(
                            text = stringResource(R.string.routine_group_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.listSidePadding().padding(start = 4.dp)
                        )
                    }
                }
                val draggable = canReorder(group)
                items(group.items, key = { reorder.itemKey(group.key, it) }) { original ->
                    val rowKey = reorder.itemKey(group.key, original)
                    DraggableListRow(
                        state = reorderableState,
                        key = rowKey,
                        enabled = draggable,
                        handleDescription = stringResource(R.string.reorder_handle_description, original.name),
                        onDragStopped = { onReorder(group.key, reorder.groupOrder(group.key)) },
                        onMoveUp = if (draggable && reorder.canMoveBy(rowKey, -1)) {
                            { reorder.moveBy(rowKey, -1)?.let { onReorder(group.key, it) } }
                        } else null,
                        onMoveDown = if (draggable && reorder.canMoveBy(rowKey, 1)) {
                            { reorder.moveBy(rowKey, 1)?.let { onReorder(group.key, it) } }
                        } else null,
                        // The handle lives in the swipe panel instead of beside the card
                        showHandle = false
                    ) { handleModifier -> CompositionLocalProvider(LocalValueEditing provides editedRow(rowKey)) {
                        // A routine group counts only the check-ins made under it
                        val routineId = group.routineId
                        // The row may show its alternative instead (flipped by the user, or a stand-in already done)
                        val rowExercise = resolveRowExercise(
                            original, routineId, dayLogs, exercisesById, viewGymId, flipOverride(routineId, original.id)
                        )
                        val exercise = rowExercise.shown
                        val slotExerciseId = rowSlotExerciseId(rowExercise, routineId)
                        val maxWeight = maxWeights[exercise.id]
                        val repsStart = quickRepsStart(exercise, lastReps[exercise.id])
                        val rowWeight = wheelValues[exercise.id] ?: quickWheelStart(exercise, maxWeight)
                        val rowReps = repsValues[exercise.id] ?: repsStart
                        val isStrength = com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper.getExerciseType(exercise.category) ==
                            com.offlinelabs.nutcracker.data.model.ExerciseType.STRENGTH

                        // Strength rows: the box and the set list follow the sets of the day's session
                        val session = if (isStrength) sessionLog(dayLogs, exercise.id, routineId, original.id) else null
                        val doneSets = session?.let { daySets[it.logId] }.orEmpty().associateBy { it.setIndex }
                        val planned = plannedSetCount(exercise.defaultSets, doneSets.keys, addedSets[exercise.id] ?: 0)
                        fun plannedSet(index: Int) = PlannedSet(
                            index,
                            carriedSetValue(index, weightChanges[exercise.id].orEmpty(), rowWeight),
                            carriedSetValue(index, repsChanges[exercise.id].orEmpty(), rowReps)
                        )
                        val tick: ToggleableState
                        val onTickClick: () -> Unit
                        if (isStrength) {
                            // A done slot (its own or a stand-in's check-in) shows fully done, whatever the
                            // shown exercise's own sets are; partly done sets keep the dash
                            val slotDone = routineId != null && rowChecked(rowExercise, routineId, checkedInIds, slotKeys)
                            val setsState = setsTick(doneSets.size, planned)
                            val state = if (slotDone && setsState == SetsTick.NONE) SetsTick.ALL else setsState
                            tick = when (state) {
                                SetsTick.NONE -> ToggleableState.Off
                                SetsTick.PARTIAL -> ToggleableState.Indeterminate
                                SetsTick.ALL -> ToggleableState.On
                            }
                            onTickClick = {
                                when (state) {
                                    // All sets at once, each with its own values
                                    SetsTick.NONE -> onCheckInSets(exercise, null, (0 until planned).map(::plannedSet), routineId, slotExerciseId)
                                    // The sets still to do
                                    SetsTick.PARTIAL -> onCheckInSets(
                                        exercise, session?.logId, (0 until planned).filter { it !in doneSets }.map(::plannedSet), routineId, slotExerciseId
                                    )
                                    SetsTick.ALL -> onRemoveCheckIns(exercise, routineId, slotExerciseId)
                                }
                            }
                        } else {
                            val checked = rowChecked(rowExercise, routineId, checkedInIds, slotKeys)
                            tick = ToggleableState(checked)
                            onTickClick = {
                                if (checked) onRemoveCheckIns(exercise, routineId, slotExerciseId)
                                else onQuickCheckIn(exercise, rowWeight, rowReps, routineId, slotExerciseId)
                            }
                        }
                        val expanded = isStrength && expandedRowKey == rowKey

                        Column {
                            ExerciseRow(
                                exercise = exercise,
                                maxWeight = maxWeight,
                                controlsFirst = controlsFirst,
                                open = openRowKey == rowKey,
                                onOpenChange = { open -> openRowKey = if (open) rowKey else openRowKey.takeIf { it != rowKey } },
                                draggable = draggable,
                                handleModifier = handleModifier,
                                wheelValue = rowWeight,
                                onWheelChange = { wheelValues[exercise.id] = it },
                                repsStart = repsStart,
                                repsValue = rowReps,
                                onRepsChange = { repsValues[exercise.id] = it },
                                tick = tick,
                                onTickClick = onTickClick,
                                expandable = isStrength,
                                expanded = expanded,
                                onToggleExpanded = { expandedRowKey = if (expanded) null else rowKey },
                                time = exerciseDayTime(dayLogs, daySets, exercise.id, routineId, original.id),
                                onClick = { onSelectExercise(rowDialogTarget(rowExercise, routineId)) },
                                onEdit = { openRowKey = null; onEditExercise(exercise) },
                                onDelete = { openRowKey = null; onDeleteExercise(exercise) },
                                originalName = original.name.takeIf { rowExercise.flipped },
                                alternativeName = resolveAlternative(original, exercisesById, viewGymId)?.name
                                    ?.takeIf { rowExercise.hasAlternative && !rowExercise.flipped },
                                canSwitch = rowExercise.canSwitch,
                                onSwitch = { openRowKey = null; onFlipChange(routineId, original.id, !rowExercise.flipped) }
                            )
                            androidx.compose.animation.AnimatedVisibility(
                                visible = expanded,
                                enter = androidx.compose.animation.expandVertically(
                                    androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)
                                ) + androidx.compose.animation.fadeIn(),
                                exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
                            ) {
                                SetList(
                                    exerciseName = exercise.name,
                                    controlsFirst = controlsFirst,
                                    planned = planned,
                                    done = doneSets,
                                    plannedSet = ::plannedSet,
                                    weightSteps = remember(rowWeight) { quickWheelValues(rowWeight, 300) },
                                    onWeightChange = { i, w -> weightChanges[exercise.id] = weightChanges[exercise.id].orEmpty() + (i to w) },
                                    onRepsChange = { i, r -> repsChanges[exercise.id] = repsChanges[exercise.id].orEmpty() + (i to r) },
                                    onTick = { i -> onCheckInSets(exercise, session?.logId, listOf(plannedSet(i)), routineId, slotExerciseId) },
                                    onUntick = { i -> session?.let { onUncheckSet(exercise, it.logId, i) } },
                                    onAddSet = { addedSets[exercise.id] = (addedSets[exercise.id] ?: 0) + 1 }
                                )
                            }
                        }
                    } }
                }
            }
        }
    }
}

// Shared with the Food tab's expanded log list (SelectMealForCheckInDialog.kt)
internal val SetRowHeight = 52.dp
internal val SetBadgeSize = 32.dp
internal val SetRailWidth = 48.dp

/**
 * The sets of a strength row, as a stepper in a soft panel under it: a numbered circle per set on
 * a thin line (tap it to tick the set: it fills with a check, and the line between done sets
 * takes the accent colour), the set's weight × reps (boxes that open a wheel; a change carries
 * over to the following sets) or, once done, its values and tick time, and "Add set" at the end.
 */
@Composable
private fun SetList(
    exerciseName: String,
    controlsFirst: Boolean,
    planned: Int,
    done: Map<Int, ExerciseSet>,
    plannedSet: (Int) -> PlannedSet,
    weightSteps: List<Double>,
    onWeightChange: (index: Int, weight: Double) -> Unit,
    onRepsChange: (index: Int, reps: Int) -> Unit,
    onTick: (index: Int) -> Unit,
    onUntick: (index: Int) -> Unit,
    onAddSet: () -> Unit
) {
    val kg = stringResource(R.string.kg_unit)
    val repsUnit = stringResource(R.string.reps_unit)
    val repsSteps = remember { (1..MAX_QUICK_REPS).map { it.toDouble() } }
    val formColors = com.offlinelabs.nutcracker.ui.components.form.FormDefaults.colors()
    val rail = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(vertical = 6.dp)
    ) {
        for (i in 0 until planned) {
            val doneSet = done[i]
            val badge: @Composable () -> Unit = {
                SetStepBadge(
                    number = i + 1,
                    done = doneSet != null,
                    lineAbove = if (i == 0) null else if (doneSet != null && done[i - 1] != null) formColors.accent else rail,
                    // The rail continues to the next set, or to "Add set"
                    lineBelow = if (doneSet != null && done[i + 1] != null) formColors.accent else rail,
                    label = stringResource(if (doneSet != null) R.string.set_remove else R.string.set_check_in, i + 1, exerciseName),
                    onClick = { if (doneSet != null) onUntick(i) else onTick(i) }
                )
            }
            val values: @Composable RowScope.() -> Unit = {
                if (doneSet != null) {
                    Text(
                        text = stringResource(R.string.set_weight_reps_format, formatWheelValue(doneSet.weight), kg, doneSet.reps),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                } else {
                    val set = plannedSet(i)
                    ValuePicker(
                        values = weightSteps,
                        value = set.weight,
                        onValueChange = { onWeightChange(i, it) },
                        unit = kg,
                        inlineUnit = true,
                        contentDescription = stringResource(R.string.quick_wheel_description, exerciseName, formatWheelValue(set.weight), kg),
                        edit = ValueEdit(
                            kind = ValueInputKind.WEIGHT,
                            title = stringResource(R.string.value_edit_set_weight, exerciseName, i + 1),
                            label = stringResource(R.string.exercise_weight_label),
                            unit = kg
                        ),
                        width = 72.dp,
                        height = 36.dp
                    )
                    Text("×", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ValuePicker(
                        values = repsSteps,
                        value = set.reps.toDouble(),
                        onValueChange = { onRepsChange(i, it.toInt()) },
                        unit = null,
                        inlineUnit = true,
                        contentDescription = stringResource(R.string.quick_wheel_description, exerciseName, set.reps.toString(), repsUnit),
                        edit = ValueEdit(
                            kind = ValueInputKind.REPS,
                            title = stringResource(R.string.value_edit_set_reps, exerciseName, i + 1),
                            label = stringResource(R.string.reps),
                            unit = repsUnit
                        ),
                        width = 44.dp,
                        height = 36.dp
                    )
                }
            }
            // When the set was ticked (completedAt is "yyyy-MM-dd HH:mm:ss")
            val time: @Composable RowScope.() -> Unit = {
                Text(
                    text = doneSet?.completedAt?.takeIf { it.length >= 16 }?.substring(11, 16).orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(SetRowHeight),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (controlsFirst) {
                    badge()
                    values()
                    Spacer(Modifier.weight(1f))
                    time()
                } else {
                    time()
                    Spacer(Modifier.weight(1f))
                    values()
                    badge()
                }
            }
        }
        // "Add set": a dashed circle closing the rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(SetRowHeight)
                .clickable(onClick = onAddSet),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (controlsFirst) Arrangement.Start else Arrangement.End
        ) {
            val addBadge: @Composable () -> Unit = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(SetRailWidth)
                        .fillMaxHeight()
                        .drawBehind {
                            val x = size.width / 2
                            val radius = SetBadgeSize.toPx() / 2
                            drawLine(rail, Offset(x, 0f), Offset(x, size.height / 2 - radius), strokeWidth = 2.dp.toPx())
                            drawCircle(
                                color = formColors.accent,
                                radius = radius,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 1.5.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                                )
                            )
                        }
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = formColors.accent, modifier = Modifier.size(18.dp))
                }
            }
            val addLabel: @Composable () -> Unit = {
                Text(
                    text = stringResource(R.string.add_set),
                    style = MaterialTheme.typography.labelLarge,
                    color = formColors.accent,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
            if (controlsFirst) {
                addBadge()
                addLabel()
            } else {
                addLabel()
                addBadge()
            }
        }
    }
}

/**
 * A set's circle on the stepper rail: its number, or a check once done (filled with the accent
 * colour). [lineAbove] / [lineBelow] are the colours of the rail segments (null: none).
 */
@Composable
internal fun SetStepBadge(
    number: Int,
    done: Boolean,
    lineAbove: androidx.compose.ui.graphics.Color?,
    lineBelow: androidx.compose.ui.graphics.Color?,
    label: String,
    onClick: () -> Unit
) {
    val formColors = com.offlinelabs.nutcracker.ui.components.form.FormDefaults.colors()
    val fill by androidx.compose.animation.animateColorAsState(
        targetValue = if (done) formColors.accent else androidx.compose.ui.graphics.Color.Transparent,
        label = "setBadge"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(SetRailWidth)
            .fillMaxHeight()
            .drawBehind {
                val x = size.width / 2
                val radius = SetBadgeSize.toPx() / 2
                val stroke = 2.dp.toPx()
                lineAbove?.let { drawLine(it, Offset(x, 0f), Offset(x, size.height / 2 - radius), strokeWidth = stroke) }
                lineBelow?.let { drawLine(it, Offset(x, size.height / 2 + radius), Offset(x, size.height), strokeWidth = stroke) }
            }
    ) {
        // The circle stays 32 dp; the touch target around it is at least 48 dp (S-083)
        val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                    // Haptic only when the tap completes the set (S-026), not when un-ticking
                    if (!done) haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                    onClick()
                }
                .semantics { contentDescription = label }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(SetBadgeSize)
                    .clip(CircleShape)
                    .background(fill)
                    .border(1.5.dp, if (done) formColors.accent else MaterialTheme.colorScheme.outline, CircleShape)
            ) {
                if (done) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = formColors.onAccent, modifier = Modifier.size(18.dp))
                } else {
                    Text(
                        text = number.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

/**
 * One exercise as a full-width row: tap opens its details; swipe left reveals Edit and Delete
 * (plus the drag handle in custom order). Strength rows have a weight and a reps wheel, cardio a
 * minutes wheel and bodyweight a reps wheel; the box checks the exercise in with them, or removes
 * the day's check-ins when unticked. [controlsFirst] puts the wheels and box on the left.
 */
@Composable
private fun ExerciseRow(
    exercise: Exercise,
    maxWeight: Double?,
    controlsFirst: Boolean,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    draggable: Boolean,
    handleModifier: Modifier,
    wheelValue: Double,
    onWheelChange: (Double) -> Unit,
    repsStart: Int,
    repsValue: Int,
    onRepsChange: (Int) -> Unit,
    tick: ToggleableState,
    onTickClick: () -> Unit,
    /** Strength rows can open their set list. */
    expandable: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    /** "HH:mm" (with "…" for several) of the day's first check-in, shown under the box. */
    time: String?,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    /** Name of the exercise this row stands in for when it shows its alternative (else null). */
    originalName: String? = null,
    /** Name of the alternative when this row has one and shows its own exercise (the badge). */
    alternativeName: String? = null,
    /** A Switch (or, when showing the alternative, Switch back) action is offered. */
    canSwitch: Boolean = false,
    onSwitch: () -> Unit = {}
) {
    val textColor = MaterialTheme.colorScheme.onSurface
    val accent = com.offlinelabs.nutcracker.ui.components.form.FormDefaults.colors().accent
    val onAccent = com.offlinelabs.nutcracker.ui.components.form.FormDefaults.colors().onAccent
    val type = remember(exercise.category) { com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper.getExerciseType(exercise.category) }
    val unit = stringResource(
        when (type) {
            com.offlinelabs.nutcracker.data.model.ExerciseType.STRENGTH -> R.string.kg_unit
            com.offlinelabs.nutcracker.data.model.ExerciseType.CARDIO -> R.string.min_unit
            com.offlinelabs.nutcracker.data.model.ExerciseType.BODYWEIGHT -> R.string.reps_unit
        }
    )
    val wheelStart = quickWheelStart(exercise, maxWeight)
    // The steps keep the start's fraction (42.5 kg gives …41.5, 42.5, 43.5…)
    val wheelSteps = remember(wheelStart, type) {
        quickWheelValues(wheelStart, if (type == com.offlinelabs.nutcracker.data.model.ExerciseType.STRENGTH) 300 else 200)
    }
    val isStrength = type == com.offlinelabs.nutcracker.data.model.ExerciseType.STRENGTH
    val repsUnit = stringResource(R.string.reps_unit)
    val repsSteps = remember { (1..MAX_QUICK_REPS).map { it.toDouble() } }
    val switchLabel = stringResource(if (originalName != null) R.string.switch_back_action else R.string.switch_to_alternative_action)

    QuickCheckRow(
        controlsFirst = controlsFirst,
        open = open,
        onOpenChange = onOpenChange,
        actionCount = 2 + (if (draggable) 1 else 0) + (if (canSwitch) 1 else 0),
        actions = {
            if (draggable) {
                ReorderSwipeAction(
                    label = stringResource(R.string.reorder_handle_description, exercise.name),
                    background = MaterialTheme.colorScheme.outline,
                    content = MaterialTheme.colorScheme.surface,
                    handleModifier = handleModifier
                )
            }
            if (canSwitch) {
                SwipeAction(Icons.Filled.AltRoute, switchLabel, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary, onClick = onSwitch)
            }
            SwipeAction(Icons.Filled.Edit, stringResource(R.string.edit), accent, onAccent, onClick = onEdit)
            SwipeAction(Icons.Filled.Delete, stringResource(R.string.delete), MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError, onClick = onDelete)
        },
        accessibilityActions = listOfNotNull(
            if (canSwitch) CustomAccessibilityAction(switchLabel) { onSwitch(); true } else null,
            CustomAccessibilityAction(stringResource(R.string.edit)) { onEdit(); true },
            CustomAccessibilityAction(stringResource(R.string.delete)) { onDelete(); true }
        ),
        onClick = onClick,
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = textColor,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (alternativeName != null) {
                        Icon(
                            imageVector = Icons.Filled.AltRoute,
                            contentDescription = stringResource(R.string.has_alternative_description, alternativeName),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp).size(16.dp)
                        )
                    }
                }
                if (originalName != null) {
                    Text(
                        text = stringResource(R.string.instead_of_format, originalName),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        },
        controls = {
            QuickControls(
                controlsFirst = controlsFirst,
                state = tick,
                onClick = onTickClick,
                checkLabel = stringResource(if (tick == ToggleableState.On) R.string.quick_remove_check_in else R.string.quick_check_in, exercise.name),
                time = time
            ) {
                // Only the chosen values show; a tap opens the wheel
                ValuePicker(
                    values = wheelSteps,
                    value = wheelValue,
                    onValueChange = onWheelChange,
                    unit = unit,
                    contentDescription = stringResource(R.string.quick_wheel_description, exercise.name, formatWheelValue(wheelValue), unit),
                    edit = ValueEdit(
                        kind = when (type) {
                            com.offlinelabs.nutcracker.data.model.ExerciseType.STRENGTH -> ValueInputKind.WEIGHT
                            com.offlinelabs.nutcracker.data.model.ExerciseType.CARDIO -> ValueInputKind.MINUTES
                            com.offlinelabs.nutcracker.data.model.ExerciseType.BODYWEIGHT -> ValueInputKind.REPS
                        },
                        title = stringResource(
                            when (type) {
                                com.offlinelabs.nutcracker.data.model.ExerciseType.STRENGTH -> R.string.value_edit_weight
                                com.offlinelabs.nutcracker.data.model.ExerciseType.CARDIO -> R.string.value_edit_minutes
                                com.offlinelabs.nutcracker.data.model.ExerciseType.BODYWEIGHT -> R.string.value_edit_reps
                            },
                            exercise.name
                        ),
                        label = stringResource(
                            when (type) {
                                com.offlinelabs.nutcracker.data.model.ExerciseType.STRENGTH -> R.string.exercise_weight_label
                                com.offlinelabs.nutcracker.data.model.ExerciseType.CARDIO -> R.string.minutes
                                com.offlinelabs.nutcracker.data.model.ExerciseType.BODYWEIGHT -> R.string.reps
                            }
                        ),
                        unit = unit
                    ),
                    width = 56.dp
                )
                if (isStrength) {
                    ValuePicker(
                        values = repsSteps,
                        value = repsValue.toDouble(),
                        onValueChange = { onRepsChange(it.toInt()) },
                        unit = repsUnit,
                        contentDescription = stringResource(R.string.quick_wheel_description, exercise.name, repsValue.toString(), repsUnit),
                        edit = ValueEdit(
                            kind = ValueInputKind.REPS,
                            title = stringResource(R.string.value_edit_reps, exercise.name),
                            label = stringResource(R.string.reps),
                            unit = repsUnit
                        ),
                        width = 48.dp
                    )
                }
            }
        }
    ) {
        Box(Modifier.height(QuickTouchSize), contentAlignment = Alignment.Center) {
            ExerciseImageIcon(exercise = exercise, size = 40.dp, showShadow = true)
        }
        Box(Modifier.height(QuickTouchSize).weight(1f), contentAlignment = Alignment.CenterStart) {
            // A max weight only means something for weighted exercises (not cardio or bodyweight)
            if (com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper.getExerciseType(exercise.category) ==
                com.offlinelabs.nutcracker.data.model.ExerciseType.STRENGTH
            ) Text(
                text = stringResource(R.string.max_weight_display, com.offlinelabs.nutcracker.ui.components.form.formatDecimal(maxWeight ?: 0.0)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 2.dp)
            )
        }
        if (expandable) {
            val rotation by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                label = "chevron"
            )
            Box(Modifier.height(QuickTouchSize), contentAlignment = Alignment.Center) {
                IconButton(onClick = onToggleExpanded, modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = stringResource(if (expanded) R.string.hide_sets else R.string.show_sets, exercise.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { rotationZ = rotation }
                    )
                }
            }
        }
    }
}
