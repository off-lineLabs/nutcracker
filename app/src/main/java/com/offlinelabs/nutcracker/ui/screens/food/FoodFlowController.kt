package com.offlinelabs.nutcracker.ui.screens.food

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import com.offlinelabs.nutcracker.FoodLogApplication
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.model.FoodInfo
import com.offlinelabs.nutcracker.data.model.MealCategory
import com.offlinelabs.nutcracker.data.model.MealCheckIn
import com.offlinelabs.nutcracker.data.model.Recipe
import com.offlinelabs.nutcracker.data.model.RecipeIngredient
import com.offlinelabs.nutcracker.data.model.ServingSizeUnit
import com.offlinelabs.nutcracker.data.model.firstSelectedCategoryId
import com.offlinelabs.nutcracker.data.mapper.FoodInfoToMealMapper
import com.offlinelabs.nutcracker.data.repo.FoodLogRepository
import com.offlinelabs.nutcracker.data.service.ImageDownloadService
import com.offlinelabs.nutcracker.ui.components.dialogs.defaultCheckInDateTime
import com.offlinelabs.nutcracker.util.logger.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Something a food screen did that the screen showing next should tell the user about. */
sealed interface FoodFlowEvent {
    /** A food or recipe was logged; the dashboard shows its "Logged" snackbar (and reloads the day). */
    data class CheckInLogged(val homeMessage: String) : FoodFlowEvent

    /** A plain message for a snackbar on whichever screen is showing. */
    data class Message(val text: String) : FoodFlowEvent
}

/**
 * Messages waiting for a screen to show them. The food screens finish their work after the user
 * has already left them (Back after logging), so the outcome is queued here instead of being
 * returned through a callback. Only compose state, so a screen reading it recomposes on a new event.
 */
class FoodFlowEvents {
    private val queue = mutableStateListOf<FoodFlowEvent>()

    /** Number of events waiting (read it from a `LaunchedEffect` key to react to new ones). */
    val size: Int get() = queue.size

    fun post(event: FoodFlowEvent) {
        queue.add(event)
    }

    /** Removes and returns the oldest event accepted by [accept] (default: any), or null. */
    fun poll(accept: (FoodFlowEvent) -> Boolean = { true }): FoodFlowEvent? {
        val index = queue.indexOfFirst(accept)
        return if (index >= 0) queue.removeAt(index) else null
    }
}

/**
 * The actions of the food search and recipe screens: logging a recipe or a found food on the day
 * the dashboard shows, and saving or deleting recipes. They run in [scope] (the navigation host's),
 * so they finish after the screen that started them was popped, and report through [events].
 * This is the same code the dashboard's Food tab dialogs ran, moved out of them.
 */
