@file:JvmName("TypeKt")

package com.offlinelabs.nutcracker.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.offlinelabs.nutcracker.R

/*
 * Inter is the app's only typeface (S-001). The variable font is registered once per weight, so
 * each Font sets the matching `wght` axis instead of synthesising bold.
 */
val InterFontFamily = FontFamily(
    Font(R.font.inter_variable, FontWeight.W400),
    Font(R.font.inter_variable, FontWeight.W500),
    Font(R.font.inter_variable, FontWeight.W600),
    Font(R.font.inter_variable, FontWeight.W700),
    Font(R.font.inter_italic_variable, FontWeight.W400, FontStyle.Italic),
    Font(R.font.inter_italic_variable, FontWeight.W500, FontStyle.Italic),
    Font(R.font.inter_italic_variable, FontWeight.W600, FontStyle.Italic),
    Font(R.font.inter_italic_variable, FontWeight.W700, FontStyle.Italic)
)

/** OpenType feature for tabular (fixed-width) figures. */
const val TabularFigures = "tnum"

/**
 * This style with tabular figures, for numbers that change or line up (calories, nutrient values,
 * timers). Example: `MaterialTheme.typography.headlineMedium.tabular()`.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = TabularFigures)

private fun inter(
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    letterSpacing: Double
) = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp
)

/**
 * The full M3 type scale in Inter (S-001/S-016): semibold display/headline/title with slightly
 * negative tracking on the large sizes, regular body, medium labels.
 */
val Typography = Typography(
    displayLarge = inter(FontWeight.W700, 57, 64, -1.0),
    displayMedium = inter(FontWeight.W600, 45, 52, -0.75),
    displaySmall = inter(FontWeight.W600, 36, 44, -0.5),

    headlineLarge = inter(FontWeight.W600, 32, 40, -0.5),
    headlineMedium = inter(FontWeight.W600, 28, 36, -0.35),
    headlineSmall = inter(FontWeight.W600, 24, 32, -0.2),

    titleLarge = inter(FontWeight.W600, 22, 28, -0.1),
    titleMedium = inter(FontWeight.W600, 16, 24, 0.0),
    titleSmall = inter(FontWeight.W600, 14, 20, 0.05),

    bodyLarge = inter(FontWeight.W400, 16, 24, 0.15),
    bodyMedium = inter(FontWeight.W400, 14, 20, 0.1),
    bodySmall = inter(FontWeight.W400, 12, 16, 0.2),

    labelLarge = inter(FontWeight.W500, 14, 20, 0.1),
    labelMedium = inter(FontWeight.W500, 12, 16, 0.3),
    labelSmall = inter(FontWeight.W500, 11, 16, 0.4)
)
