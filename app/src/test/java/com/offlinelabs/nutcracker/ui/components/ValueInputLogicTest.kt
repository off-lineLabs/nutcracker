package com.offlinelabs.nutcracker.ui.components

import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import com.offlinelabs.nutcracker.ui.components.dialogs.portionWheelValues
import com.offlinelabs.nutcracker.ui.components.dialogs.quickWheelValues
import com.offlinelabs.nutcracker.ui.components.dialogs.roundPortion
import com.offlinelabs.nutcracker.ui.components.form.FieldError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ValueInputLogicTest {

    @Test
    fun roundPortion_keepsTypedDecimals() {
        assertEquals(150.5, roundPortion(150.49999999999999, ServingSizeUnit.GRAMS), 0.0)
        assertEquals(1.5, roundPortion(1.5, ServingSizeUnit.PIECES), 0.0)
        assertEquals(1.255, roundPortion(1.255, ServingSizeUnit.KILOGRAMS), 0.0)
    }

    @Test
    fun withWheelValue_insertsOffWheelValuesInOrder() {
        val values = listOf(42.5, 43.5, 44.5)
        assertSame(values, withWheelValue(values, 43.5))
        assertEquals(listOf(42.5, 43.5, 43.7, 44.5), withWheelValue(values, 43.7))
        assertEquals(listOf(42.5, 43.5, 44.5, 500.0), withWheelValue(values, 500.0))
        assertEquals(listOf(1.0, 42.5, 43.5, 44.5), withWheelValue(values, 1.0))
        assertEquals(listOf(42.5, 43.5000000001, 44.5), withWheelValue(values, 43.5000000001))
    }

    @Test
    fun quickWheelValues_haveNoFloatNoise() {
        assertTrue(44.7 in quickWheelValues(43.7, 300))
    }

    @Test
    fun portionWheel_keepsThreeDecimalsAndStaysSmallForHugeAmounts() {
        assertTrue(0.125 in portionWheelValues(0.125, ServingSizeUnit.KILOGRAMS))
        val huge = portionWheelValues(MAX_TYPED_AMOUNT, ServingSizeUnit.KILOGRAMS)
        assertTrue(huge.size <= 2001)
        assertTrue(MAX_TYPED_AMOUNT in huge)
    }

    @Test
    fun validation_perKind() {
        assertEquals(41.25, parseValueInput(ValueInputKind.WEIGHT, "41,25")!!, 0.0)
        assertNull(validateValueInput(ValueInputKind.WEIGHT, "0"))
        assertEquals(FieldError.InvalidNumber, validateValueInput(ValueInputKind.WEIGHT, "10000"))
        assertEquals(150.0, parseValueInput(ValueInputKind.REPS, "150")!!, 0.0)
        assertNull(validateValueInput(ValueInputKind.REPS, "0"))
        assertEquals(FieldError.InvalidNumber, validateValueInput(ValueInputKind.REPS, "1.5"))
        assertEquals(FieldError.MustBePositive, validateValueInput(ValueInputKind.MINUTES, "0"))
        assertEquals(150.5, parseValueInput(ValueInputKind.AMOUNT, "150,5")!!, 0.0)
        assertEquals(FieldError.InvalidNumber, validateValueInput(ValueInputKind.AMOUNT, "150.55"))
        assertNull(validateValueInput(ValueInputKind.AMOUNT, "1.255", maxDecimals = 3))
        assertEquals(FieldError.MustBePositive, validateValueInput(ValueInputKind.AMOUNT, "0"))
        assertEquals(FieldError.Required, validateValueInput(ValueInputKind.AMOUNT, ""))
    }
}
