package com.offlinelabs.nutcracker.ui.components

import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import com.offlinelabs.nutcracker.ui.components.form.FieldError
import com.offlinelabs.nutcracker.ui.components.form.parseDecimal
import com.offlinelabs.nutcracker.ui.components.form.validateDecimal
import com.offlinelabs.nutcracker.ui.components.workout.validateWeight
import com.offlinelabs.nutcracker.ui.components.workout.validateWholeNumber
import kotlin.math.abs

/* Pure logic behind typing a value into a [ValuePicker] box. */

/** What a box holds, which decides how a typed value is checked. */
enum class ValueInputKind { WEIGHT, REPS, MINUTES, AMOUNT }

/** Largest food amount that can be typed (in the food's unit). */
const val MAX_TYPED_AMOUNT = 1_000_000.0

/** Decimals a food amount keeps: three for kg and L (1 g / 1 ml), one otherwise. */
fun amountDecimals(unit: ServingSizeUnit): Int =
    if (unit == ServingSizeUnit.KILOGRAMS || unit == ServingSizeUnit.LITERS) 3 else 1

/**
 * Validates the typed [text]. Weight, reps and minutes follow play mode's limits; a food amount is
 * above zero with at most [maxDecimals] decimals.
 */
fun validateValueInput(kind: ValueInputKind, text: String, maxDecimals: Int = 1): FieldError? = when (kind) {
    ValueInputKind.WEIGHT -> validateWeight(text)
    ValueInputKind.REPS -> validateWholeNumber(text, allowZero = true)
    ValueInputKind.MINUTES -> validateWholeNumber(text, allowZero = false)
    ValueInputKind.AMOUNT -> validateDecimal(text, required = true, allowZero = false) ?: run {
        val decimals = text.trim().replace(',', '.').substringAfter('.', "").trimEnd('0').length
        val value = parseDecimal(text)
        if (value == null || decimals > maxDecimals || value > MAX_TYPED_AMOUNT) FieldError.InvalidNumber else null
    }
}

/** The value typed in [text], or null when [validateValueInput] rejects it. */
fun parseValueInput(kind: ValueInputKind, text: String, maxDecimals: Int = 1): Double? =
    if (validateValueInput(kind, text, maxDecimals) == null) parseDecimal(text) else null

/**
 * [values] (ascending) holding exactly [value], so a wheel can start on it without changing it: an
 * entry that only differs by float noise is replaced, a missing value is inserted in its place.
 */
fun withWheelValue(values: List<Double>, value: Double): List<Double> {
    if (value in values) return values
    val near = values.indexOfFirst { abs(it - value) < 1e-6 }
    if (near >= 0) return values.toMutableList().also { it[near] = value }
    val at = values.indexOfFirst { it > value }.let { if (it < 0) values.size else it }
    return values.toMutableList().also { it.add(at, value) }
}
