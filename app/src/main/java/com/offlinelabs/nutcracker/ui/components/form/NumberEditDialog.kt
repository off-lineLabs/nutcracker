package com.offlinelabs.nutcracker.ui.components.form

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.offlinelabs.nutcracker.R
import kotlinx.coroutines.flow.first

/**
 * "Edit <[title]>": one number field with Cancel and Save; Done on the keyboard saves too. Cancel,
 * back and a tap outside only call [onDismiss].
 *
 * @param focusOnOpen focus the field and open the keyboard straight away.
 * @param selectAll the value is selected when the field gets focus, so typing replaces it.
 */
@Composable
fun NumberEditDialog(
    title: String,
    label: String,
    unit: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: FieldError?,
    keyboardType: KeyboardType,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    focusOnOpen: Boolean = false,
    selectAll: Boolean = false
) {
    FormDialog(
        title = stringResource(R.string.workout_edit_value, title),
        onDismissRequest = onDismiss,
        actions = {
            FormDialogActions(
                confirmText = stringResource(R.string.save),
                onConfirm = onConfirm,
                onDismiss = onDismiss,
                confirmEnabled = error == null
            )
        }
    ) {
        val focus = remember { FocusRequester() }
        // Both belong to the dialog's own window, so they are read inside it
        val window = LocalWindowInfo.current
        val keyboard = LocalSoftwareKeyboardController.current
        if (focusOnOpen) {
            LaunchedEffect(Unit) {
                snapshotFlow { window.isWindowFocused }.first { it }
                focus.requestFocus()
                keyboard?.show()
            }
        }
        NumericInputRow(
            label = label,
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.focusRequester(focus),
            unit = unit,
            errorText = error?.let { stringResource(it.messageRes) },
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { if (error == null) onConfirm() }),
            keyboardType = keyboardType,
            selectAllOnFocus = selectAll
        )
    }
}
