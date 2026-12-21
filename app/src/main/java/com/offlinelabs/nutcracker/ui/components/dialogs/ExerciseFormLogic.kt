package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseCategoryMapper
import com.offlinelabs.nutcracker.data.model.ExerciseType
import com.offlinelabs.nutcracker.data.model.ExternalExercise
import com.offlinelabs.nutcracker.data.model.getDefaultKcalPerUnit
import com.offlinelabs.nutcracker.ui.components.form.FieldError
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import com.offlinelabs.nutcracker.ui.components.form.parseDecimal
import com.offlinelabs.nutcracker.ui.components.form.validateDecimal
import com.offlinelabs.nutcracker.ui.components.form.validateRequiredText
import com.offlinelabs.nutcracker.R
import androidx.annotation.StringRes
import com.offlinelabs.nutcracker.ui.components.workout.RestInputError
import com.offlinelabs.nutcracker.ui.components.workout.formatRestMinSec
import com.offlinelabs.nutcracker.ui.components.workout.restSecondsOrNull
import com.offlinelabs.nutcracker.ui.components.workout.validateRestInput
import java.util.Locale

/*
 * Pure logic behind AddExerciseDialog, kept free of Compose so it can be unit tested.
 */

/** The typed inputs of the exercise form. Numbers are kept as text, as typed. */
data class ExerciseFormInput(
    val name: String = "",
    val type: ExerciseType = ExerciseType.STRENGTH,
    val kcal: String = "",
    val weight: String = "",
    /** Strength reps. */
    val reps: String = "",
    val sets: String = "",
    /** Cardio minutes. */
    val minutes: String = "",
    /** Bodyweight reps. */
    val bodyweightReps: String = "",
    val notes: String = "",
    /** Gym the exercise belongs to; null means shared (All gyms). */
    val gymId: Long? = null,
    /** Primary muscle groups, normalized with [normalizeMuscle]. */
    val primaryMuscles: List<String> = emptyList(),
    /** Rest after each set, as typed ("90" or "1:30"); blank = use the workout's rest setting. */
    val rest: String = "",
    /** Reps-in-reserve target as typed (0-5); blank = not set. Not used for cardio. */
    val rir: String = "",
    /** The exercise to do instead when this one isn't available; null = none. */
    val alternativeId: Long? = null
)

/** Why a typed RIR target is rejected. */
enum class RirInputError(@param:StringRes val messageRes: Int) {
    INVALID(R.string.exercise_rir_error)
}

/** Highest RIR target the form accepts. */
const val MAX_RIR_TARGET = 5

/** The RIR typed in [text] (a whole number 0..[MAX_RIR_TARGET]), or null when blank or invalid. */
fun rirOrNull(text: String): Int? =
    text.trim().takeIf { Regex("\\d{1,2}").matches(it) }?.toIntOrNull()?.takeIf { it in 0..MAX_RIR_TARGET }

/** Validation of a typed RIR target; blank is valid (not set). */
fun validateRirInput(text: String): RirInputError? =
    if (text.isBlank() || rirOrNull(text) != null) null else RirInputError.INVALID

/** Validation of the typed rest; blank is valid (use the workout's setting). */
fun validateExerciseRest(text: String): RestInputError? =
    if (text.isBlank()) null else validateRestInput(text)

/** Whether the form shows the RIR field for [type] (not meaningful for cardio). */
fun showsRirField(type: ExerciseType): Boolean = type != ExerciseType.CARDIO

/**
 * Exercises that can be picked as the alternative of exercise [exerciseId] used at [gymId]: visible
 * ones available at that gym (its own and shared ones; every one when [gymId] is null), never the
 * exercise itself. Sorted by name.
 */
fun alternativeCandidates(exercises: List<Exercise>, exerciseId: Long?, gymId: Long?): List<Exercise> =
    exercises.filter { it.isVisible && it.id != exerciseId && (gymId == null || it.gymId == null || it.gymId == gymId) }
        .sortedBy { foldForSearch(it.name) }

/** [alternativeId] if it is among [candidates], otherwise null (a stale pick is dropped). */
fun validAlternativeId(alternativeId: Long?, candidates: List<Exercise>): Long? =
    alternativeId?.takeIf { id -> candidates.any { it.id == id } }

/** Muscle names are stored trimmed, lower-case and with single spaces, like the exercise database. */
fun normalizeMuscle(raw: String): String = raw.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

