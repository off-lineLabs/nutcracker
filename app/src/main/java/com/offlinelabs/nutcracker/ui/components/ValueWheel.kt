package com.offlinelabs.nutcracker.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import com.offlinelabs.nutcracker.ui.components.form.NumberEditDialog
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import com.offlinelabs.nutcracker.ui.components.lists.LocalRowDragBlock
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.compose.material3.minimumInteractiveComponentSize
import android.content.Context
import android.view.accessibility.AccessibilityManager
import com.offlinelabs.nutcracker.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.abs

internal val WheelItemHeight = 24.dp

/** Unit labels under the wheels: 12 sp is the smallest readable size (S-046). */
private val UnitLabelSize = 12.sp

/** The entry of [values] closest to [target]. */
internal fun nearestValue(values: List<Double>, target: Double): Double? =
    values.minByOrNull { abs(it - target) }

/** The entry [delta] places away from the one closest to [current], or null past either end. */
internal fun adjacentValue(values: List<Double>, current: Double, delta: Int): Double? {
    val index = values.indices.minByOrNull { abs(values[it] - current) } ?: return null
    return values.getOrNull(index + delta)
}

/**
 * What a closing wheel still has to report: the [centred] value when it differs from the [shown]
 * one, else null. [centred] is null for a wheel that was never turned.
 */
internal fun wheelCloseReport(centred: Double?, shown: Double): Double? = centred?.takeIf { it != shown }

/** Lets the owner of a [ValueWheel] read the value in its centre at once, also while it moves. */
class ValueWheelReadout {
    /** The centred value of a wheel that has been turned, else null. */
    var turnedValue: () -> Double? = { null }
}

/** "42" for whole values, otherwise up to three decimals ("42.5", "41.25"). */
fun formatWheelValue(value: Double): String = formatDecimal(value, maxFractionDigits = 3)

/** How a [ValuePicker]'s value is typed (a long press on the box). */
data class ValueEdit(
    val kind: ValueInputKind,
    /** What is edited, for the dialog's "Edit …" title. */
    val title: String,
    /** The field's label. */
    val label: String,
    val unit: String,
    val maxDecimals: Int = 1
)

/** Told when a box's typing dialog opens and closes (see [rememberEditedRowKeeper]). */
val LocalValueEditing = compositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * Keeps the row of an open typing dialog composed across a rotation: the dialog belongs to its row,
 * which a shorter screen may otherwise leave scrolled out. Provide the returned function's result
 * for a row's key as [LocalValueEditing].
 */
@Composable
fun rememberEditedRowKeeper(listState: LazyListState): (key: Any) -> (Boolean) -> Unit {
    var editedIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(Unit) {
        val index = editedIndex ?: return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > index }
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == index }) listState.scrollToItem(index)
    }
    return remember(listState) {
        { key ->
            { editing ->
                editedIndex = if (editing) listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index else null
            }
        }
    }
}

/**
 * A number box that only shows the chosen value (so scrolling a list can't change it by
 * accident). Tapping it opens a wheel floating over it (springing open vertically, the row
 * doesn't move); the wheel closes itself shortly after it stops, or on a tap on it or outside.
 * A long press opens a dialog to type the value instead ([edit]); saving it does what settling the
 * wheel there does.
 *
 * @param unit shown under the value, or after it with [inlineUnit] (compact boxes).
 * @param onClose called when the wheel closes (e.g. to save the settled value once).
 */
