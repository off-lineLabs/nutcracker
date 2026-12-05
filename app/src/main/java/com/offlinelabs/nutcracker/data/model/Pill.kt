package com.offlinelabs.nutcracker.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A supplement.
 *
 * @param iconKey key of a preset icon (see SupplementIcons); null or unknown = the default pill icon.
 * @param reminderMinutes daily reminder as minute of the day (0..1439); null = no reminder.
 */
@Entity(tableName = "pills")
data class Pill(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val iconKey: String? = null,
    val reminderMinutes: Int? = null
)
