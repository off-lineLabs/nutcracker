package com.offlinelabs.nutcracker.ui.screens.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.ui.components.SectionHeader
import com.offlinelabs.nutcracker.data.dao.DailyTotals
import com.offlinelabs.nutcracker.data.model.UserGoal
import com.offlinelabs.nutcracker.ui.components.ExerciseToggle
import com.offlinelabs.nutcracker.ui.components.FilterableHistoryView
import com.offlinelabs.nutcracker.ui.components.MultiPillTracker
import com.offlinelabs.nutcracker.ui.components.TEFToggle
import com.offlinelabs.nutcracker.ui.components.form.formatSaltMg
import com.offlinelabs.nutcracker.ui.theme.TabularFigures
import com.offlinelabs.nutcracker.ui.theme.appContainerBackgroundColor
import com.offlinelabs.nutcracker.ui.theme.calorieRingProgressColor
import com.offlinelabs.nutcracker.ui.theme.calorieRingTrackColor
import com.offlinelabs.nutcracker.ui.theme.exceededColor
import com.offlinelabs.nutcracker.ui.theme.exceededPositiveColor
import com.offlinelabs.nutcracker.ui.theme.tabular
import com.offlinelabs.nutcracker.ui.theme.appTextPrimaryColor
import com.offlinelabs.nutcracker.ui.theme.appTextSecondaryColor
import com.offlinelabs.nutcracker.ui.theme.nutrientCarbsColor
import com.offlinelabs.nutcracker.ui.theme.nutrientFatColor
import com.offlinelabs.nutcracker.ui.theme.nutrientProteinColor
import com.offlinelabs.nutcracker.ui.theme.progressTrackColor
import java.util.Locale