@Composable
fun ValuePicker(
    values: List<Double>,
    value: Double,
    onValueChange: (Double) -> Unit,
    unit: String?,
    contentDescription: String,
    edit: ValueEdit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 44.dp,
    inlineUnit: Boolean = false,
    onClose: () -> Unit = {}
) {
    var open by remember { mutableStateOf(false) }
    // The wheel's list, fixed while it is open and always holding the value it opened on
    var openValues by remember { mutableStateOf(values) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var initialDraft by rememberSaveable { mutableStateOf("") }
    val onEditing = LocalValueEditing.current
    val currentOnClose by rememberUpdatedState(onClose)
    val accent = FormDefaults.colors().accent
    // Assistive tech can't drag a wheel: Increase/Decrease actions and a slider-like range step the
    // value to its neighbour in [values] (S-045). The latest value/values are read when invoked.
    val currentValue by rememberUpdatedState(value)
    val listWithValue = remember(values, value) { withWheelValue(values, value) }
    val currentValues by rememberUpdatedState(listWithValue)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val readout = remember { ValueWheelReadout() }
    // The value shown is reported before onClose: a wheel still moving hasn't reported it yet
    val close = {
        if (open) {
            wheelCloseReport(readout.turnedValue(), currentValue)?.let { currentOnChange(it) }
            open = false
            currentOnClose()
        }
    }
    val increaseLabel = stringResource(R.string.increase)
    val decreaseLabel = stringResource(R.string.decrease)
    val openLabel = stringResource(R.string.value_picker_open_action)
    val valueText = if (unit != null) stringResource(R.string.value_unit_format, formatWheelValue(value), unit) else formatWheelValue(value)
    val setTo: (Double) -> Unit = { target ->
        if (target != currentValue) {
            currentOnChange(target)
            currentOnClose()
        }
    }
    val openWheel = {
        openValues = withWheelValue(values, value)
        open = true
    }
    val typeLabel = stringResource(R.string.type_value_action)
    val startTyping = {
        if (!open) {
            draft = formatWheelValue(currentValue)
            initialDraft = draft
            editing = true
            onEditing(true)
        }
    }
    val stopTyping = {
        editing = false
        onEditing(false)
    }
    val blockRowDrag by rememberUpdatedState(LocalRowDragBlock.current)
    DisposableEffect(Unit) { onDispose { blockRowDrag(false) } }
    val shape = RoundedCornerShape(10.dp)
    // The box keeps its look; the layout leaves room for a 48 dp touch target around it (S-046)
    Box(modifier = modifier.minimumInteractiveComponentSize(), contentAlignment = Alignment.Center) {
        Surface(
            shape = shape,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, if (open) accent else MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(width = width, height = height)
                .clip(shape)
                // A press here is the box's: the row around it must not start a long-press drag
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        blockRowDrag(true)
                        try {
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Final)
                            } while (event.changes.any { it.pressed })
                        } finally {
                            blockRowDrag(false)
                        }
                    }
                }
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = openLabel,
                    onLongClickLabel = typeLabel,
                    onLongClick = startTyping,
                    onClick = openWheel
                )
                .semantics {
                    this.contentDescription = contentDescription
                    stateDescription = valueText
                    val list = currentValues
                    if (list.size > 1) {
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = currentValue.toFloat(),
                            range = list.first().toFloat()..list.last().toFloat(),
                            steps = (list.size - 2).coerceAtLeast(0)
                        )
                        setProgress { target -> nearestValue(list, target.toDouble())?.let(setTo); true }
                    }
                    customActions = listOfNotNull(
                        CustomAccessibilityAction(typeLabel) { startTyping(); true },
                        if (list.size > 1) CustomAccessibilityAction(increaseLabel) { adjacentValue(list, currentValue, 1)?.let(setTo); true } else null,
                        if (list.size > 1) CustomAccessibilityAction(decreaseLabel) { adjacentValue(list, currentValue, -1)?.let(setTo); true } else null
                    )
                }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    text = if (inlineUnit && unit != null) stringResource(R.string.value_unit_format, formatWheelValue(value), unit) else formatWheelValue(value),
                    style = if (inlineUnit) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                if (unit != null && !inlineUnit) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = UnitLabelSize),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
        if (open) {
            Popup(
                alignment = Alignment.Center,
                onDismissRequest = close,
                properties = PopupProperties(focusable = true)
            ) {
                // Springs open from the box's height
                val reveal = remember { Animatable(0f) }
                LaunchedEffect(Unit) { reveal.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
                // Closes itself a moment after the user stops turning it
                var scrolling by remember { mutableStateOf(false) }
                var turned by remember { mutableStateOf(false) }
                // ...unless touch exploration is on: a screen reader user needs time (WCAG 2.2.1)
                val context = LocalContext.current
                val keepOpen = remember {
                    (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)
                        ?.let { it.isEnabled && it.isTouchExplorationEnabled } == true
                }
                LaunchedEffect(scrolling, turned) {
                    if (turned && !scrolling && !keepOpen) {
                        delay(900)
                        close()
                    }
                }
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            transformOrigin = TransformOrigin.Center
                            scaleY = 0.35f + 0.65f * reveal.value
                            alpha = reveal.value
                        }
                        // A tap (not a drag) on the wheel picks the centred value and closes it
                        .clickable(interactionSource = null, indication = null) { close() }
                ) {
                    ValueWheel(
                        values = openValues,
                        value = value,
                        // After closing, a late report must not differ from what was saved
                        onValueChange = { if (open) currentOnChange(it) },
                        readout = readout,
                        unit = null,
                        contentDescription = contentDescription,
                        width = width + 8.dp,
                        itemHeight = 32.dp,
                        visibleItems = 5,
                        elevated = true,
                        onScrollingChange = { now ->
                            scrolling = now
                            if (now) turned = true
                        }
                    )
                }
            }
        }
        if (editing) {
            val error = validateValueInput(edit.kind, draft, edit.maxDecimals)
            NumberEditDialog(
                title = edit.title,
                label = edit.label,
                unit = edit.unit,
                value = draft,
                onValueChange = { draft = it },
                error = error,
                keyboardType = if (edit.kind == ValueInputKind.WEIGHT || edit.kind == ValueInputKind.AMOUNT) {
                    KeyboardType.Decimal
                } else {
                    KeyboardType.Number
                },
                onConfirm = {
                    parseValueInput(edit.kind, draft, edit.maxDecimals)?.let { typed ->
                        stopTyping()
                        // The text as it was filled in changes nothing, even if it shows fewer decimals
                        if (draft != formatWheelValue(currentValue)) setTo(typed)
                    }
                },
                onDismiss = stopTyping,
                focusOnOpen = true,
                selectAll = draft == initialDraft
            )
        }
    }
}

