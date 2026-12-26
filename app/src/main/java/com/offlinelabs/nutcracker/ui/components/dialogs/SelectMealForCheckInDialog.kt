package com.offlinelabs.nutcracker.ui.components.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.ListGroup
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.MealCheckIn
import com.offlinelabs.nutcracker.ui.components.AddAction
import com.offlinelabs.nutcracker.ui.components.AddActionButton
import com.offlinelabs.nutcracker.ui.components.AddActionSheet
import com.offlinelabs.nutcracker.ui.components.EmptyState
import com.offlinelabs.nutcracker.ui.theme.AppTheme
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.LocalValueEditing
import com.offlinelabs.nutcracker.ui.components.ValueEdit
import com.offlinelabs.nutcracker.ui.components.ValueInputKind
import com.offlinelabs.nutcracker.ui.components.ValuePicker
import com.offlinelabs.nutcracker.ui.components.amountDecimals
import com.offlinelabs.nutcracker.ui.components.rememberEditedRowKeeper
import com.offlinelabs.nutcracker.ui.components.formatWheelValue
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.offlinelabs.nutcracker.ui.components.lists.DraggableListRow
import com.offlinelabs.nutcracker.ui.components.lists.stickyGroupHeader
import com.offlinelabs.nutcracker.ui.components.lists.stickyGroupHeaderHeight
import com.offlinelabs.nutcracker.ui.components.lists.QuickCheckRow
import com.offlinelabs.nutcracker.ui.components.lists.QuickTouchSize
import com.offlinelabs.nutcracker.ui.components.lists.SwipeAction
import com.offlinelabs.nutcracker.ui.components.lists.groupTitleText
import com.offlinelabs.nutcracker.ui.components.lists.listSidePadding
import com.offlinelabs.nutcracker.ui.components.lists.rememberGroupedReorderState
import com.offlinelabs.nutcracker.ui.theme.brandAccentShade
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.offlinelabs.nutcracker.ui.components.lists.ReorderSwipeAction
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Inline meal picker shown on the dashboard's Food tab. It fills the space it is given and has no
 * dialog chrome (no card, no back arrow); the whole list scrolls together with the action buttons.
 * Foods are full-width rows like the Exercise tab's: an amount wheel and a check-in box. A row
 * logged on the day shown, in its group, is tinted with a bar on its edge and expands to list
 * its logs (each editable or removable) with "Log again".
 */
