package com.offlinelabs.nutcracker.ui.screens.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.first
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.Recipe
import com.offlinelabs.nutcracker.data.model.RecipeIngredient
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import com.offlinelabs.nutcracker.ui.components.AppTopBar
import com.offlinelabs.nutcracker.ui.components.form.AppAlertDialog
import com.offlinelabs.nutcracker.ui.components.form.AppDialogDismissButton
import com.offlinelabs.nutcracker.ui.components.form.ConfirmDeleteDialog
import com.offlinelabs.nutcracker.ui.components.form.DiscardChangesDialog
import androidx.activity.compose.BackHandler
import com.offlinelabs.nutcracker.ui.components.form.FormDefaults
import com.offlinelabs.nutcracker.ui.components.form.FormDialog
import com.offlinelabs.nutcracker.ui.components.form.FormDialogActions
import com.offlinelabs.nutcracker.ui.components.form.FormDialogSurface
import com.offlinelabs.nutcracker.ui.components.form.QuantityUnitInput
import com.offlinelabs.nutcracker.ui.components.form.formatDecimal
import com.offlinelabs.nutcracker.ui.components.form.parseDecimal
import com.offlinelabs.nutcracker.ui.components.form.validateDecimal
import com.offlinelabs.nutcracker.ui.components.items.MealItem
import com.offlinelabs.nutcracker.ui.components.items.RecipeIngredientItem
import com.offlinelabs.nutcracker.ui.navigation.AppNavigator
import com.offlinelabs.nutcracker.ui.navigation.Screen
import com.offlinelabs.nutcracker.ui.screens.food.FoodFlowController
import com.offlinelabs.nutcracker.ui.screens.food.ShowFoodFlowMessages
import com.offlinelabs.nutcracker.ui.theme.FoodLogTheme

/**
 * True when the recipe draft differs from the values the editor started with (empty for a new
 * recipe): name, description (blank = none) or the ingredient list. Used for the E-019 discard prompt.
 */
internal fun isRecipeDraftChanged(
    name: String, description: String, draft: List<RecipeIngredient>,
    baseName: String, baseDescription: String, baseDraft: List<RecipeIngredient>
): Boolean = name != baseName || description != baseDescription || draft != baseDraft

/** An ingredient as one string, so the editor's draft survives rotation (inverse: [decodeIngredient]). */
internal fun encodeIngredient(ingredient: RecipeIngredient): String =
    listOf(
        ingredient.id, ingredient.recipeId, ingredient.mealId, ingredient.quantity,
        ingredient.unit.abbreviation, ingredient.order
    ).joinToString("|")

/** Null for a malformed string or an unknown unit. */
internal fun decodeIngredient(encoded: String): RecipeIngredient? {
    val parts = encoded.split("|")
    if (parts.size != 6) return null
    return try {
        RecipeIngredient(
            id = parts[0].toLong(),
            recipeId = parts[1].toLong(),
            mealId = parts[2].toLong(),
            quantity = parts[3].toDouble(),
            unit = ServingSizeUnit.fromAbbreviation(parts[4]) ?: return null,
            order = parts[5].toInt()
        )
    } catch (_: NumberFormatException) {
        null
    }
}

private val IngredientsSaver: Saver<List<RecipeIngredient>, Any> = listSaver(
    save = { list -> list.map(::encodeIngredient) },
    restore = { saved -> saved.mapNotNull { decodeIngredient(it) } }
)

/**
 * Creates a recipe ([recipeId] null) or edits one. The draft (name, description, ingredients) is
 * saved across rotation. Saving goes through [FoodFlowController.saveRecipe] and then goes Back;
 * the screen underneath shows the outcome.
 */