/** The Home tab: calorie ring with the booster toggles, nutrients, supplements and the day's history. */
@Composable
internal fun DashboardState.HomeTab() {
    LazyColumn(
        state = lazyListState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "calorie_ring") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .tutorialTarget("calorie_ring", 16.dp, registerElementCoordinates),
                contentAlignment = Alignment.Center
            ) {
                CaloriesRing(
                    foodCalories = foodCalories,
                    goalCalories = userGoal.caloriesGoal.toDouble(),
                    exerciseCalories = exerciseCaloriesBurned,
                    tefCalories = tefCaloriesBurned,
                    includeExercise = includeExerciseCalories,
                    includeTEF = includeTEFBonus,
                    labelColor = appTextSecondaryColor(),
                    valueColor = appTextPrimaryColor(),
                    consumedColor = appTextPrimaryColor(),
                    goalColor = appTextSecondaryColor()
                )
                ExerciseToggle(
                    isEnabled = includeExerciseCalories,
                    onToggle = { toggleExerciseCalories() },
                    exerciseCalories = exerciseCaloriesBurned,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .tutorialTarget("exercise_bonus", 8.dp, registerElementCoordinates)
                )
                TEFToggle(
                    isEnabled = includeTEFBonus,
                    onToggle = { toggleTefBonus() },
                    tefCalories = tefCaloriesBurned,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .tutorialTarget("tef_bonus", 8.dp, registerElementCoordinates)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        item(key = "nutrients") {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                SectionHeader(
                    text = stringResource(id = R.string.nutrient_details_title),
                    modifier = Modifier.padding(start = 4.dp),
                    action = {
                        IconButton(
                            onClick = { showSetGoalDialog = true },
                            modifier = Modifier.tutorialTarget("edit_goals_icon", 8.dp, registerElementCoordinates)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = stringResource(R.string.set_goal),
                                tint = appTextSecondaryColor(),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                NutrientBox(totals = dailyTotalsConsumed, goals = userGoal)
                Spacer(modifier = Modifier.height(16.dp))
            }
        }

        item(key = "supplements") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .tutorialTarget("supplement_pill", 16.dp, registerElementCoordinates),
                contentAlignment = Alignment.Center
            ) {
                MultiPillTracker(
                    pills = pills,
                    pillCheckIns = pillCheckInsMap,
                    onPillToggle = { togglePill(it) },
                    onPillLongPress = { pill -> editingPillId = pill.id },
                    onAddPill = { showAddPillDialog = true }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        item(key = "history") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .tutorialTarget("check_in_history", 16.dp, registerElementCoordinates),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SectionHeader(
                    text = stringResource(R.string.recent_check_ins),
                    modifier = Modifier.padding(start = 4.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                // Deleting is only offered in the edit dialogs
                FilterableHistoryView(
                    mealEntries = dailyMealCheckIns,
                    exerciseEntries = dailyExerciseLogs,
                    onDeleteMeal = { },
                    onDeleteExercise = { },
                    onEditMeal = { checkIn -> showEditMealDialog = checkIn },
                    onEditExercise = { exerciseEntry -> showEditExerciseDialog = exerciseEntry },
                    exerciseSets = dailyExerciseSets,
                    isToday = selectedDate == java.time.LocalDate.now()
                )
            }
        }
    }
}

@Composable
fun NutrientProgressDisplay(
    nutrientName: String,
    consumed: Double,
    goal: Double,
    unit: String,
    labelColor: Color,
    valueColor: Color,
    goalColor: Color,
    wholeNumbers: Boolean = false
) {
    val locale = Locale.getDefault()
    val fiberLabel = stringResource(R.string.fiber_label)
    val isFiber = nutrientName == fiberLabel
    val finalValueColor = when {
        consumed > goal && isFiber -> exceededPositiveColor()
        consumed > goal -> exceededColor()
        else -> valueColor
    }

    fun amount(value: Double) = if (wholeNumbers) formatSaltMg(value, locale) else String.format(locale, "%.1f", value)
    val over = overBy(consumed, goal)
    val description = if (over != null) {
        stringResource(R.string.nutrient_cd_over_format, nutrientName, amount(consumed), amount(goal), unit, amount(over))
    } else {
        stringResource(R.string.nutrient_cd_format, nutrientName, amount(consumed), amount(goal), unit)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(progressFraction(consumed, goal), 0f..1f)
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Same label style as the Carbs / Protein / Fat rows (sentence case, no ALL CAPS)
            Text(
                text = nutrientName,
                color = labelColor,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = buildAnnotatedString {
                    withStyle(style = SpanStyle(color = finalValueColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TabularFigures)) {
                        append(amount(consumed))
                    }
                    withStyle(style = SpanStyle(color = goalColor, fontSize = 12.sp, fontWeight = FontWeight.Normal)) {
                        append(" / ")
                        append(amount(goal))
                        append(" $unit")
                    }
                },
                textAlign = TextAlign.End
            )
        }
        if (over != null) OverByLabel(text = stringResource(R.string.over_by_format, "${amount(over)} $unit"), color = finalValueColor)
    }
    Spacer(modifier = Modifier.height(4.dp))
}

/** How much [consumed] is above [goal], or null when it isn't (the "Over by N" cue). */
internal fun overBy(consumed: Double, goal: Double): Double? = if (consumed > goal) consumed - goal else null

/** [consumed] as a fraction of [goal], clamped to 0..1 (0 without a goal). */
internal fun progressFraction(consumed: Double, goal: Double): Float =
    if (goal > 0) (consumed / goal).toFloat().coerceIn(0f, 1f) else 0f

/** A small arrow-up icon with "Over by N": the non-colour cue for going over a goal (S-039). */
@Composable
private fun OverByLabel(text: String, color: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = color, modifier = Modifier.size(12.dp))
        Text(text = text, color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CaloriesRing(
    foodCalories: Double,
    goalCalories: Double,
    exerciseCalories: Double = 0.0,
    tefCalories: Double = 0.0,
    includeExercise: Boolean = false,
    includeTEF: Boolean = false,
    labelColor: Color,
    valueColor: Color,
    consumedColor: Color,
    goalColor: Color,
    ringTrackColor: Color = calorieRingTrackColor(),
    ringProgressColor: Color = calorieRingProgressColor(),
    sizeDp: Dp = 160.dp,
    strokeWidthDp: Dp = 12.dp
) {
    // Remaining calories = goal - food calories + booster bonuses
    val exerciseBonus = if (includeExercise) exerciseCalories else 0.0
    val tefBonus = if (includeTEF) tefCalories else 0.0
    val remaining = goalCalories - foodCalories + exerciseBonus + tefBonus
    val progress = if (goalCalories > 0) (foodCalories / goalCalories).toFloat().coerceIn(0f, 1f) else 0f
    val over = remaining.toInt() < 0
    val finalValueColor = if (over) exceededColor() else valueColor
    val kcalUnit = stringResource(R.string.unit_kcal)
    val locale = Locale.getDefault()
    val description = if (over) {
        stringResource(
            R.string.ring_cd_over,
            String.format(locale, "%.0f", foodCalories), goalCalories.toInt().toString(), (-remaining).toInt().toString()
        )
    } else {
        stringResource(
            R.string.ring_cd_remaining,
            String.format(locale, "%.0f", foodCalories), goalCalories.toInt().toString(), remaining.toInt().toString()
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = description
            progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
        }
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val stroke = Stroke(width = strokeWidthDp.toPx(), cap = StrokeCap.Round)
            val diameter = size.minDimension - strokeWidthDp.toPx()
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)
            // Track (full circle), then the progress
            drawArc(ringTrackColor, startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
            drawArc(ringProgressColor, startAngle = -90f, sweepAngle = 360f * progress, useCenter = false, topLeft = topLeft, size = arcSize, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (over) {
                // Over the goal: not just red; an arrow and "Over by", with the amount below
                OverByLabel(text = stringResource(R.string.over_by_label), color = finalValueColor)
            } else {
                Text(text = stringResource(id = R.string.calories_remaining_label), color = labelColor, fontSize = 12.sp)
            }
            Text(text = (if (over) -remaining else remaining).toInt().toString(), color = finalValueColor, fontSize = 36.sp, fontWeight = FontWeight.Bold, style = LocalTextStyle.current.tabular())
            Text(
                text = buildAnnotatedString {
                    withStyle(style = SpanStyle(color = consumedColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TabularFigures)) {
                        append(String.format(Locale.getDefault(), "%.0f", foodCalories))
                    }
                    withStyle(style = SpanStyle(color = goalColor, fontSize = 12.sp, fontWeight = FontWeight.Normal)) {
                        append(" / ")
                        append("${goalCalories.toInt()}")
                        append(" ")
                        append(kcalUnit)
                    }
                }
            )
        }
    }
}

@Composable
private fun NutrientBarRow(
    title: String,
    consumed: Double,
    goal: Double,
    barStartColor: Color,
    barEndColor: Color,
    trackColor: Color,
    unit: String
) {
    val proteinLabel = stringResource(R.string.protein_label)
    val fiberLabel = stringResource(R.string.fiber_label)
    val isProteinOrFiber = title == proteinLabel || title == fiberLabel
    val finalConsumedColor = when {
        consumed > goal && isProteinOrFiber -> exceededPositiveColor()
        consumed > goal -> exceededColor()
        else -> appTextPrimaryColor()
    }

    val goalText = String.format(Locale.getDefault(), "%.0f", goal)
    val consumedText = String.format(Locale.getDefault(), "%.0f", consumed)
    val over = overBy(consumed, goal)
    val overText = over?.let { String.format(Locale.getDefault(), "%.0f", it) }
    val description = if (overText != null) {
        stringResource(R.string.nutrient_cd_over_format, title, consumedText, goalText, unit, overText)
    } else {
        stringResource(R.string.nutrient_cd_format, title, consumedText, goalText, unit)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(progressFraction(consumed, goal), 0f..1f)
            }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, fontWeight = FontWeight.SemiBold, color = appTextPrimaryColor())
            Text(
                text = buildAnnotatedString {
                    withStyle(style = SpanStyle(color = finalConsumedColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = TabularFigures)) {
                        append(consumedText)
                    }
                    withStyle(style = SpanStyle(color = appTextSecondaryColor(), fontSize = 12.sp)) {
                        append(" / ${goalText}${unit}")
                    }
                }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(trackColor)
        ) {
            val pct = progressFraction(consumed, goal)
            Box(
                modifier = Modifier
                    .fillMaxWidth(pct)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(barStartColor, barEndColor)))
            )
        }
        if (overText != null) {
            Spacer(modifier = Modifier.height(4.dp))
            OverByLabel(text = stringResource(R.string.over_by_format, "$overText $unit"), color = finalConsumedColor)
        }
    }
}

