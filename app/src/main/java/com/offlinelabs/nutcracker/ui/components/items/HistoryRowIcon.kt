package com.offlinelabs.nutcracker.ui.components.items

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.data.model.ExerciseType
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

/** The one glyph per exercise type, used everywhere an exercise has no photo (running person for cardio). */
fun exerciseTypeIcon(type: ExerciseType): ImageVector = when (type) {
    ExerciseType.CARDIO -> Icons.AutoMirrored.Rounded.DirectionsRun
    ExerciseType.BODYWEIGHT -> Icons.Rounded.SportsGymnastics
    ExerciseType.STRENGTH -> Icons.Rounded.FitnessCenter
}

/**
 * Stand-in for a missing exercise photo: a flat red-tinted rounded square the size of the photos,
 * with the exercise type's glyph, so the column lines up with photo rows.
 */
@Composable
fun ExerciseTypeTile(type: ExerciseType, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(8.dp))
            .background(AppTheme.extendedColors.exerciseFill.copy(alpha = TONAL_ALPHA)),
        contentAlignment = Alignment.Center
    ) {
        Icon(exerciseTypeIcon(type), contentDescription = null, tint = redTextColor(), modifier = Modifier.size(size * 0.55f))
    }
}
