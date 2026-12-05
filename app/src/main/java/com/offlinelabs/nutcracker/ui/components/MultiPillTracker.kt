package com.offlinelabs.nutcracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Pill
import com.offlinelabs.nutcracker.data.model.PillCheckIn
import com.offlinelabs.nutcracker.ui.components.supplements.SupplementLogic
import com.offlinelabs.nutcracker.ui.theme.appTextPrimaryColor

private val TileSpacing = 8.dp

/** One cell of the tile grid: a supplement or the trailing "add" tile. */
private sealed interface TileItem {
    data class PillItem(val pill: Pill) : TileItem
    data object Add : TileItem
}

/**
 * The supplements section: a title and a wrapping grid of tiles (no lazy grid, as Home scrolls),
 * with the add tile last. The number of columns follows the available width.
 */
@Composable
fun MultiPillTracker(
    pills: List<Pill>,
    pillCheckIns: Map<Long, PillCheckIn>,
    onPillToggle: (Long) -> Unit,
    onPillLongPress: (Pill) -> Unit,
    onAddPill: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.supplement_tracker),
            style = MaterialTheme.typography.titleMedium,
            color = appTextPrimaryColor(),
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val columns = SupplementLogic.columnCount(maxWidth.value)
            val items: List<TileItem> = pills.map { TileItem.PillItem(it) } + TileItem.Add
            val rows = SupplementLogic.chunkRows(items, columns)
            Column(verticalArrangement = Arrangement.spacedBy(TileSpacing)) {
                rows.forEach { rowItems ->
                    // Equal tile heights within a row: the row is as tall as its tallest tile
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(TileSpacing)
                    ) {
                        // If one tile shows a time, the others keep its line empty so icons and names line up
                        val rowHasTime = rowItems.any { item ->
                            item is TileItem.PillItem &&
                                (pillCheckIns[item.pill.id] != null || item.pill.reminderMinutes != null)
                        }
                        rowItems.forEach { item ->
                            val tileModifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                            when (item) {
                                is TileItem.PillItem -> PillTracker(
                                    pill = item.pill,
                                    pillCheckIn = pillCheckIns[item.pill.id],
                                    onPillToggle = { onPillToggle(item.pill.id) },
                                    onLongPress = { onPillLongPress(item.pill) },
                                    reserveTimeLine = rowHasTime,
                                    modifier = tileModifier
                                )
                                TileItem.Add -> AddPillTile(onClick = onAddPill, modifier = tileModifier)
                            }
                        }
                        // Keep the last row's tiles the same width as the others
                        repeat(columns - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
