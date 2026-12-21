package com.offlinelabs.nutcracker.ui.components.workout

import androidx.annotation.StringRes
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.workout.PaceMotion
import com.offlinelabs.nutcracker.data.workout.WorkoutSettingsDefaults
import com.offlinelabs.nutcracker.ui.components.form.FieldError
import com.offlinelabs.nutcracker.ui.components.form.parseDecimal
import com.offlinelabs.nutcracker.ui.components.form.validateDecimal
import com.offlinelabs.nutcracker.workout.WorkoutPhaseKind
import com.offlinelabs.nutcracker.workout.WorkoutState
import kotlin.math.cos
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

/** What the Start button will begin; the "Next:" row of the rest screen. */
sealed interface NextUp {
    /** Another set of the exercise just worked on: "Set [number] of [total]". */
    data class NextSet(val number: Int, val total: Int) : NextUp

    /** The first set of a different exercise. */
    data class NextExercise(val name: String) : NextUp
}

/** The upcoming set/exercise while resting (incl. extra rest); null while exercising or when complete. */
fun nextUp(state: WorkoutState): NextUp? {
    if (state.phase != WorkoutPhaseKind.REST) return null
    val item = state.currentItem ?: return null
    val last = state.lastDoneSet
    val label = state.setLabel
    return if (last != null && last.item.exerciseId == item.exerciseId && label != null) {
        NextUp.NextSet(label.number, label.total)
    } else NextUp.NextExercise(item.name)
}

/** The "Done:" row (last checked-in set, editable) shows during rest, extra rest and when complete. */
fun showDoneRow(state: WorkoutState): Boolean =
    state.phase != WorkoutPhaseKind.ACTIVE && state.lastDoneSet != null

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

// ----- Rep-pace bar -----

/** Length of one rep (up + hold at top + down + hold at bottom) in milliseconds. */
fun paceCycleMillis(upSeconds: Int, downSeconds: Int, holdTopSeconds: Int = 0, holdBottomSeconds: Int = 0): Long =
    (WorkoutSettingsDefaults.clampTempo(upSeconds) + WorkoutSettingsDefaults.clampTempo(downSeconds) +
        WorkoutSettingsDefaults.clampHold(holdTopSeconds) + WorkoutSettingsDefaults.clampHold(holdBottomSeconds)) * 1000L

/** Maps the progress [t] (0..1) of a move through the [motion]; linear is the identity, smooth is a sine ease-in-out. */
fun paceEase(t: Float, motion: PaceMotion): Float {
    val c = t.coerceIn(0f, 1f)
    return when (motion) {
        PaceMotion.LINEAR -> c
        PaceMotion.SMOOTH -> ((1.0 - cos(Math.PI * c)) / 2.0).toFloat()
    }
}

/**
 * Fill of the pace bar, 0..1, [elapsedMillis] after the phase started. One rep is: up for [upSeconds]
 * (0 -> 1), stay full for [holdTopSeconds], down for [downSeconds] (1 -> 0), stay empty for
 * [holdBottomSeconds]; then it repeats. Moves follow [motion].
 */
fun paceFill(
    elapsedMillis: Long,
    upSeconds: Int,
    downSeconds: Int,
    holdTopSeconds: Int = 0,
    holdBottomSeconds: Int = 0,
    motion: PaceMotion = PaceMotion.LINEAR
): Float {
    val upMs = WorkoutSettingsDefaults.clampTempo(upSeconds) * 1000L
    val downMs = WorkoutSettingsDefaults.clampTempo(downSeconds) * 1000L
    val topMs = WorkoutSettingsDefaults.clampHold(holdTopSeconds) * 1000L
    val bottomMs = WorkoutSettingsDefaults.clampHold(holdBottomSeconds) * 1000L
    val position = Math.floorMod(elapsedMillis.coerceAtLeast(0L), upMs + topMs + downMs + bottomMs)
    return when {
        position < upMs -> paceEase(position.toFloat() / upMs, motion)
        position < upMs + topMs -> 1f
        position < upMs + topMs + downMs -> 1f - paceEase((position - upMs - topMs).toFloat() / downMs, motion)
        else -> 0f
    }
}

/** Hint of how many full reps the pace has run since the phase started (never the logged reps). */
fun paceReps(
    elapsedMillis: Long,
    upSeconds: Int,
    downSeconds: Int,
    holdTopSeconds: Int = 0,
    holdBottomSeconds: Int = 0
): Int =
    (elapsedMillis.coerceAtLeast(0L) / paceCycleMillis(upSeconds, downSeconds, holdTopSeconds, holdBottomSeconds)).toInt()

// ----- Rest time input -----

enum class RestInputError(@param:StringRes val messageRes: Int) {
    INVALID(R.string.workout_rest_error_invalid),
    OUT_OF_RANGE(R.string.workout_rest_error_range)
}

private val RestSecondsPattern = Regex("\\d{1,6}")
private val RestMinSecPattern = Regex("(\\d{1,4}):(\\d{1,2})")

/** Seconds typed as "90" or as "m:ss" ("1:30"); null when not in either form. Range isn't checked. */
fun parseRestInput(text: String): Int? {
    val t = text.trim()
    if (RestSecondsPattern.matches(t)) return t.toIntOrNull()
    val match = RestMinSecPattern.matchEntire(t) ?: return null
    val minutes = match.groupValues[1].toInt()
    val seconds = match.groupValues[2].toInt()
    return if (seconds >= 60) null else minutes * 60 + seconds
}

fun validateRestInput(text: String): RestInputError? {
    val seconds = parseRestInput(text) ?: return RestInputError.INVALID
    return if (seconds in WorkoutSettingsDefaults.REST_RANGE) null else RestInputError.OUT_OF_RANGE
}

/** Rest seconds as "m:ss" without a leading zero ("1:30", "0:45", "60:00"), the form typed in the field. */
fun formatRestMinSec(seconds: Int): String {
    val s = seconds.coerceAtLeast(0)
    return "%d:%02d".format(java.util.Locale.ROOT, s / 60, s % 60)
}

/** The valid rest in seconds typed in [text], or null when [validateRestInput] rejects it. */
fun restSecondsOrNull(text: String): Int? =
    if (validateRestInput(text) == null) parseRestInput(text) else null
