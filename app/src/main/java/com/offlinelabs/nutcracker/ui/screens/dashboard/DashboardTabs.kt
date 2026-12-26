package com.offlinelabs.nutcracker.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.ListSort
import com.offlinelabs.nutcracker.data.MealGrouping
import com.offlinelabs.nutcracker.data.model.Exercise
import com.offlinelabs.nutcracker.data.model.ExerciseLog
import com.offlinelabs.nutcracker.data.model.ExerciseSet
import com.offlinelabs.nutcracker.ui.components.dialogs.DayLog
import com.offlinelabs.nutcracker.ui.components.dialogs.PlannedSet
import com.offlinelabs.nutcracker.data.model.Meal
import com.offlinelabs.nutcracker.data.model.MealCheckIn
import com.offlinelabs.nutcracker.ui.components.dialogs.ExercisePickerContent
import com.offlinelabs.nutcracker.ui.components.dialogs.MealPickerContent
import com.offlinelabs.nutcracker.ui.components.dialogs.mealTypesOf
import com.offlinelabs.nutcracker.ui.components.dialogs.UpdatePlan
import com.offlinelabs.nutcracker.ui.components.dialogs.toMealCheckIn
import com.offlinelabs.nutcracker.ui.components.dialogs.quickCheckIn
import com.offlinelabs.nutcracker.ui.components.gym.GymDropdown
import com.offlinelabs.nutcracker.ui.components.gym.selectedGymOrNull
import com.offlinelabs.nutcracker.ui.components.lists.ListArrangementBar
import com.offlinelabs.nutcracker.ui.components.lists.exerciseGroupingLabel
import com.offlinelabs.nutcracker.ui.components.lists.mealGroupingLabel
import com.offlinelabs.nutcracker.util.logger.AppLogger
import com.offlinelabs.nutcracker.ui.navigation.LocalNavigator
import com.offlinelabs.nutcracker.ui.navigation.Screen
import kotlinx.coroutines.launch

