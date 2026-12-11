package com.offlinelabs.nutcracker.ui.screens.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.RecipeIngredient
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import java.util.Locale

/** Whole-recipe nutrition (one serving of the recipe), from its ingredients. */
data class RecipeNutrition(
    val calories: Double = 0.0,
    val carbs: Double = 0.0,
    val protein: Double = 0.0,
    val fat: Double = 0.0,
    val fiber: Double = 0.0,
    val sodium: Double = 0.0
)

/** Sums each ingredient's nutrition scaled by its quantity; an ingredient without its food adds nothing. */
fun recipeNutritionTotals(ingredients: List<Pair<RecipeIngredient, Meal?>>): RecipeNutrition {
    var total = RecipeNutrition()
    ingredients.forEach { (ingredient, meal) ->
        meal ?: return@forEach
        val multiplier = ServingSizeUnit.servingMultiplier(
            quantity = ingredient.quantity,
            unit = ingredient.unit,
            servingValue = meal.servingSize_value,
            servingUnit = meal.servingSize_unit
        )
        total = RecipeNutrition(
            calories = total.calories + meal.calories * multiplier,
            carbs = total.carbs + meal.carbohydrates_g * multiplier,
            protein = total.protein + meal.protein_g * multiplier,
            fat = total.fat + meal.fat_g * multiplier,
            fiber = total.fiber + meal.fiber_g * multiplier,
            sodium = total.sodium + meal.sodium_mg * multiplier
        )
    }
    return total
}

/** The "Total Nutrition" summary card of the recipe editor and the recipe details. */
@Composable
fun RecipeNutritionCard(nutrition: RecipeNutrition, modifier: Modifier = Modifier) {
    @Composable fun grams(value: Double) =
        stringResource(R.string.grams_value_format, String.format(Locale.getDefault(), "%.1f", value))
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.total_nutrition),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = stringResource(R.string.label_value_format, stringResource(R.string.calories_label), stringResource(R.string.calories_value, nutrition.calories.toInt())),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(R.string.label_value_format, stringResource(R.string.protein_label), grams(nutrition.protein)),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = stringResource(R.string.label_value_format, stringResource(R.string.carbs_g), grams(nutrition.carbs)),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stringResource(R.string.label_value_format, stringResource(R.string.fat_g), grams(nutrition.fat)),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
