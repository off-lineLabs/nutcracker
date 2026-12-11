package com.offlinelabs.nutcracker.ui.components

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerColors
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.form.AppDialogConfirmButton
import com.offlinelabs.nutcracker.ui.components.form.AppDialogDismissButton
import com.offlinelabs.nutcracker.ui.components.form.FormColors
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Material's DatePicker works in UTC midnight: the picker millis for the calendar day [date]. */
fun localDateToPickerMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** The calendar day shown by the DatePicker for [pickedUtcMillis] (UTC midnight). */
fun pickerMillisToLocalDate(pickedUtcMillis: Long): LocalDate =
    Instant.ofEpochMilli(pickedUtcMillis).atZone(ZoneOffset.UTC).toLocalDate()

/**
 * The app's one date-picker dialog (S-075/S-028): M3 `DatePickerDialog` on the form-kit navy card,
 * with the selected day, today marker, headline and buttons coloured from the theme so they read in
 * dark and light (accent on the dialog surface, `onPrimary` on the selected day).
 *
 * @param initialUtcMillis the selected day as UTC midnight (see [dateToPickerMillis] /
 *   [localDateToPickerMillis]).
 * @param onConfirm the picked day as UTC midnight (see [applyPickedDate] / [pickerMillisToLocalDate]);
 *   not called when nothing is selected.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDatePickerDialog(
    initialUtcMillis: Long,
    onDismiss: () -> Unit,
    onConfirm: (utcMillis: Long) -> Unit
) {
    val colors = FormDefaults.colors()
    val state = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            AppDialogConfirmButton(
                text = stringResource(R.string.ok),
                enabled = state.selectedDateMillis != null,
                onClick = { state.selectedDateMillis?.let(onConfirm) }
            )
        },
        dismissButton = { AppDialogDismissButton(onClick = onDismiss) },
        colors = appDatePickerColors(colors)
    ) {
        DatePicker(state = state, colors = appDatePickerColors(colors))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun appDatePickerColors(colors: FormColors): DatePickerColors =
    DatePickerDefaults.colors(
        containerColor = colors.container,
        titleContentColor = colors.contentSecondary,
        headlineContentColor = colors.content,
        weekdayContentColor = colors.contentSecondary,
        subheadContentColor = colors.contentSecondary,
        navigationContentColor = colors.content,
        yearContentColor = colors.content,
        disabledYearContentColor = colors.content.copy(alpha = 0.38f),
        currentYearContentColor = colors.accent,
        selectedYearContentColor = colors.onAccent,
        disabledSelectedYearContentColor = colors.onAccent.copy(alpha = 0.38f),
        selectedYearContainerColor = colors.accent,
        disabledSelectedYearContainerColor = colors.accent.copy(alpha = 0.38f),
        dayContentColor = colors.content,
        disabledDayContentColor = colors.content.copy(alpha = 0.38f),
        selectedDayContentColor = colors.onAccent,
        disabledSelectedDayContentColor = colors.onAccent.copy(alpha = 0.38f),
        selectedDayContainerColor = colors.accent,
        disabledSelectedDayContainerColor = colors.accent.copy(alpha = 0.38f),
        todayContentColor = colors.accent,
        todayDateBorderColor = colors.accent,
        dividerColor = colors.divider
    )
