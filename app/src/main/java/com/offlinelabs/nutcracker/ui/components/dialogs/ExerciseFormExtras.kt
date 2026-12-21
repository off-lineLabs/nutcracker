package com.offlinelabs.nutcracker.ui.components.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.gymLabel
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.Gym
import com.offlinelabs.nutcracker.ui.components.form.AppAlertDialog
import com.offlinelabs.nutcracker.ui.components.form.AppDialogConfirmButton
import com.offlinelabs.nutcracker.ui.components.form.AppDialogDismissButton
import com.offlinelabs.nutcracker.ui.components.form.CompactNumberField
import com.offlinelabs.nutcracker.ui.components.form.FieldErrorText
import com.offlinelabs.nutcracker.ui.components.form.FormColors
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.form.FormRowIcon
import com.offlinelabs.nutcracker.ui.components.form.NumericInputRow

/*
 * Form rows for the workout fields of an exercise: rest time, RIR target and alternative exercise.
 */

/** Rest after each set: seconds or m:ss; blank = use the workout's rest setting. */
@Composable
fun ExerciseRestRow(
    value: String,
    onValueChange: (String) -> Unit,
    colors: FormColors
) {
    val error = validateExerciseRest(value)?.let { stringResource(it.messageRes) }
    Column {
        NumericInputRow(
            label = stringResource(R.string.exercise_rest_label),
            value = value,
            onValueChange = onValueChange,
            errorText = error,
            placeholder = stringResource(R.string.exercise_rest_placeholder),
            keyboardType = KeyboardType.Text,
            colors = colors
        )
        if (error == null) {
            Text(
                text = stringResource(R.string.exercise_rest_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.contentSecondary,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

/** RIR target 0-5 with an (i) button that explains it. Not shown for cardio. */
@Composable
fun ExerciseRirRow(
    value: String,
    onValueChange: (String) -> Unit,
    colors: FormColors
) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    val error = validateRirInput(value)?.let { stringResource(it.messageRes) }
    val label = stringResource(R.string.exercise_rir_label)
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.content,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            CompactNumberField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.width(FormDefaults.numberFieldWidth()),
                accessibilityLabel = label,
                isError = error != null,
                errorText = error,
                placeholder = stringResource(R.string.exercise_rir_placeholder),
                keyboardType = KeyboardType.Number,
                colors = colors
            )
            // Sits where the other rows have their unit, so the fields stay aligned
            IconButton(onClick = { showInfo = true }, modifier = Modifier.padding(start = 4.dp).size(FormDefaults.UnitSuffixWidth)) {
                Icon(
                    Icons.Filled.Info,
                    contentDescription = stringResource(R.string.exercise_rir_info_cd),
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (error != null) FieldErrorText(error, Modifier.padding(end = FormDefaults.UnitSuffixWidth), colors)
    }
    if (showInfo) {
        AppAlertDialog(
            onDismissRequest = { showInfo = false },
            icon = { Icon(Icons.Filled.Info, contentDescription = null) },
            title = { Text(stringResource(R.string.exercise_rir_info_title)) },
            text = { Text(stringResource(R.string.exercise_rir_info_message)) },
            confirmButton = { AppDialogConfirmButton(text = stringResource(R.string.ok), onClick = { showInfo = false }) },
            scrollable = true
        )
    }
}

/**
 * The alternative exercise: shows its name (or "None") and opens a searchable single-choice picker
 * over [candidates]. [selectedId] not among [candidates] reads as none.
 */
@Composable
fun ExerciseAlternativeRow(
    selectedId: Long?,
    candidates: List<Exercise>,
    gyms: List<Gym>,
    onSelected: (Long?) -> Unit,
    colors: FormColors
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val selected = candidates.firstOrNull { it.id == selectedId }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { showPicker = true }
            .padding(vertical = 8.dp)
    ) {
        FormRowIcon(Icons.Filled.AltRoute, colors.accent)
        Text(
            text = stringResource(R.string.exercise_alt_label),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.content,
            maxLines = 2,
            modifier = Modifier.padding(start = 10.dp).weight(1f)
        )
        Text(
            text = selected?.name ?: stringResource(R.string.none),
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected != null) colors.content else colors.contentSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false)
        )
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = stringResource(R.string.exercise_alt_choose_cd),
            tint = colors.contentSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
    if (showPicker) {
        SingleExercisePickerDialog(
            title = stringResource(R.string.exercise_alt_picker_title),
            candidates = candidates,
            gyms = gyms,
            selectedId = selected?.id,
            onSelected = { showPicker = false; onSelected(it) },
            onClear = { showPicker = false; onSelected(null) },
            onDismiss = { showPicker = false }
        )
    }
}

/**
 * Dialog to pick ONE exercise from [candidates] with a search field (case and accent insensitive).
 * Tapping a row calls [onSelected]; "Clear" ([onClear]) shows while something is [selectedId].
 */
@Composable
fun SingleExercisePickerDialog(
    title: String,
    candidates: List<Exercise>,
    gyms: List<Gym>,
    selectedId: Long?,
    onSelected: (Long) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
    /** When set, a "From exercise database" button tops the list. */
    onPickFromDatabase: (() -> Unit)? = null,
    /** When set, a "New exercise" button tops the list. */
    onNewExercise: (() -> Unit)? = null
) {
    val colors = FormDefaults.colors()
    var query by rememberSaveable { mutableStateOf("") }
    val gymsById = remember(gyms) { gyms.associateBy { it.id } }
    val shown = remember(candidates, query) {
        val q = foldForSearch(query)
        candidates.filter { q.isEmpty() || foldForSearch(it.name).contains(q) }
    }
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                if (onPickFromDatabase != null) {
                    OutlinedButton(onClick = onPickFromDatabase, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.accent)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.routine_add_from_database), color = colors.accent)
                    }
                }
                if (onNewExercise != null) {
                    OutlinedButton(onClick = onNewExercise, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.accent)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.routine_add_new_exercise), color = colors.accent)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.routine_pick_search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    colors = FormDefaults.outlinedTextFieldColors(colors),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                )
                if (candidates.isEmpty()) {
                    Text(
                        stringResource(R.string.routine_pick_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    items(shown, key = { it.id }) { exercise ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelected(exercise.id) }
                                .padding(vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exercise.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = exercise.gymId?.let { id -> gymsById[id]?.let { gymLabel(it.name, it.unit) } }
                                        ?: stringResource(R.string.gym_shared_section),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (exercise.id == selectedId) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedId != null) {
                AppDialogConfirmButton(text = stringResource(R.string.clear), onClick = onClear)
            }
        },
        dismissButton = { AppDialogDismissButton(onClick = onDismiss) }
    )
}
