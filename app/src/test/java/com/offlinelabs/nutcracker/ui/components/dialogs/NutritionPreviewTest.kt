package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.mapper.FoodInfoToMealMapper
import com.offlinelabs.nutcracker.data.model.FoodInfo
import com.offlinelabs.nutcracker.data.model.NovaClassification
import com.offlinelabs.nutcracker.data.model.NutritionInfo
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NutritionPreviewTest {
    private fun food(calories: Double?, grams: Double?, saltMg: Double?) = FoodInfo(
        name = "x", brand = null, imageUrl = null, nutritionImageUrl = null,
        nutrition = NutritionInfo(
            calories = calories, fat = grams, saturatedFat = null, carbohydrates = grams, proteins = grams,
            sodium = saltMg, fiber = grams, sugars = null, cholesterol = null,
            vitaminC = null, calcium = null, iron = null
        ),
        novaClassification = NovaClassification(0, ""), greenScore = null, nutriscore = null,
        ingredients = null, quantity = null, servingSize = null
    )

    @Test fun valuesAreThoseOfTheSavedFood() {
        val food = food(calories = 449.0, grams = 6.3, saltMg = 1234.0)
        val meal = FoodInfoToMealMapper.mapToMeal(food, servingSizeValue = 150.0)
        val values = nutritionPreviewValues(food, 150.0, locale = Locale.US)
        assertEquals(meal.calories.toString(), values.calories)
        assertEquals("9.5", values.fiber)
        assertEquals("1,851", values.salt)
        assertEquals(1851.0, meal.sodium_mg, 0.001)
    }

    @Test fun theUnitCounts() {
        val food = food(calories = 50.0, grams = 10.0, saltMg = 100.0)
        fun meal(value: Double, unit: ServingSizeUnit) = FoodInfoToMealMapper.mapToMeal(food, value, unit)
        assertEquals(500, meal(1.0, ServingSizeUnit.KILOGRAMS).calories)
        assertEquals(500, meal(1.0, ServingSizeUnit.LITERS).calories)
        assertEquals(50, meal(100.0, ServingSizeUnit.MILLILITERS).calories)
        assertEquals(2.835, meal(1.0, ServingSizeUnit.OUNCES).fiber_g, 0.001)
        assertEquals(236.6, meal(1.0, ServingSizeUnit.CUPS).sodium_mg, 0.1)
        assertEquals(1.0, meal(1.0, ServingSizeUnit.KILOGRAMS).servingSize_value, 0.0)
        assertEquals("500", nutritionPreviewValues(food, 1.0, ServingSizeUnit.KILOGRAMS, Locale.US).calories)
    }

    @Test fun onlyWeightsAndVolumesAreOffered() {
        val offered = ServingSizeUnit.entries.filter(ServingSizeUnit::isMeasurable)
        assertEquals(10, offered.size)
        assertFalse(ServingSizeUnit.SLICES in offered || ServingSizeUnit.PORTIONS in offered || ServingSizeUnit.UNITS in offered)
    }

    @Test fun missingIsNullAndZeroIsZero() {
        val missing = nutritionPreviewValues(food(null, null, null), 100.0, locale = Locale.US)
        assertEquals(NutritionPreviewValues(null, null, null, null, null, null), missing)
        val zero = nutritionPreviewValues(food(0.0, 0.0, 0.0), 100.0, locale = Locale.US)
        assertEquals(NutritionPreviewValues("0", "0", "0", "0", "0", "0"), zero)
    }
}
