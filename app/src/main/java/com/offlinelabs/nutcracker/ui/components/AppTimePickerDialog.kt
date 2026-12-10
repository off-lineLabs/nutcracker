package com.offlinelabs.nutcracker.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerColors
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.form.AppAlertDialog
import com.offlinelabs.nutcracker.ui.components.form.AppDialogConfirmButton
import com.offlinelabs.nutcracker.ui.components.form.AppDialogDismissButton
import com.offlinelabs.nutcracker.ui.components.form.FormColors
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults

/**
 * The app's one time-picker dialog (S-075): M3 clock dial with a toggle to typed input
 * (`TimeInput`), in 12 or 24 h as the device is set (`DateFormat.is24HourFormat`), on the shared
 * dialog card. On short screens (landscape) it opens in typed mode, as the dial doesn't fit.
 *
 * @param onConfirm the picked time in 24 h terms (hour 0-23, minute 0-59), whatever the display
 *   format.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit
) {
    val colors = FormDefaults.colors()
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val state = rememberTimePickerState(
        initialHour = initialHour,
        initialMinute = initialMinute,
        is24Hour = is24Hour
    )
    val shortScreen = LocalConfiguration.current.screenHeightDp < 480
    var typed by rememberSaveable { mutableStateOf(shortScreen) }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (typed) {
                    TimeInput(state = state, colors = appTimePickerColors(colors))
                } else {
                    TimePicker(state = state, colors = appTimePickerColors(colors))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    IconButton(onClick = { typed = !typed }) {
                        Icon(
                            imageVector = if (typed) Icons.Filled.Schedule else Icons.Filled.Keyboard,
                            contentDescription = stringResource(
                                if (typed) R.string.time_picker_use_dial else R.string.time_picker_use_keyboard
                            ),
                            tint = colors.accent
                        )
                    }
                }
            }
        },
        confirmButton = {
            AppDialogConfirmButton(
                text = stringResource(R.string.ok),
                onClick = { onConfirm(state.hour, state.minute) }
            )
        },
        dismissButton = { AppDialogDismissButton(onClick = onDismiss) },
        scrollable = true
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun appTimePickerColors(colors: FormColors): TimePickerColors =
    TimePickerDefaults.colors(
        containerColor = colors.container,
        clockDialColor = colors.section,
        clockDialSelectedContentColor = colors.onAccent,
        clockDialUnselectedContentColor = colors.content,
        selectorColor = colors.accent,
        periodSelectorBorderColor = colors.fieldBorder,
        periodSelectorSelectedContainerColor = colors.accent,
        periodSelectorUnselectedContainerColor = colors.container,
        periodSelectorSelectedContentColor = colors.onAccent,
        periodSelectorUnselectedContentColor = colors.content,
        timeSelectorSelectedContainerColor = colors.accent,
        timeSelectorUnselectedContainerColor = colors.section,
        timeSelectorSelectedContentColor = colors.onAccent,
        timeSelectorUnselectedContentColor = colors.content
    )
