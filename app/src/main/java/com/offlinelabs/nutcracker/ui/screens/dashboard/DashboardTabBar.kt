package com.offlinelabs.nutcracker.ui.screens.dashboard

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.theme.fabExerciseColor
import com.offlinelabs.nutcracker.ui.theme.fabMealColor
import com.offlinelabs.nutcracker.ui.theme.onTabPillColor
import com.offlinelabs.nutcracker.ui.theme.tabHomeColor

/** Pager pages of the dashboard, in swipe order. */
const val DASHBOARD_PAGE_FOOD = 0
const val DASHBOARD_PAGE_HOME = 1
const val DASHBOARD_PAGE_EXERCISE = 2

private val TabBarHeight = 56.dp
private val PillHorizontalPadding = 14.dp
private val IconLabelGap = 6.dp
private val IconSize = 24.dp

/**
 * Bottom tab bar: Food, Home, Exercise. Compact (56 dp plus the system inset) and icon-only;
 * the labels appear *beside* the icons only during the tutorial. Because they grow sideways
 * inside the fixed height, the page content never reflows. The selected item's pill is tinted with the former FAB
 * colours (gold / red) and a neutral grey for Home. A single pill is drawn behind the icons; it
 * follows [pagePosition] (pager page plus swipe fraction, read in the draw phase only) and blends
 * its colour between the neighbouring tabs.
 *
 * Each item always exposes its label as the accessible name, shown or not. The Food and Exercise
 * items register their coordinates under the tutorial's "food_tab" / "exercise_tab" keys (the
 * item cells keep a fixed size, so the bounds hold while the labels animate).
 */
@Composable
fun DashboardTabBar(
    selectedPage: Int,
    pagePosition: () -> Float,
    onSelectPage: (Int) -> Unit,
    tutorialActive: Boolean,
    registerElementCoordinates: (String, Offset, Size) -> Unit
) {
    val density = LocalDensity.current
    val context = LocalContext.current
    // "Remove animations": show and hide the labels without motion
    val animationsOn = remember(context) {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }

    // Icons only, except during the tutorial, which points at the tabs by name
    val showLabels = tutorialActive

    fun Modifier.trackForTutorial(key: String?): Modifier =
        if (key == null) this else this.onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInWindow()
            val padding = with(density) { 4.dp.toPx() }
            registerElementCoordinates(
                key,
                bounds.center,
                Size(bounds.width + padding * 2, bounds.height + padding * 2)
            )
        }

    val pillColors = listOf(fabMealColor(), tabHomeColor(), fabExerciseColor())
    // Measured pill size (icon + padding + label) of each item, read in the draw phase
    val pillWidths = remember { List(3) { mutableIntStateOf(0) } }
    val pillHeights = remember { List(3) { mutableIntStateOf(0) } }

    @Composable
    fun RowScope.TabItem(
        page: Int,
        icon: @Composable () -> Unit,
        labelRes: Int,
        pillColor: Color,
        tutorialKey: String?
    ) {
        val selected = selectedPage == page
        val label = stringResource(labelRes)
        TabBarItem(
            selected = selected,
            showLabel = showLabels,
            animate = animationsOn,
            label = label,
            icon = icon,
            pillColor = pillColor,
            onPillSizeChanged = { size ->
                pillWidths[page].intValue = size.width
                pillHeights[page].intValue = size.height
            },
            onClick = { onSelectPage(page) },
            modifier = Modifier.weight(1f).trackForTutorial(tutorialKey)
        )
    }

    Surface(
        color = NavigationBarDefaults.containerColor,
        tonalElevation = NavigationBarDefaults.Elevation
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .height(TabBarHeight)
                .drawBehind {
                    // "Remove animations": jump to the selected tab instead of following the pager
                    val position = if (animationsOn) {
                        pagePosition().coerceIn(0f, 2f)
                    } else {
                        selectedPage.toFloat()
                    }
                    val width = interpolateTabValue(
                        position, FloatArray(3) { pillWidths[it].intValue.toFloat() }
                    )
                    val height = interpolateTabValue(
                        position, FloatArray(3) { pillHeights[it].intValue.toFloat() }
                    )
                    if (width <= 0f || height <= 0f) return@drawBehind
                    val (lower, fraction) = tabSegment(position)
                    val color = lerp(pillColors[lower], pillColors[lower + 1], fraction)
                    val centerX = (position + 0.5f) * size.width / 3f
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(centerX - width / 2f, (size.height - height) / 2f),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(height / 2f, height / 2f)
                    )
                }
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabItem(
                page = DASHBOARD_PAGE_FOOD,
                icon = { Icon(Icons.Filled.Restaurant, contentDescription = null) },
                labelRes = R.string.tab_food,
                pillColor = fabMealColor(),
                tutorialKey = "food_tab"
            )
            TabItem(
                page = DASHBOARD_PAGE_HOME,
                icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                labelRes = R.string.tab_home,
                pillColor = tabHomeColor(),
                tutorialKey = null
            )
            TabItem(
                page = DASHBOARD_PAGE_EXERCISE,
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_sprint),
                        contentDescription = null,
                        modifier = Modifier.size(IconSize)
                    )
                },
                labelRes = R.string.tab_exercise,
                pillColor = fabExerciseColor(),
                tutorialKey = "exercise_tab"
            )
        }
    }
}

