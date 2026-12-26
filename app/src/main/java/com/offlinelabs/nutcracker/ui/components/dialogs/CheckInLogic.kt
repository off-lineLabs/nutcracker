package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.ui.components.form.FieldError
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import com.offlinelabs.nutcracker.ui.components.form.parseDecimal
import com.offlinelabs.nutcracker.ui.components.form.validateDecimal

/*
 * Pure logic behind the check-in dialogs (UnifiedCheckInDialog), kept free of Compose so it can be
 * unit tested.
 */

/**
 * Timestamp for a new check-in while the dashboard shows [selectedDate]: [now] when that is today,
 * otherwise the selected day at the current time of day (so a back-filled log lands on that day).
 */
fun defaultCheckInDateTime(
    selectedDate: java.time.LocalDate,
    now: java.time.LocalDateTime = java.time.LocalDateTime.now(),
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault()
): java.util.Date =
    java.util.Date.from(selectedDate.atTime(now.toLocalTime()).atZone(zone).toInstant())

/** Values of a quick check-in from the exercise list (weight in kg; reps hold minutes for cardio). */
data class QuickCheckIn(val weight: Double, val reps: Int, val sets: Int, val caloriesBurned: Double)

/**
 * What the list row's wheel adjusts: the weight for strength, the minutes for cardio and the reps
 * for bodyweight. Strength starts at the heaviest logged weight ([maxWeight]), or the default
 * weight before the first log; the others start at the default reps (minutes).
 */
fun quickWheelStart(exercise: com.offlinelabs.nutcracker.data.model.Exercise, maxWeight: Double? = null): Double =
    when (com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper.getExerciseType(exercise.category)) {
        ExerciseType.STRENGTH -> maxWeight?.takeIf { it > 0.0 } ?: exercise.defaultWeight
        ExerciseType.CARDIO, ExerciseType.BODYWEIGHT -> exercise.defaultReps.toDouble()
    }.coerceAtLeast(0.0)

/**
 * Wheel values in 1-unit steps from 0 to [max], keeping the fraction of [start] (42.5 kg gives
 * 0.5, 1.5 … 42.5 …). Whole units only (no fraction) for minutes and reps.
 */
fun quickWheelValues(start: Double, max: Int): List<Double> {
    val fraction = start - kotlin.math.floor(start)
    // Rounded so a fraction like .7 gives 44.7, not 44.70000000000001
    return (0..max).map { kotlin.math.round((it + fraction) * 1e6) / 1e6 }
}

/** Highest value of the strength rows' reps wheel. */
const val MAX_QUICK_REPS = 100

/**
 * Where a strength row's reps wheel starts: the reps of the exercise's last check-in
 * ([lastReps]), or its default reps before the first one; at least 1. Reps typed above the wheel's
 * [MAX_QUICK_REPS] are kept.
 */
fun quickRepsStart(exercise: com.offlinelabs.nutcracker.data.model.Exercise, lastReps: Int?): Int =
    (lastReps?.takeIf { it > 0 } ?: exercise.defaultReps).coerceIn(1, com.offlinelabs.nutcracker.ui.components.workout.MAX_WHOLE_VALUE)

/**
 * A quick check-in with the wheel's [value] and the exercise's defaults for the rest. Strength:
 * value = weight, [reps] (the reps wheel; default reps when not given) and the default sets, kcal
 * per set. Cardio: value = minutes, one set, kcal per minute. Bodyweight: value = reps, one set,
 * kcal per rep.
 */
fun quickCheckIn(
    exercise: com.offlinelabs.nutcracker.data.model.Exercise,
    value: Double,
    reps: Int = exercise.defaultReps
): QuickCheckIn {
    val kcal = exercise.kcalBurnedPerUnit ?: 0.0
    return when (com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper.getExerciseType(exercise.category)) {
        ExerciseType.STRENGTH -> QuickCheckIn(value, reps, exercise.defaultSets, exercise.defaultSets * kcal)
        ExerciseType.CARDIO -> value.toInt().let { minutes -> QuickCheckIn(0.0, minutes, 1, minutes * kcal) }
        ExerciseType.BODYWEIGHT -> value.toInt().let { reps -> QuickCheckIn(0.0, reps, 1, reps * kcal) }
    }
}

/** Step of a food row's portion wheel: 10 g / 10 ml, 0.1 kg / L, otherwise ½ (pieces, servings, cups...). */
fun portionStep(unit: com.offlinelabs.nutcracker.data.model.ServingSizeUnit): Double = when (unit) {
    com.offlinelabs.nutcracker.data.model.ServingSizeUnit.GRAMS,
    com.offlinelabs.nutcracker.data.model.ServingSizeUnit.MILLILITERS -> 10.0
    com.offlinelabs.nutcracker.data.model.ServingSizeUnit.KILOGRAMS,
    com.offlinelabs.nutcracker.data.model.ServingSizeUnit.LITERS -> 0.1
    else -> 0.5
}

/** The food's serving size, or 1 when it has none (a multiplier then equals the amount). */
internal fun baseServing(meal: com.offlinelabs.nutcracker.data.model.Meal): Double =
    meal.servingSize_value.takeIf { it > 0 } ?: 1.0

