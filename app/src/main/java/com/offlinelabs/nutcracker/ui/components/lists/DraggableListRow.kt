package com.offlinelabs.nutcracker.ui.components.lists

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState

/**
 * The "Move up / Move down" accessibility actions of the [DraggableListRow] being composed. A row
 * with its own focusable surface (e.g. [QuickCheckRow], whose handle is hidden in a swipe panel)
 * adds them to that surface; an empty list when there is nothing to add.
 */
val LocalReorderActions = compositionLocalOf<List<CustomAccessibilityAction>> { emptyList() }

/**
 * Lets a control inside a [DraggableListRow] that has its own long press (a value box) switch the
 * row's long-press drag off while it is pressed: pass true on the press and false on release.
 */
val LocalRowDragBlock = compositionLocalOf<(Boolean) -> Unit> { {} }

/** The row's move callbacks (null = can't move that way), for the handle's tap menu (S-069). */
class ReorderMoves(val up: (() -> Unit)?, val down: (() -> Unit)?)

val LocalReorderMoves = compositionLocalOf { ReorderMoves(null, null) }

/** "Move up / Move down" menu opened by a tap on a drag handle; same callbacks as the custom actions. */
@Composable
fun ReorderMenu(expanded: Boolean, onDismiss: () -> Unit) {
    val moves = LocalReorderMoves.current
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.move_up)) },
            enabled = moves.up != null,
            onClick = { onDismiss(); moves.up?.invoke() }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.move_down)) },
            enabled = moves.down != null,
            onClick = { onDismiss(); moves.down?.invoke() }
        )
    }
}

/** The swipe-panel drag handle: a drag (via [handleModifier]) reorders, a tap opens the [ReorderMenu]. */
@Composable
fun ReorderSwipeAction(label: String, background: Color, content: Color, handleModifier: Modifier) {
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxHeight()) {
        SwipeAction(
            icon = Icons.Filled.DragIndicator,
            label = label,
            background = background,
            content = content,
            modifier = handleModifier,
            onClickLabel = stringResource(R.string.reorder_options),
            onClick = { menu = true }
        )
        ReorderMenu(menu) { menu = false }
    }
}

/**
 * A list row that can be dragged within a reorderable LazyColumn when [enabled]: long-press
 * anywhere on it, or drag a handle straight away. With [showHandle] the handle icon is drawn on
 * the right; otherwise the row places it itself using the `handleModifier` passed to [content]
 * (e.g. inside a swipe-revealed panel). [onDragStopped] fires when the row is dropped.
 */
@Composable
fun LazyItemScope.DraggableListRow(
    state: ReorderableLazyListState,
    key: String,
    enabled: Boolean,
    handleDescription: String,
    onDragStopped: () -> Unit,
    showHandle: Boolean = true,
    /** Single-tap alternatives to dragging (WCAG 2.5.7), exposed as accessibility actions; null = can't move that way. */
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    content: @Composable (handleModifier: Modifier) -> Unit
) {
    // The drag gesture outlives recompositions: without this, a later drag would save the order of an old list
    val currentOnDragStopped by rememberUpdatedState(onDragStopped)
    ReorderableItem(state, key = key, enabled = enabled) { isDragging ->
        val elevation by animateDpAsState(if (isDragging) 8.dp else 0.dp, label = "dragElevation")
        val haptics = LocalHapticFeedback.current
        val handleModifier = if (enabled) {
            Modifier.draggableHandle(
                onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                onDragStopped = { currentOnDragStopped() }
            )
        } else {
            Modifier
        }
        val moveUpLabel = stringResource(R.string.move_up)
        val moveDownLabel = stringResource(R.string.move_down)
        val moveActions = if (enabled) {
            listOfNotNull(
                onMoveUp?.let { move -> CustomAccessibilityAction(moveUpLabel) { move(); true } },
                onMoveDown?.let { move -> CustomAccessibilityAction(moveDownLabel) { move(); true } }
            )
        } else {
            emptyList()
        }
        var dragBlocked by remember { mutableStateOf(false) }
        val blockDrag = remember { { blocked: Boolean -> dragBlocked = blocked } }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(elevation, RoundedCornerShape(12.dp))

                .then(
                    if (enabled) {
                        Modifier.longPressDraggableHandle(
                            enabled = !dragBlocked,
                            onDragStarted = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragStopped = { currentOnDragStopped() }
                        )
                    } else {
                        Modifier
                    }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                CompositionLocalProvider(
                    LocalReorderActions provides moveActions,
                    LocalRowDragBlock provides blockDrag,
                    LocalReorderMoves provides ReorderMoves(if (enabled) onMoveUp else null, if (enabled) onMoveDown else null)
                ) { content(handleModifier) }
            }
            if (enabled && showHandle) {
                var menu by remember { mutableStateOf(false) }
                val moves = ReorderMoves(onMoveUp, onMoveDown)
                Box {
                    Icon(
                        imageVector = Icons.Filled.DragIndicator,
                        contentDescription = handleDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        // Slim icon, but a 48 dp target: tapping it opens the Move up/down menu
                        modifier = Modifier
                            .padding(start = 2.dp)
                            .semantics { customActions = moveActions }
                            .then(handleModifier)
                            .minimumInteractiveComponentSize()
                            .clickable(onClickLabel = stringResource(R.string.reorder_options)) { menu = true }
                            .padding(vertical = 12.dp)
                            .size(width = 16.dp, height = 20.dp)
                    )
                    CompositionLocalProvider(LocalReorderMoves provides moves) {
                        ReorderMenu(menu) { menu = false }
                    }
                }
            }
        }
    }
}
