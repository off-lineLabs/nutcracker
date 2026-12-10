package com.offlinelabs.nutcracker.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * WCAG 2.2 AA contrast for both colour schemes: every text/background pair >= 4.5:1, outlines and
 * icon-only pairs >= 3:1. Luminance is computed here per WCAG (no Android runtime).
 */
class ContrastTest {

    private data class Theme(val name: String, val scheme: ColorScheme, val extended: ExtendedColors)

    private val themes = listOf(
        Theme("dark", DarkColors, DarkExtendedColors),
        Theme("light", LightColors, LightExtendedColors)
    )

    /** Every surface a text role can sit on. */
    private fun surfaces(s: ColorScheme) = listOf(
        "background" to s.background,
        "surface" to s.surface,
        "surfaceVariant" to s.surfaceVariant,
        "surfaceDim" to s.surfaceDim,
        "surfaceBright" to s.surfaceBright,
        "surfaceContainerLowest" to s.surfaceContainerLowest,
        "surfaceContainerLow" to s.surfaceContainerLow,
        "surfaceContainer" to s.surfaceContainer,
        "surfaceContainerHigh" to s.surfaceContainerHigh,
        "surfaceContainerHighest" to s.surfaceContainerHighest
    )

    @Test
    fun onColors_onTheirColor_meetAA() = check(4.5) { t ->
        val s = t.scheme
        listOf(
            Triple("onPrimary", s.onPrimary, "primary" to s.primary),
            Triple("onSecondary", s.onSecondary, "secondary" to s.secondary),
            Triple("onTertiary", s.onTertiary, "tertiary" to s.tertiary),
            Triple("onError", s.onError, "error" to s.error),
            Triple("onPrimaryContainer", s.onPrimaryContainer, "primaryContainer" to s.primaryContainer),
            Triple("onSecondaryContainer", s.onSecondaryContainer, "secondaryContainer" to s.secondaryContainer),
            Triple("onTertiaryContainer", s.onTertiaryContainer, "tertiaryContainer" to s.tertiaryContainer),
            Triple("onErrorContainer", s.onErrorContainer, "errorContainer" to s.errorContainer),
            Triple("onBackground", s.onBackground, "background" to s.background),
            Triple("inverseOnSurface", s.inverseOnSurface, "inverseSurface" to s.inverseSurface),
            Triple("inversePrimary", s.inversePrimary, "inverseSurface" to s.inverseSurface),
            Triple("onExerciseFill", t.extended.onExerciseFill, "exerciseFill" to t.extended.exerciseFill)
        )
    }

    @Test
    fun textRoles_onEverySurface_meetAA() = check(4.5) { t ->
        val s = t.scheme
        // onSurface/onSurfaceVariant are the app's primary/secondary text (appTextPrimaryColor,
        // appTextSecondaryColor, appTextTertiaryColor). primary and error are also used as text
        // (TextButton labels, supporting text); the extended colours are text tints.
        val text = listOf(
            "onSurface" to s.onSurface,
            "onSurfaceVariant" to s.onSurfaceVariant,
            "primary" to s.primary,
            "error" to s.error,
            "goldText" to t.extended.goldText,
            "redText" to t.extended.redText,
            "success" to t.extended.success,
            "exceeded" to t.extended.exceeded,
            "exceededPositive" to t.extended.exceededPositive
        )
        text.flatMap { (name, fg) -> surfaces(s).map { bg -> Triple(name, fg, bg) } }
    }

    @Test
    fun outline_againstEverySurface_isAtLeast3to1() = check(3.0) { t ->
        surfaces(t.scheme).map { bg -> Triple("outline", t.scheme.outline, bg) }
    }

    @Test
    fun iconsOnBrandFills_areAtLeast3to1() = check(3.0) { t ->
        listOf(
            Triple("onMealFill", t.extended.onMealFill, "mealFill" to t.extended.mealFill),
            // Tab pill content is chosen by onTabPillColor
            Triple("onTabPill", onTabPillColor(t.extended.mealFab), "mealFab" to t.extended.mealFab),
            Triple("onTabPill", onTabPillColor(t.extended.exerciseFab), "exerciseFab" to t.extended.exerciseFab)
        )
    }

    @Test
    fun labelOnMealAction_isAtLeast4_5to1() = check(4.5) { t ->
        listOf(Triple("onMealAction", t.extended.onMealAction, "mealAction" to t.extended.mealAction))
    }

    @Test
    fun brandFills_keepTheirValues() {
        assertTrue(BrandNavy == Color(0xFF0B1426))
        assertTrue(BrandNavyLight == Color(0xFF283D59))
        assertTrue(BrandGold == Color(0xFFA66A21))
        assertTrue(BrandGoldLight == Color(0xFFD9A25F))
        assertTrue(BrandRed == Color(0xFFA62934))
        assertTrue(DarkColors.background == BrandNavy)
        assertTrue(DarkColors.surface == BrandNavyLight)
    }

    @Test
    fun luminance_matchesWcagReference() {
        assertTrue(kotlin.math.abs(contrast(Color.White, Color.Black) - 21.0) < 0.01)
        assertTrue(kotlin.math.abs(contrast(Color.White, Color.White) - 1.0) < 0.001)
        // #767676 on white is the classic 4.54:1 reference
        assertTrue(kotlin.math.abs(contrast(Color(0xFF767676), Color.White) - 4.54) < 0.01)
    }

    private fun check(min: Double, pairs: (Theme) -> List<Triple<String, Color, Pair<String, Color>>>) {
        val failures = themes.flatMap { t ->
            pairs(t).mapNotNull { (fgName, fg, bg) ->
                val ratio = contrast(fg, bg.second)
                if (ratio + 1e-9 < min) "${t.name}: $fgName on ${bg.first} = ${String.format(java.util.Locale.ROOT, "%.2f", ratio)}:1 (< $min)" else null
            }
        }
        assertTrue("Contrast failures:\n" + failures.joinToString("\n"), failures.isEmpty())
    }

    companion object {
        private fun channel(c: Float): Double {
            val v = c.toDouble()
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }

        /** WCAG relative luminance of an opaque sRGB colour. */
        fun luminance(color: Color): Double {
            require(color.alpha == 1f) { "Contrast is only defined for opaque colours: $color" }
            return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
        }

        fun contrast(a: Color, b: Color): Double {
            val la = luminance(a)
            val lb = luminance(b)
            return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
        }
    }
}