class FoodFlowController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val app = context.applicationContext as FoodLogApplication
    val repository: FoodLogRepository = app.foodLogRepository
    val events = FoodFlowEvents()

    /** The day the dashboard shows: where logs go. Kept up to date by the navigation host. */
    var selectedDate: LocalDate = LocalDate.now()

    fun newCheckInDateTime(): java.util.Date = defaultCheckInDateTime(selectedDate)

    /** Logs one serving of [recipe] (a hidden nutrition snapshot meal per log). */
    fun logRecipe(recipe: Recipe) {
        scope.launch {
            try {
                val snapshotMealId = repository.createRecipeSnapshotMeal(recipe.id)
                if (snapshotMealId != null) {
                    repository.insertMealCheckIn(
                        MealCheckIn.create(
                            mealId = snapshotMealId,
                            servingSize = 1.0,
                            notes = "recipe:${recipe.id}",
                            customDateTime = newCheckInDateTime()
                        )
                    )
                    events.post(FoodFlowEvent.CheckInLogged(context.getString(R.string.check_in_completed_success)))
                } else {
                    // Recipe nutrition could not be calculated (e.g., no ingredients)
                    events.post(FoodFlowEvent.Message(context.getString(R.string.check_in_completed_error)))
                }
            } catch (e: Exception) {
                AppLogger.exception("FoodFlow", "Failed to log recipe", e)
                events.post(FoodFlowEvent.Message(context.getString(R.string.check_in_completed_error)))
            }
        }
    }

    fun deleteRecipe(recipe: Recipe, onDeleted: () -> Unit = {}) {
        scope.launch {
            try {
                repository.deleteRecipe(recipe)
                events.post(FoodFlowEvent.Message(context.getString(R.string.recipe_deleted)))
                onDeleted()
            } catch (e: Exception) {
                AppLogger.exception("FoodFlow", "Failed to delete recipe", e)
                events.post(FoodFlowEvent.Message(context.getString(R.string.failed_delete_recipe)))
            }
        }
    }

    /** Inserts (id 0) or updates [recipe] with [ingredients]; [onSaved] runs only when that worked. */
    fun saveRecipe(recipe: Recipe, ingredients: List<RecipeIngredient>, onSaved: () -> Unit) {
        scope.launch {
            try {
                val recipeId = if (recipe.id > 0) {
                    repository.updateRecipe(recipe)
                    // Replace the old ingredients
                    repository.deleteIngredientsByRecipeId(recipe.id)
                    recipe.id
                } else {
                    repository.insertRecipe(recipe)
                }
                repository.insertRecipeIngredients(ingredients.map { it.copy(recipeId = recipeId) })
                events.post(
                    FoodFlowEvent.Message(
                        context.getString(if (recipe.id > 0) R.string.recipe_updated else R.string.recipe_created)
                    )
                )
                onSaved()
            } catch (e: Exception) {
                AppLogger.exception("FoodFlow", "Failed to save recipe", e)
                events.post(FoodFlowEvent.Message(context.getString(R.string.failed_save_recipe)))
            }
        }
    }

    /**
     * Saves a food found by search as a meal ([isVisible] false: only for this check-in) and
     * optionally checks it in on the day shown.
     */
    fun saveFood(
        foodInfo: FoodInfo,
        servingSizeValue: Double,
        servingSizeUnit: ServingSizeUnit,
        isVisible: Boolean,
        checkIn: Boolean,
        categoryIds: List<Long>,
        mealCategories: List<MealCategory>,
        successMessage: String
    ) {
        scope.launch {
            try {
                val mealId = insertMealFromFoodInfo(
                    repository, app.imageDownloadService, app.appScope, foodInfo, servingSizeValue, servingSizeUnit, null, isVisible
                )
                if (categoryIds.isNotEmpty()) repository.setMealCategories(mealId, categoryIds)
                if (checkIn) {
                    repository.insertMealCheckIn(
                        MealCheckIn.create(
                            mealId = mealId,
                            servingSize = 1.0,
                            notes = null,
                            customDateTime = newCheckInDateTime(),
                            mealCategoryId = firstSelectedCategoryId(mealCategories, categoryIds)
                        )
                    )
                    events.post(FoodFlowEvent.CheckInLogged(successMessage))
                } else {
                    events.post(FoodFlowEvent.Message(successMessage))
                }
            } catch (e: Exception) {
                AppLogger.exception("FoodFlow", "Failed to save searched food", e, mapOf("foodName" to foodInfo.name))
                events.post(
                    FoodFlowEvent.Message(
                        context.getString(R.string.failed_to_complete_action_with_reason)
                    )
                )
            }
        }
    }
}

/**
 * Saves a food found by barcode or search as a meal and returns its id right away. Its picture is
 * downloaded afterwards in [imageScope] (it used to hold up the save, and the snackbar, for up to
 * the download's timeouts) and attached when it arrives.
 */
internal suspend fun insertMealFromFoodInfo(
    repository: FoodLogRepository,
    imageDownloadService: ImageDownloadService,
    imageScope: CoroutineScope,
    foodInfo: FoodInfo,
    servingSizeValue: Double,
    servingSizeUnit: ServingSizeUnit,
    barcode: String?,
    isVisible: Boolean
): Long {
    val meal = FoodInfoToMealMapper.mapToMeal(
        foodInfo = foodInfo,
        servingSizeValue = servingSizeValue,
        servingSizeUnit = servingSizeUnit,
        barcode = barcode,
        source = if (barcode != null) "barcode" else "search",
        isVisible = isVisible
    )
    val mealId = repository.insertMeal(meal.copy(localImagePath = null))
    foodInfo.imageUrl?.takeIf { it.isNotBlank() }?.let { url ->
        imageScope.launch { attachDownloadedImage(repository, imageDownloadService, mealId, url) }
    }
    return mealId
}

/**
 * Downloads [imageUrl] and makes it food [mealId]'s picture. The file is deleted again when the
 * food is gone or got a picture meanwhile (e.g. the user picked one while it downloaded).
 */
internal suspend fun attachDownloadedImage(
    repository: FoodLogRepository,
    imageDownloadService: ImageDownloadService,
    mealId: Long,
    imageUrl: String
) {
    val path = imageDownloadService.downloadAndSaveImage(imageUrl) ?: return
    try {
        if (!repository.setMealImageIfMissing(mealId, path)) imageDownloadService.deleteLocalImage(path)
    } catch (e: Exception) {
        AppLogger.exception("FoodFlow", "Failed to attach downloaded image", e, mapOf("mealId" to mealId.toString()))
        imageDownloadService.deleteLocalImage(path)
    }
}

/** Provided by `AppNavigation`; null in previews and tests. */
val LocalFoodFlow = compositionLocalOf<FoodFlowController?> { null }

/** Shows the plain messages the food flows post (the dashboard handles every kind itself). */
@Composable
fun ShowFoodFlowMessages(controller: FoodFlowController, snackbarHostState: SnackbarHostState) {
    LaunchedEffect(controller.events.size) {
        while (true) {
            val message = controller.events.poll { it is FoodFlowEvent.Message } as? FoodFlowEvent.Message ?: break
            snackbarHostState.showSnackbar(message = message.text)
        }
    }
}
