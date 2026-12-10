package com.offlinelabs.nutcracker.ui.screens.recipes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Recipe
import com.offlinelabs.nutcracker.ui.components.AppTopBar
import com.offlinelabs.nutcracker.ui.components.EmptyState
import com.offlinelabs.nutcracker.ui.components.form.ConfirmDeleteDialog
import com.offlinelabs.nutcracker.ui.navigation.AppNavigator
import com.offlinelabs.nutcracker.ui.navigation.Screen
import com.offlinelabs.nutcracker.ui.screens.food.FoodFlowController
import com.offlinelabs.nutcracker.ui.screens.food.ShowFoodFlowMessages

/**
 * "My recipes" as a screen. Tapping a recipe logs it on the day the dashboard shows and returns to
 * the dashboard; the row's buttons open its details or editor, or delete it.
 */
@Composable
fun RecipesScreen(controller: FoodFlowController, navigator: AppNavigator) {
    val recipes: List<Recipe>? by remember { controller.repository.getAllRecipes() }
        .collectAsState<List<Recipe>, List<Recipe>?>(initial = null)
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    ShowFoodFlowMessages(controller, snackbarHostState)

    pendingDeleteId?.let { id ->
        val recipe = recipes?.firstOrNull { it.id == id }
        if (recipe == null) {
            pendingDeleteId = null
        } else {
            ConfirmDeleteDialog(
                title = stringResource(R.string.confirm_delete_recipe_title),
                message = stringResource(R.string.confirm_delete_recipe_message, recipe.name),
                onConfirm = {
                    pendingDeleteId = null
                    controller.deleteRecipe(recipe)
                },
                onDismiss = { pendingDeleteId = null }
            )
        }
    }

    Scaffold(
        topBar = { AppTopBar(title = stringResource(R.string.my_recipes), onBack = { navigator.back() }) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        val list = recipes
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            when {
                list == null -> Unit
                list.isEmpty() -> EmptyState(
                    icon = Icons.Filled.Restaurant,
                    title = stringResource(R.string.recipes_empty_title),
                    message = stringResource(R.string.recipes_empty_message),
                    actionLabel = stringResource(R.string.create_recipe),
                    onAction = { navigator.navigate(Screen.RecipeEditor()) }
                )

                else -> {
                    Button(
                        onClick = { navigator.navigate(Screen.RecipeEditor()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.create_new_recipe))
                    }
                    Spacer(Modifier.height(16.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(list, key = { it.id }) { recipe ->
                            RecipeRow(
                                recipe = recipe,
                                onClick = {
                                    controller.logRecipe(recipe)
                                    navigator.popTo(Screen.Dashboard)
                                },
                                onDetails = { navigator.navigate(Screen.RecipeDetails(recipe.id)) },
                                onEdit = { navigator.navigate(Screen.RecipeEditor(recipe.id)) },
                                onDelete = { pendingDeleteId = recipe.id }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeRow(
    recipe: Recipe,
    onClick: () -> Unit,
    onDetails: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = recipe.name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )
                recipe.description?.let { description ->
                    Text(text = description, style = MaterialTheme.typography.bodySmall, color = secondary)
                }
            }
            IconButton(onClick = onDetails) {
                Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.recipe_view_details), tint = secondary)
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.edit), tint = secondary)
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
