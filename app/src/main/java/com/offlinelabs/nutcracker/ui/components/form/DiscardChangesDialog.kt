package com.offlinelabs.nutcracker.ui.components.form

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.R

/**
 * "Discard changes?" confirmation shown when Back / tap-outside is used on a filled form (E-019).
 * [FormDialog] shows it itself when `isDirty`; full-screen forms show it from their own back handler.
 */
@Composable
fun DiscardChangesDialog(onKeepEditing: () -> Unit, onDiscard: () -> Unit) {
    AppDialog(
        title = stringResource(R.string.discard_changes_title),
        message = stringResource(R.string.discard_changes_message),
        onDismissRequest = onKeepEditing,
        confirmText = stringResource(R.string.discard_changes_confirm),
        onConfirm = onDiscard,
        dismissText = stringResource(R.string.discard_changes_keep_editing),
        destructive = true
    )
}
