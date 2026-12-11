package com.offlinelabs.nutcracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * The app's radius scale (S-027), passed to MaterialTheme. Use `MaterialTheme.shapes.*`:
 * - extraSmall 8 dp: chips, small badges, menus, text fields
 * - small 12 dp: list rows, compact cards, buttons with a shape
 * - medium 16 dp: section cards, tiles
 * - large 24 dp: large containers (home card), FAB
 * - extraLarge 28 dp: dialogs, bottom sheets, date picker
 * For fully rounded pills use [PillShape].
 */
val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Fully rounded ends (replaces ad-hoc `RoundedCornerShape(999.dp)` / `50%`). */
val PillShape = RoundedCornerShape(percent = 50)