/**
 * Muscle choices for the form: the exercise database's muscles ([known]), every muscle already used
 * by the user's exercises ([used], so custom entries come back) and the current [selected] ones;
 * normalized, without blanks or duplicates, alphabetical.
 */
fun muscleOptions(known: List<String>, used: List<String>, selected: List<String>): List<String> =
    (known + used + selected).map(::normalizeMuscle).filter { it.isNotEmpty() }.distinct().sorted()

/** Lower-case text without accents, so "glúteos" matches "Gluteos". */
fun foldForSearch(text: String): String =
    java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase(Locale.ROOT)
        .trim()

/**
 * Suggestions for the muscle search: [options] not yet [selected] whose key or translated [label]
 * contains [query] (case- and accent-insensitive), matches starting with the query first, then
 * alphabetical by label. A blank query suggests every unselected option.
 */
fun muscleSuggestions(
    options: List<String>,
    selected: List<String>,
    query: String,
    label: (String) -> String
): List<String> {
    val q = foldForSearch(query)
    return options.filter { it !in selected }
        .map { it to foldForSearch(label(it)) }
        .filter { (key, shown) -> q.isEmpty() || shown.contains(q) || foldForSearch(key).contains(q) }
        .sortedWith(compareBy<Pair<String, String>> { (_, shown) -> if (q.isNotEmpty() && shown.startsWith(q)) 0 else 1 }.thenBy { it.second })
        .map { it.first }
}

/**
 * The muscle to store for typed [query]: an option whose key or [label] equals it (ignoring case
 * and accents), otherwise the typed text itself as a custom muscle; null when blank.
 */
fun resolveTypedMuscle(options: List<String>, query: String, label: (String) -> String): String? {
    val q = foldForSearch(query)
    if (q.isEmpty()) return null
    return options.firstOrNull { foldForSearch(it) == q || foldForSearch(label(it)) == q } ?: normalizeMuscle(query)
}

/** [muscles] with [muscle] added (normalized, ignored if blank or present) or removed if present. */
fun toggleMuscle(muscles: List<String>, muscle: String): List<String> {
    val m = normalizeMuscle(muscle)
    if (m.isEmpty()) return muscles
    return if (m in muscles) muscles - m else muscles + m
}

/** Fields that can be invalid. */
enum class ExerciseFormField { NAME, KCAL, WEIGHT, REPS, SETS, MINUTES, BODYWEIGHT_REPS }

/** The numeric fields the form shows for [type] (hidden ones are neither validated nor saved). */
fun visibleExerciseFormFields(type: ExerciseType): List<ExerciseFormField> = when (type) {
    ExerciseType.STRENGTH -> listOf(
        ExerciseFormField.KCAL, ExerciseFormField.WEIGHT, ExerciseFormField.REPS, ExerciseFormField.SETS
    )
    ExerciseType.CARDIO -> listOf(ExerciseFormField.KCAL, ExerciseFormField.MINUTES)
    ExerciseType.BODYWEIGHT -> listOf(ExerciseFormField.KCAL, ExerciseFormField.BODYWEIGHT_REPS)
}

/** An optional whole-number field: blank is fine (saved as 0), otherwise it must be an integer >= 0. */
fun validateOptionalWholeNumber(text: String): FieldError? =
    if (text.isBlank()) null else validateWholeNumber(text)

/** Validation of one field of [input]; null if valid. */
fun validateExerciseFormField(field: ExerciseFormField, input: ExerciseFormInput): FieldError? = when (field) {
    ExerciseFormField.NAME -> validateRequiredText(input.name)
    ExerciseFormField.KCAL -> validateDecimal(input.kcal, required = false)
    ExerciseFormField.WEIGHT -> validateDecimal(input.weight, required = false)
    ExerciseFormField.REPS -> validateOptionalWholeNumber(input.reps)
    ExerciseFormField.SETS -> validateOptionalWholeNumber(input.sets)
    ExerciseFormField.MINUTES -> validateOptionalWholeNumber(input.minutes)
    ExerciseFormField.BODYWEIGHT_REPS -> validateOptionalWholeNumber(input.bodyweightReps)
}

/** Errors for the name and every visible field. Empty if the form can be saved. */
fun exerciseFormErrors(input: ExerciseFormInput): Map<ExerciseFormField, FieldError> =
    buildMap {
        (listOf(ExerciseFormField.NAME) + visibleExerciseFormFields(input.type)).forEach { field ->
            validateExerciseFormField(field, input)?.let { put(field, it) }
        }
    }

