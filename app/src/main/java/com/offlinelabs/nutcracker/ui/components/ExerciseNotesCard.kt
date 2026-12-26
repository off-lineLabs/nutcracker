package com.offlinelabs.nutcracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.form.FormDialog
import com.offlinelabs.nutcracker.ui.components.form.FormDialogActions
import com.offlinelabs.nutcracker.ui.components.form.FormTextField
import com.offlinelabs.nutcracker.ui.screens.analytics.SegmentedTab
import com.offlinelabs.nutcracker.ui.screens.analytics.SegmentedTabs
import kotlinx.coroutines.flow.first

/** A session note being written: the check-in it belongs to, that check-in's date and its text so far. */
data class SessionNoteEdit(val logId: Long, val logDate: String, val text: String) {
    companion object {
        fun of(log: ExerciseLog) = SessionNoteEdit(log.id, log.logDate, log.notes.orEmpty())

        val NullableSaver: Saver<SessionNoteEdit?, Any> = Saver(
            save = { edit -> edit?.let { arrayListOf(it.logId, it.logDate, it.text) } ?: arrayListOf<Any>() },
            restore = { saved ->
                val parts = saved as List<*>
                if (parts.isEmpty()) null else SessionNoteEdit(parts[0] as Long, parts[1] as String, parts[2] as String)
            }
        )
    }
}

/** Taller journals scroll inside the card, so the rest of the screen stays close. */
private val JournalMaxHeight = 240.dp

/**
 * An exercise's notes with a switch to its journal: the notes of its sessions, oldest first, opened
 * at the latest one. Tapping an entry edits it; the button below writes the note of [target].
 *
 * @param notes the exercise's own notes, edited in the exercise form.
 * @param logs the exercise's check-ins; null while loading.
 * @param target the check-in the button writes to; null shows [noTargetText] instead.
 * @param collapseNotes long notes show 3 lines until tapped.
 */
@Composable
fun ExerciseNotesCard(
    notes: String?,
    logs: List<ExerciseLog>?,
    target: ExerciseLog?,
    tab: ExerciseNotesTab,
    onTabChange: (ExerciseNotesTab) -> Unit,
    onEditNote: (SessionNoteEdit) -> Unit,
    noTargetText: String,
    modifier: Modifier = Modifier,
    collapseNotes: Boolean = false,
    containerColor: Color = FormDefaults.colors().section
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SegmentedTabs(
                tabs = listOf(
                    SegmentedTab(stringResource(R.string.exercise_notes_tab)),
                    SegmentedTab(stringResource(R.string.exercise_journal_tab))
                ),
                selectedIndex = tab.ordinal,
                onSelect = { onTabChange(ExerciseNotesTab.entries[it]) }
            )
            when (tab) {
                ExerciseNotesTab.NOTES ->
                    if (notes.isNullOrBlank()) HintText(stringResource(R.string.exercise_notes_empty))
                    else FixedNotes(notes, collapseNotes)
                ExerciseNotesTab.JOURNAL -> if (logs != null) Journal(logs, target, onEditNote, noTargetText)
            }
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = FormDefaults.colors().contentSecondary,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    )
}

/** The exercise's own notes: with [collapse], at most 3 lines; when longer, tap to show or hide the rest. */
@Composable
private fun FixedNotes(notes: String, collapse: Boolean) {
    val colors = FormDefaults.colors()
    var expanded by rememberSaveable { mutableStateOf(!collapse) }
    var overflows by remember(notes) { mutableStateOf(false) }
    val expandable = collapse && (overflows || expanded)
    val toggleLabel = stringResource(if (expanded) R.string.workout_notes_collapse else R.string.workout_notes_expand)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (expandable) Modifier.clickable(onClickLabel = toggleLabel) { expanded = !expanded } else Modifier)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = notes,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.content,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) overflows = it.hasVisualOverflow },
            modifier = Modifier.weight(1f)
        )
        if (expandable) {
            Spacer(Modifier.width(8.dp))
            Icon(
                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                contentDescription = null,
                tint = colors.contentSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun Journal(
    logs: List<ExerciseLog>,
    target: ExerciseLog?,
    onEditNote: (SessionNoteEdit) -> Unit,
    noTargetText: String
) {
    val colors = FormDefaults.colors()
    val entries = remember(logs) { journalEntries(logs) }
    if (entries.isEmpty()) {
        HintText(stringResource(R.string.exercise_journal_empty))
    } else {
        // Starts at the end (the scroll state clamps this to its real maximum) and returns there for a new note
        val scroll = rememberScrollState(initial = Int.MAX_VALUE)
        LaunchedEffect(entries.size, entries.last().logId) {
            withFrameNanos { }
            scroll.animateScrollTo(scroll.maxValue)
        }
        Column(Modifier.fillMaxWidth().heightIn(max = JournalMaxHeight).verticalScroll(scroll)) {
            entries.forEach { entry ->
                val date = formatJournalDate(entry.logDate)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(onClickLabel = stringResource(R.string.exercise_journal_edit_note, date)) {
                            onEditNote(SessionNoteEdit(entry.logId, entry.logDate, entry.text))
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (entry.showDate) {
                        Text(
                            text = date,
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = colors.contentSecondary
                        )
                    }
                    Text(text = entry.text, style = MaterialTheme.typography.bodyMedium, color = colors.content)
                }
            }
        }
    }
    if (target == null) {
        HintText(noTargetText)
    } else {
        val hasNote = !target.notes.isNullOrBlank()
        TextButton(
            onClick = { onEditNote(SessionNoteEdit.of(target)) },
            colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
            // Lines the icon up with the notes above
            contentPadding = PaddingValues(start = 4.dp, end = 12.dp),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Icon(if (hasNote) Icons.Filled.Edit else Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(
                    if (hasNote) R.string.exercise_journal_edit_note else R.string.exercise_journal_add_note,
                    formatJournalDate(target.logDate)
                )
            )
        }
    }
}

/** Writes the note of one session. Saving it empty removes it. */
@Composable
fun SessionNoteDialog(
    edit: SessionNoteEdit,
    onSave: (logId: Long, note: String?) -> Unit,
    onDismiss: () -> Unit
) {
    var text by rememberSaveable(edit.logId) { mutableStateOf(edit.text) }
    FormDialog(
        title = stringResource(R.string.exercise_journal_note_title, formatJournalDate(edit.logDate)),
        onDismissRequest = onDismiss,
        isDirty = text != edit.text,
        actions = {
            FormDialogActions(
                confirmText = stringResource(R.string.save),
                onConfirm = {
                    onSave(edit.logId, text.trim().ifEmpty { null })
                    onDismiss()
                },
                onDismiss = onDismiss
            )
        }
    ) {
        val focus = remember { FocusRequester() }
        // Both belong to the dialog's own window, so they are read inside it
        val window = LocalWindowInfo.current
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            snapshotFlow { window.isWindowFocused }.first { it }
            focus.requestFocus()
            keyboard?.show()
        }
        FormTextField(
            value = text,
            onValueChange = { text = it },
            label = stringResource(R.string.exercise_journal_note_label),
            modifier = Modifier.focusRequester(focus),
            singleLine = false,
            minLines = 3,
            maxLines = 8,
            imeAction = ImeAction.Default
        )
    }
}