@Composable
fun RecipeEditorScreen(recipeId: Long?, controller: FoodFlowController, navigator: AppNavigator) {
    val repository = controller.repository
    val meals by remember { repository.getAllMeals() }.collectAsState(initial = emptyList<Meal>())
    // The stored recipe when editing (null while loading, and for a new recipe)
    val existing by produceState<Recipe?>(null, recipeId) {
        value = recipeId?.let { repository.getRecipeById(it).first() }
    }
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable(stateSaver = IngredientsSaver) { mutableStateOf(emptyList<RecipeIngredient>()) }
    // True once the stored recipe filled the form (a new recipe starts filled), so rotation doesn't reset it
    var initialized by rememberSaveable { mutableStateOf(recipeId == null) }
    // What the form was filled with (empty for a new recipe); the draft is "dirty" when it differs
    var baseName by rememberSaveable { mutableStateOf("") }
    var baseDescription by rememberSaveable { mutableStateOf("") }
    var baseDraft by rememberSaveable(stateSaver = IngredientsSaver) { mutableStateOf(emptyList<RecipeIngredient>()) }
    var showDiscard by rememberSaveable { mutableStateOf(false) }
    var saving by rememberSaveable { mutableStateOf(false) }
    var showMealSelector by rememberSaveable { mutableStateOf(false) }
    var editingIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var deleteIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    ShowFoodFlowMessages(controller, snackbarHostState)

    LaunchedEffect(recipeId, existing) {
        val recipe = existing
        if (!initialized && recipeId != null && recipe != null) {
            name = recipe.name
            description = recipe.description.orEmpty()
            draft = repository.getIngredientsByRecipeIdSync(recipeId).sortedBy { it.order }
            baseName = name
            baseDescription = description
            baseDraft = draft
            initialized = true
        }
    }

    val isDirty = initialized && isRecipeDraftChanged(name, description, draft, baseName, baseDescription, baseDraft)
    fun requestBack() {
        if (isDirty && !saving) showDiscard = true else navigator.back()
    }
    BackHandler(enabled = isDirty && !saving) { showDiscard = true }
    if (showDiscard) {
        DiscardChangesDialog(
            onKeepEditing = { showDiscard = false },
            onDiscard = {
                showDiscard = false
                navigator.back()
            }
        )
    }

    val ingredients = remember(draft, meals) {
        draft.map { ingredient -> ingredient to meals.firstOrNull { it.id == ingredient.mealId } }
    }
    val nutrition = remember(ingredients) { recipeNutritionTotals(ingredients) }
    val canSave = initialized && !saving && name.isNotBlank() && draft.isNotEmpty() &&
        (recipeId == null || existing != null)

    deleteIndex?.let { index ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.confirm_delete_ingredient_title),
            message = stringResource(R.string.confirm_delete_ingredient_message, ingredients.getOrNull(index)?.second?.name.orEmpty()),
            onConfirm = {
                draft = draft.filterIndexed { i, _ -> i != index }
                deleteIndex = null
            },
            onDismiss = { deleteIndex = null }
        )
    }
    editingIndex?.let { index ->
        val (ingredient, meal) = ingredients.getOrNull(index) ?: run { editingIndex = null; return@let }
        EditIngredientQuantityDialog(
            ingredient = ingredient,
            meal = meal,
            onDismiss = { editingIndex = null },
            onSave = { updated ->
                draft = draft.mapIndexed { i, old -> if (i == index) updated else old }
                editingIndex = null
            }
        )
    }
    if (showMealSelector) {
        SelectMealForIngredientDialog(
            meals = meals,
            onDismiss = { showMealSelector = false },
            onMealSelected = { meal ->
                // Add the ingredient with the food's own serving as its quantity
                draft = draft + RecipeIngredient(
                    recipeId = recipeId ?: 0L,
                    mealId = meal.id,
                    quantity = meal.servingSize_value,
                    unit = meal.servingSize_unit,
                    order = draft.size
                )
                showMealSelector = false
            }
        )
    }

    Scaffold(
        topBar = {
            AppTopBar(
                title = stringResource(if (recipeId != null) R.string.edit_recipe else R.string.create_recipe),
                onBack = { requestBack() }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.recipe_name)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.description_optional)) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                }
                item {
                    Button(onClick = { showMealSelector = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.add_ingredient))
                    }
                }
                if (ingredients.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.no_ingredients_added),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(ingredients.size) { index ->
                        val (ingredient, meal) = ingredients[index]
                        RecipeIngredientItem(
                            ingredient = ingredient,
                            meal = meal,
                            onEdit = { editingIndex = index },
                            onDelete = { deleteIndex = index }
                        )
                    }
                }
                item { RecipeNutritionCard(nutrition) }
            }
            Button(
                onClick = {
                    val recipe = existing?.copy(name = name, description = description.ifBlank { null })
                        ?: Recipe(name = name, description = description.ifBlank { null })
                    val list = draft.mapIndexed { index, ingredient -> ingredient.copy(order = index) }
                    saving = true
                    controller.saveRecipe(recipe, list) {
                        saving = false
                        if (navigator.current == Screen.RecipeEditor(recipeId)) navigator.back()
                    }
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text(stringResource(R.string.save))
            }
        }
    }
}

