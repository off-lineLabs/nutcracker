package com.offlinelabs.nutcracker.ui.screens.food

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.service.SearchProgress
import com.offlinelabs.nutcracker.ui.navigation.rememberReducedMotion
import com.offlinelabs.nutcracker.ui.theme.FoodLogTheme
import kotlinx.coroutines.delay

/** Whole seconds left of a wait, rounded up, so "1 s" shows until it is over. */
internal fun countdownSeconds(remainingMillis: Long): Int = ((remainingMillis + 999) / 1000).toInt()

/**
 * The loading area of a search: a plain spinner for a first request; while Open Food Facts is busy
 * or the request cap is reached, a food icon in a ring that says what is going on. TalkBack hears
 * each situation once, not the countdown.
 */
@Composable
internal fun SearchWaiting(progress: SearchProgress) {
    val announcement = stringResource(
        when (progress) {
            SearchProgress.Requesting -> R.string.search_loading
            SearchProgress.WaitingForSlot -> R.string.search_waiting_slot
            is SearchProgress.WaitingToRetry, SearchProgress.Retrying -> R.string.search_busy_announcement
        }
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clearAndSetSemantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = announcement
        }
    ) {
        val total = (progress as? SearchProgress.WaitingToRetry)?.delayMillis
        var remaining by remember(progress) { mutableLongStateOf(total ?: 0L) }
        val reducedMotion = rememberReducedMotion()
        // Driven by delay(), so the countdown also runs with system animations off
        LaunchedEffect(progress) {
            val step = if (reducedMotion) 1000L else 100L
            while (remaining > 0) {
                delay(step.coerceAtMost(remaining))
                remaining = (remaining - step).coerceAtLeast(0)
            }
        }

        if (progress == SearchProgress.Requesting) {
            CircularProgressIndicator()
        } else {
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                when {
                    total != null -> CircularProgressIndicator(
                        progress = { remaining.toFloat() / total },
                        modifier = Modifier.fillMaxSize(),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    reducedMotion -> CircularProgressIndicator(progress = { 1f }, modifier = Modifier.fillMaxSize())
                    else -> CircularProgressIndicator(
                        modifier = Modifier.fillMaxSize(),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                PulsingFoodIcon(animate = !reducedMotion)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = when (progress) {
                SearchProgress.Requesting -> stringResource(R.string.search_loading)
                SearchProgress.WaitingForSlot -> stringResource(R.string.search_waiting_slot)
                SearchProgress.Retrying -> stringResource(R.string.search_retrying)
                is SearchProgress.WaitingToRetry ->
                    stringResource(R.string.search_busy_countdown, countdownSeconds(remaining))
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PulsingFoodIcon(animate: Boolean) {
    val scale = if (animate) {
        val transition = rememberInfiniteTransition(label = "food")
        val value by transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "pulse"
        )
        value
    } else {
        1f
    }
    Icon(
        Icons.Filled.Restaurant,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    )
}

@Preview(name = "Busy - dark", widthDp = 360, showBackground = true, backgroundColor = 0xFF0B1426)
@Composable
private fun SearchBusyDarkPreview() {
    FoodLogTheme(darkTheme = true) { SearchWaiting(SearchProgress.WaitingToRetry(4_000)) }
}

@Preview(name = "Cap - light, es-ES", widthDp = 360, showBackground = true, backgroundColor = 0xFFFAFBFC, locale = "es-rES")
@Composable
private fun SearchCapLightPreview() {
    FoodLogTheme(darkTheme = false) { SearchWaiting(SearchProgress.WaitingForSlot) }
}