@Composable
fun MealPickerContent(
    meals: List<Meal>,
    onAddMeal: () -> Unit,
    onSelectMeal: (Meal) -> Unit,
    onEditMeal: (Meal) -> Unit = {},
    onSearchMeal: () -> Unit = {},
    onScanBarcode: () -> Unit = {},
    onSelectRecipe: () -> Unit = {},
    onManageRecipes: () -> Unit = {},
    modifier: Modifier = Modifier,
    registerElementCoordinates: ((String, Offset, androidx.compose.ui.geometry.Size) -> Unit)? = null,
    /** [meals] sorted and grouped for display; defaults to one ungrouped group in the given order. */
    groups: List<ListGroup<Meal>> = listOf(ListGroup("all", null, meals)),
    /** Whether rows of a group can be dragged (custom order). */
    canReorder: (ListGroup<Meal>) -> Boolean = { false },
    /** New order of a dragged group's meal ids, called with the group key when a row is dropped. */
    onReorder: (groupKey: String, ids: List<Long>) -> Unit = { _, _ -> },
    /** Sort/group controls shown above the list. */
    arrangementBar: @Composable () -> Unit = {},
    /** Rows put their controls (the amount box) on the left, away from a scrolling right thumb. */
    controlsFirst: Boolean = false,
    /**
     * The check-ins of the day shown. A meal type group counts its own (a food's first group also
     * those without one of its types), other groups all of them ([groupDayLogs]).
     */
    dayCheckIns: List<MealCheckIn> = emptyList(),
    /** Serving multiplier of each food's last check-in (where its wheel starts outside meal types). */
    lastServings: Map<Long, Double> = emptyMap(),
    /** Last serving multiplier per (meal id, meal type id): where the wheel starts in a meal type group. */
    lastServingsByCategory: Map<Pair<Long, Long?>, Double> = emptyMap(),
    /** Logs the food (a new check-in of the serving multiplier) under the group's meal type (or null). */
    onQuickCheckIn: (meal: Meal, servingMultiplier: Double, mealCategoryId: Long?) -> Unit = { _, _, _ -> },
    /** Gives one check-in a new serving multiplier (its amount wheel; the caller offers Undo). */
    onUpdateCheckIn: (checkIn: MealCheckIn, servingMultiplier: Double) -> Unit = { _, _ -> },
    /** Deletes one check-in (its tick in the expanded list; the caller offers Undo). */
    onRemoveCheckIn: (checkIn: MealCheckIn) -> Unit = {},
    /** Deletes the group's check-ins of the day (the row's tick; the caller offers Undo). */
    onRemoveCheckIns: (checkIns: List<MealCheckIn>) -> Unit = {},
    /** Hide from the row's swipe panel (the caller hides at once and offers Undo). */
    onHideMeal: (Meal) -> Unit = {},
    /** Hidden foods the "Hidden" group lists (already without recipe snapshots and duplicates). */
    hiddenMeals: List<Meal> = emptyList(),
    /** Whether the "Hidden" group is shown (the eye toggle). */
    showHidden: Boolean = false,
    /** Makes a hidden food visible again. */
    onRestoreMeal: (Meal) -> Unit = {}
) {
    // Only the id is saved so the details dialog survives rotation; the meal is looked up again.
    var selectedMealId by rememberSaveable { mutableStateOf<Long?>(null) }
    val selectedMeal = selectedMealId?.let { id -> meals.find { it.id == id } }
    val density = LocalDensity.current
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

    if (showAddSheet) {
        val settingsManager = (LocalContext.current.applicationContext as com.offlinelabs.nutcracker.FoodLogApplication).settingsManager
        val online = !settingsManager.offlineMode
        AddActionSheet(
            header = {
                if (!online) {
                    com.offlinelabs.nutcracker.ui.components.OfflineModeNotice(
                        settingsManager,
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            },
            actions = listOf(
                AddAction(Icons.Filled.QrCodeScanner, stringResource(R.string.scan_barcode), onScanBarcode, enabled = online),
                AddAction(Icons.Filled.Search, stringResource(R.string.search_meal_database), onSearchMeal, enabled = online),
                AddAction(Icons.Filled.Edit, stringResource(R.string.add_food_type_it_in), onAddMeal),
                AddAction(Icons.Filled.Restaurant, stringResource(R.string.add_food_from_recipe), onSelectRecipe)
            ),
            secondaryActions = listOf(
                AddAction(Icons.Filled.Restaurant, stringResource(R.string.manage_recipes), onManageRecipes)
            ),
            onDismiss = { showAddSheet = false }
        )
    }

    selectedMeal?.let { meal ->
        UnifiedMealDetailsDialog(
            meal = meal,
            onBack = { selectedMealId = null },
            onEdit = { mealToEdit ->
                selectedMealId = null
                onEditMeal(mealToEdit)
            },
            onCheckIn = {
                onSelectMeal(meal)
                selectedMealId = null
            }
        )
    }

    val reorder = rememberGroupedReorderState(groups, prefix = "meal") { it.id }
    val lazyListState = rememberLazyListState()
    val editedRow = rememberEditedRowKeeper(lazyListState)
    // A drag auto-scrolls from below a stuck group heading
    val stuckHeight = if (reorder.groups.any { it.title != null }) stickyGroupHeaderHeight() else 0.dp
    val reorderableState = rememberReorderableLazyListState(
        lazyListState,
        scrollThresholdPadding = PaddingValues(top = stuckHeight)
    ) { from, to ->
        reorder.move(from.key, to.key)
    }
    // Only one row's swipe panel is open at a time, and one row's log list
    var openRowKey by remember { mutableStateOf<String?>(null) }
    var expandedRowKey by rememberSaveable { mutableStateOf<String?>(null) }
    // Pending amounts per (meal id, group's meal type): one food shown under two meal types keeps
    // two. They survive rows scrolling out of view (reset when the tab leaves composition).
    val portions = remember { mutableStateMapOf<Pair<Long, Long?>, Double>() }
    // Each food's meal types in order: the first group takes the check-ins without a type of its own
    val typeIds = remember(groups) { mealTypeIdsByMeal(groups) }

    // One food row (and its log list) under [categoryId]; hidden foods pass [onRestore] and are
    // logged without a meal type like the ungrouped view
    val mealEntry: @Composable (Meal, Long?, String, Boolean, Modifier, (() -> Unit)?) -> Unit =
        { meal, categoryId, rowKey, draggable, handleModifier, onRestore ->
            val portionKey = meal.id to categoryId
            val start = portionWheelStart(
                meal,
                wheelStartMultiplier(meal.id, categoryId, lastServingsByCategory, lastServings)
            )
            val types = typeIds[meal.id].orEmpty()
            val logs = remember(dayCheckIns, meal.id, categoryId, types) { groupDayLogs(dayCheckIns, meal.id, categoryId, types) }
            val portion = portions[portionKey] ?: start
            val expanded = logs.count > 0 && expandedRowKey == rowKey
            val updateLog: (MealCheckIn, Double) -> Unit = { log, amount ->
                logUpdateMultiplier(amount, log, meal)?.let { onUpdateCheckIn(log, it) }
            }
            CompositionLocalProvider(LocalValueEditing provides editedRow(rowKey)) { Column {
                MealRow(
                    meal = meal,
                    controlsFirst = controlsFirst,
                    open = openRowKey == rowKey,
                    onOpenChange = { open -> openRowKey = if (open) rowKey else openRowKey.takeIf { it != rowKey } },
                    draggable = draggable,
                    handleModifier = handleModifier,
                    portion = portion,
                    onPortionChange = { portions[portionKey] = it },
                    logs = logs,
                    onLog = {
                        // Removing the logs later brings back the meal type's start
                        portions.remove(portionKey)
                        onQuickCheckIn(meal, amountToLogMultiplier(portion, meal), categoryId)
                    },
                    onRemoveAll = {
                        if (expandedRowKey == rowKey) expandedRowKey = null
                        onRemoveCheckIns(logs.inOrder())
                    },
                    onUpdateLog = updateLog,
                    expanded = expanded,
                    onToggleExpanded = { expandedRowKey = if (expanded) null else rowKey },
                    // Hidden foods aren't in [meals], so they have no details dialog
                    onClick = { if (onRestore == null) selectedMealId = meal.id },
                    onEdit = { openRowKey = null; onEditMeal(meal) },
                    onHide = { openRowKey = null; onHideMeal(meal) },
                    onRestore = onRestore?.let { restore -> { openRowKey = null; restore() } }
                )
                androidx.compose.animation.AnimatedVisibility(
                    visible = expanded,
                    enter = androidx.compose.animation.expandVertically(
                        androidx.compose.animation.core.spring(stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow)
                    ) + androidx.compose.animation.fadeIn(),
                    exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
                ) {
                    FoodLogList(
                        meal = meal,
                        controlsFirst = controlsFirst,
                        logs = remember(logs) { logs.inOrder() },
                        onUpdate = updateLog,
                        onRemove = onRemoveCheckIn,
                        // A new log of the meal type's usual amount (the latest log's, once logged)
                        onLogAgain = { onQuickCheckIn(meal, amountToLogMultiplier(start, meal), categoryId) }
                    )
                }
            } }
        }

    // Rows span the full width; the other items keep the screen's side padding
    LazyColumn(
        state = lazyListState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 20.dp)
    ) {
        // An empty list offers the same action in its empty state instead
        if (meals.isNotEmpty() || hiddenMeals.isNotEmpty()) item(key = "add_food") {
            AddActionButton(
                label = stringResource(R.string.add_food),
                containerColor = AppTheme.extendedColors.mealAction,
                contentColor = AppTheme.extendedColors.onMealAction,
                onClick = { showAddSheet = true },
                icon = Icons.Filled.Add,
                modifier = Modifier
                    .listSidePadding()
                    .onGloballyPositioned { coordinates: LayoutCoordinates ->
                        val bounds = coordinates.boundsInWindow()
                        val padding = with(density) { 8.dp.toPx() }
                        val size = androidx.compose.ui.geometry.Size(
                            width = bounds.width + padding * 2,
                            height = bounds.height + padding * 2
                        )
                        registerElementCoordinates?.invoke("add_food_button", bounds.center, size)
                    }
            )
        }

        // With hidden foods around, the bar (and its eye toggle) stays even when no food is visible
        if (meals.isEmpty() && hiddenMeals.isEmpty()) {
            item(key = "no_meals") {
                EmptyState(
                    icon = Icons.Filled.Restaurant,
                    title = stringResource(R.string.food_list_empty_title),
                    message = stringResource(R.string.food_list_empty_message),
                    actionLabel = stringResource(R.string.add_food),
                    onAction = { showAddSheet = true },
                    modifier = Modifier.listSidePadding()
                )
            }
        } else {
            item(key = "arrangement_bar") {
                Box(modifier = Modifier.listSidePadding().padding(top = 16.dp, bottom = 8.dp)) { arrangementBar() }
            }
            reorder.groups.forEach { group ->
                group.title?.let { title ->
                    stickyGroupHeader("meal_header_${group.key}") { groupTitleText(title) }
                }
                val draggable = canReorder(group)
                // A meal type group counts the check-ins made under it (see groupDayLogs)
                val categoryId = group.mealCategoryId
                items(group.items, key = { reorder.itemKey(group.key, it) }) { meal ->
                    val rowKey = reorder.itemKey(group.key, meal)
                    DraggableListRow(
                        state = reorderableState,
                        key = rowKey,
                        enabled = draggable,
                        handleDescription = stringResource(R.string.reorder_handle_description, meal.name),
                        onDragStopped = { onReorder(group.key, reorder.groupOrder(group.key)) },
                        onMoveUp = if (draggable && reorder.canMoveBy(rowKey, -1)) {
                            { reorder.moveBy(rowKey, -1)?.let { onReorder(group.key, it) } }
                        } else null,
                        onMoveDown = if (draggable && reorder.canMoveBy(rowKey, 1)) {
                            { reorder.moveBy(rowKey, 1)?.let { onReorder(group.key, it) } }
                        } else null,
                        // The handle lives in the swipe panel instead of beside the row
                        showHandle = false
                    ) { handleModifier ->
                        mealEntry(meal, categoryId, rowKey, draggable, handleModifier, null)
                    }
                }
            }
            if (showHidden && hiddenMeals.isNotEmpty()) {
                stickyGroupHeader("hidden_header") { stringResource(R.string.group_hidden) }
                items(hiddenMeals, key = { "hidden_${it.id}" }) { meal ->
                    mealEntry(meal, null, "hidden_${meal.id}", false, Modifier) { onRestoreMeal(meal) }
                }
            }
        }
    }
}

/**
 * One food as a full-width row, like an exercise row: the check-in box at the outer edge, an
 * amount wheel in the food's unit, the picture and three lines (name, kcal, NOVA). Not logged in
 * its group on the day shown, the wheel and kcal preview the pending [portion] and the box logs
 * it. Logged, the row is tinted with a bar on its edge and a chevron opens its log list. With one
 * log the wheel edits it and unticking removes it; with more, a small count sits under the box,
 * the wheel shows the total, and the box and the total open the list instead (where each log is
 * edited or removed). Tap opens the details; swipe reveals Edit and Hide (plus the drag handle in
 * custom order). A hidden food ([onRestore]) is faded and struck through, logs the same way, and
 * has an eye button (and a swipe action) that restores it.
 */
@Composable
private fun MealRow(
    meal: Meal,
    controlsFirst: Boolean,
    open: Boolean,
    onOpenChange: (Boolean) -> Unit,
    draggable: Boolean,
    handleModifier: Modifier,
    portion: Double,
    onPortionChange: (Double) -> Unit,
    logs: GroupDayLogs,
    onLog: () -> Unit,
    onRemoveAll: () -> Unit,
    onUpdateLog: (MealCheckIn, Double) -> Unit,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onHide: () -> Unit,
    onRestore: (() -> Unit)? = null
) {
    val colors = FormDefaults.colors()
    val hidden = onRestore != null
    val several = logs.count >= 2
    val unit = stringResource(meal.servingSize_unit.abbreviationResId)
    val logged = logs.count > 0
    val steps = remember(portion, meal.servingSize_unit) { portionWheelValues(portion, meal.servingSize_unit) }
    val kcal = meal.calories * (if (logged) logs.totalMultiplier else portionMultiplier(portion, meal))
    // The unit sits right of the value, so a long unit ("c. sopa") gets a wider box
    val amountWidth = mealAmountWidth(unit)
    // Under the box: when it was logged; with several logs the first time and an ellipsis
    val time = (if (several) logs.inOrder().firstOrNull()?.let { logTime(it) }?.takeIf { it.isNotEmpty() }?.plus("…")
        else logs.latest?.let { logTime(it) })?.takeIf { it.isNotEmpty() }

    QuickCheckRow(
        controlsFirst = controlsFirst,
        open = open,
        onOpenChange = onOpenChange,
        actionCount = if (draggable) 3 else 2,
        // Food is the first page: a swipe left turns to Home, so the actions open with a swipe right
        revealFromLeft = true,
        highlight = if (logged) colors.accent.copy(alpha = LOGGED_ROW_TINT_ALPHA) else null,
        actions = {
            if (draggable) {
                ReorderSwipeAction(
                    label = stringResource(R.string.reorder_handle_description, meal.name),
                    background = MaterialTheme.colorScheme.outline,
                    content = MaterialTheme.colorScheme.surface,
                    handleModifier = handleModifier
                )
            }
            SwipeAction(Icons.Filled.Edit, stringResource(R.string.edit), colors.accent, colors.onAccent, onClick = onEdit)
            if (onRestore != null) {
                SwipeAction(Icons.Filled.Visibility, stringResource(R.string.restore_food, meal.name), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface, onClick = onRestore)
            } else {
                SwipeAction(Icons.Filled.VisibilityOff, stringResource(R.string.hide_food), MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface, onClick = onHide)
            }
        },
        accessibilityActions = listOfNotNull(
            CustomAccessibilityAction(stringResource(R.string.edit)) { onEdit(); true },
            if (onRestore != null) {
                CustomAccessibilityAction(stringResource(R.string.restore_food, meal.name)) { onRestore(); true }
            } else {
                CustomAccessibilityAction(stringResource(R.string.hide_food)) { onHide(); true }
            }
        ),
        onClick = onClick,
        title = {
            Text(
                text = meal.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 20.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.alpha(if (hidden) HIDDEN_ROW_ALPHA else 1f)
            )
        },
        // The tallest thing on line 2: the amount box with the kcal under it
        lineMinHeight = MealLineMinHeight,
        controls = {
            val box: @Composable () -> Unit = {
                LogCheckBox(
                    logged = logged,
                    several = several,
                    time = time,
                    trimEnd = controlsFirst,
                    // Several logs: we can't tell which one to remove, so the box opens the list
                    onClick = {
                        when {
                            several -> onToggleExpanded()
                            logged -> onRemoveAll()
                            else -> onLog()
                        }
                    },
                    label = when {
                        several -> stringResource(if (expanded) R.string.hide_food_logs else R.string.show_food_logs, meal.name)
                        logged -> stringResource(R.string.quick_remove_check_in, meal.name)
                        else -> stringResource(R.string.quick_check_in, meal.name)
                    }
                )
            }
            val amount: @Composable () -> Unit = {
                val latest = logs.latest
                when {
                    several -> {
                        val total = loggedAmount(logs.totalMultiplier, meal)
                        TotalBox(
                            amount = total,
                            unit = unit,
                            description = stringResource(R.string.food_total_description, meal.name, formatWheelValue(total), unit, logs.count),
                            expanded = expanded,
                            onClick = onToggleExpanded,
                            width = amountWidth
                        )
                    }
                    latest != null -> LogAmountPicker(latest, meal, unit, onUpdateLog, width = amountWidth, inlineUnit = true)
                    else -> ValuePicker(
                        values = steps,
                        value = portion,
                        onValueChange = onPortionChange,
                        unit = unit,
                        contentDescription = stringResource(R.string.quick_wheel_description, meal.name, formatWheelValue(portion), unit),
                        edit = amountEdit(meal, unit),
                        width = amountWidth,
                        inlineUnit = true
                    )
                }
            }
            if (controlsFirst) {
                box()
                amount()
            } else {
                amount()
                box()
            }
        }
    ) {
        val fade = if (hidden) HIDDEN_ROW_ALPHA else 1f
        // The picture and the kcal/NOVA pair are centred on the amount box (line 2 is
        // MealLineMinHeight tall and its children start at the top)
        Box(Modifier.height(MealLineMinHeight).alpha(fade), contentAlignment = Alignment.Center) {
            MealThumbnail(meal, size = 40.dp)
        }
        // kcal over NOVA, right of the photo; the NOVA slot is always reserved (drawn invisible
        // when the food has none) so the eye and chevron don't move between rows. The group's
        // risk colour is a small dot; the text names the group in plain words ("Processed"),
        // grey like the kcal, and TalkBack hears "NOVA 3: Processed". The column takes the free
        // width up to the eye/chevron, so a long name ellipsizes instead of pushing them out.
        val nova = meal.novaClassification?.takeIf { it.group in 1..4 }
        val novaName = stringResource(novaLevelName(nova?.group ?: 4))
        val novaSpoken = stringResource(R.string.nova_level_description, nova?.group ?: 4, novaName)
        Column(Modifier.weight(1f).height(MealLineMinHeight).alpha(fade), verticalArrangement = Arrangement.Center) {
            Text(
                text = stringResource(R.string.kcal_value_format, kotlin.math.round(kcal).toLong().toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (nova != null) {
                    Modifier.clearAndSetSemantics { contentDescription = novaSpoken }
                } else {
                    Modifier.alpha(0f).clearAndSetSemantics {}
                }
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .background(com.offlinelabs.nutcracker.ui.theme.novaMarkColor(nova?.group ?: 4), CircleShape)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = novaName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
        if (onRestore != null) {
            Box(Modifier.height(QuickTouchSize), contentAlignment = Alignment.Center) {
                IconButton(onClick = onRestore, modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)) {
                    Icon(
                        Icons.Filled.Visibility,
                        contentDescription = stringResource(R.string.restore_food, meal.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (logged) {
            val rotation by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                label = "chevron"
            )
            Box(Modifier.height(QuickTouchSize), contentAlignment = Alignment.Center) {
                IconButton(onClick = onToggleExpanded, modifier = Modifier.minimumInteractiveComponentSize().size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.ExpandMore,
                        contentDescription = stringResource(if (expanded) R.string.hide_food_logs else R.string.show_food_logs, meal.name),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.graphicsLayer { rotationZ = rotation }
                    )
                }
            }
        }
    }
}

/**
 * A row's check-in box: a tick for one log, a double tick for [several], and the log [time] in
 * small text just under the box (in its touch area's free space, so the box doesn't move). The
 * box takes [LogBoxTrim] less room on the wheel's side ([trimEnd]: its right) than its 48dp touch
 * area, which still reaches a little under the wheel; the wheel wins taps there. The time is left
 * out of the accessibility tree.
 */
@Composable
private fun LogCheckBox(
    logged: Boolean,
    several: Boolean,
    time: String?,
    trimEnd: Boolean,
    onClick: () -> Unit,
    label: String
) {
    val colors = FormDefaults.colors()
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            // Drawn and hit-tested under the wheel where they overlap
            .zIndex(-1f)
            .layout { measurable, constraints ->
                val trim = LogBoxTrim.roundToPx()
                val placeable = measurable.measure(constraints)
                layout((placeable.width - trim).coerceAtLeast(0), placeable.height) {
                    placeable.place(if (trimEnd) 0 else -trim, 0)
                }
            }
    ) {
        TriStateCheckbox(
            state = ToggleableState(logged),
            onClick = onClick,
            colors = CheckboxDefaults.colors(
                checkedColor = colors.accent,
                // The double tick is drawn over the box instead
                checkmarkColor = if (several) Color.Transparent else colors.onAccent,
                uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            modifier = Modifier.semantics { contentDescription = label }
        )
        if (several) {
            Icon(Icons.Filled.DoneAll, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(16.dp))
        }
        if (time != null) {
            Text(
                text = time,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                lineHeight = 10.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 2.dp)
                    .clearAndSetSemantics {}
            )
        }
    }
}

/** How much narrower the check-in box's slot is than its touch area, on the wheel's side. */
private val LogBoxTrim = 10.dp

/** Alpha of a hidden food's name and picture. */
private const val HIDDEN_ROW_ALPHA = 0.5f

/** Width of a row's amount box (wheel or total) for a [unit] shown right of the value. */
private fun mealAmountWidth(unit: String): Dp = if (unit.length <= 3) 76.dp else 100.dp

/** Line 2 of a food row: the check-in box and the amount box are 48dp touch targets. */
private val MealLineMinHeight = 48.dp

/** Plain-words name of a NOVA group for the food rows (1 = unprocessed … 4 = ultra-processed). */
private fun novaLevelName(group: Int): Int = when (group) {
    1 -> R.string.nova_level_1
    2 -> R.string.nova_level_2
    3 -> R.string.nova_level_3
    else -> R.string.nova_level_4
}

/** How a food's amount box is typed. */
@Composable
private fun amountEdit(meal: Meal, unit: String) = ValueEdit(
    kind = ValueInputKind.AMOUNT,
    title = stringResource(R.string.value_edit_amount, meal.name),
    label = stringResource(R.string.amount),
    unit = unit,
    maxDecimals = amountDecimals(meal.servingSize_unit)
)

/**
 * The amount wheel of one logged check-in: it starts at the log's amount, and the value it settles
 * on is passed to [onUpdate] once it closes (so turning it writes one change, with one Undo).
 */
@Composable
private fun LogAmountPicker(
    log: MealCheckIn,
    meal: Meal,
    unit: String,
    onUpdate: (MealCheckIn, Double) -> Unit,
    width: Dp,
    height: Dp = 44.dp,
    inlineUnit: Boolean = false
) {
    val logged = loggedAmount(log.servingSize, meal)
    // Back to the stored amount whenever it changes (saved, or undone)
    var pending by remember(log.id, logged) { mutableStateOf(logged) }
    val steps = remember(logged, meal.servingSize_unit) { portionWheelValues(logged, meal.servingSize_unit) }
    ValuePicker(
        values = steps,
        value = pending,
        onValueChange = { pending = it },
        unit = unit,
        contentDescription = stringResource(R.string.quick_wheel_description, meal.name, formatWheelValue(pending), unit),
        edit = amountEdit(meal, unit),
        width = width,
        height = height,
        inlineUnit = inlineUnit,
        onClose = { onUpdate(log, pending) }
    )
}

/**
 * A row's day total when it has several logs: looks like the amount wheel's box, but a tap opens
 * (or closes) the log list, where each log has its own wheel.
 */
@Composable
private fun TotalBox(amount: Double, unit: String, description: String, expanded: Boolean, onClick: () -> Unit, width: Dp) {
    val accent = FormDefaults.colors().accent
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, if (expanded) accent else MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .size(width = width, height = 44.dp)
            .semantics { contentDescription = description }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.value_unit_format, formatWheelValue(amount), unit),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

/**
 * A logged row's logs of the day, as a stepper in a soft panel under it (like an exercise's sets):
 * a filled check per log on a rail (tap it to remove that log), its time and kcal, its own amount
 * wheel, and "Log again" closing the rail.
 */
@Composable
private fun FoodLogList(
    meal: Meal,
    controlsFirst: Boolean,
    logs: List<MealCheckIn>,
    onUpdate: (MealCheckIn, Double) -> Unit,
    onRemove: (MealCheckIn) -> Unit,
    onLogAgain: () -> Unit
) {
    val unit = stringResource(meal.servingSize_unit.abbreviationResId)
    val formColors = FormDefaults.colors()
    val rail = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, bottom = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(vertical = 6.dp)
    ) {
        logs.forEachIndexed { i, log ->
            val time = logTime(log)
            val badge: @Composable () -> Unit = {
                SetStepBadge(
                    number = i + 1,
                    done = true,
                    lineAbove = if (i == 0) null else formColors.accent,
                    // The rail continues to the next log, or to "Log again"
                    lineBelow = if (i < logs.lastIndex) formColors.accent else rail,
                    label = stringResource(R.string.food_log_remove_one, time, meal.name),
                    onClick = { onRemove(log) }
                )
            }
            val amount: @Composable () -> Unit = {
                LogAmountPicker(log, meal, unit, onUpdate, width = 84.dp, height = 36.dp, inlineUnit = true)
            }
            val details: @Composable () -> Unit = {
                Text(
                    text = stringResource(
                        R.string.pair_dot_format,
                        time,
                        stringResource(
                            R.string.kcal_value_format,
                            kotlin.math.round(meal.calories * log.servingSize).toLong().toString()
                        )
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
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
                    amount()
                    Spacer(Modifier.weight(1f))
                    details()
                } else {
                    details()
                    Spacer(Modifier.weight(1f))
                    amount()
                    badge()
                }
            }
        }
        // "Log again": a dashed circle closing the rail
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(SetRowHeight)
                .clickable(onClick = onLogAgain),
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
                    text = stringResource(R.string.food_amount_log_again),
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

/** The food's picture, or a neutral plate icon so the names line up. */
@Composable
private fun MealThumbnail(meal: Meal, size: Dp = 40.dp) {
    // Foods deleted before 2.1.0 lost their local picture; fall back to the online one when restored
    val localPath = meal.localImagePath
    val localExists = remember(localPath) { localPath != null && java.io.File(localPath).exists() }
    val model = localPath?.takeIf { localExists } ?: meal.imageUrl
    val shape = RoundedCornerShape(8.dp)
    if (model != null) {
        AsyncImage(
            model = model,
            contentDescription = stringResource(R.string.food_image),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(shape)
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(size).clip(shape).background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Icon(Icons.Filled.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** Alpha of the accent tint behind a logged row (readable in light and dark). */
private const val LOGGED_ROW_TINT_ALPHA = 0.12f
