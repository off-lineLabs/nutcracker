package com.offlinelabs.nutcracker.ui.components.dialogs

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.ValueWheel
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.formatWheelValue

/** Height of one value of the amount popup's wheel, and how many show at once. */
private val PopupWheelItemHeight = 32.dp
private const val POPUP_WHEEL_ITEMS = 5
private val PopupPadding = 8.dp

/**
 * A Food tab row's amount box: the only control of the row. Not logged it is outlined and shows
 * the pending [amount]; logged (on the day shown, in the row's group) it is filled with the accent
 * colour and shows the group's total, a check mark and a ×N badge from two logs on.
 *
 * Tapping it opens a wheel with buttons under it ([amountActions]): not logged, turning the wheel
 * changes the pending amount at once ([onPendingChange]) and Log logs it; logged, the wheel starts
 * at the total and its value stays inside the popup until Update, Log again or Remove. A tap
 * outside (or Back) closes it, dropping a logged row's unsaved value; a button acts and closes it.
 */
@Composable
fun FoodAmountPicker(
    values: List<Double>,
    amount: Double,
    unit: String,
    count: Int,
    contentDescription: String,
    wheelDescription: String,
    onPendingChange: (Double) -> Unit,
    onAction: (action: AmountAction, amount: Double) -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 60.dp,
    height: Dp = 44.dp
) {
    val logged = count > 0
    var open by rememberSaveable { mutableStateOf(false) }
    // A logged row's wheel value while the popup is open (null: the logged total)
    var pending by rememberSaveable { mutableStateOf<Double?>(null) }
    val colors = FormDefaults.colors()
    val content = if (logged) colors.onAccent else MaterialTheme.colorScheme.onSurface
    val close = {
        open = false
        pending = null
    }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Surface(
            onClick = {
                pending = null
                open = true
            },
            shape = RoundedCornerShape(10.dp),
            color = if (logged) colors.accent else MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, if (logged || open) colors.accent else MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .size(width = width, height = height)
                .semantics { this.contentDescription = contentDescription }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(
                    text = formatWheelValue(amount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = content,
                    maxLines = 1
                )
                AmountBoxUnitLine(unit = unit, logged = logged, count = count, color = if (logged) content else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (open) {
            AmountPopup(
                values = values,
                value = if (logged) pending ?: amount else amount,
                logged = logged,
                loggedAmount = amount,
                wheelDescription = wheelDescription,
                wheelWidth = width + 8.dp,
                onValueChange = { if (logged) pending = it else onPendingChange(it) },
                onDismiss = close,
                onAction = { action, value ->
                    close()
                    onAction(action, value)
                }
            )
        }
    }
}

/** The unit under the amount; logged it starts with a check mark and ends with the ×N badge. */
@Composable
private fun AmountBoxUnitLine(unit: String, logged: Boolean, count: Int, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 3.dp)) {
        if (logged) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = color, modifier = Modifier.size(11.dp))
        }
        Text(
            text = unit,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // The badge keeps its room; a long unit is cut instead
            modifier = Modifier.weight(1f, fill = false)
        )
        if (showsCountBadge(count)) {
            Text(
                text = " " + stringResource(R.string.food_amount_count_badge, count),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1
            )
        }
    }
}

