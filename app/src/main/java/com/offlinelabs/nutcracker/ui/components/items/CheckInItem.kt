package com.offlinelabs.nutcracker.ui.components.items

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import com.offlinelabs.nutcracker.R
import com.offlinelabs.nutcracker.data.dao.DailyNutritionEntry

/** Home history row of a meal check-in: name, then "Brand · 250 kcal". */
@Composable
fun CheckInItem(
    checkIn: DailyNutritionEntry,
    onEdit: (() -> Unit)? = null
) {
    val kcal = stringResource(R.string.calories_value, checkIn.totalCalories.toInt())
    val brand = checkIn.mealBrand?.takeIf { it.isNotBlank() }
    HistoryRowCard(
        icon = { MealRowIcon(Icons.Rounded.Restaurant) },
        time = formatHistoryTime(checkIn.checkInDateTime),
        name = checkIn.mealName,
        detail = AnnotatedString(if (brand != null) "$brand · $kcal" else kcal),
        onEdit = onEdit
    )
}
