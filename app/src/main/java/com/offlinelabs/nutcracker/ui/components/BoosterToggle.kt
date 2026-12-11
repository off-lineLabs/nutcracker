package com.offlinelabs.nutcracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.theme.appTextSecondaryColor

/**
 * A calorie booster switch on Home (exercise, TEF). On is a filled circle with a check badge, off
 * an outlined circle, so the state doesn't depend on colour; the whole control is one switch for
 * TalkBack, named by [label] with an On/Off state. Below it, the kcal the booster adds.
 */
@Composable
internal fun BoosterToggle(
    isEnabled: Boolean,
    onToggle: () -> Unit,
    label: String,
    fillColor: Color,
    onFillColor: Color,
    textColor: Color,
    calories: Double,
    modifier: Modifier = Modifier,
    icon: @Composable (tint: Color) -> Unit
) {
    val stateText = stringResource(if (isEnabled) R.string.toggle_state_on else R.string.toggle_state_off)
    val scheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .toggleable(value = isEnabled, role = Role.Switch, onValueChange = { onToggle() })
            .semantics {
                contentDescription = label
                stateDescription = stateText
            }
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .then(
                    if (isEnabled) Modifier.background(fillColor)
                    else Modifier.border(BorderStroke(2.dp, scheme.outline), CircleShape)
                ),
            contentAlignment = Alignment.Center
        ) {
            icon(if (isEnabled) onFillColor else appTextSecondaryColor())
            if (isEnabled) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = onFillColor,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 3.dp)
                        .size(12.dp)
                )
            }
        }

        // Always reserve space for the kcal so nothing shifts when it appears
        Box(
            // Wide enough for "+1250 kcal" (and "+355 kcal" at 1.3x font) with room for the clip's corners; at most 84 dp so it
            // never reaches the ring on a 360 dp screen (longer text wraps to a second line)
            modifier = Modifier
                .heightIn(min = 24.dp)
                .widthIn(min = 48.dp, max = 84.dp)
                .padding(horizontal = 6.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            if (calories != 0.0) {
                Text(
                    text = stringResource(
                        R.string.kcal_value_format,
                        "${if (calories >= 0) "+" else ""}${calories.toInt()}"
                    ),
                    fontSize = 12.sp,
                    lineHeight = 14.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isEnabled) textColor else appTextSecondaryColor()
                )
            }
        }
    }
}
