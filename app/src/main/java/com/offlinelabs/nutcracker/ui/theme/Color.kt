package com.offlinelabs.nutcracker.ui.theme

import androidx.compose.ui.graphics.Color

// Raw palette. Composables should not use these directly: read MaterialTheme.colorScheme roles,
// AppTheme.extendedColors or the accessors in AppColors.kt. Contrast pairs are checked by
// ContrastTest (unit test), so change values here only together with that test passing.

// ===== BRAND (protected identity: keep these fill values) =====
val BrandNavy = Color(0xFF0B1426)        // Dark navy: dark page background, light-mode ink
val BrandNavyLight = Color(0xFF283D59)   // Navy: dark surface/dialog, light-mode primary
val BrandRed = Color(0xFFA62934)         // Red: exercise fills, light-mode red text/error
val BrandGold = Color(0xFFA66A21)        // Gold: meal fills
val BrandGoldLight = Color(0xFFD9A25F)   // Light gold: highlights, dark tertiary fill

// ===== TEXT TINTS OF THE BRAND (S-005) =====
// Gold/red used as text. The fills above stay as they are; these pass 4.5:1 on their surfaces.
val BrandRedLight = Color(0xFFF2A9AF)    // Red text/error on dark navy surfaces
val GoldTextDark = Color(0xFFE6BA80)     // Gold text on dark navy surfaces
val GoldTextLight = Color(0xFF85551A)    // Darkened gold: text and tertiary fill on light
val GoldOnNavy = Color(0xFFF2CC96)       // Gold content on the dark primary container
val GoldOnInverse = Color(0xFFEBC48E)    // Snackbar action (inversePrimary) on the dark inverse surface

// ===== DARK: ONE NAVY RAMP (S-009, S-018) =====
val NavyLowest = Color(0xFF070E1C)       // surfaceContainerLowest
val NavyLow = Color(0xFF132036)          // surfaceContainerLow (sheets, page gradient end)
val NavyContainer = Color(0xFF1B2B45)    // surfaceContainer (menus, tab bar, home card)
val NavyHighest = Color(0xFF314566)      // surfaceContainerHighest
val NavyVariant = Color(0xFF34496A)      // surfaceVariant / surfaceBright (cards inside dialogs)
val NavyPrimaryContainer = Color(0xFF2E4A70)
val NavyInverse = Color(0xFF34507A)      // Snackbar container in dark
val NavyOutline = Color(0xFF8FA2BD)      // Field borders, >= 3:1 on every navy surface
val NavyOutlineVariant = Color(0xFF4B5F7A) // Decorative dividers, progress tracks
val NavyOnVariant = Color(0xFFBCCADC)    // Secondary text on navy
val SteelPrimary = Color(0xFFA3C0E0)     // Dark primary: light steel tint of the navy (S-004)
val RedContainerDark = Color(0xFF5C1F29)
val OnRedContainerDark = Color(0xFFFFD9DC)
val GoldContainerDark = Color(0xFF553A16)
val OnGoldContainerDark = Color(0xFFFFDDB0)

// ===== LIGHT: WARM OFF-WHITE RAMP (S-006, S-008) =====
val Ivory = Color(0xFFF7F4EE)            // Page background
val WarmLow = Color(0xFFFBF9F5)          // surfaceContainerLow
val WarmContainer = Color(0xFFF2EEE6)    // surfaceContainer
val WarmHigh = Color(0xFFECE7DE)         // surfaceContainerHigh
val WarmHighest = Color(0xFFE6E0D5)      // surfaceContainerHighest
val WarmVariant = Color(0xFFECE6DB)      // surfaceVariant
val WarmDim = Color(0xFFE2DCD1)          // surfaceDim
val WarmOutline = Color(0xFF7A7468)      // Field borders, >= 3:1 on every warm surface
val WarmOutlineVariant = Color(0xFFD6CFC3) // Card edges and dividers (decorative)
val SlateOnVariant = Color(0xFF4A5160)   // Secondary text on warm surfaces
val SteelContainerLight = Color(0xFFD7E2EF)
val RedContainerLight = Color(0xFFF8DADC)
val OnRedContainerLight = Color(0xFF5E0F18)
val GoldContainerLight = Color(0xFFF6E3C8)
val OnGoldContainerLight = Color(0xFF4A2D07)
val InkContainer = Color(0xFF1B2B45)     // Snackbar container in light

// ===== SEMANTIC =====
val Success = Color(0xFF08703A)          // Positive values on light surfaces
val SuccessLight = Color(0xFF34D399)     // Positive values on dark surfaces
val ExceededColor = Color(0xFF9C3E3A)    // Exceeded goal, light surfaces
val ExceededColorDark = Color(0xFFF4A19B) // Exceeded goal, dark surfaces
val ProteinFiberColor = Color(0xFF386A48) // Protein/fiber over goal (good), light surfaces
val ProteinFiberColorDark = Color(0xFF93CDA2) // Protein/fiber over goal (good), dark surfaces

// ===== CALORIE RING (protected: keep exactly) =====
val CalorieRingTrack = Color(0xFF374151)
val CalorieRingProgress = Color(0xFFFFA94D)

// ===== NUTRIENT COLORS (S-017 postponed: keep exactly) =====
val NutrientCarbs = Color(0xFF60A5FA)
val NutrientCarbsDark = Color(0xFF2563EB)
val NutrientProtein = Color(0xFFF87171)
val NutrientProteinDark = Color(0xFFDC2626)
val NutrientFat = Color(0xFFFBBF24)
val NutrientFatDark = Color(0xFFD97706)
val NutrientFiber = Color(0xFF10B981)
val NutrientFiberDark = Color(0xFF059669)

// ===== COMPONENT COLORS =====
val ToggleOff = Color(0xFF9E9E9E)        // Exercise/TEF booster toggles when off
val FabMealLight = BrandGoldLight        // Meal tab pill in light (content colour chosen by contrast)
