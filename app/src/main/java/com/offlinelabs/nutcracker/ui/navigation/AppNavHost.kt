package com.offlinelabs.nutcracker.ui.navigation

import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlin.coroutines.cancellation.CancellationException

private const val TRANSITION_MILLIS = 250

/** True when the user turned animations off (animator duration scale 0): screens then switch instantly. */
@Composable
internal fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember(resolver) {
        Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
}

/**
 * Shows [AppNavigator.current] with a slide + fade transition and wires system Back, including the
 * predictive back gesture (the swipe scrubs the same transition, previewing the previous screen).
 *
 * The back handler is registered here, before the screens compose, so a `BackHandler` inside a screen
 * or dialog (composed later) takes priority.
 */
@Composable
fun AppNavHost(
    navigator: AppNavigator,
    modifier: Modifier = Modifier,
    content: @Composable (Screen) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val seekState = remember { SeekableTransitionState(navigator.current) }
    val transition = rememberTransition(seekState, label = "navigation")

    // Every stack change (button, notification, gesture commit) plays out through the transition.
    LaunchedEffect(navigator.current) {
        seekState.animateTo(navigator.current)
    }

    PredictiveBackHandler(enabled = navigator.canGoBack) { progress ->
        val target = navigator.previous ?: return@PredictiveBackHandler
        navigator.lastChangeWasBack = true
        try {
            progress.collect { event -> seekState.seekTo(event.progress, target) }
            navigator.back() // the effect above finishes the transition from where the swipe stopped
        } catch (e: CancellationException) {
            seekState.snapTo(seekState.currentState)
            throw e
        }
    }

    transition.AnimatedContent(
        modifier = modifier,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else if (navigator.lastChangeWasBack) {
                val spec = tween<androidx.compose.ui.unit.IntOffset>(TRANSITION_MILLIS, easing = FastOutSlowInEasing)
                val fade = tween<Float>(TRANSITION_MILLIS, easing = FastOutSlowInEasing)
                (slideIntoContainer(SlideDirection.End, spec) { it / 6 } + fadeIn(fade)) togetherWith
                    (slideOutOfContainer(SlideDirection.End, spec) { it / 3 } + fadeOut(fade)) // leaving screen stays on top
            } else {
                val spec = tween<androidx.compose.ui.unit.IntOffset>(TRANSITION_MILLIS, easing = FastOutSlowInEasing)
                val fade = tween<Float>(TRANSITION_MILLIS, easing = FastOutSlowInEasing)
                (slideIntoContainer(SlideDirection.Start, spec) { it / 3 } + fadeIn(fade)) togetherWith
                    (slideOutOfContainer(SlideDirection.Start, spec) { it / 6 } + fadeOut(fade))
            }.let { transform: ContentTransform ->
                transform.apply { targetContentZIndex = if (navigator.lastChangeWasBack) -1f else 1f }
                    .using(SizeTransform(clip = false))
            }
        },
        contentKey = { it }
    ) { screen ->
        // Opaque, so the other screen never shows through a fade
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            content(screen)
        }
    }
}
