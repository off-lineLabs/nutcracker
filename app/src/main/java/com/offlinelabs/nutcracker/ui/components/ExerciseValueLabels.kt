package com.offlinelabs.nutcracker.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.offlinelabs.nutcracker.R

/*
 * The exercise database's fixed values (equipment, category, level, force, mechanic) are stored as
 * English keys, like muscles. Only the display is translated: known values map to string resources
 * (an explicit `when`, so R8's resource shrinker keeps them); anything else is shown as stored,
 * capitalised.
 */

private fun String.norm() = trim().lowercase()

@StringRes
fun equipmentLabelRes(value: String): Int? = when (value.norm()) {
    "bands" -> R.string.equipment_bands
    "barbell" -> R.string.equipment_barbell
    "body only" -> R.string.equipment_body_only
    "cable" -> R.string.equipment_cable
    "dumbbell" -> R.string.equipment_dumbbell
    "e-z curl bar" -> R.string.equipment_ez_curl_bar
    "exercise ball" -> R.string.equipment_exercise_ball
    "foam roll" -> R.string.equipment_foam_roll
    "kettlebells" -> R.string.equipment_kettlebells
    "machine" -> R.string.equipment_machine
    "medicine ball" -> R.string.equipment_medicine_ball
    "other" -> R.string.equipment_other
    else -> null
}

@StringRes
fun categoryLabelRes(value: String): Int? = when (value.norm()) {
    "cardio" -> R.string.exercise_category_cardio
    "olympic weightlifting" -> R.string.exercise_category_olympic_weightlifting
    "plyometrics" -> R.string.exercise_category_plyometrics
    "powerlifting" -> R.string.exercise_category_powerlifting
    "strength" -> R.string.exercise_category_strength
    "stretching" -> R.string.exercise_category_stretching
    "strongman" -> R.string.exercise_category_strongman
    else -> null
}

@StringRes
fun levelLabelRes(value: String): Int? = when (value.norm()) {
    "beginner" -> R.string.exercise_level_beginner
    "intermediate" -> R.string.exercise_level_intermediate
    "expert" -> R.string.exercise_level_expert
    else -> null
}

@StringRes
fun forceLabelRes(value: String): Int? = when (value.norm()) {
    "pull" -> R.string.exercise_force_pull
    "push" -> R.string.exercise_force_push
    "static" -> R.string.exercise_force_static
    else -> null
}

@StringRes
fun mechanicLabelRes(value: String): Int? = when (value.norm()) {
    "compound" -> R.string.exercise_mechanic_compound
    "isolation" -> R.string.exercise_mechanic_isolation
    else -> null
}

/** Fallback display of an unknown value: as stored, first letter capitalised. */
fun capitalizedRaw(value: String): String = value.trim().replaceFirstChar { it.uppercase() }

@Composable
@ReadOnlyComposable
private fun label(@StringRes res: Int?, raw: String): String =
    if (res != null) stringResource(res) else capitalizedRaw(raw)

@Composable
@ReadOnlyComposable
fun equipmentLabel(value: String): String = label(equipmentLabelRes(value), value)

@Composable
@ReadOnlyComposable
fun categoryLabel(value: String): String = label(categoryLabelRes(value), value)

@Composable
@ReadOnlyComposable
fun levelLabel(value: String): String = label(levelLabelRes(value), value)

@Composable
@ReadOnlyComposable
fun forceLabel(value: String): String = label(forceLabelRes(value), value)

@Composable
@ReadOnlyComposable
fun mechanicLabel(value: String): String = label(mechanicLabelRes(value), value)
