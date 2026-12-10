package com.offlinelabs.nutcracker.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/*
 * App colour accessors. Backgrounds and text are routed through MaterialTheme.colorScheme roles;
 * colours without a role come from AppTheme.extendedColors. "Dark" is the in-app theme flag
 * (LocalIsDarkTheme), never a colour comparison. New code should prefer the roles directly.
 */

@Composable
@ReadOnlyComposable
private fun isDarkTheme(): Boolean = LocalIsDarkTheme.current

// ===== THEMED BRAND COLORS =====
/** Interactive brand colour (selected day, confirm text): the scheme's primary. */
@Composable
@ReadOnlyComposable
fun brandPrimaryColor(): Color = MaterialTheme.colorScheme.primary

/** Brand red as a fill (white content). */
@Composable
@ReadOnlyComposable
fun brandSecondaryColor(): Color = BrandRed

/** Brand gold as a fill with white content: brand gold in dark, darkened gold in light. */
@Composable
@ReadOnlyComposable
fun brandAccentColor(): Color = if (isDarkTheme()) BrandGold else GoldTextLight

// ===== THEMED BACKGROUND COLORS =====
/** Page background. */
@Composable
@ReadOnlyComposable
fun appBackgroundColor(): Color = MaterialTheme.colorScheme.background

/** Large container on the page (home card, search dialog, date picker): surfaceContainer. */
@Composable
@ReadOnlyComposable
fun appSurfaceColor(): Color = MaterialTheme.colorScheme.surfaceContainer

/** End of the page gradient: surfaceContainerLow. */
@Composable
@ReadOnlyComposable
fun appSurfaceVariantColor(): Color = MaterialTheme.colorScheme.surfaceContainerLow

/** Cards and sections on the page (log rows, home sections): surface. */
@Composable
@ReadOnlyComposable
fun appContainerBackgroundColor(): Color = MaterialTheme.colorScheme.surface

// ===== THEMED TEXT COLORS =====
@Composable
@ReadOnlyComposable
fun appTextPrimaryColor(): Color = MaterialTheme.colorScheme.onSurface

