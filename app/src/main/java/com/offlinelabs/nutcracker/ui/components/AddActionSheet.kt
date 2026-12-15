package com.offlinelabs.nutcracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** One row of an [AddActionSheet]. */
data class AddAction(
    val icon: ImageVector,
    val label: String,
    val onClick: () -> Unit,
    /** False greys the row out and makes it not clickable (e.g. online options in offline mode). */
    val enabled: Boolean = true
)

/**
 * The one primary "Add ..." button of a list tab (S-030): full width, filled with
 * [containerColor] and a label in [contentColor] (chosen for >= 4.5:1 on the fill).
 */
@Composable
fun AddActionButton(
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label)
    }
}

/**
 * Bottom sheet listing the ways to add something: [actions] as 56 dp rows (icon and label), then
 * a divider and the [secondaryActions] (e.g. "Manage recipes"). Every row closes the sheet first
 * through [onDismiss], then runs its action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddActionSheet(
    actions: List<AddAction>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryActions: List<AddAction> = emptyList(),
    /** Optional content above the rows (e.g. a notice). */
    header: @Composable () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            header()
            actions.forEach { AddActionRow(it, onDismiss) }
            if (secondaryActions.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp, horizontal = 24.dp))
                secondaryActions.forEach { AddActionRow(it, onDismiss) }
            }
        }
    }
}

@Composable
private fun AddActionRow(action: AddAction, onDismiss: () -> Unit) {
    val textColor = if (action.enabled) Color.Unspecified else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    ListItem(
        headlineContent = { Text(action.label, style = MaterialTheme.typography.bodyLarge, color = textColor) },
        leadingContent = {
            Icon(
                action.icon, contentDescription = null,
                tint = if (action.enabled) MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier
            .heightIn(min = 56.dp)
            .clickable(enabled = action.enabled) {
                onDismiss()
                action.onClick()
            }
    )
}
