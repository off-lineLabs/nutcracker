package com.offlinelabs.nutcracker.ui.screens.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.AppDatabase
import com.offlinelabs.nutcracker.data.export.DatabaseExportManager
import com.offlinelabs.nutcracker.data.export.ExportSummary
import com.offlinelabs.nutcracker.util.logger.AppLogger
import kotlinx.coroutines.launch

/** What the user is told once an export has ended: a summary to share, or a plain-language failure. */
data class ExportOutcome(
    val uri: String?,
    val summary: ExportSummary?,
    val error: String?
) {
    companion object {
        val Saver = listSaver<ExportOutcome?, Any>(
            save = { o ->
                if (o == null) emptyList() else listOf(
                    o.uri ?: "", o.summary?.fileName ?: "", o.summary?.checkIns ?: 0,
                    o.summary?.exerciseLogs ?: 0, o.summary?.recipes ?: 0,
                    o.summary?.supplements ?: 0, o.summary != null, o.error ?: ""
                )
            },
            restore = { l ->
                if (l.isEmpty()) null else ExportOutcome(
                    uri = (l[0] as String).ifEmpty { null },
                    summary = if (l[6] as Boolean) ExportSummary(
                        l[1] as String, l[2] as Int, l[3] as Int, l[4] as Int, l[5] as Int
                    ) else null,
                    error = (l[7] as String).ifEmpty { null }
                )
            }
        )
    }
}

/**
 * Database export handler using the Activity Result API.
 * Picks the destination file, runs the export and exposes progress and the outcome.
 */
@Composable
fun rememberDatabaseExportHandler(
    database: AppDatabase
): DatabaseExportHandler {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isExporting by remember { mutableStateOf(false) }
    var outcome by rememberSaveable(stateSaver = ExportOutcome.Saver) { mutableStateOf<ExportOutcome?>(null) }

    val exportManager = remember { DatabaseExportManager(context, database) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                outcome = null
                outcome = try {
                    exportManager.exportDatabase(uri).fold(
                        onSuccess = { ExportOutcome(uri.toString(), it, null) },
                        onFailure = {
                            AppLogger.exception("DatabaseExport", "Export failed", it)
                            ExportOutcome(null, null, context.getString(R.string.export_failed_with_reason))
                        }
                    )
                } catch (e: Exception) {
                    AppLogger.exception("DatabaseExport", "Export failed", e)
                    ExportOutcome(null, null, context.getString(R.string.export_failed_with_reason))
                } finally {
                    isExporting = false
                }
            }
        }
    }

    val startExport = {
        filePickerLauncher.launch(exportManager.generateExportFilename())
    }

    // Not remembered: a new snapshot is built on every recomposition so callers see the current state.
    return DatabaseExportHandler(
        isExporting = isExporting,
        outcome = outcome,
        onDismissOutcome = { outcome = null },
        onStartExport = startExport
    )
}

/** Export handler state. */
data class DatabaseExportHandler(
    val isExporting: Boolean,
    val outcome: ExportOutcome?,
    val onDismissOutcome: () -> Unit,
    val onStartExport: () -> Unit
)
