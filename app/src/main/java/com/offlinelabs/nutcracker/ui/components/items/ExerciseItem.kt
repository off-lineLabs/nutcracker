package com.offlinelabs.nutcracker.ui.components.items

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.dao.DailyExerciseEntry
import com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.setsAreUniform
import com.offlinelabs.nutcracker.ui.components.formatWheelValue
import com.offlinelabs.nutcracker.ui.theme.successColor

/** Home history row of an exercise check-in: name, then "3 sets · 8 reps · 20 kg · -120 kcal". */
@Composable
fun ExerciseItem(
    exerciseEntry: DailyExerciseEntry,
    onEdit: (() -> Unit)? = null,
    /** The check-in's sets; when they differ they're listed as "40×8 · 45×6 · 50×6 kg". */
    sets: List<ExerciseSet> = emptyList()
) {
    val exerciseType = ExerciseCategoryMapper.getExerciseType(exerciseEntry.exerciseType)
    val kg = stringResource(R.string.kg_unit)

    val parts = mutableListOf<String>()
    if (exerciseType == ExerciseType.STRENGTH && sets.size > 1 && !setsAreUniform(sets)) {
        // Each set's weight × reps, in order
        parts += stringResource(
            R.string.value_unit_format,
            sets.sortedBy { it.setIndex }.joinToString(" · ") { "${formatWheelValue(it.weight)}×${it.reps}" },
            kg
        )
    } else {
        if (exerciseType == ExerciseType.CARDIO) {
            parts += stringResource(R.string.value_unit_format, exerciseEntry.reps.toString(), stringResource(R.string.min_unit))
        } else {
            parts += pluralStringResource(R.plurals.exercise_sets_count, exerciseEntry.sets, exerciseEntry.sets)
            parts += stringResource(R.string.value_unit_format, exerciseEntry.reps.toString(), stringResource(R.string.reps_unit))
            if (exerciseType == ExerciseType.STRENGTH) {
                parts += stringResource(R.string.value_unit_format, formatWheelValue(exerciseEntry.weight), kg)
            }
        }
    }
    val kcal = stringResource(R.string.kcal_value_format, "-${exerciseEntry.caloriesBurned.toInt()}")
    val kcalColor = successColor()
    val detail = buildAnnotatedString {
        parts.forEach { append(it); append(" · ") }
        withStyle(SpanStyle(color = kcalColor, fontWeight = FontWeight.SemiBold)) { append(kcal) }
    }

    HistoryRowCard(
        icon = { ExerciseRowIcon(exerciseTypeIcon(exerciseType)) },
        time = formatHistoryTime(exerciseEntry.logDateTime),
        name = exerciseEntry.exerciseName,
        detail = detail,
        onEdit = onEdit
    )
}
