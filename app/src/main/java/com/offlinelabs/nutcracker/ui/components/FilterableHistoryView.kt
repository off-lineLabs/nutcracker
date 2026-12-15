package com.offlinelabs.nutcracker.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextAlign
import com.offlinelabs.nutcracker.ui.theme.fabExerciseColor
import com.offlinelabs.nutcracker.ui.theme.fabMealColor
import com.offlinelabs.nutcracker.ui.theme.onTabPillColor
import com.offlinelabs.nutcracker.ui.theme.tabHomeColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.R
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.data.dao.DailyNutritionEntry
import com.offlinelabs.nutcracker.data.dao.DailyExerciseEntry
import com.offlinelabs.nutcracker.ui.components.items.CheckInItem
import com.offlinelabs.nutcracker.ui.components.items.ExerciseItem
import com.offlinelabs.nutcracker.ui.components.items.HistoryRowTextInset
import com.offlinelabs.nutcracker.data.gymLabel
import com.offlinelabs.nutcracker.ui.theme.appTextSecondaryColor
import java.text.SimpleDateFormat
import java.util.*

// Sealed class to represent unified history items
sealed class HistoryItem {
    data class MealItem(val entry: DailyNutritionEntry) : HistoryItem()
    data class ExerciseItem(val entry: DailyExerciseEntry) : HistoryItem()
    
    val timestamp: String
        get() = when (this) {
            is MealItem -> entry.checkInDateTime
            is ExerciseItem -> entry.logDateTime
        }
}

enum class HistoryFilter {
    ALL, MEALS, EXERCISES
}

@Composable
fun FilterableHistoryView(
    mealEntries: List<DailyNutritionEntry>,
    exerciseEntries: List<DailyExerciseEntry>,
    onDeleteMeal: (DailyNutritionEntry) -> Unit,
    onDeleteExercise: (DailyExerciseEntry) -> Unit,
    onEditMeal: (DailyNutritionEntry) -> Unit,
    onEditExercise: (DailyExerciseEntry) -> Unit,
    /** Sets of the exercise check-ins by check-in id (varied sets are listed one by one). */
    exerciseSets: Map<Long, List<com.offlinelabs.nutcracker.data.model.ExerciseSet>> = emptyMap(),
    /** Whether the day shown is today (the empty state says "today" only then). */
    isToday: Boolean = true
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    
    // Convert to unified history items and sort by timestamp
    val allHistoryItems = remember(mealEntries, exerciseEntries) {
        val items = mutableListOf<HistoryItem>()
        items.addAll(mealEntries.map { HistoryItem.MealItem(it) })
        items.addAll(exerciseEntries.map { HistoryItem.ExerciseItem(it) })
        
        // Sort by timestamp (most recent first)
        items.sortedByDescending { item ->
            try {
                val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
                formatter.parse(item.timestamp)?.time ?: 0L
            } catch (e: Exception) {
                0L
            }
        }
    }
    
    // Filter items based on selected filter
    val filteredItems = remember(allHistoryItems, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> allHistoryItems
            HistoryFilter.MEALS -> allHistoryItems.filterIsInstance<HistoryItem.MealItem>()
            HistoryFilter.EXERCISES -> allHistoryItems.filterIsInstance<HistoryItem.ExerciseItem>()
        }
    }
    
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        // Filter chips: labelled, with a selected state (S-049)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Same order as the bottom bar: Food, Home, Exercise
            HistoryFilterChip(
                text = stringResource(R.string.meals),
                isSelected = selectedFilter == HistoryFilter.MEALS,
                onClick = { selectedFilter = HistoryFilter.MEALS },
                accent = fabMealColor(),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                icon = Icons.Filled.Restaurant
            )
            HistoryFilterChip(
                text = stringResource(R.string.all),
                isSelected = selectedFilter == HistoryFilter.ALL,
                onClick = { selectedFilter = HistoryFilter.ALL },
                accent = tabHomeColor(),
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            HistoryFilterChip(
                text = stringResource(R.string.exercises),
                isSelected = selectedFilter == HistoryFilter.EXERCISES,
                onClick = { selectedFilter = HistoryFilter.EXERCISES },
                accent = fabExerciseColor(),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                painter = painterResource(R.drawable.ic_sprint)
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Content based on filter
        if (filteredItems.isEmpty()) {
            EmptyState(
                icon = when (selectedFilter) {
                    HistoryFilter.ALL -> Icons.Rounded.History
                    HistoryFilter.MEALS -> Icons.Filled.Restaurant
                    HistoryFilter.EXERCISES -> Icons.Rounded.FitnessCenter
                },
                title = stringResource(if (isToday) R.string.history_empty_title_today else R.string.history_empty_title_day),
                message = stringResource(
                    when (selectedFilter) {
                        HistoryFilter.ALL -> R.string.history_empty_all
                        HistoryFilter.MEALS -> R.string.history_empty_meals
                        HistoryFilter.EXERCISES -> R.string.history_empty_exercises
                    }
                )
            )
        } else {
            Column {
                val visibleItems = historyVisibleItems(filteredItems, showAll)
                val gymLabels = gymRunLabels(visibleItems)
                visibleItems.forEachIndexed { index, item ->
                    gymLabels[index]?.let { (gymName, gymUnit) ->
                        Text(
                            text = gymLabel(gymName, gymUnit),
                            style = MaterialTheme.typography.labelMedium,
                            color = appTextSecondaryColor(),
                            modifier = Modifier
                                .padding(start = HistoryRowTextInset, top = 4.dp)
                        )
                    }
                    when (item) {
                        is HistoryItem.MealItem -> {
                            CheckInItem(
                                checkIn = item.entry,
                                onEdit = { onEditMeal(item.entry) }
                            )
                        }
                        is HistoryItem.ExerciseItem -> {
                            ExerciseItem(
                                exerciseEntry = item.entry,
                                onEdit = { onEditExercise(item.entry) },
                                sets = exerciseSets[item.entry.logId].orEmpty()
                            )
                        }
                    }
                }
                // Nothing is dropped silently: say that more exist and let the user show them
                if (!showAll && filteredItems.size > HISTORY_INITIAL_LIMIT) {
                    TextButton(
                        onClick = { showAll = true },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(stringResource(R.string.history_show_all, filteredItems.size))
                    }
                }
            }
        }
    }
}

