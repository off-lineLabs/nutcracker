package com.offlinelabs.nutcracker.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.theme.AppTheme
import com.offlinelabs.nutcracker.ui.theme.redTextColor

/** Switch for counting exercise calories in the day's budget; red when on. */
@Composable
fun ExerciseToggle(
    isEnabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    exerciseCalories: Double = 0.0
) {
    val extended = AppTheme.extendedColors
    BoosterToggle(
        isEnabled = isEnabled,
        onToggle = onToggle,
        label = stringResource(R.string.exercise_bonus_toggle),
        fillColor = extended.exerciseFill,
        onFillColor = extended.onExerciseFill,
        textColor = redTextColor(),
        calories = exerciseCalories,
        modifier = modifier
    ) { tint ->
        Icon(
            painter = painterResource(id = R.drawable.ic_arrow_shape_up_stack_24),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}