@Composable
private fun TabBarItem(
    selected: Boolean,
    showLabel: Boolean,
    animate: Boolean,
    label: String,
    icon: @Composable () -> Unit,
    pillColor: Color,
    onPillSizeChanged: (IntSize) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onPill = onTabPillColor(pillColor)
    val contentColor by animateColorAsState(
        targetValue = if (selected) onPill else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = if (animate) tween(200) else snap(),
        label = "tabContent"
    )
    val textMeasurer = rememberTextMeasurer()
    val baseStyle = MaterialTheme.typography.labelMedium
    val labelSpec: FiniteAnimationSpec<Float> = if (animate) tween(220) else snap()
    val sizeSpec: FiniteAnimationSpec<IntSize> = if (animate) tween(220) else snap()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            // The whole cell is the touch target (>= 48 dp tall and wide)
            // No indication: the gliding pill is the feedback, and a cell-wide ripple read as a square glow
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        // Shrink a long label (pt-BR / es-ES, large font scale) to fit beside the icon, never ellipsize
        val availablePx = with(LocalDensity.current) {
            (maxWidth - PillHorizontalPadding * 2 - IconSize - IconLabelGap).roundToPx()
        }
        val naturalWidth = remember(label, baseStyle, availablePx) {
            textMeasurer.measure(label, baseStyle, maxLines = 1, softWrap = false).size.width
        }
        val fittedSize: TextUnit = if (naturalWidth > availablePx && availablePx > 0) {
            baseStyle.fontSize * (availablePx.toFloat() / naturalWidth).coerceAtLeast(0.6f)
        } else {
            baseStyle.fontSize
        }
        Row(
            modifier = Modifier
                .onSizeChanged(onPillSizeChanged)
                .padding(horizontal = PillHorizontalPadding, vertical = 4.dp)
                .animateContentSize(sizeSpec),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides contentColor
            ) {
                icon()
                AnimatedVisibility(
                    visible = showLabel,
                    enter = fadeIn(labelSpec) + expandHorizontally(sizeSpec),
                    exit = fadeOut(labelSpec) + shrinkHorizontally(sizeSpec)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(IconLabelGap))
                        // The cell's contentDescription is the accessible name; avoid reading it twice
                        Text(
                            text = label,
                            style = baseStyle,
                            fontSize = fittedSize,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.clearAndSetSemantics { }
                        )
                    }
                }
            }
        }
    }
}