/**
 * Slot-machine style picker: [values] scroll vertically and snap, the centred one is the selection
 * (neighbours fade out above and below). [onValueChange] fires when the wheel settles on a new
 * value; [unit] is shown under it.
 */
@Composable
fun ValueWheel(
    values: List<Double>,
    value: Double,
    onValueChange: (Double) -> Unit,
    /** Shown under the wheel; null for none. */
    unit: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    width: Dp = 60.dp,
    /** Height of one value. */
    itemHeight: Dp = WheelItemHeight,
    /** Values shown at once (odd): the centred one and as many above as below. */
    visibleItems: Int = 3,
    /** A floating wheel: opaque with a shadow (the [ValuePicker]'s). */
    elevated: Boolean = false,
    /** Told when the wheel starts and stops moving. */
    onScrollingChange: ((Boolean) -> Unit)? = null,
    /** Filled in so the owner can read the centred value without waiting for [onValueChange]. */
    readout: ValueWheelReadout? = null
) {
    val startIndex = remember(values) { values.indices.minByOrNull { abs(values[it] - value) } ?: 0 }
    // With padding of half the window above and below, the first visible item is the centred one
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    val fling = rememberSnapFlingBehavior(listState, snapPosition = SnapPosition.Center)
    val haptics = LocalHapticFeedback.current
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnScrolling by rememberUpdatedState(onScrollingChange)
    // The latest value: comparing with the one from launch time would miss a scroll back to it
    val currentValue by rememberUpdatedState(value)
    val centredIndex by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val centre = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - centre) }?.index ?: startIndex
        }
    }

    val currentValues by rememberUpdatedState(values)
    var turned by remember { mutableStateOf(false) }
    androidx.compose.runtime.DisposableEffect(readout) {
        readout?.turnedValue = {
            currentValues.getOrNull(centredIndex)?.takeIf { turned || listState.isScrollInProgress }
        }
        onDispose { readout?.turnedValue = { null } }
    }

    // A tick per value passed, and report the value once the wheel stops
    LaunchedEffect(listState) {
        snapshotFlow { centredIndex }.distinctUntilChanged().drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(listState, values) {
        snapshotFlow { listState.isScrollInProgress }.distinctUntilChanged().collect { scrolling ->
            if (scrolling) turned = true
            currentOnScrolling?.invoke(scrolling)
            if (!scrolling) values.getOrNull(centredIndex)?.let { if (it != currentValue) currentOnChange(it) }
        }
    }
    // Removed while still moving: keep the value shown in the centre, which the "stopped" report
    // above would never deliver
    androidx.compose.runtime.DisposableEffect(listState) {
        onDispose {
            currentValues.getOrNull(centredIndex)?.let { if (it != currentValue) currentOnChange(it) }
        }
    }

    val half = visibleItems / 2
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (elevated) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, if (elevated) FormDefaults.colors().accent else MaterialTheme.colorScheme.outline),
            shadowElevation = if (elevated) 8.dp else 0.dp,
            modifier = Modifier
                .size(width = width, height = itemHeight * visibleItems)
                .semantics { this.contentDescription = contentDescription }
        ) {
            Box {
                LazyColumn(
                    state = listState,
                    flingBehavior = fling,
                    contentPadding = PaddingValues(vertical = itemHeight * half),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(values) { index, v ->
                        val distance = abs(index - centredIndex)
                        Text(
                            text = formatWheelValue(v),
                            // Short items use a smaller font so their neighbours fit
                            style = if (itemHeight < WheelItemHeight) {
                                MaterialTheme.typography.bodyMedium.copy(lineHeight = TextUnit(16f, TextUnitType.Sp))
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            fontWeight = if (distance == 0) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .graphicsLayer {
                                    alpha = when (distance) {
                                        0 -> 1f
                                        1 -> 0.45f
                                        else -> 0.2f
                                    }
                                    val scale = if (distance == 0) 1f else 0.85f
                                    scaleX = scale
                                    scaleY = scale
                                }
                        )
                    }
                }
            }
        }
        if (unit != null) {
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = UnitLabelSize),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