@Composable
private fun NutrientBox(totals: DailyTotals?, goals: UserGoal) {
    val track = progressTrackColor()
    val gramsUnit = stringResource(R.string.unit_g)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(color = appContainerBackgroundColor(), shape = MaterialTheme.shapes.medium)
            // White on ivory in light: a hairline edge keeps the card distinguishable (S-037)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
            .padding(16.dp)
    ) {
        NutrientBarRow(
            title = stringResource(id = R.string.carbohydrates_label),
            consumed = totals?.totalCarbohydrates ?: 0.0,
            goal = goals.carbsGoal_g.toDouble(),
            barStartColor = nutrientCarbsColor(),
            barEndColor = nutrientCarbsColor(),
            trackColor = track,
            unit = gramsUnit
        )
        Spacer(modifier = Modifier.height(12.dp))
        NutrientBarRow(
            title = stringResource(id = R.string.protein_label),
            consumed = totals?.totalProtein ?: 0.0,
            goal = goals.proteinGoal_g.toDouble(),
            barStartColor = nutrientProteinColor(),
            barEndColor = nutrientProteinColor(),
            trackColor = track,
            unit = gramsUnit
        )
        Spacer(modifier = Modifier.height(12.dp))
        NutrientBarRow(
            title = stringResource(id = R.string.fat_label),
            consumed = totals?.totalFat ?: 0.0,
            goal = goals.fatGoal_g.toDouble(),
            barStartColor = nutrientFatColor(),
            barEndColor = nutrientFatColor(),
            trackColor = track,
            unit = gramsUnit
        )
        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = track)
        // Secondary nutrients
        NutrientProgressDisplay(
            nutrientName = stringResource(id = R.string.fiber_label),
            consumed = totals?.totalFiber ?: 0.0,
            goal = goals.fiberGoal_g.toDouble(),
            unit = gramsUnit,
            labelColor = appTextSecondaryColor(),
            valueColor = appTextPrimaryColor(),
            goalColor = appTextSecondaryColor()
        )
        NutrientProgressDisplay(
            nutrientName = stringResource(id = R.string.sodium_label),
            consumed = totals?.totalSodium ?: 0.0,
            goal = goals.sodiumGoal_mg.toDouble(),
            unit = stringResource(R.string.unit_mg),
            labelColor = appTextSecondaryColor(),
            valueColor = appTextPrimaryColor(),
            goalColor = appTextSecondaryColor(),
            wholeNumbers = true
        )
    }
}
