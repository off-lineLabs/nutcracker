package com.offlinelabs.nutcracker.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.theme.AppTheme
import com.offlinelabs.nutcracker.ui.theme.goldTextColor

/** Switch for the thermic effect of food (TEF) bonus calories; gold when on. */
@Composable
fun TEFToggle(
    isEnabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    tefCalories: Double = 0.0
) {
    val extended = AppTheme.extendedColors
    BoosterToggle(
        isEnabled = isEnabled,
        onToggle = onToggle,
        label = stringResource(R.string.tef_bonus_toggle),
        fillColor = extended.mealFill,
        onFillColor = extended.onMealFill,
        textColor = goldTextColor(),
        calories = tefCalories,
        modifier = modifier
    ) { tint ->
        Icon(
            imageVector = if (isEnabled) Icons.Filled.LocalFireDepartment else Icons.Outlined.LocalFireDepartment,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
    }
}
