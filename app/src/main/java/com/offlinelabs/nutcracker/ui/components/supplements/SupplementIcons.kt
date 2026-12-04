package com.offlinelabs.nutcracker.ui.components.supplements

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SetMeal
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.offlinelabs.nutcracker.R

/** One selectable supplement icon. [key] is what is stored in the database and in backups; never rename it. */
data class SupplementIcon(
    val key: String,
    val imageVector: ImageVector,
    @param:StringRes val labelRes: Int
)

/** The preset supplement icons, in picker order. */
object SupplementIcons {
    const val DEFAULT_KEY = "pill"

    val all: List<SupplementIcon> = listOf(
        SupplementIcon(DEFAULT_KEY, Icons.Filled.Medication, R.string.supplement_icon_pill),
        SupplementIcon("liquid", Icons.Filled.Vaccines, R.string.supplement_icon_liquid),
        SupplementIcon("sun", Icons.Filled.WbSunny, R.string.supplement_icon_sun),
        SupplementIcon("drop", Icons.Filled.WaterDrop, R.string.supplement_icon_drop),
        SupplementIcon("fish", Icons.Filled.SetMeal, R.string.supplement_icon_fish),
        SupplementIcon("strength", Icons.Filled.FitnessCenter, R.string.supplement_icon_strength),
        SupplementIcon("blood", Icons.Filled.Bloodtype, R.string.supplement_icon_blood),
        SupplementIcon("herbal", Icons.Filled.Spa, R.string.supplement_icon_herbal),
        SupplementIcon("sleep", Icons.Filled.Bedtime, R.string.supplement_icon_sleep),
        SupplementIcon("brain", Icons.Filled.Psychology, R.string.supplement_icon_brain),
        SupplementIcon("heart", Icons.Filled.Favorite, R.string.supplement_icon_heart),
        SupplementIcon("drink", Icons.Filled.LocalDrink, R.string.supplement_icon_drink),
        SupplementIcon("science", Icons.Filled.Science, R.string.supplement_icon_science),
        SupplementIcon("leaf", Icons.Filled.Eco, R.string.supplement_icon_leaf)
    )

    /** The icon for [key]; the default pill icon for null or unknown keys. */
    fun forKey(key: String?): SupplementIcon =
        all.firstOrNull { it.key == key } ?: all.first()

    /** The key to show as selected in the picker: [key] if known, else the default. */
    fun selectedKey(key: String?): String = forKey(key).key
}
