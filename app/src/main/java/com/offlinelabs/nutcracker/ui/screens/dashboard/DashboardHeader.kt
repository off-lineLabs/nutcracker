package com.offlinelabs.nutcracker.ui.screens.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.theme.appTextPrimaryColor
import com.offlinelabs.nutcracker.ui.theme.appTextSecondaryColor
import java.time.LocalDate

/**
 * Reports this element's centre and size (grown by [padding] on each side) to the tutorial under
 * [id], so its spotlight can frame it.
 */
@Composable
internal fun Modifier.tutorialTarget(
    id: String,
    padding: Dp,
    register: (String, Offset, Size) -> Unit
): Modifier {
    val paddingPx = with(LocalDensity.current) { padding.toPx() }
    return onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        register(id, bounds.center, Size(bounds.width + paddingPx * 2, bounds.height + paddingPx * 2))
    }
}

/** Size of a header touch target (S-031). */
private val HeaderTarget = 48.dp

/**
 * True when the date switcher doesn't fit between the icon groups on one row, so the header stacks
 * into two (icons, then the date). Seven 48 dp targets (five icons, two arrows), 16 dp of side
 * padding and a 24 dp margin are taken off [widthDp]; the date needs about 84 dp at 16 sp,
 * growing with [fontScale].
 */
internal fun headerNeedsTwoRows(widthDp: Float, fontScale: Float): Boolean {
    val free = widthDp - 7 * 48f - 16f - 24f
    return free < 84f * fontScale
}

/**
 * The dashboard's top bar: help and calendar, "back to today", the day with arrows, settings and
 * analytics. On phones it stacks into two rows and "back to today" sits in the middle of the
 * icon row; on wide screens it follows the calendar icon.
 */
@Composable
internal fun DashboardHeader(
    selectedDate: LocalDate,
    onSelectedDateChange: (LocalDate) -> Unit,
    onOpenCalendar: () -> Unit,
    onNavigateToHelp: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    registerElementCoordinates: (String, Offset, Size) -> Unit,
    modifier: Modifier = Modifier
) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(modifier = modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
        val twoRows = headerNeedsTwoRows(maxWidth.value, fontScale)
        val leftIcons: @Composable () -> Unit = {
            Row {
                HeaderIcon(Icons.AutoMirrored.Filled.Help, stringResource(R.string.help), onNavigateToHelp)
                HeaderIcon(
                    Icons.Filled.DateRange, stringResource(R.string.select_date), onOpenCalendar,
                    Modifier.tutorialTarget("calendar_icon", 8.dp, registerElementCoordinates)
                )
            }
        }
        val isToday = selectedDate == LocalDate.now()
        // Greyed out (disabled) while today is already shown
        val todayButton: @Composable () -> Unit = {
            HeaderIcon(
                Icons.Filled.History, stringResource(R.string.go_to_today),
                onClick = { onSelectedDateChange(LocalDate.now()) },
                enabled = !isToday
            )
        }
        val rightIcons: @Composable () -> Unit = {
            Row {
                HeaderIcon(
                    Icons.Filled.Settings, stringResource(R.string.settings_icon_description), onNavigateToSettings,
                    Modifier.tutorialTarget("settings_icon", 8.dp, registerElementCoordinates)
                )
                HeaderIcon(
                    Icons.Filled.BarChart, stringResource(R.string.progress_details), onNavigateToAnalytics,
                    Modifier.tutorialTarget("analytics_icon", 8.dp, registerElementCoordinates)
                )
            }
        }
        if (twoRows) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    leftIcons()
                    todayButton()
                    rightIcons()
                }
                DateSwitcher(selectedDate, onSelectedDateChange, onOpenCalendar)
            }
        } else {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                leftIcons()
                todayButton()
                DateSwitcher(selectedDate, onSelectedDateChange, onOpenCalendar, Modifier.weight(1f))
                rightIcons()
            }
        }
    }
}

/** Previous-day arrow, the date (opens the calendar, like the calendar icon) and next-day arrow. */
@Composable
private fun DateSwitcher(
    selectedDate: LocalDate,
    onSelectedDateChange: (LocalDate) -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        DayArrow(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_day)) {
            onSelectedDateChange(selectedDate.minusDays(1))
        }
        val dateText = if (selectedDate == LocalDate.now()) {
            stringResource(R.string.today)
        } else {
            selectedDate.format(
                java.time.format.DateTimeFormatter
                    .ofLocalizedDate(java.time.format.FormatStyle.SHORT)
                    .withLocale(java.util.Locale.getDefault())
            )
        }
        Box(
            modifier = Modifier
                .weight(1f, fill = false)
                .widthIn(min = 64.dp)
                .heightIn(min = HeaderTarget)
                .clickable(
                    onClickLabel = stringResource(R.string.select_date),
                    role = Role.Button,
                    onClick = onOpenCalendar
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = dateText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = appTextPrimaryColor(),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
        DayArrow(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_day)) {
            onSelectedDateChange(selectedDate.plusDays(1))
        }
    }
}

@Composable
private fun HeaderIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    IconButton(onClick = onClick, enabled = enabled, modifier = modifier.size(HeaderTarget)) {
        Icon(
            icon,
            contentDescription = description,
            tint = appTextSecondaryColor().copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun DayArrow(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(HeaderTarget)) {
        Icon(icon, contentDescription = description, tint = appTextSecondaryColor(), modifier = Modifier.size(24.dp))
    }
}