/** Secondary text; >= 4.5:1 on background, surface, surfaceVariant and every surfaceContainer. */
@Composable
@ReadOnlyComposable
fun appTextSecondaryColor(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** Same as [appTextSecondaryColor]: a dimmer tertiary grey cannot reach 4.5:1 (S-003). */
@Composable
@ReadOnlyComposable
fun appTextTertiaryColor(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** Text on [brandPrimaryColor] fills: onPrimary. */
@Composable
@ReadOnlyComposable
fun appTextInverseColor(): Color = MaterialTheme.colorScheme.onPrimary

// ===== THEMED SEMANTIC COLORS =====
@Composable
@ReadOnlyComposable
fun successColor(): Color = AppTheme.extendedColors.success

/** Exceeded goal (text). */
@Composable
@ReadOnlyComposable
fun exceededColor(): Color = AppTheme.extendedColors.exceeded

/** Protein/fiber over goal, which is good (text). */
@Composable
@ReadOnlyComposable
fun exceededPositiveColor(): Color = AppTheme.extendedColors.exceededPositive

/** Gold as text/icon on surfaces (S-005). */
@Composable
@ReadOnlyComposable
fun goldTextColor(): Color = AppTheme.extendedColors.goldText

/** Red as text/icon on surfaces (S-005). */
@Composable
@ReadOnlyComposable
fun redTextColor(): Color = AppTheme.extendedColors.redText

// ===== THEMED NUTRIENT COLORS (S-017 postponed: unchanged) =====
@Composable
@ReadOnlyComposable
fun nutrientCarbsColor(): Color = if (isDarkTheme()) NutrientCarbs else NutrientCarbsDark

@Composable
@ReadOnlyComposable
fun nutrientProteinColor(): Color = if (isDarkTheme()) NutrientProtein else NutrientProteinDark

@Composable
@ReadOnlyComposable
fun nutrientFatColor(): Color = if (isDarkTheme()) NutrientFat else NutrientFatDark

@Composable
@ReadOnlyComposable
fun nutrientFiberColor(): Color = if (isDarkTheme()) NutrientFiber else NutrientFiberDark

// ===== THEMED COMPONENT COLORS =====
@Composable
@ReadOnlyComposable
fun exerciseEnabledColor(): Color = BrandRed

@Composable
@ReadOnlyComposable
fun exerciseDisabledColor(): Color = ToggleOff

@Composable
@ReadOnlyComposable
fun tefEnabledColor(): Color = BrandGold

@Composable
@ReadOnlyComposable
fun tefDisabledColor(): Color = ToggleOff

// ===== THEMED FAB AND ACTION COLORS =====
@Composable
@ReadOnlyComposable
fun fabExerciseColor(): Color = AppTheme.extendedColors.exerciseFab

@Composable
@ReadOnlyComposable
fun fabMealColor(): Color = AppTheme.extendedColors.mealFab

/** Neutral grey indicator pill for the selected Home tab in the dashboard bottom bar. */
@Composable
@ReadOnlyComposable
fun tabHomeColor(): Color = if (isDarkTheme()) Color(0xFF5A6068) else Color(0xFFCBD0D6)

/** Black or white, whichever has the higher WCAG contrast ratio on [background]. */
fun onTabPillColor(background: Color): Color {
    // Crossover where white and black contrast equally is a relative luminance of ~0.179.
    return if (background.luminance() > 0.179f) Color.Black else Color.White
}

/** Exercise tile fill (brand red); white icons/text on it. */
@Composable
@ReadOnlyComposable
fun exerciseItemBackgroundColor(): Color = AppTheme.extendedColors.exerciseFill

/** Meal tile fill (brand gold); white icons on it. */
@Composable
@ReadOnlyComposable
fun mealItemBackgroundColor(): Color = AppTheme.extendedColors.mealFill

// ===== THEMED PROGRESS COLORS =====
/** Track behind progress bars (decorative): outlineVariant. */
@Composable
@ReadOnlyComposable
fun progressTrackColor(): Color = MaterialTheme.colorScheme.outlineVariant

// ===== THEMED CALORIE RING COLORS (protected: unchanged) =====
@Composable
@ReadOnlyComposable
fun calorieRingTrackColor(): Color =
    // Dark: the protected slate. Light: a light neutral, so an empty ring reads as empty (S-039)
    if (isDarkTheme()) CalorieRingTrack else MaterialTheme.colorScheme.outlineVariant

@Composable
@ReadOnlyComposable
fun calorieRingProgressColor(): Color =
    // Dark: the protected orange. Light: brand gold, since the orange is under 3:1 on ivory (S-039)
    if (isDarkTheme()) CalorieRingProgress else BrandGold

// ===== UTILITY FUNCTIONS =====
/**
 * Determines the appropriate text color (black or white) based on the background color's luminance.
 * Uses a threshold of 0.5 - if the background is lighter than this, use black text, otherwise white.
 */
@Composable
fun getContrastingTextColor(backgroundColor: Color): Color {
    return if (backgroundColor.luminance() > 0.5f) {
        Color.Black
    } else {
        Color.White
    }
}

/**
 * Get a softer contrasting color for icons - provides contrast but with reduced intensity
 * This is useful for icons that need to be visible but not as prominent as text
 */
@Composable
fun getContrastingIconColor(backgroundColor: Color): Color {
    return if (backgroundColor.luminance() > 0.5f) {
        // For light backgrounds, use a dark gray instead of pure black
        Color(0xFF424242) // Dark gray
    } else {
        // For dark backgrounds, use a light gray instead of pure white
        Color(0xFFBDBDBD) // Light gray
    }
}

/**
 * Blend a color with the background to reduce contrast (make it more discrete)
 *
 * @param color The color to blend
 * @param backgroundColor The background color to blend with
 * @param blendFactor The amount to blend (0.0 = no blend, 1.0 = full blend to background).
 *                    Lower values (0.3-0.5) create subtle, discrete colors
 * @return A color blended with the background for reduced contrast
 */
fun blendWithBackground(color: Color, backgroundColor: Color, blendFactor: Float = 0.4f): Color {
    val clampedBlend = blendFactor.coerceIn(0f, 1f)
    return Color(
        red = color.red * (1f - clampedBlend) + backgroundColor.red * clampedBlend,
        green = color.green * (1f - clampedBlend) + backgroundColor.green * clampedBlend,
        blue = color.blue * (1f - clampedBlend) + backgroundColor.blue * clampedBlend,
        alpha = color.alpha
    )
}

/**
 * Get a discrete text color that blends with the background for minimal contrast
 * This is useful for buttons or text that should be visible but not prominent
 */
@Composable
fun getDiscreteTextColor(backgroundColor: Color = appBackgroundColor()): Color {
    val baseColor = appTextSecondaryColor()
    return blendWithBackground(baseColor, backgroundColor, blendFactor = 0.65f)
}

/**
 * Generate different shades of a color with varying contrast levels
 *
 * @param baseColor The base color to create shades from
 * @param level Contrast level from 0-4:
 *   - 0: No change (returns original color)
 *   - 1: Very subtle contrast adjustment
 *   - 2: Subtle contrast adjustment
 *   - 3: Moderate contrast adjustment
 *   - 4: High contrast adjustment
 * @param backgroundColor The background color to contrast against (optional, uses theme background if not provided)
 * @return A new color with the specified contrast level
 */
fun generateColorShade(
    baseColor: Color,
    level: Int,
    backgroundColor: Color? = null
): Color {
    if (level == 0) return baseColor

    // Clamp level to valid range
    val clampedLevel = level.coerceIn(0, 4)

    // Convert to HSL for better color manipulation
    val hsl = rgbToHsl(baseColor)

    // Calculate contrast adjustment based on level (more gradual steps)
    val contrastFactor = when (clampedLevel) {
        1 -> 0.08f  // Very subtle
        2 -> 0.15f  // Subtle
        3 -> 0.25f  // Moderate
        4 -> 0.40f  // High
        else -> 0f
    }

    // Determine contrast direction based on background luminance (like getContrastingTextColor)
    val backgroundLuminance = backgroundColor?.luminance() ?: 0.5f
    val shouldLighten = backgroundLuminance < 0.5f

    // Adjust lightness based on background contrast
    val newLightness = if (shouldLighten) {
        // For dark backgrounds, make colors lighter for better contrast
        (hsl.lightness + contrastFactor).coerceAtMost(0.9f)
    } else {
        // For light backgrounds, make colors darker for better contrast
        (hsl.lightness - contrastFactor).coerceAtLeast(0.1f)
    }

    // Slightly adjust saturation for more vibrant results
    val newSaturation = (hsl.saturation + (contrastFactor * 0.2f)).coerceAtMost(1f)

    return hslToRgb(hsl.hue, newSaturation, newLightness)
}

/**
 * Generate a themed color shade that automatically detects the current theme background
 */
@Composable
fun generateThemedColorShade(baseColor: Color, level: Int): Color {
    val backgroundColor = MaterialTheme.colorScheme.background
    return generateColorShade(baseColor, level, backgroundColor)
}

/**
 * Generate different shades of your brand colors
 */
@Composable
fun brandSecondaryShade(level: Int): Color {
    return generateThemedColorShade(brandSecondaryColor(), level)
}

@Composable
fun brandAccentShade(level: Int): Color {
    return generateThemedColorShade(brandAccentColor(), level)
}

/**
 * OutlinedTextField colors for dialogs: the scheme's primary is legible on every dialog surface,
 * so focused border and label use it directly.
 */
@Composable
fun dialogOutlinedTextFieldColorsMaxContrast(): TextFieldColors {
    val dialogPrimary = MaterialTheme.colorScheme.primary
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = dialogPrimary,
        focusedLabelColor = dialogPrimary,
        focusedTextColor = MaterialTheme.colorScheme.onSurface
    )
}

/**
 * RGB to HSL conversion
 */
private fun rgbToHsl(color: Color): HslColor {
    val r = color.red
    val g = color.green
    val b = color.blue

    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min

    val lightness = (max + min) / 2f

    val saturation = if (delta == 0f) {
        0f
    } else {
        if (lightness < 0.5f) {
            delta / (max + min)
        } else {
            delta / (2f - max - min)
        }
    }

    val hue = when {
        delta == 0f -> 0f
        max == r -> ((g - b) / delta + (if (g < b) 6 else 0)) / 6f
        max == g -> ((b - r) / delta + 2) / 6f
        else -> ((r - g) / delta + 4) / 6f
    }

    return HslColor(hue, saturation, lightness)
}

/**
 * HSL to RGB conversion
 */
private fun hslToRgb(hue: Float, saturation: Float, lightness: Float): Color {
    val h = hue * 6f
    val s = saturation
    val l = lightness

    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h % 2f) - 1f))
    val m = l - c / 2f

    val (r, g, b) = when {
        h < 1f -> Triple(c, x, 0f)
        h < 2f -> Triple(x, c, 0f)
        h < 3f -> Triple(0f, c, x)
        h < 4f -> Triple(0f, x, c)
        h < 5f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }

    return Color(
        red = (r + m).coerceIn(0f, 1f),
        green = (g + m).coerceIn(0f, 1f),
        blue = (b + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}

/**
 * HSL color data class
 */
private data class HslColor(
    val hue: Float,
    val saturation: Float,
    val lightness: Float
)
