package com.offlinelabs.nutcracker.ui.components.lists

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.offlinelabs.nutcracker.ui.theme.appBackgroundColor
import com.offlinelabs.nutcracker.ui.theme.appSurfaceVariantColor
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.MenuField
import com.offlinelabs.nutcracker.ui.components.SectionHeader
import com.offlinelabs.nutcracker.data.ExerciseGrouping
import com.offlinelabs.nutcracker.data.GroupTitle
import com.offlinelabs.nutcracker.data.ListSort
import com.offlinelabs.nutcracker.data.MealGrouping
import com.offlinelabs.nutcracker.data.gymLabel
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.ui.components.muscleLabel
import com.offlinelabs.nutcracker.ui.components.mealcategory.mealCategoryLabel

@Composable
fun sortLabel(sort: ListSort): String = stringResource(
    when (sort) {
        ListSort.CUSTOM -> R.string.sort_custom
        ListSort.ALPHABETICAL -> R.string.sort_alphabetical
        ListSort.ADDED_DATE -> R.string.sort_added_date
        ListSort.LAST_CHECKED_IN -> R.string.sort_last_checked_in
    }
)

@Composable
fun mealGroupingLabel(grouping: MealGrouping): String = stringResource(
    when (grouping) {
        MealGrouping.NONE -> R.string.group_none
        MealGrouping.MEAL_TYPE -> R.string.group_meal_type
        MealGrouping.NOVA -> R.string.group_nova
    }
)

@Composable
fun exerciseGroupingLabel(grouping: ExerciseGrouping): String = stringResource(
    when (grouping) {
        ExerciseGrouping.NONE -> R.string.group_none
        ExerciseGrouping.GYM -> R.string.group_gym
        ExerciseGrouping.ROUTINE -> R.string.group_routine
        ExerciseGrouping.MUSCLE -> R.string.group_muscle
        ExerciseGrouping.TYPE -> R.string.group_exercise_type
    }
)

@Composable
fun groupTitleText(title: GroupTitle): String = when (title) {
    is GroupTitle.MealType -> mealCategoryLabel(title.name, title.defaultKey)
    GroupTitle.NoMealType -> stringResource(R.string.group_no_meal_type)
    is GroupTitle.Nova -> stringResource(R.string.group_nova_number, title.group)
    GroupTitle.NoNova -> stringResource(R.string.group_no_nova)
    is GroupTitle.GymName -> gymLabel(title.name, title.unit)
    GroupTitle.Shared -> stringResource(R.string.gym_shared_section)
    is GroupTitle.RoutineName -> title.gym?.let { stringResource(R.string.pair_dot_format, title.name, gymLabel(it.name, it.unit)) } ?: title.name
    GroupTitle.NoRoutine -> stringResource(R.string.group_no_routine)
    is GroupTitle.Muscle -> muscleLabel(title.muscle)
    GroupTitle.NoMuscle -> stringResource(R.string.group_no_muscle)
    is GroupTitle.Type -> stringResource(
        when (title.type) {
            ExerciseType.STRENGTH -> R.string.strength
            ExerciseType.CARDIO -> R.string.cardio
            ExerciseType.BODYWEIGHT -> R.string.bodyweight
        }
    )
}

/**
 * One row: Sort and Group (hidden when [groupings] has a single entry), each a [MenuField] showing
 * the current choice. For sorts with a direction, a 48 dp button between them flips it.
 */
@Composable
fun <G> ListArrangementBar(
    sort: ListSort,
    descending: Boolean,
    onSortChange: (ListSort) -> Unit,
    onDescendingChange: (Boolean) -> Unit,
    grouping: G,
    groupings: List<G>,
    groupingLabel: @Composable (G) -> String,
    onGroupingChange: (G) -> Unit,
    modifier: Modifier = Modifier
) {
    // Each field gets width in proportion to what it shows (its text plus the field's padding and
    // arrow), so a short choice doesn't take room a long one needs
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val valueStyle = MaterialTheme.typography.bodyMedium
    val density = androidx.compose.ui.platform.LocalDensity.current
    val sortText = sortLabel(sort)
    val groupText = groupingLabel(grouping)
    val sortWeight = remember(sortText, groupText, valueStyle, density) {
        val chrome = with(density) { 64.dp.toPx() }
        val sortNeed = measurer.measure(sortText, valueStyle).size.width + chrome
        val groupNeed = measurer.measure(groupText, valueStyle).size.width + chrome
        (sortNeed / groupNeed).coerceIn(0.6f, 1.8f)
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MenuField(
            label = stringResource(R.string.sort_label),
            options = ListSort.entries,
            selected = sort,
            optionLabel = { sortLabel(it) },
            onSelect = onSortChange,
            modifier = Modifier.weight(if (groupings.size > 1) sortWeight else 1f)
        )
        if (sort.hasDirection) {
            IconButton(onClick = { onDescendingChange(!descending) }) {
                Icon(
                    imageVector = if (descending) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                    contentDescription = stringResource(
                        if (descending) R.string.sort_descending else R.string.sort_ascending
                    ),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (groupings.size > 1) {
            MenuField(
                label = stringResource(R.string.group_label),
                options = groupings,
                selected = grouping,
                optionLabel = groupingLabel,
                onSelect = onGroupingChange,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Title above a group of list items: the shared [SectionHeader]. */
@Composable
fun ListGroupHeader(text: String, modifier: Modifier = Modifier) {
    SectionHeader(text = text, modifier = modifier.padding(top = 6.dp, start = 4.dp))
}

/** Where the page's vertical gradient sits in the window, so a sticky heading can repaint its slice. */
@Stable
class PageGradient {
    var top by mutableFloatStateOf(0f)
    var height by mutableFloatStateOf(0f)
}

val LocalPageGradient = staticCompositionLocalOf<PageGradient?> { null }

private val GroupGap = 12.dp
private val GroupHeaderPadding = 6.dp

/** Height of a stuck [stickyGroupHeader] with a one-line title (e.g. to start auto-scroll below it). */
@Composable
fun stickyGroupHeaderHeight(): Dp = with(LocalDensity.current) {
    MaterialTheme.typography.titleSmall.lineHeight.toDp()
} + GroupHeaderPadding * 2

/**
 * A group's [ListGroupHeader] that stays at the top of the list while its group scrolls, until the
 * next one pushes it away. The space above it is an item of its own, so only the title sticks.
 */
fun LazyListScope.stickyGroupHeader(key: String, title: @Composable () -> String) {
    item(key = "${key}_gap") { Spacer(Modifier.height(GroupGap)) }
    stickyHeader(key = key) { StickyGroupHeader(title()) }
}

/**
 * Opaque, so rows can't show through: it paints the part of the page gradient behind it, which
 * looks like no background at all. It also takes the taps, so none reach a row underneath.
 */
@Composable
private fun StickyGroupHeader(text: String) {
    val page = LocalPageGradient.current
    val colors = listOf(appBackgroundColor(), appSurfaceVariantColor())
    // Read only while drawing: scrolling redraws the heading without recomposing it
    var top by remember { mutableFloatStateOf(0f) }
    Box(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { top = it.positionInWindow().y }
            .drawBehind {
                if (page == null || page.height <= 0f) {
                    drawRect(colors.first())
                } else {
                    val start = page.top - top
                    drawRect(Brush.verticalGradient(colors, startY = start, endY = start + page.height))
                }
            }
            .pointerInput(Unit) { detectTapGestures() }
    ) {
        ListGroupHeader(text, Modifier.listSidePadding().padding(bottom = GroupHeaderPadding))
    }
}
