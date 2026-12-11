package com.offlinelabs.nutcracker.ui.components.gym

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Gym

/**
 * Gym selector at the top of the Exercise tab, drawn as an outlined chip with a caret: it shows the
 * selected gym's name and optional unit, or "All gyms" when [selectedGym] is null.
 * The menu lists "All gyms", each gym of [gyms], then "Add gym…" and "Manage gyms…".
 */
@Composable
fun GymDropdown(
    selectedGym: Gym?,
    gyms: List<Gym>,
    onSelectAll: () -> Unit,
    onSelectGym: (Long) -> Unit,
    onAddGym: () -> Unit,
    onManageGyms: () -> Unit,
    modifier: Modifier = Modifier,
    /** Stretch the chip over the width it's given (caret at the end), e.g. beside the Routines button. */
    fillWidth: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    val clickLabel = stringResource(R.string.gym_dropdown_click_label)
    Box(modifier = modifier) {
        // Looks like a chip (outline, caret) so it reads as tappable rather than as a heading (S-084)
        val chipShape = MaterialTheme.shapes.small
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .clip(chipShape)
                .border(1.dp, MaterialTheme.colorScheme.outline, chipShape)
                .clickable(onClickLabel = clickLabel, role = Role.Button) { expanded = true }
                .heightIn(min = 48.dp)
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val unit = selectedGym?.unit
            Row(
                modifier = if (fillWidth) Modifier.weight(1f) else Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically
            ) {
            Text(
                text = selectedGym?.name ?: stringResource(R.string.gym_all_gyms),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!unit.isNullOrBlank()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 6.dp).weight(1f, fill = false)
                )
            }
            }
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 200.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = MaterialTheme.shapes.medium
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.gym_all_gyms),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                trailingIcon = { if (selectedGym == null) SelectedCheck() },
                onClick = {
                    expanded = false
                    onSelectAll()
                }
            )
            gyms.forEach { gym ->
                DropdownMenuItem(
                    text = {
                        GymNameText(
                            name = gym.name,
                            unit = gym.unit,
                            nameStyle = MaterialTheme.typography.bodyLarge,
                            unitStyle = MaterialTheme.typography.bodySmall
                        )
                    },
                    trailingIcon = { if (gym.id == selectedGym?.id) SelectedCheck() },
                    onClick = {
                        expanded = false
                        onSelectGym(gym.id)
                    }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.gym_menu_add), maxLines = 2) },
                onClick = {
                    expanded = false
                    onAddGym()
                }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.gym_menu_manage), maxLines = 2) },
                onClick = {
                    expanded = false
                    onManageGyms()
                }
            )
        }
    }
}

@Composable
private fun SelectedCheck() {
    Icon(
        imageVector = Icons.Filled.Check,
        contentDescription = stringResource(R.string.gym_selected),
        // primary is navy on the dark menu surface; onSurface reads in both themes
        tint = MaterialTheme.colorScheme.onSurface
    )
}

/** Gym name with the unit (if any) on a smaller second line. Text is shown as typed. */
@Composable
fun GymNameText(
    name: String,
    unit: String?,
    nameStyle: androidx.compose.ui.text.TextStyle,
    unitStyle: androidx.compose.ui.text.TextStyle,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.Center) {
        Text(
            text = name,
            style = nameStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!unit.isNullOrBlank()) {
            Text(
                text = unit,
                style = unitStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
