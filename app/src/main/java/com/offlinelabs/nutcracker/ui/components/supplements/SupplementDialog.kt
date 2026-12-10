package com.offlinelabs.nutcracker.ui.components.supplements

import com.offlinelabs.nutcracker.ui.components.form.AppAlertDialog
import com.offlinelabs.nutcracker.ui.components.form.AppDialogConfirmButton
import com.offlinelabs.nutcracker.ui.components.form.AppDialogDismissButton
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Pill
import com.offlinelabs.nutcracker.ui.components.form.ConfirmDeleteDialog
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.form.FormDialog
import com.offlinelabs.nutcracker.ui.components.form.FormDialogActions
import com.offlinelabs.nutcracker.ui.components.form.FormSection

/**
 * Add / edit dialog for a supplement: name, icon preset and an optional daily reminder time.
 *
 * @param initial the supplement being edited, or null to add a new one.
 * @param onSave called with the pill to store (id 0 for a new one).
 * @param onDelete shows a delete action (with confirmation) when non-null.
 */
@Composable
fun SupplementDialog(
    initial: Pill?,
    title: String,
    onDismiss: () -> Unit,
    onSave: (Pill) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val colors = FormDefaults.colors()
    // Drafts survive rotation; keyed by the pill so another pill never starts from a stale draft
    var name by rememberSaveable(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var iconKey by rememberSaveable(initial?.id) {
        mutableStateOf(SupplementIcons.selectedKey(initial?.iconKey))
    }
    var reminderOn by rememberSaveable(initial?.id) { mutableStateOf(initial?.reminderMinutes != null) }
    var reminderMinutes by rememberSaveable(initial?.id) {
        mutableIntStateOf(initial?.reminderMinutes ?: SupplementLogic.DEFAULT_REMINDER_MINUTES)
    }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }

    val reminder = if (reminderOn) reminderMinutes else null
    val canSave = name.isNotBlank() && (
        initial == null || SupplementLogic.isChanged(
            initial.name, initial.iconKey, initial.reminderMinutes, name, iconKey, reminder
        )
    )
    val save = {
        onSave(
            Pill(
                id = initial?.id ?: 0L,
                name = name.trim(),
                iconKey = iconKey.takeUnless { it == SupplementIcons.DEFAULT_KEY },
                reminderMinutes = reminder
            )
        )
    }

    FormDialog(
        title = title,
        onDismissRequest = onDismiss,
        actions = {
            FormDialogActions(
                confirmText = stringResource(R.string.save),
                onConfirm = save,
                onDismiss = onDismiss,
                confirmEnabled = canSave,
                onDelete = onDelete?.let { { showDeleteConfirm = true } },
                colors = colors
            )
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.pill_name)) },
            placeholder = { Text(stringResource(R.string.pill_name_placeholder)) },
            colors = FormDefaults.outlinedTextFieldColors(colors),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done
            )
        )
        Spacer(Modifier.height(16.dp))
        FormSection(header = stringResource(R.string.supplement_choose_icon), colors = colors) {
            IconPicker(selectedKey = iconKey, onSelect = { iconKey = it })
        }
        Spacer(Modifier.height(16.dp))
        FormSection(colors = colors) {
            ReminderRow(
                enabled = reminderOn,
                minutes = reminderMinutes,
                onEnabledChange = { reminderOn = it },
                onPickTime = { showTimePicker = true }
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    if (showTimePicker) {
        ReminderTimePickerDialog(
            initialMinutes = reminderMinutes,
            onDismiss = { showTimePicker = false },
            onConfirm = {
                reminderMinutes = it
                showTimePicker = false
            }
        )
    }
    if (showDeleteConfirm && onDelete != null) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.confirm_delete_pill_title),
            message = stringResource(R.string.confirm_delete_pill_message),
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconPicker(selectedKey: String, onSelect: (String) -> Unit) {
    val colors = FormDefaults.colors()
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SupplementIcons.all.forEach { icon ->
            val selected = icon.key == selectedKey
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) colors.accent else colors.container,
                contentColor = if (selected) colors.onAccent else colors.content,
                border = if (selected) null else BorderStroke(1.dp, colors.fieldBorder),
                modifier = Modifier
                    .size(48.dp)
                    .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(icon.key) })
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon.imageVector,
                        contentDescription = stringResource(icon.labelRes),
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReminderRow(
    enabled: Boolean,
    minutes: Int,
    onEnabledChange: (Boolean) -> Unit,
    onPickTime: () -> Unit
) {
    val colors = FormDefaults.colors()
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)
    var notificationsOn by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    // The user may flip the notification setting in system settings and come back
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = FormDefaults.FieldMinHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.supplement_daily_reminder),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.content,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = enabled,
            onCheckedChange = { on ->
                onEnabledChange(on)
                if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.accent,
                checkedThumbColor = colors.onAccent
            )
        )
    }
    if (enabled && !notificationsOn) {
        Text(
            text = stringResource(R.string.supplement_notifications_off),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.fillMaxWidth()
        )
        TextButton(onClick = {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }) {
            Text(stringResource(R.string.supplement_open_notification_settings), color = colors.accent)
        }
    }
    if (enabled) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = FormDefaults.FieldMinHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.supplement_reminder_time),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.content,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(
                onClick = onPickTime,
                border = BorderStroke(1.dp, colors.fieldBorder)
            ) {
                Text(
                    text = SupplementLogic.formatMinutes(minutes, is24Hour),
                    color = colors.accent
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val colors = FormDefaults.colors()
    val is24Hour = DateFormat.is24HourFormat(LocalContext.current)
    val state = rememberTimePickerState(
        initialHour = SupplementLogic.hourOf(initialMinutes),
        initialMinute = SupplementLogic.minuteOf(initialMinutes),
        is24Hour = is24Hour
    )
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.supplement_reminder_time)) },
        text = {
            // Scrolls in landscape, where the dial doesn't fit
            Box(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(
                    state = state,
                    colors = TimePickerDefaults.colors(
                        clockDialSelectedContentColor = colors.onAccent,
                        clockDialUnselectedContentColor = colors.content,
                        selectorColor = colors.accent,
                        timeSelectorSelectedContainerColor = colors.accent,
                        timeSelectorSelectedContentColor = colors.onAccent,
                        timeSelectorUnselectedContentColor = colors.content,
                        periodSelectorSelectedContainerColor = colors.accent,
                        periodSelectorSelectedContentColor = colors.onAccent,
                        periodSelectorUnselectedContentColor = colors.content,
                        periodSelectorBorderColor = colors.fieldBorder
                    )
                )
            }
        },
        confirmButton = {
            AppDialogConfirmButton(
                text = stringResource(R.string.save),
                onClick = { onConfirm(SupplementLogic.toMinutes(state.hour, state.minute)) }
            )
        },
        dismissButton = { AppDialogDismissButton(onClick = onDismiss) }
    )
}
