package com.offlinelabs.nutcracker.ui.components.items

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.ui.theme.AppTheme
import com.offlinelabs.nutcracker.ui.theme.goldTextColor
import com.offlinelabs.nutcracker.ui.theme.redTextColor

/** Alpha of the tint behind a history row's glyph (S-085). */
private const val TONAL_ALPHA = 0.16f

/** A 40 dp tonal circle with one glyph: the icon of a history row (S-085). */
@Composable
private fun TonalIconCircle(icon: ImageVector, fill: Color, glyph: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(fill.copy(alpha = TONAL_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = glyph, modifier = Modifier.size(22.dp))
    }
}

/** The meal rows' icon: a gold-tinted circle with the restaurant glyph. */
@Composable
fun MealRowIcon(icon: ImageVector, modifier: Modifier = Modifier) =
    TonalIconCircle(icon, AppTheme.extendedColors.mealFill, goldTextColor(), modifier)

/** The exercise rows' icon: a red-tinted circle with the glyph of the exercise type. */
@Composable
fun ExerciseRowIcon(icon: ImageVector, modifier: Modifier = Modifier) =
    TonalIconCircle(icon, AppTheme.extendedColors.exerciseFill, redTextColor(), modifier)
