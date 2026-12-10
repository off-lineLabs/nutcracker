package com.offlinelabs.nutcracker.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Whether the app is drawing its dark scheme. Follows the in-app theme setting (passed to
 * [FoodLogTheme]), not the system. Use this instead of comparing colours to decide "dark".
 */
val LocalIsDarkTheme = staticCompositionLocalOf { false }

/** App colours without a Material role (brand text tints, meal/exercise fills, semantic). */
val LocalExtendedColors = staticCompositionLocalOf { DarkExtendedColors }

/** Theme values beyond [MaterialTheme]. */
object AppTheme {
    /** True when the dark scheme is active (in-app setting). */
    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalIsDarkTheme.current

    val extendedColors: ExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current
}

/** Window background for the given theme, matching the XML themes' cold-start colour. */
fun windowBackgroundArgb(darkTheme: Boolean): Int =
    (if (darkTheme) DarkColors.background else LightColors.background).toArgb()

@Composable
fun FoodLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity
            if (activity != null) {
                val window = activity.window
                // Edge-to-edge is enabled by MainActivity via enableEdgeToEdge().
                // Keep the window background (seen before the first frame and during
                // transitions) and the system bar icons in step with the in-app theme.
                window.setBackgroundDrawable(ColorDrawable(windowBackgroundArgb(darkTheme)))
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalExtendedColors provides extendedColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
