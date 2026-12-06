package com.offlinelabs.nutcracker.ui.components.workout

import com.offlinelabs.nutcracker.ui.components.form.FieldError
import com.offlinelabs.nutcracker.ui.components.form.parseDecimal
import com.offlinelabs.nutcracker.ui.components.form.validateDecimal
import com.offlinelabs.nutcracker.workout.WorkoutPhaseKind
import com.offlinelabs.nutcracker.workout.WorkoutState
import kotlin.math.roundToInt

/*
 * Pure logic of the workout screen (kept out of the composables so it can be unit-tested).
 */

/** What the phase card shows; the screen maps each to a label and a colour role. */
enum class PhaseCue { ACTIVE, REST, EXTRA_REST, COMPLETE }

fun phaseCue(state: WorkoutState): PhaseCue = when (state.phase) {
    WorkoutPhaseKind.ACTIVE -> PhaseCue.ACTIVE
    WorkoutPhaseKind.REST -> if (state.isExtraRest) PhaseCue.EXTRA_REST else PhaseCue.REST
    WorkoutPhaseKind.COMPLETE -> PhaseCue.COMPLETE
}

/** Rest adjustment step of the chips, in seconds. */
const val REST_STEP_SECONDS = 15

const val REPS_STEP = 1
const val WEIGHT_STEP_KG = 2.5
const val MINUTES_STEP = 1

/** Upper bound accepted when typing reps / minutes. */
const val MAX_WHOLE_VALUE = 9_999

/** Upper bound accepted when typing a weight (kg). */
const val MAX_WEIGHT_KG = 9_999.0

/** Milliseconds from [now] to the next whole second of the epoch clock (1..1000). */
fun millisToNextSecond(now: Long): Long = 1000L - Math.floorMod(now, 1000L)

/** A countdown shown rounded up to the second, so it reads 00:00 only once the time is over. */
fun formatCountdown(remainingMillis: Long): String {
    val ms = remainingMillis.coerceAtLeast(0L)
    return formatElapsed((ms + 999L) / 1000L * 1000L)
}

/** Extra rest as "+m:ss" (a count-up beyond the planned rest). */
fun formatExtraRest(extraMillis: Long): String = "+" + formatElapsed(extraMillis)

/** A rest setting in seconds as "mm:ss". */
fun formatRestSetting(seconds: Int): String = formatElapsed(seconds * 1000L)

/** Share of the planned rest already elapsed, 0..1 (1 when nothing was planned). */
fun restProgress(plannedSeconds: Int, remainingMillis: Long): Float {
    if (plannedSeconds <= 0) return 1f
    val planned = plannedSeconds * 1000f
    return ((planned - remainingMillis.coerceIn(0L, plannedSeconds * 1000L)) / planned).coerceIn(0f, 1f)
}

fun stepReps(current: Int, direction: Int): Int =
    (current + direction * REPS_STEP).coerceIn(0, MAX_WHOLE_VALUE)

/** Weight stepped by 2.5 kg, at least 0; rounded to avoid float drift. */
fun stepWeight(current: Double, direction: Int): Double {
    val next = current + direction * WEIGHT_STEP_KG
    return ((next.coerceIn(0.0, MAX_WEIGHT_KG)) * 100).roundToInt() / 100.0
}

/** Cardio minutes stepped by 1, at least 1 (a Done set needs a duration). */
fun stepMinutes(current: Int, direction: Int): Int =
    (current + direction * MINUTES_STEP).coerceIn(1, MAX_WHOLE_VALUE)

/** Validates typed reps (whole number >= 0) or minutes ([allowZero] = false: >= 1). */
fun validateWholeNumber(text: String, allowZero: Boolean): FieldError? {
    validateDecimal(text, required = true, allowZero = allowZero)?.let { return it }
    val value = parseDecimal(text) ?: return FieldError.InvalidNumber
    return if (value != Math.floor(value) || value > MAX_WHOLE_VALUE) FieldError.InvalidNumber else null
}

/** The whole number typed in [text], or null when [validateWholeNumber] would reject it. */
fun parseWholeNumber(text: String, allowZero: Boolean): Int? =
    if (validateWholeNumber(text, allowZero) == null) parseDecimal(text)?.roundToInt() else null

/** Validates a typed weight in kg (>= 0). */
fun validateWeight(text: String): FieldError? {
    validateDecimal(text, required = true)?.let { return it }
    val value = parseDecimal(text) ?: return FieldError.InvalidNumber
    return if (value > MAX_WEIGHT_KG) FieldError.InvalidNumber else null
}

/** The weight typed in [text], or null when [validateWeight] would reject it. */
fun parseWeight(text: String): Double? = if (validateWeight(text) == null) parseDecimal(text) else null