/** Whether the form can be saved: the fields of [exerciseFormErrors] plus the rest and RIR inputs. */
fun isExerciseFormValid(input: ExerciseFormInput): Boolean =
    exerciseFormErrors(input).isEmpty() &&
        validateExerciseRest(input.rest) == null &&
        (!showsRirField(input.type) || validateRirInput(input.rir) == null)

private fun wholeOrZero(text: String): Int = text.trim().toIntOrNull() ?: 0

/**
 * Applies a valid [input] to [base] (a new or existing exercise). Reps hold minutes for cardio and
 * bodyweight reps for bodyweight; cardio and bodyweight always have one set.
 */
fun applyExerciseForm(base: Exercise, input: ExerciseFormInput): Exercise = base.copy(
    name = input.name.trim(),
    category = ExerciseCategoryMapper.getCategory(input.type),
    kcalBurnedPerUnit = parseDecimal(input.kcal),
    defaultWeight = parseDecimal(input.weight) ?: 0.0,
    defaultReps = when (input.type) {
        ExerciseType.CARDIO -> wholeOrZero(input.minutes)
        ExerciseType.BODYWEIGHT -> wholeOrZero(input.bodyweightReps)
        ExerciseType.STRENGTH -> wholeOrZero(input.reps)
    },
    defaultSets = when (input.type) {
        ExerciseType.STRENGTH -> wholeOrZero(input.sets)
        ExerciseType.CARDIO, ExerciseType.BODYWEIGHT -> 1
    },
    notes = input.notes.takeIf { it.isNotBlank() },
    gymId = input.gymId,
    primaryMuscles = input.primaryMuscles,
    restSeconds = if (input.rest.isBlank()) null else restSecondsOrNull(input.rest),
    rirTarget = if (showsRirField(input.type)) rirOrNull(input.rir) else null,
    alternativeExerciseId = input.alternativeId?.takeIf { it != base.id }
)

private fun whole(value: Int): String = value.toString()

/** Initial form contents when editing [existing]. Numbers use [locale]'s separator, no trailing ".0". */
fun exerciseFormFrom(existing: Exercise, locale: Locale = Locale.getDefault()): ExerciseFormInput {
    val type = ExerciseCategoryMapper.getExerciseType(existing.category)
    return ExerciseFormInput(
        name = existing.name,
        type = type,
        kcal = existing.kcalBurnedPerUnit?.let { formatDecimal(it, locale) } ?: "",
        weight = formatDecimal(existing.defaultWeight, locale),
        reps = if (type == ExerciseType.STRENGTH) whole(existing.defaultReps) else "",
        sets = if (type == ExerciseType.STRENGTH) whole(existing.defaultSets) else "",
        minutes = if (type == ExerciseType.CARDIO) whole(existing.defaultReps) else "",
        bodyweightReps = if (type == ExerciseType.BODYWEIGHT) whole(existing.defaultReps) else "",
        notes = existing.notes ?: "",
        gymId = existing.gymId,
        primaryMuscles = existing.primaryMuscles.map(::normalizeMuscle).filter { it.isNotEmpty() }.distinct(),
        rest = existing.restSeconds?.let(::formatRestMinSec) ?: "",
        rir = if (type == ExerciseType.CARDIO) "" else existing.rirTarget?.toString() ?: "",
        alternativeId = existing.alternativeExerciseId
    )
}

/** Initial form contents when importing [external], with the suggested defaults per type. */
fun exerciseFormFrom(
    external: ExternalExercise,
    locale: Locale = Locale.getDefault(),
    gymId: Long? = null
): ExerciseFormInput {
    val type = ExerciseCategoryMapper.getExerciseType(external.category)
    val base = ExerciseFormInput(
        name = external.name,
        gymId = gymId,
        primaryMuscles = external.primaryMuscles.map(::normalizeMuscle).filter { it.isNotEmpty() }.distinct(),
        type = type,
        kcal = formatDecimal(getDefaultKcalPerUnit(external), locale)
    )
    return when (type) {
        ExerciseType.STRENGTH -> {
            val weight = when (external.equipment?.lowercase()) {
                "barbell", "dumbbell", "kettlebells" -> 20.0
                else -> 0.0
            }
            base.copy(weight = formatDecimal(weight, locale), reps = "8", sets = "3")
        }
        ExerciseType.CARDIO -> base
        ExerciseType.BODYWEIGHT -> base.copy(
            bodyweightReps = when (external.category.lowercase()) {
                "stretching" -> "1"
                else -> "10"
            }
        )
    }
}
