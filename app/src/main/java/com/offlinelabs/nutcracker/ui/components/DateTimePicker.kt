package com.offlinelabs.nutcracker.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import java.util.*

/**
 * Material's DatePicker works in UTC midnight. Converts the local calendar day of [date] to that
 * representation so the picker opens on the right day in every time zone.
 */
fun dateToPickerMillis(date: Date): Long {
    val local = Calendar.getInstance().apply { time = date }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

/**
 * Applies the day picked in the DatePicker ([pickedUtcMillis], UTC midnight) to [current], keeping
 * its hour and minute (seconds and millis are zeroed).
 */
fun applyPickedDate(current: Date, pickedUtcMillis: Long): Date {
    val picked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pickedUtcMillis }
    return Calendar.getInstance().apply {
        time = current
        set(picked.get(Calendar.YEAR), picked.get(Calendar.MONTH), picked.get(Calendar.DAY_OF_MONTH))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time
}

/**
 * Date and time entry: two field-styled buttons that open the app's [AppDatePickerDialog] and
 * [AppTimePickerDialog] (the time shown in the device's 12/24 h format). The value kept is the same
 * `Date`: picking a date keeps the time, picking a time keeps the date (seconds and millis zeroed).
 *
 * @param selectedDateTime The currently selected date and time
 * @param onDateTimeChanged Callback when date or time is changed
 * @param modifier Modifier for the component
 * @param onValidityChanged Unused: the pickers can't produce an invalid time. Kept so callers
 *   needn't change.
 */
@Composable
fun DateTimePicker(
    selectedDateTime: Date,
    onDateTimeChanged: (Date) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") onValidityChanged: (Boolean) -> Unit = {}
) {
    val colors = FormDefaults.colors()
    val context = LocalContext.current
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }

    val calendar = Calendar.getInstance().apply { time = selectedDateTime }

    val dateFormat = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, Locale.getDefault())
    val today = Calendar.getInstance()
    val isToday = calendar.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
                  calendar.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    val dateDisplayText = if (isToday) stringResource(R.string.today) else dateFormat.format(selectedDateTime)
    // Follows the device's 12/24 h setting
    val timeDisplayText = DateFormat.getTimeFormat(context).format(selectedDateTime)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        PickerButton(
            icon = Icons.Filled.CalendarToday,
            iconDescription = stringResource(R.string.select_date),
            text = dateDisplayText,
            onClick = { showDatePicker = true }
        )
        PickerButton(
            icon = Icons.Filled.Schedule,
            iconDescription = stringResource(R.string.select_time),
            text = timeDisplayText,
            onClick = { showTimePicker = true }
        )
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialUtcMillis = dateToPickerMillis(selectedDateTime),
            onDismiss = { showDatePicker = false },
            onConfirm = { millis ->
                // Preserves the time from the current selection
                onDateTimeChanged(applyPickedDate(selectedDateTime, millis))
                showDatePicker = false
            }
        )
    }
    if (showTimePicker) {
        AppTimePickerDialog(
            title = stringResource(R.string.select_time),
            initialHour = calendar.get(Calendar.HOUR_OF_DAY),
            initialMinute = calendar.get(Calendar.MINUTE),
            onDismiss = { showTimePicker = false },
            onConfirm = { hour, minute ->
                onDateTimeChanged(applyPickedTime(selectedDateTime, hour, minute))
                showTimePicker = false
            }
        )
    }
}

/** Applies [hour] and [minute] to [current], keeping its day (seconds and millis are zeroed). */
fun applyPickedTime(current: Date, hour: Int, minute: Int): Date =
    Calendar.getInstance().apply {
        time = current
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.time

/** Full-width field-styled button (icon + value) that opens a picker dialog. */
@Composable
private fun PickerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconDescription: String,
    text: String,
    onClick: () -> Unit
) {
    val colors = FormDefaults.colors()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = colors.field,
        contentColor = colors.content,
        border = BorderStroke(1.dp, colors.fieldBorder),
        modifier = Modifier.fillMaxWidth().heightIn(min = FormDefaults.FieldMinHeight)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = iconDescription,
                modifier = Modifier.size(18.dp),
                tint = colors.accent
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.content,
                maxLines = 1
            )
        }
    }
}
