package com.offlinelabs.nutcracker.ui.screens.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.Recipe
import com.offlinelabs.nutcracker.data.model.RecipeIngredient
import com.offlinelabs.nutcracker.ui.components.AppTopBar
import com.offlinelabs.nutcracker.ui.components.form.ConfirmDeleteDialog
import com.offlinelabs.nutcracker.ui.components.items.RecipeIngredientItem
import com.offlinelabs.nutcracker.ui.navigation.AppNavigator
import com.offlinelabs.nutcracker.ui.navigation.Screen
import com.offlinelabs.nutcracker.ui.screens.food.FoodFlowController
import com.offlinelabs.nutcracker.ui.screens.food.ShowFoodFlowMessages

/** One recipe: its description, total nutrition and ingredients, with Log, Edit and Delete. */
@Composable
fun RecipeDetailsScreen(recipeId: Long, controller: FoodFlowController, navigator: AppNavigator) {
    val repository = controller.repository
    // Loaded as flows, so coming back from the editor shows the saved changes
    val loaded by produceState<Pair<Recipe?, Boolean>>(null to false, recipeId) {
        repository.getRecipeById(recipeId).collect { value = it to true }
    }
    val recipe = loaded.first
    val ingredientRows by remember(recipeId) { repository.getIngredientsByRecipeId(recipeId) }
        .collectAsState(initial = emptyList<RecipeIngredient>())
    val meals by remember { repository.getAllMeals() }.collectAsState(initial = emptyList<Meal>())
    val ingredients = remember(ingredientRows, meals) {
        ingredientRows.sortedBy { it.order }.map { row -> row to meals.firstOrNull { it.id == row.mealId } }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    ShowFoodFlowMessages(controller, snackbarHostState)

    if (showDeleteConfirm && recipe != null) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.confirm_delete_recipe_title),
            message = stringResource(R.string.confirm_delete_recipe_message, recipe.name),
            onConfirm = {
                showDeleteConfirm = false
                controller.deleteRecipe(recipe) {
                    if (navigator.current == Screen.RecipeDetails(recipeId)) navigator.back()
                }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = recipe?.name ?: stringResource(R.string.my_recipes),
                onBack = { navigator.back() },
                actions = {
                    if (recipe != null) {
                        IconButton(onClick = { navigator.navigate(Screen.RecipeEditor(recipeId)) }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit))
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = stringResource(R.string.delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        when {
            recipe != null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                recipe.description?.let { description ->
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(16.dp))
                }
                RecipeNutritionCard(remember(ingredients) { recipeNutritionTotals(ingredients) })
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.ingredients),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ingredients) { (ingredient, meal) ->
                        RecipeIngredientItem(
                            ingredient = ingredient,
                            meal = meal,
                            onEdit = {},
                            onDelete = {},
                            readOnly = true
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        controller.logRecipe(recipe)
                        navigator.popTo(Screen.Dashboard)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Text(stringResource(R.string.log_recipe))
                }
            }

            loaded.second -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.recipe_not_found),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )
            }

            else -> Unit
        }
    }
}
