package com.offlinelabs.nutcracker.ui.components.items

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.offlinelabs.nutcracker.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.offlinelabs.nutcracker.data.dao.DailyNutritionEntry
import com.offlinelabs.nutcracker.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInItem(
    checkIn: DailyNutritionEntry,
    onEdit: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable { onEdit?.invoke() },
        colors = CardDefaults.cardColors(
            containerColor = appContainerBackgroundColor() // Use themed container color
        ),
        shape = MaterialTheme.shapes.small,
        // White on ivory in light: a hairline edge keeps the row distinguishable
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MealRowIcon(Icons.Rounded.Restaurant)

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = checkIn.mealName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = appTextPrimaryColor()
                )
                
                // Show brand if available
                checkIn.mealBrand?.let { brand ->
                    Text(
                        text = brand,
                        style = MaterialTheme.typography.bodySmall,
                        color = appTextSecondaryColor()
                    )
                }
                
                Spacer(modifier = Modifier.height(4.dp))
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.calories_value,
                            checkIn.totalCalories.toInt()
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = appTextSecondaryColor()
                    )
                    
                    if (checkIn.servingSize != 1.0) {
                        Text(
                            text = stringResource(
                                R.string.serving_size_display,
                                checkIn.servingSize
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = appTextTertiaryColor()
                        )
                    }
                }
                
                
                // Show notes if available (never the internal "recipe:<id>" link)
                com.offlinelabs.nutcracker.ui.components.dialogs.visibleCheckInNotes(checkIn.notes).let { notes ->
                    if (notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = appTextTertiaryColor(),
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                    }
                }
                
                // Show time
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatCheckInTime(checkIn.checkInDateTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = appTextSecondaryColor()
                )
            }
        }
    }
}

private fun formatCheckInTime(dateTimeString: String): String {
    return try {
        val inputFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
        val outputFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        val date = inputFormat.parse(dateTimeString)
        date?.let { outputFormat.format(it) } ?: dateTimeString
    } catch (e: Exception) {
        // Log the parsing error for debugging
        com.offlinelabs.nutcracker.util.logger.AppLogger.w("CheckInItem", "Failed to parse date: $dateTimeString", e)
        // Fallback to showing the original string if parsing fails
        dateTimeString
    }
}


