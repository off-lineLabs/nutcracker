package com.offlinelabs.nutcracker.ui.screens.workout

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.AppTopBar
import com.offlinelabs.nutcracker.ui.components.SectionHeader
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import com.offlinelabs.nutcracker.ui.components.workout.formatElapsed
import com.offlinelabs.nutcracker.ui.theme.tabular
import com.offlinelabs.nutcracker.workout.WorkoutSummary
import com.offlinelabs.nutcracker.workout.loadWorkoutSummary
import kotlin.math.roundToInt

/** Loading state of the summary; the screen reloads from the database, so it survives rotation and process death. */
private sealed interface SummaryLoad {
    data object Loading : SummaryLoad
    data object Missing : SummaryLoad
    data class Ready(val summary: WorkoutSummary) : SummaryLoad
}

/**
 * The recap shown after a workout is finished (E-017): duration, exercises, sets, volume, kcal and
 * personal bests. [onDone] and Back both lead to the dashboard.
 */
@Composable
fun WorkoutSummaryScreen(sessionId: Long, onDone: () -> Unit, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as FoodLogApplication
    var load by remember(sessionId) { mutableStateOf<SummaryLoad>(SummaryLoad.Loading) }
    LaunchedEffect(sessionId) {
        val summary = try {
            loadWorkoutSummary(app.foodLogRepository, sessionId)
        } catch (_: Exception) {
            null
        }
        load = if (summary == null) SummaryLoad.Missing else SummaryLoad.Ready(summary)
    }
    BackHandler(onBack = onBack)
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            AppTopBar(
                title = stringResource(R.string.workout_summary_title),
                onBack = onBack,
                windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                titleMaxLines = 2
            )
            when (val l = load) {
                SummaryLoad.Loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                SummaryLoad.Missing -> Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.workout_summary_missing),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is SummaryLoad.Ready -> SummaryContent(l.summary, Modifier.weight(1f))
            }
            DoneButton(onDone)
        }
    }
}

@Composable
private fun DoneButton(onDone: () -> Unit) {
    val colors = FormDefaults.colors()
    Button(
        onClick = onDone,
        modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 56.dp),
        colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
        contentPadding = PaddingValues(horizontal = 16.dp)
    ) {
        Text(stringResource(R.string.workout_done), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SummaryContent(summary: WorkoutSummary, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (summary.routineName.isNotBlank()) {
            Text(
                summary.routineName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        SectionHeader(stringResource(R.string.workout_summary_stats_header))
        StatRow(stringResource(R.string.workout_summary_duration), formatElapsed(summary.durationMillis))
        StatRow(stringResource(R.string.workout_summary_exercises), summary.exercisesDone.toString())
        StatRow(stringResource(R.string.workout_summary_sets), summary.setsCompleted.toString())
        StatRow(
            stringResource(R.string.workout_summary_volume),
            stringResource(R.string.workout_summary_volume_value, formatDecimal(summary.totalVolume, maxFractionDigits = 1))
        )
        StatRow(
            stringResource(R.string.workout_summary_kcal),
            stringResource(R.string.calories_value, summary.kcal.roundToInt())
        )
        SectionHeader(stringResource(R.string.workout_summary_pb_header), Modifier.padding(top = 16.dp))
        val bests = summary.personalBests
        if (bests.isEmpty()) {
            Text(
                stringResource(R.string.workout_summary_no_pb),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            bests.forEach { e ->
                if (e.newMaxWeight) {
                    BestRow(stringResource(R.string.workout_summary_pb_max_weight, e.name, formatDecimal(e.maxWeight)))
                }
                if (e.newBestVolume) {
                    BestRow(stringResource(R.string.workout_summary_pb_volume, e.name, formatDecimal(e.volume, maxFractionDigits = 1)))
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.titleLarge.tabular(),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun BestRow(text: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = FormDefaults.colors().accent)
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