/** The decimals an amount can be typed with: three for kg and L, otherwise one. */
internal fun roundPortion(amount: Double, unit: com.offlinelabs.nutcracker.data.model.ServingSizeUnit): Double {
    val scale = if (com.offlinelabs.nutcracker.ui.components.amountDecimals(unit) == 3) 1000.0 else 10.0
    return kotlin.math.round(amount * scale) / scale
}

/**
 * Where a food row's portion wheel starts, in the food's unit: the amount of its last check-in
 * ([lastMultiplier] × serving size), or its serving size before the first one.
 */
fun portionWheelStart(meal: com.offlinelabs.nutcracker.data.model.Meal, lastMultiplier: Double?): Double {
    val base = baseServing(meal)
    return roundPortion(lastMultiplier?.takeIf { it > 0 }?.let { it * base } ?: base, meal.servingSize_unit)
        .takeIf { it > 0 } ?: portionStep(meal.servingSize_unit)
}

/**
 * The portion wheel's values in [portionStep]s, all above zero and including [start] (125 g gives
 * 5, 15 … 125 …). Goes up to 4× the start, and at least 100 steps; for a very large start only
 * the [PORTION_WHEEL_REACH] steps on each side of it.
 */
fun portionWheelValues(start: Double, unit: com.offlinelabs.nutcracker.data.model.ServingSizeUnit): List<Double> {
    val step = portionStep(unit)
    val remainder = start - kotlin.math.floor(start / step + 1e-9) * step
    val first = if (remainder < 1e-6 || step - remainder < 1e-6) step else remainder
    val max = maxOf(start * 4, step * 100)
    val count = ((max - first) / step).toInt() + 1
    val from = (((start - first) / step).toInt() - PORTION_WHEEL_REACH).coerceAtLeast(0)
    val to = minOf(count, from + 2 * PORTION_WHEEL_REACH + 1)
    return (from until to).map { kotlin.math.round((first + it * step) * 1000) / 1000 }
}

private const val PORTION_WHEEL_REACH = 1000

/** The serving multiplier stored for a check-in of [amount] (in the food's unit). */
fun portionMultiplier(amount: Double, meal: com.offlinelabs.nutcracker.data.model.Meal): Double = amount / baseServing(meal)

/** The inputs of the exercise check-in. For cardio, [REPS] holds the minutes. */
enum class ExerciseField { WEIGHT, REPS, SETS }

/** The fields the dialog shows (and therefore validates) for an exercise of [type]. */
fun requiredExerciseFields(type: ExerciseType): List<ExerciseField> = when (type) {
    ExerciseType.STRENGTH -> listOf(ExerciseField.WEIGHT, ExerciseField.REPS, ExerciseField.SETS)
    ExerciseType.BODYWEIGHT -> listOf(ExerciseField.REPS, ExerciseField.SETS)
    ExerciseType.CARDIO -> listOf(ExerciseField.REPS)
}

/** Validates a whole-number field such as reps, sets or minutes. Blank is [FieldError.Required]. */
fun validateWholeNumber(text: String): FieldError? {
    if (text.isBlank()) return FieldError.Required
    val value = text.trim().toIntOrNull() ?: return FieldError.InvalidNumber
    return if (value < 0) FieldError.Negative else null
}

/** Validation of a single exercise field's text. */
fun validateExerciseField(field: ExerciseField, text: String): FieldError? = when (field) {
    ExerciseField.WEIGHT -> validateDecimal(text, required = true, allowZero = true)
    ExerciseField.REPS, ExerciseField.SETS -> validateWholeNumber(text)
}

/** True if every field shown for [type] is valid. Fields that are hidden don't matter. */
fun isExerciseInputValid(type: ExerciseType, weight: String, reps: String, sets: String): Boolean =
    requiredExerciseFields(type).all { field ->
        val text = when (field) {
            ExerciseField.WEIGHT -> weight
            ExerciseField.REPS -> reps
            ExerciseField.SETS -> sets
        }
        validateExerciseField(field, text) == null
    }

/** Weight text to kilograms; accepts `,` or `.`; blank or invalid is 0. */
fun parseWeight(text: String): Double = parseDecimal(text) ?: 0.0

/** Validation of the manual serving amount: required and greater than zero. */
fun validateServingAmount(text: String): FieldError? =
    validateDecimal(text, required = true, allowZero = false)

/**
 * Converts a manually typed amount (in the meal's serving unit) to a serving multiplier, or null
 * if the text isn't a valid positive number. Small amounts are kept as typed.
 * A non-positive [baseServing] is treated as 1.
 */
fun amountToMultiplier(amountText: String, baseServing: Double): Double? {
    if (validateServingAmount(amountText) != null) return null
    val amount = parseDecimal(amountText) ?: return null
    val base = if (baseServing > 0) baseServing else 1.0
    return amount / base
}

/** "1.5" as before, but with up to three decimals below 0.1, so a small amount doesn't read "0.0". */
internal fun servingMultiplierText(multiplier: Double, locale: java.util.Locale = java.util.Locale.getDefault()): String =
    if (multiplier < 0.1) formatDecimal(multiplier, locale, 3) else String.format(locale, "%.1f", multiplier)

/** The amount in the meal's serving unit for a [multiplier]. */
fun multiplierToAmount(multiplier: Double, baseServing: Double): Double {
    val base = if (baseServing > 0) baseServing else 1.0
    return multiplier * base
}