@Composable
private fun EditIngredientQuantityDialog(
    ingredient: RecipeIngredient,
    meal: Meal?,
    onDismiss: () -> Unit,
    onSave: (RecipeIngredient) -> Unit
) {
    var quantity by rememberSaveable { mutableStateOf(formatDecimal(ingredient.quantity)) }
    var selectedUnit by rememberSaveable { mutableStateOf(ingredient.unit) }

    val error = validateDecimal(quantity, required = true, allowZero = false)
    val parsed = parseDecimal(quantity)
    val isValid = error == null && parsed != null && parsed > 0
    val save = {
        if (isValid && parsed != null) {
            onSave(ingredient.copy(quantity = parsed, unit = selectedUnit))
        }
    }

    FormDialog(
        title = stringResource(R.string.edit_ingredient),
        onDismissRequest = onDismiss,
        actions = {
            FormDialogActions(
                confirmText = stringResource(R.string.save),
                onConfirm = save,
                onDismiss = onDismiss,
                confirmEnabled = isValid
            )
        }
    ) {
        EditIngredientContent(
            mealName = meal?.name,
            quantity = quantity,
            onQuantityChange = { quantity = it },
            unit = selectedUnit,
            onUnitChange = { selectedUnit = it },
            errorText = error?.let { stringResource(it.messageRes) },
            onDone = save
        )
    }
}

@Composable
private fun EditIngredientContent(
    mealName: String?,
    quantity: String,
    onQuantityChange: (String) -> Unit,
    unit: ServingSizeUnit,
    onUnitChange: (ServingSizeUnit) -> Unit,
    errorText: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = FormDefaults.colors()
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (mealName != null) {
            Text(
                text = mealName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.content,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        QuantityUnitInput(
            label = stringResource(R.string.quantity),
            amount = quantity,
            onAmountChange = onQuantityChange,
            unit = unit,
            onUnitChange = onUnitChange,
            errorText = errorText,
            imeAction = ImeAction.Done,
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            colors = colors
        )
    }
}

@Composable
private fun EditIngredientPreviewContent(quantity: String, error: String?) {
    Box(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
        FormDialogSurface(
            title = stringResource(R.string.edit_ingredient),
            actions = {
                FormDialogActions(
                    confirmText = stringResource(R.string.save),
                    onConfirm = {},
                    onDismiss = {},
                    confirmEnabled = error == null
                )
            }
        ) {
            EditIngredientContent("Rolled oats", quantity, {}, ServingSizeUnit.GRAMS, {}, error, {})
        }
    }
}

@Preview(name = "Edit ingredient - light", widthDp = 360, heightDp = 400, showBackground = true, backgroundColor = 0xFFFAFBFC)
@Composable
private fun EditIngredientLightPreview() {
    FoodLogTheme(darkTheme = false) { EditIngredientPreviewContent("50", null) }
}

@Preview(name = "Edit ingredient - dark, error", widthDp = 360, heightDp = 400, showBackground = true, backgroundColor = 0xFF0B1426)
@Composable
private fun EditIngredientDarkErrorPreview() {
    FoodLogTheme(darkTheme = true) {
        EditIngredientPreviewContent("abc", stringResource(R.string.form_error_invalid_number))
    }
}

@Composable
private fun SelectMealForIngredientDialog(
    meals: List<Meal>,
    onDismiss: () -> Unit,
    onMealSelected: (Meal) -> Unit
) {
    // Only foods the user can see
    val visibleMeals = meals.filter { it.isVisible }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.select_ingredient)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(visibleMeals) { meal ->
                    MealItem(meal = meal, onMealClick = { onMealSelected(meal) })
                }
            }
        },
        confirmButton = {},
        dismissButton = { AppDialogDismissButton(onClick = onDismiss) }
    )
}
