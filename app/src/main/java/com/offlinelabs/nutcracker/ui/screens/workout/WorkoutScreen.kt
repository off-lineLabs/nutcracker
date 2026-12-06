package com.offlinelabs.nutcracker.ui.screens.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.R
import kotlinx.coroutines.launch

/**
 * Placeholder workout screen (replaced by the real one in a later group): the routine, the current
 * exercise and set, and a button that finishes the workout. It leaves by itself once no workout is
 * running. System Back is handled by the caller and keeps the workout running.
 */
@Composable
fun WorkoutScreen(onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val controller = remember(context) { (context.applicationContext as FoodLogApplication).workoutSessionController }
    val state by controller.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // The workout ended (finished here or elsewhere): nothing left to show
    LaunchedEffect(state == null) {
        if (state == null) onNavigateBack()
    }

    val current = state ?: return
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = current.routineName,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            val item = current.currentItem
            if (item != null) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                current.setLabel?.let { label ->
                    Text(
                        text = stringResource(R.string.workout_set_label, label.number, label.total),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = stringResource(R.string.workout_all_done),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Button(onClick = { scope.launch { controller.finish() } }) {
                Text(stringResource(R.string.workout_finish))
            }
        }
    }
}
