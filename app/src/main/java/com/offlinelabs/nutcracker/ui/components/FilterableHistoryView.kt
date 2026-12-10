package com.offlinelabs.nutcracker.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.R
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.data.dao.DailyNutritionEntry
import com.offlinelabs.nutcracker.data.dao.DailyExerciseEntry
import com.offlinelabs.nutcracker.ui.components.items.CheckInItem
import com.offlinelabs.nutcracker.ui.components.items.ExerciseItem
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
    exerciseSets: Map<Long, List<com.offlinelabs.nutcracker.data.model.ExerciseSet>> = emptyMap()
) {
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    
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
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            HistoryFilterChip(
                text = stringResource(R.string.exercises),
                isSelected = selectedFilter == HistoryFilter.EXERCISES,
                onClick = { selectedFilter = HistoryFilter.EXERCISES },
                painter = painterResource(R.drawable.ic_sprint)
            )
            HistoryFilterChip(
                text = stringResource(R.string.all),
                isSelected = selectedFilter == HistoryFilter.ALL,
                onClick = { selectedFilter = HistoryFilter.ALL }
            )
            HistoryFilterChip(
                text = stringResource(R.string.meals),
                isSelected = selectedFilter == HistoryFilter.MEALS,
                onClick = { selectedFilter = HistoryFilter.MEALS },
                icon = Icons.Filled.Restaurant
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Content based on filter
        if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (selectedFilter) {
                        HistoryFilter.ALL -> stringResource(R.string.no_activities_today)
                        HistoryFilter.MEALS -> stringResource(R.string.no_meals_today)
                        HistoryFilter.EXERCISES -> stringResource(R.string.no_exercises_today)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Column {
                filteredItems.take(30).forEach { item ->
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
            }
        }
    }
}

@Composable
private fun HistoryFilterChip(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    painter: Painter? = null
) {
    FilterChip(
        selected = isSelected,
        onClick = onClick,
        modifier = modifier,
        label = { Text(text = text, maxLines = 1) },
        leadingIcon = if (icon == null && painter == null) null else {
            {
                icon?.let { Icon(imageVector = it, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                painter?.let { Icon(painter = it, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
            }
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}