/** The Food tab: the food list with search, scan, recipes, order and grouping. */
@Composable
internal fun DashboardState.FoodTab() {
    // Session-level (not persisted): the eye toggle lists the hidden foods for restoring
    var showHidden by rememberSaveable { mutableStateOf(false) }
    val navigator = LocalNavigator.current
    MealPickerContent(
        meals = meals,
        onAddMeal = { showAddMealDialog = true },
        onSelectMeal = { meal -> showCheckInMealDialog = meal },
        onEditMeal = { meal -> openEditMealDefinition(meal) },
        onSearchMeal = { navigator.navigate(Screen.FoodSearch) },
        onScanBarcode = { showBarcodeScanDialog = true },
        onSelectRecipe = { navigator.navigate(Screen.Recipes) },
        onManageRecipes = { navigator.navigate(Screen.Recipes) },
        registerElementCoordinates = registerElementCoordinates,
        groups = mealGroups,
        canReorder = { mealSort == ListSort.CUSTOM },
        onReorder = { key, ids -> saveMealOrder(key, ids) },
        arrangementBar = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ListArrangementBar(
                    sort = mealSort,
                    descending = mealDescending,
                    onSortChange = { changeMealSort(it) },
                    onDescendingChange = { changeMealDescending(it) },
                    grouping = mealGrouping,
                    groupings = MealGrouping.entries,
                    groupingLabel = { mealGroupingLabel(it) },
                    onGroupingChange = { changeMealGrouping(it) },
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showHidden = !showHidden }) {
                    Icon(
                        imageVector = if (showHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = stringResource(
                            if (showHidden) R.string.hide_hidden_foods else R.string.show_hidden_foods
                        ),
                        tint = if (showHidden) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        hiddenMeals = hiddenFoods,
        showHidden = showHidden,
        onRestoreMeal = { restoreMeal(it) },
        controlsFirst = controlsFirst,
        dayCheckIns = remember(dailyMealCheckIns) { dailyMealCheckIns.map { it.toMealCheckIn() } },
        lastServings = mealLastServings,
        lastServingsByCategory = mealLastServingsByCategory,
        onQuickCheckIn = { meal, multiplier, categoryId -> quickCheckInMeal(meal, multiplier, categoryId) },
        onUpdateCheckIn = { checkIn, multiplier -> updateMealCheckIn(checkIn, multiplier) },
        onRemoveCheckIn = { removeMealCheckIns(listOf(it)) },
        onRemoveCheckIns = { removeMealCheckIns(it) },
        onHideMeal = { hideMeal(it) }
    )
}

/**
 * The Exercise tab: gym dropdown, routines, the exercise list (order, grouping, swipe actions)
 * and the rows' quick check-in.
 */
@Composable
internal fun DashboardState.ExerciseTab() {
    val navigator = LocalNavigator.current
    ExercisePickerContent(
        exercises = listedExercises,
        groups = exerciseGroups,
        // In custom order rows drag; inside a routine group that edits the routine's own order
        canReorder = { exerciseSort == ListSort.CUSTOM },
        onReorder = { key, ids -> saveExerciseOrder(key, ids) },
        arrangementBar = {
            ListArrangementBar(
                sort = exerciseSort,
                descending = exerciseDescending,
                onSortChange = { changeExerciseSort(it) },
                onDescendingChange = { changeExerciseDescending(it) },
                grouping = effectiveExerciseGrouping,
                groupings = exerciseGroupings,
                groupingLabel = { exerciseGroupingLabel(it) },
                onGroupingChange = { changeExerciseGrouping(it) }
            )
        },
        header = { ExerciseTabHeader() },
        // Room for the workout button, so it never covers the last row
        bottomContentPadding = 96.dp,
        onAddExercise = { showAddExerciseDialog = true },
        onSearchExternal = { navigator.navigate(Screen.ExerciseSearch) },
        onSelectExercise = { exercise -> showUnifiedExerciseDetailDialog = exercise },
        onEditExercise = { exercise ->
            selectedExerciseForEdit = exercise
            showAddExerciseDialog = true
        },
        controlsFirst = controlsFirst,
        checkedInIds = remember(dailyExerciseLogs) { dailyExerciseLogs.map { it.exerciseId }.toSet() },
        checkedInRoutineKeys = remember(dailyExerciseLogs) { dailyExerciseLogs.map { it.exerciseId to it.routineId }.toSet() },
        maxWeights = exerciseMaxWeights,
        lastReps = exerciseLastReps,
        onQuickCheckIn = { exercise, value, reps, routineId, slot -> quickCheckInExercise(exercise, value, reps, routineId, slot) },
        onRemoveCheckIns = { exercise, routineId, slot -> removeDayCheckIns(exercise, routineId, slot) },
        dayLogs = remember(dailyExerciseLogs) {
            dailyExerciseLogs.map { DayLog(it.logId, it.exerciseId, it.routineId, it.logDateTime, it.routineSlotExerciseId) }
        },
        daySets = dailyExerciseSets,
        onCheckInSets = { exercise, sessionLogId, sets, routineId, slot -> checkInExerciseSets(exercise, sessionLogId, sets, routineId, slot) },
        onUncheckSet = { exercise, logId, setIndex -> uncheckSetWithUndo(exercise, logId, setIndex) },
        onDeleteExercise = { confirmDeleteExercise(it) },
        exercisesById = remember(exercises) { exercises.associateBy { it.id } },
        viewGymId = selectedGymForList,
        flipOverride = { routineId, exerciseId -> rowFlipOverride(routineId, exerciseId) },
        onFlipChange = { routineId, exerciseId, flipped -> setRowFlip(routineId, exerciseId, flipped) }
    )
}

@Composable
private fun DashboardState.ExerciseTabHeader() {
    // One compact row (S-081): the gym chip and the routines entry, so the list starts higher
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GymDropdown(
            selectedGym = selectedGymOrNull(gymSelection, gyms),
            gyms = gyms,
            onSelectAll = { selectGym(null) },
            onSelectGym = { selectGym(it) },
            onAddGym = { gymDialogsState.showAdd = true },
            onManageGyms = { gymDialogsState.showManage = true },
            // The gym takes the space the Routines button doesn't need
            modifier = Modifier.weight(1f),
            fillWidth = true
        )
        OutlinedButton(
            onClick = { showRoutines = true },
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
        ) {
            Icon(Icons.Filled.FormatListNumbered, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            val routinesLabel = stringResource(R.string.routines_button)
            Text(
                text = if (listedRoutines.isEmpty()) routinesLabel else stringResource(R.string.pair_dot_format, routinesLabel, listedRoutines.size.toString()),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Quick check-in from the row: the wheels' values plus the exercise's defaults, on the day shown,
 * remembering the routine group it was ticked in (if any).
 */
private fun DashboardState.quickCheckInExercise(exercise: Exercise, value: Double, reps: Int, routineId: Long?, slotExerciseId: Long? = null) {
    coroutineScope.launch {
        try {
            val quick = quickCheckIn(exercise, value, reps)
            foodLogRepository.insertExerciseLog(
                ExerciseLog.create(
                    exerciseId = exercise.id,
                    weight = quick.weight,
                    reps = quick.reps,
                    sets = quick.sets,
                    caloriesBurned = quick.caloriesBurned,
                    notes = null,
                    customDateTime = newCheckInDateTime(),
                    routineId = routineId,
                    routineSlotExerciseId = slotExerciseId
                )
            )
            showCheckInLoggedSnackbar(context.getString(R.string.exercise_check_in_completed_success))
        } catch (e: Exception) {
            AppLogger.exception("DashboardScreen", "Quick check-in failed", e)
            snackbarHostState.showSnackbar(message = context.getString(R.string.failed_to_complete_exercise_check_in))
        }
    }
}

/**
 * Unticking removes that day's check-ins of the exercise, with Undo: in a routine group the ones
 * made under that routine (and those without one, which show there too), elsewhere all of them.
 */
private fun DashboardState.removeDayCheckIns(exercise: Exercise, routineId: Long?, slotExerciseId: Long? = null) {
    coroutineScope.launch {
        // In a routine group the slot is cleared: the original's logs and every stand-in for it
        val removed = if (routineId != null) {
            foodLogRepository.removeSlotCheckIns(slotExerciseId ?: exercise.id, selectedDateString, routineId)
        } else {
            foodLogRepository.removeExerciseCheckIns(exercise.id, selectedDateString, routineId)
        }
        if (removed.isNotEmpty()) {
            clearSnackbarsForUndo()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.quick_check_ins_removed),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) foodLogRepository.restoreExerciseLogs(removed)
        }
    }
}

/**
 * Unticks one set of a strength exercise (its badge in the set list), with Undo putting the set
 * back (and its check-in, if that was the last set).
 */
private fun DashboardState.uncheckSetWithUndo(exercise: Exercise, logId: Long, setIndex: Int) {
    val kcalPerSet = exercise.kcalBurnedPerUnit ?: 0.0
    coroutineScope.launch {
        val unchecked = try {
            foodLogRepository.uncheckSetForUndo(logId, setIndex, kcalPerSet)
        } catch (e: Exception) {
            AppLogger.exception("DashboardScreen", "Set removal failed", e)
            null
        } ?: return@launch
        clearSnackbarsForUndo()
        val result = snackbarHostState.showSnackbar(
            message = context.getString(R.string.set_removed, setIndex + 1),
            actionLabel = context.getString(R.string.undo),
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) foodLogRepository.restoreUncheckedSet(unchecked, kcalPerSet)
    }
}

/**
 * Ticks sets of a strength exercise from its row or set list, each with its own weight and reps,
 * on the day shown (the tick time is kept per set): into the day's session, or a new check-in
 * under the group's routine. Starting a session shows the "Logged" message.
 */
private fun DashboardState.checkInExerciseSets(exercise: Exercise, sessionLogId: Long?, sets: List<PlannedSet>, routineId: Long?, slotExerciseId: Long? = null) {
    if (sets.isEmpty()) return
    coroutineScope.launch {
        try {
            val at = newCheckInDateTime()
            val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.ROOT).format(at)
            // The summary is recomputed from the sets once they're stored
            val newLog = ExerciseLog.create(
                exerciseId = exercise.id,
                weight = sets.maxOf { it.weight },
                reps = sets.last().reps,
                sets = sets.size,
                caloriesBurned = 0.0,
                customDateTime = at,
                routineId = routineId,
                routineSlotExerciseId = slotExerciseId
            )
            foodLogRepository.checkInSets(
                sessionLogId,
                newLog,
                sets.map { ExerciseSet(logId = 0, setIndex = it.index, weight = it.weight, reps = it.reps, completedAt = stamp) },
                exercise.kcalBurnedPerUnit ?: 0.0
            )
            if (sessionLogId == null) showCheckInLoggedSnackbar(context.getString(R.string.exercise_check_in_completed_success))
        } catch (e: Exception) {
            AppLogger.exception("DashboardScreen", "Set check-in failed", e)
            snackbarHostState.showSnackbar(message = context.getString(R.string.failed_to_complete_exercise_check_in))
        }
    }
}

/**
 * Quick check-in of a food from its row: the portion wheel, on the day shown, under the group's meal
 * type, or else the food's own when it has exactly one.
 */
private fun DashboardState.quickCheckInMeal(meal: Meal, servingMultiplier: Double, mealCategoryId: Long?) {
    val type = mealCategoryId ?: mealTypesOf(meal.id, mealCategories, mealCategoryLinks).singleOrNull()?.id
    coroutineScope.launch {
        try {
            foodLogRepository.insertMealCheckIn(
                MealCheckIn.create(
                    mealId = meal.id,
                    servingSize = servingMultiplier,
                    customDateTime = newCheckInDateTime(),
                    mealCategoryId = type
                )
            )
            showCheckInLoggedSnackbar(context.getString(R.string.check_in_completed_success))
        } catch (e: Exception) {
            AppLogger.exception("DashboardScreen", "Quick meal check-in failed", e)
            snackbarHostState.showSnackbar(message = context.getString(R.string.check_in_completed_error))
        }
    }
}

/**
 * A food log's amount wheel (on its row, or in the row's log list): the check-in gets
 * [servingMultiplier], with Undo putting it back as it was.
 */
private fun DashboardState.updateMealCheckIn(checkIn: MealCheckIn, servingMultiplier: Double) {
    val plan = UpdatePlan(checkIn.copy(servingSize = servingMultiplier), emptyList())
    val before = listOf(checkIn)
    coroutineScope.launch {
        try {
            foodLogRepository.applyCheckInUpdate(plan)
            // Replace a showing "Logged · View" so the Undo lands under the finger right away
            clearSnackbarsForUndo()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.food_log_updated),
                actionLabel = context.getString(R.string.undo),
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) foodLogRepository.restoreMealCheckIns(before)
        } catch (e: Exception) {
            AppLogger.exception("DashboardScreen", "Food log update failed", e)
            snackbarHostState.showSnackbar(message = context.getString(R.string.check_in_completed_error))
        }
    }
}

/**
 * Removes food logs: one (its tick in a row's log list) or a group's day (the row's tick), with
 * Undo putting them all back.
 */
private fun DashboardState.removeMealCheckIns(checkIns: List<MealCheckIn>) {
    if (checkIns.isEmpty()) return
    coroutineScope.launch {
        try {
            checkIns.forEach { foodLogRepository.deleteMealCheckIn(it) }
        } catch (e: Exception) {
            AppLogger.exception("DashboardScreen", "Food log removal failed", e)
            return@launch
        }
        clearSnackbarsForUndo()
        val result = snackbarHostState.showSnackbar(
            message = context.getString(if (checkIns.size > 1) R.string.food_logs_removed else R.string.food_log_removed),
            actionLabel = context.getString(R.string.undo),
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) foodLogRepository.restoreMealCheckIns(checkIns)
    }
}

/**
 * Hides [meal] at once (from the row's swipe actions or its edit form), with Undo. Its picture and
 * check-ins stay; the Food tab's eye toggle lists it for restoring.
 */
internal fun DashboardState.hideMeal(meal: Meal, onHidden: () -> Unit = {}) {
    coroutineScope.launch {
        try {
            foodLogRepository.hideMeal(meal)
        } catch (e: Exception) {
            AppLogger.exception("DashboardScreen", "Failed to hide meal", e, mapOf(
                "mealId" to meal.id.toString(),
                "mealName" to meal.name
            ))
            snackbarHostState.showSnackbar(
                message = context.getString(R.string.failed_to_delete_meal_with_reason)
            )
            return@launch
        }
        onHidden()
        clearSnackbarsForUndo()
        val result = snackbarHostState.showSnackbar(
            message = context.getString(R.string.food_hidden),
            actionLabel = context.getString(R.string.undo),
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) foodLogRepository.restoreMeal(meal.id)
    }
}

/** Makes a hidden food visible again (the eye button of a hidden row). */
internal fun DashboardState.restoreMeal(meal: Meal) {
    coroutineScope.launch {
        try {
            foodLogRepository.restoreMeal(meal.id)
        } catch (e: Exception) {
            AppLogger.exception("DashboardScreen", "Failed to restore meal", e, mapOf("mealId" to meal.id.toString()))
            return@launch
        }
        snackbarHostState.showSnackbar(message = context.getString(R.string.food_restored), duration = SnackbarDuration.Short)
    }
}

/** Asks before deleting [exercise] (from the row's swipe actions or its edit form). */
internal fun DashboardState.confirmDeleteExercise(exercise: Exercise, onDeleted: () -> Unit = {}) {
    pendingDelete = PendingDelete(
        title = context.getString(R.string.confirm_delete_exercise_title),
        message = context.getString(R.string.confirm_delete_exercise_message, exercise.name)
    ) {
        coroutineScope.launch {
            try {
                foodLogRepository.deleteExercise(exercise)
                snackbarHostState.showSnackbar(message = context.getString(R.string.exercise_deleted_success))
            } catch (e: Exception) {
                AppLogger.exception("DashboardScreen", "Failed to delete exercise", e, mapOf(
                    "exerciseId" to exercise.id.toString(),
                    "exerciseName" to exercise.name
                ))
                snackbarHostState.showSnackbar(
                    message = context.getString(R.string.failed_to_delete_exercise_with_reason)
                )
            }
        }
        onDeleted()
    }
}