/**
 * Gym labels for the list: the index of the first row of each run of consecutive exercises of the
 * same gym (name and unit) maps to that gym. Shared exercises (no gym) and meals break a run and get no label.
 */
internal fun gymRunLabels(items: List<HistoryItem>): Map<Int, Pair<String, String?>> {
    val labels = mutableMapOf<Int, Pair<String, String?>>()
    var current: Pair<String, String?>? = null
    items.forEachIndexed { index, item ->
        val entry = (item as? HistoryItem.ExerciseItem)?.entry
        val gym = entry?.gymName?.let { it to entry.gymUnit }
        if (gym != null && gym != current) labels[index] = gym
        current = gym
    }
    return labels
}

/** How many history rows are listed before "Show all N". */
internal const val HISTORY_INITIAL_LIMIT = 30

/** The rows to list: the first [limit] unless [showAll]. Nothing is dropped without a way to see it. */
internal fun <T> historyVisibleItems(items: List<T>, showAll: Boolean, limit: Int = HISTORY_INITIAL_LIMIT): List<T> =
    if (showAll || items.size <= limit) items else items.take(limit)

@Composable
private fun HistoryFilterChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    painter: Painter? = null
) {
    // Selected: the tab's pill colour. Unselected: a soft tint of it, so the link to the tab stays visible.
    val onSelected = onTabPillColor(accent)
    val onUnselected = MaterialTheme.colorScheme.onSurface
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        modifier = modifier,
        label = {
            Text(
                text = text,
                maxLines = 2,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        },
        leadingIcon = if (icon == null && painter == null) null else {
            {
                icon?.let { Icon(imageVector = it, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                painter?.let { Icon(painter = it, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            }
        },
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = isSelected,
            borderColor = accent,
            selectedBorderColor = accent
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = accent.copy(alpha = 0.16f),
            labelColor = onUnselected,
            iconColor = onUnselected,
            selectedContainerColor = accent,
            selectedLabelColor = onSelected,
            selectedLeadingIconColor = onSelected
        )
    )
}
