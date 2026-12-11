package com.offlinelabs.nutcracker.ui.screens.recipes

import com.offlinelabs.nutcracker.data.model.RecipeIngredient
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecipeEditorLogicTest {
    @Test
    fun ingredientSurvivesEncoding() {
        val ingredient = RecipeIngredient(id = 5, recipeId = 2, mealId = 9, quantity = 37.5, unit = ServingSizeUnit.GRAMS, order = 3)
        assertEquals(ingredient, decodeIngredient(encodeIngredient(ingredient)))
    }

    @Test
    fun malformedIngredientsAreDropped() {
        assertNull(decodeIngredient("1|2|3"))
        assertNull(decodeIngredient("a|2|3|4.0|g|0"))
        assertNull(decodeIngredient("1|2|3|4.0|notaunit|0"))
    }

    @Test
    fun emptyRecipeHasNoNutrition() {
        assertEquals(RecipeNutrition(), recipeNutritionTotals(emptyList()))
    }

    @Test
    fun ingredientWithoutItsFoodAddsNothing() {
        val ingredient = RecipeIngredient(recipeId = 1, mealId = 1, quantity = 100.0, unit = ServingSizeUnit.GRAMS)
        assertEquals(RecipeNutrition(), recipeNutritionTotals(listOf(ingredient to null)))
    }

    @Test
    fun draftChange_isComparedWithWhatWasLoaded() {
        val one = RecipeIngredient(recipeId = 1, mealId = 1, quantity = 100.0, unit = ServingSizeUnit.GRAMS)
        val two = one.copy(mealId = 2)
        assertEquals(false, isRecipeDraftChanged("", "", emptyList(), "", "", emptyList()))
        assertEquals(true, isRecipeDraftChanged("Soup", "", emptyList(), "", "", emptyList()))
        assertEquals(true, isRecipeDraftChanged("", "", listOf(one), "", "", emptyList()))
        assertEquals(false, isRecipeDraftChanged("Soup", "x", listOf(one), "Soup", "x", listOf(one)))
        assertEquals(true, isRecipeDraftChanged("Soup", "x", listOf(two), "Soup", "x", listOf(one)))
        assertEquals(true, isRecipeDraftChanged("Soup", "y", listOf(one), "Soup", "x", listOf(one)))
    }
}
