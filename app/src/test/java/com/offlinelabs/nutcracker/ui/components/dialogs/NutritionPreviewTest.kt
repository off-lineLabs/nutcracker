package com.offlinelabs.nutcracker.ui.components.dialogs

import com.offlinelabs.nutcracker.data.mapper.FoodInfoToMealMapper
import com.offlinelabs.nutcracker.data.model.FoodInfo
import com.offlinelabs.nutcracker.data.model.NovaClassification
import com.offlinelabs.nutcracker.data.model.NutritionInfo
import java.util.Locale
import org.junit.Assert.assertEquals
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
        val values = nutritionPreviewValues(food, 150.0, Locale.US)
        assertEquals(meal.calories.toString(), values.calories)
        assertEquals("9.5", values.fiber)
        assertEquals("1,851", values.salt)
        assertEquals(1851.0, meal.sodium_mg, 0.001)
    }

    @Test fun missingIsNullAndZeroIsZero() {
        val missing = nutritionPreviewValues(food(null, null, null), 100.0, Locale.US)
        assertEquals(NutritionPreviewValues(null, null, null, null, null, null), missing)
        val zero = nutritionPreviewValues(food(0.0, 0.0, 0.0), 100.0, Locale.US)
        assertEquals(NutritionPreviewValues("0", "0", "0", "0", "0", "0"), zero)
    }
}
