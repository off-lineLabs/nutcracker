package com.offlinelabs.nutcracker.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Pill
import com.offlinelabs.nutcracker.data.model.PillCheckIn
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.supplements.SupplementIcons
import com.offlinelabs.nutcracker.ui.components.supplements.SupplementLogic
import java.time.format.DateTimeFormatter

private val TileShape = RoundedCornerShape(12.dp)
private val TileMinHeight = 56.dp
private val TileIconSize = 20.dp
private val EditTargetSize = 32.dp
/** Size of the taken / reminder time under the name (S-051: at least 12 sp). */
private val TimeFontSize = 12.sp
private val NameFontSize = 13.sp
private val AlarmIconSize = 16.dp

/**
 * A supplement tile: icon, full name (up to two lines), and the taken time or the reminder time.
 * Tap toggles taken; a small edit button in the corner (and a long press) edits. Taken tiles are
 * filled with the gold container and show a check, so the state isn't colour only.
 * The caller gives it the width and height ([androidx.compose.foundation.layout.RowScope.weight] and
 * `fillMaxHeight`), so tiles in a row are equally tall. With [reserveTimeLine] (another tile of
 * the row shows a time) a tile without one keeps that line empty, so icons and names line up.
 */
@Composable
fun PillTracker(
    pill: Pill,
    pillCheckIn: PillCheckIn?,
    onPillToggle: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    reserveTimeLine: Boolean = false
) {
    val colors = FormDefaults.colors()
    val scheme = MaterialTheme.colorScheme
    val taken = pillCheckIn != null
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val contentColor = if (taken) scheme.onTertiaryContainer else colors.content
    val secondaryColor = if (taken) scheme.onTertiaryContainer else colors.contentSecondary
    val toggleLabel = stringResource(R.string.supplement_tile_toggle_action)
    val editLabel = stringResource(R.string.supplement_tile_edit_action)
    val editDescription = stringResource(R.string.supplement_edit_named, pill.name)
    val takenText = stringResource(R.string.supplement_taken)
    val reminderText = pill.reminderMinutes?.let { SupplementLogic.formatMinutes(it, is24Hour) }
    val reminderDescription = reminderText?.let { stringResource(R.string.supplement_reminder_at, it) }
    val icon = SupplementIcons.forKey(pill.iconKey)
    val takenPattern = if (is24Hour) "HH:mm" else "h:mm a"

    Box(modifier = modifier.heightIn(min = TileMinHeight)) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .semantics(mergeDescendants = true) {
                    if (taken) stateDescription = takenText
                },
            shape = TileShape,
            color = if (taken) scheme.tertiaryContainer else colors.section,
            contentColor = contentColor,
            border = if (taken) null else BorderStroke(1.dp, colors.fieldBorder)
        ) {
            Box(
                modifier = Modifier
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = toggleLabel,
                        onClick = onPillToggle,
                        onLongClickLabel = editLabel,
                        onLongClick = onLongPress
                    )
                    .padding(horizontal = 4.dp, vertical = 6.dp)
            ) {
                // From the top, so icons and names line up across a row whatever the name's length
                Column(
                    modifier = Modifier.align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Top
                ) {
                    Icon(
                        imageVector = icon.imageVector,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(TileIconSize)
                    )
                    Spacer(Modifier.size(2.dp))
                    Text(
                        text = pill.name,
                        fontSize = NameFontSize,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (pillCheckIn != null) {
                        Text(
                            text = pillCheckIn.timestamp.format(DateTimeFormatter.ofPattern(takenPattern)),
                            fontSize = TimeFontSize,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = secondaryColor
                        )
                    } else if (reminderText != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.semantics { contentDescription = reminderDescription.orEmpty() }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Alarm,
                                contentDescription = null,
                                tint = secondaryColor,
                                modifier = Modifier.size(AlarmIconSize)
                            )
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = reminderText,
                                fontSize = TimeFontSize,
                                lineHeight = 16.sp,
                                color = secondaryColor,
                                modifier = Modifier.clearAndSetSemantics { }
                            )
                        }
                    } else if (reserveTimeLine) {
                        // Same height as a time line, empty
                        Text(
                            text = " ",
                            fontSize = TimeFontSize,
                            lineHeight = 16.sp,
                            modifier = Modifier.clearAndSetSemantics { }
                        )
                    }
                }
                if (taken) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .size(16.dp)
                    )
                }
            }
        }
        // Visible edit affordance, outside the tile's merged semantics so it is its own button
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(EditTargetSize)
                .clickable(role = Role.Button, onClick = onLongPress)
                .semantics { contentDescription = editDescription },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = null,
                tint = secondaryColor,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** The last tile of the grid: adds a supplement. Same look as an untaken tile. */
@Composable
fun AddPillTile(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = FormDefaults.colors()
    Surface(
        modifier = modifier.heightIn(min = TileMinHeight),
        shape = TileShape,
        color = androidx.compose.ui.graphics.Color.Transparent,
        contentColor = colors.contentSecondary,
        border = BorderStroke(1.dp, colors.fieldBorder)
    ) {
        Box(
            modifier = Modifier.combinedClickable(
                role = Role.Button,
                onClick = onClick
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = stringResource(R.string.add_pill),
                tint = colors.contentSecondary,
                modifier = Modifier.size(TileIconSize)
            )
        }
    }
}