/**
 * The floating wheel with the action buttons under it, placed so the wheel is centred on the box
 * and the whole card stays inside the window's safe area. It doesn't close by itself.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AmountPopup(
    values: List<Double>,
    value: Double,
    logged: Boolean,
    loggedAmount: Double,
    wheelDescription: String,
    wheelWidth: Dp,
    onValueChange: (Double) -> Unit,
    onDismiss: () -> Unit,
    onAction: (AmountAction, Double) -> Unit
) {
    val density = LocalDensity.current
    val insets = WindowInsets.safeDrawing
    val position = remember(density, insets) {
        with(density) {
            AmountPopupPosition(
                wheelCentreY = (PopupPadding + PopupWheelItemHeight * POPUP_WHEEL_ITEMS / 2).roundToPx(),
                margin = 8.dp.roundToPx(),
                topInset = insets.getTop(density),
                bottomInset = insets.getBottom(density)
            )
        }
    }
    val maxWidth = with(density) { LocalWindowInfo.current.containerSize.width.toDp() } - 16.dp
    val colors = FormDefaults.colors()
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true)
    ) {
        // Springs open from the box's height
        val reveal = remember { Animatable(0f) }
        LaunchedEffect(Unit) { reveal.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) }
        // Buttons wait while the wheel moves, so they never act on a value it hasn't settled on
        var scrolling by remember { mutableStateOf(false) }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.dp, colors.accent),
            shadowElevation = 8.dp,
            modifier = Modifier
                .widthIn(max = maxWidth)
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleY = 0.35f + 0.65f * reveal.value
                    alpha = reveal.value
                }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(PopupPadding)
            ) {
                ValueWheel(
                    values = values,
                    value = value,
                    onValueChange = onValueChange,
                    unit = null,
                    contentDescription = wheelDescription,
                    width = wheelWidth,
                    itemHeight = PopupWheelItemHeight,
                    visibleItems = POPUP_WHEEL_ITEMS,
                    onScrollingChange = { scrolling = it }
                )
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.Center
                ) {
                    amountActions(logged).forEach { action ->
                        AmountActionButton(
                            action = action,
                            // Update only when the wheel shows a different amount
                            enabled = !scrolling && (action != AmountAction.UPDATE || kotlin.math.abs(value - loggedAmount) > 1e-6),
                            onClick = { onAction(action, value) }
                        )
                    }
                }
            }
        }
    }
}

/** Log / Update: filled accent; Log again: outlined; Remove: text in the error colour. */
@Composable
private fun AmountActionButton(action: AmountAction, enabled: Boolean, onClick: () -> Unit) {
    val colors = FormDefaults.colors()
    val padding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    val label: @Composable () -> Unit = {
        Text(
            text = stringResource(
                when (action) {
                    AmountAction.LOG -> R.string.food_amount_log
                    AmountAction.UPDATE -> R.string.food_amount_update
                    AmountAction.LOG_AGAIN -> R.string.food_amount_log_again
                    AmountAction.REMOVE -> R.string.food_amount_remove
                }
            ),
            textAlign = TextAlign.Center
        )
    }
    when (action) {
        AmountAction.LOG, AmountAction.UPDATE -> Button(
            onClick = onClick,
            enabled = enabled,
            contentPadding = padding,
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
        ) { label() }
        AmountAction.LOG_AGAIN -> OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            contentPadding = padding,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
        ) { label() }
        AmountAction.REMOVE -> TextButton(
            onClick = onClick,
            enabled = enabled,
            contentPadding = padding,
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) { label() }
    }
}

/** Places the popup with [amountPopupOffset]. */
private class AmountPopupPosition(
    private val wheelCentreY: Int,
    private val margin: Int,
    private val topInset: Int,
    private val bottomInset: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = amountPopupOffset(
        anchorCentreX = anchorBounds.center.x,
        anchorCentreY = anchorBounds.center.y,
        wheelCentreY = wheelCentreY,
        popupSize = popupContentSize,
        windowSize = windowSize,
        margin = margin,
        topInset = topInset,
        bottomInset = bottomInset
    )
}

/**
 * Top-left corner of the amount popup: centred horizontally on the box with its wheel's centre
 * ([wheelCentreY] below the popup's top) on the box's centre, then moved inside the window less
 * [margin] and the system bars ([topInset], [bottomInset]). A popup larger than the room left
 * sticks to the top/left edge.
 */
internal fun amountPopupOffset(
    anchorCentreX: Int,
    anchorCentreY: Int,
    wheelCentreY: Int,
    popupSize: IntSize,
    windowSize: IntSize,
    margin: Int,
    topInset: Int = 0,
    bottomInset: Int = 0
): IntOffset {
    val minX = margin
    val maxX = maxOf(minX, windowSize.width - popupSize.width - margin)
    val minY = topInset + margin
    val maxY = maxOf(minY, windowSize.height - bottomInset - popupSize.height - margin)
    return IntOffset(
        (anchorCentreX - popupSize.width / 2).coerceIn(minX, maxX),
        (anchorCentreY - wheelCentreY).coerceIn(minY, maxY)
    )
}
