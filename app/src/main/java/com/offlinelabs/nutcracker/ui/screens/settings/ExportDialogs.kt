package com.offlinelabs.nutcracker.ui.screens.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.form.FormColors
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.form.FormDialog
import com.offlinelabs.nutcracker.ui.components.form.FormSection
import com.offlinelabs.nutcracker.ui.components.form.FormSectionDivider

/** Non-dismissable progress dialog shown while the backup file is being written. */
@Composable
internal fun ExportProgressDialog() {
    val colors = FormDefaults.colors()
    FormDialog(
        title = stringResource(R.string.exporting_database),
        onDismissRequest = { /* Cannot dismiss during export */ },
        dismissOnClickOutside = false,
        actions = {}
    ) {
        Column(modifier = Modifier.padding(bottom = 8.dp)) {
            Text(
                text = stringResource(R.string.export_progress_message),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.content
            )
            Spacer(Modifier.height(16.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = colors.accent,
                trackColor = colors.content.copy(alpha = 0.16f)
            )
        }
    }
}

/** Summary of a finished export with Share and Done, or the reason it failed. */
@Composable
internal fun ExportResultDialog(outcome: ExportOutcome, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = FormDefaults.colors()
    val summary = outcome.summary
    FormDialog(
        title = stringResource(if (summary != null) R.string.export_completed else R.string.export_failed),
        onDismissRequest = onDismiss,
        actions = {
            ExportResultActions(
                canShare = outcome.uri != null,
                onShare = {
                    val uri = outcome.uri?.toUri() ?: return@ExportResultActions
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "application/zip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    val chooser = Intent.createChooser(send, context.getString(R.string.export_share)).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        clipData = android.content.ClipData.newRawUri(null, uri)
                    }
                    try {
                        context.startActivity(chooser)
                    } catch (_: Exception) {
                        // No app can take the file: the user still has it where they saved it
                    }
                },
                onDone = onDismiss,
                colors = colors
            )
        }
    ) {
        if (summary != null) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.export_saved_as, summary.fileName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.content
                )
                FormSection(header = stringResource(R.string.export_contents), colors = colors) {
                    SummaryRow(stringResource(R.string.export_count_check_ins), "${summary.checkIns}", colors)
                    FormSectionDivider(colors = colors)
                    SummaryRow(stringResource(R.string.export_count_exercise_logs), "${summary.exerciseLogs}", colors)
                    FormSectionDivider(colors = colors)
                    SummaryRow(stringResource(R.string.export_count_recipes), "${summary.recipes}", colors)
                    FormSectionDivider(colors = colors)
                    SummaryRow(stringResource(R.string.export_count_supplements), "${summary.supplements}", colors)
                }
            }
        } else {
            Text(
                text = outcome.error.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.error
            )
        }
    }
}

@Composable
private fun ExportResultActions(
    canShare: Boolean,
    onShare: () -> Unit,
    onDone: () -> Unit,
    colors: FormColors
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End)
    ) {
        if (canShare) {
            OutlinedButton(
                onClick = onShare,
                modifier = Modifier.heightIn(min = 44.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.accent)
            ) {
                Text(stringResource(R.string.export_share), maxLines = 2, textAlign = TextAlign.Center)
            }
        }
        Button(
            onClick = onDone,
            modifier = Modifier.heightIn(min = 44.dp),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
        ) {
            Text(stringResource(R.string.export_done), maxLines = 2, textAlign = TextAlign.Center)
        }
    }
}
