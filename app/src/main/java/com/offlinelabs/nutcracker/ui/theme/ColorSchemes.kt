package com.offlinelabs.nutcracker.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/*
 * The app's two colour schemes. Plain (non-composable) values so ContrastTest can check every
 * text/background pair on the JVM. Dark navy is the canonical theme; light is derived from the
 * same brand (warm ivory page, white surfaces, navy ink, darkened gold).
 */

/** Dark scheme: one navy ramp, light steel primary, brand red/gold as secondary/tertiary. */
internal val DarkColors: ColorScheme = darkColorScheme(
    primary = SteelPrimary,
    onPrimary = BrandNavy,
    primaryContainer = NavyPrimaryContainer,
    onPrimaryContainer = GoldOnNavy,
    inversePrimary = GoldOnInverse,

    secondary = BrandRed,
    onSecondary = Color.White,
    secondaryContainer = RedContainerDark,
    onSecondaryContainer = OnRedContainerDark,

    tertiary = BrandGoldLight,
    onTertiary = BrandNavy,
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = OnGoldContainerDark,

    background = BrandNavy,
    onBackground = Color.White,
    surface = BrandNavyLight,
    onSurface = Color.White,
    surfaceVariant = NavyVariant,
    onSurfaceVariant = NavyOnVariant,
    surfaceTint = SteelPrimary,
    inverseSurface = NavyInverse,
    inverseOnSurface = Color.White,

    error = BrandRedLight,
    onError = BrandNavy,
    errorContainer = RedContainerDark,
    onErrorContainer = OnRedContainerDark,

    outline = NavyOutline,
    outlineVariant = NavyOutlineVariant,
    scrim = Color.Black,

    surfaceBright = NavyVariant,
    surfaceDim = BrandNavy,
    surfaceContainerLowest = NavyLowest,
    surfaceContainerLow = NavyLow,
    surfaceContainer = NavyContainer,
    // Stock AlertDialog/DatePicker use this: same navy as the form-kit dialogs
    surfaceContainerHigh = BrandNavyLight,
    surfaceContainerHighest = NavyHighest
)

/** Light scheme: warm off-white ramp, navy ink and primary, darkened gold, brand red. */
internal val LightColors: ColorScheme = lightColorScheme(
    primary = BrandNavyLight,
    onPrimary = Color.White,
    primaryContainer = SteelContainerLight,
    onPrimaryContainer = BrandNavy,
    inversePrimary = BrandGoldLight,

    secondary = BrandRed,
    onSecondary = Color.White,
    secondaryContainer = RedContainerLight,
    onSecondaryContainer = OnRedContainerLight,

    tertiary = GoldTextLight,
    onTertiary = Color.White,
    tertiaryContainer = GoldContainerLight,
    onTertiaryContainer = OnGoldContainerLight,

    background = Ivory,
    onBackground = BrandNavy,
    surface = Color.White,
    onSurface = BrandNavy,
    surfaceVariant = WarmVariant,
    onSurfaceVariant = SlateOnVariant,
    surfaceTint = BrandNavyLight,
    inverseSurface = InkContainer,
    inverseOnSurface = Ivory,

    error = BrandRed,
    onError = Color.White,
    errorContainer = RedContainerLight,
    onErrorContainer = OnRedContainerLight,

    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant,
    scrim = Color.Black,

    surfaceBright = Color.White,
    surfaceDim = WarmDim,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = WarmLow,
    surfaceContainer = WarmContainer,
    surfaceContainerHigh = WarmHigh,
    surfaceContainerHighest = WarmHighest
)

/**
 * App colours that have no Material role: brand text tints, meal/exercise fills and semantic
 * values. Read them with [AppTheme.extendedColors].
 */
@Immutable
data class ExtendedColors(
    /** Gold as text/icon on background, surface and every surfaceContainer (>= 4.5:1). */
    val goldText: Color,
    /** Red as text/icon on background, surface and every surfaceContainer (>= 4.5:1). */
    val redText: Color,
    /** Meal fill (brand gold). Only icons sit on it: use [onMealFill] (>= 3:1). */
    val mealFill: Color,
    val onMealFill: Color,
    /** Fill of the Food tab's primary "Add food" button, with its label colour [onMealAction] (>= 4.5:1). */
    val mealAction: Color,
    val onMealAction: Color,
    /** Exercise fill (brand red), with [onExerciseFill] text/icons (>= 4.5:1). */
    val exerciseFill: Color,
    val onExerciseFill: Color,
    /** Meal tab pill / FAB fill. Pick its content with [onTabPillColor]. */
    val mealFab: Color,
    /** Exercise tab pill / FAB fill. Pick its content with [onTabPillColor]. */
    val exerciseFab: Color,
    /** Positive values (text) on surfaces. */
    val success: Color,
    /** Exceeded goal (text) on surfaces. */
    val exceeded: Color,
    /** Protein/fiber over goal, which is good (text) on surfaces. */
    val exceededPositive: Color
)

internal val DarkExtendedColors = ExtendedColors(
    goldText = GoldTextDark,
    redText = BrandRedLight,
    mealFill = BrandGold,
    onMealFill = Color.White,
    mealAction = BrandGoldLight,
    onMealAction = BrandNavy,
    exerciseFill = BrandRed,
    onExerciseFill = Color.White,
    mealFab = BrandGold,
    exerciseFab = BrandRed,
    success = SuccessLight,
    exceeded = ExceededColorDark,
    exceededPositive = ProteinFiberColorDark
)

internal val LightExtendedColors = ExtendedColors(
    goldText = GoldTextLight,
    redText = BrandRed,
    mealFill = BrandGold,
    onMealFill = Color.White,
    mealAction = BrandGoldLight,
    onMealAction = BrandNavy,
    exerciseFill = BrandRed,
    onExerciseFill = Color.White,
    mealFab = FabMealLight,
    exerciseFab = BrandRed,
    success = Success,
    exceeded = ExceededColor,
    exceededPositive = ProteinFiberColor
)
