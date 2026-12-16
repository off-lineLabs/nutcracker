package com.offlinelabs.nutcracker.ui.theme

import androidx.compose.ui.graphics.Color

// NOVA group and Nutri-Score / Eco-Score badge colours (S-012 / S-054). Semantic "good to bad"
// scale shared by the food details dialogs and the check-in food list. Same values in light and dark.

val NovaGroup1 = Color(0xFF2E7D32)
val NovaGroup2 = Color(0xFF4CAF50)
val NovaGroup3 = Color(0xFFFF6F00)
val NovaGroup4 = Color(0xFFD32F2F)

val ScoreGradeA = Color(0xFF2E7D32)
val ScoreGradeB = Color(0xFF4CAF50)
val ScoreGradeC = Color(0xFFF57F17)
val ScoreGradeD = Color(0xFFFF6F00)
val ScoreGradeE = Color(0xFFD32F2F)

/** Unknown / not classified. */
val ScoreUnknown = Color(0xFF616161)

/** Badge colour for a NOVA group (1 = unprocessed … 4 = ultra-processed). */
fun novaGroupColor(group: Int): Color = when (group) {
    1 -> NovaGroup1
    2 -> NovaGroup2
    3 -> NovaGroup3
    4 -> NovaGroup4
    else -> ScoreUnknown
}

/**
 * Softer NOVA tones for the small dot beside "NOVA n" in the food rows: the same green → red risk
 * order as [novaGroupColor], lighter and less saturated so they sit calmly next to the grey kcal
 * text on the navy page instead of shouting. The badges in the details dialogs keep the strong
 * colours (they carry white text).
 */
fun novaMarkColor(group: Int): Color = when (group) {
    1 -> Color(0xFF6FBF73)
    2 -> Color(0xFFB4C84A)
    3 -> Color(0xFFF0A445)
    4 -> Color(0xFFE5675A)
    else -> ScoreUnknown
}

/** Badge colour for a Nutri-Score / Eco-Score grade letter (A..E, case-insensitive). */
fun scoreGradeColor(grade: String): Color = when (grade.uppercase()) {
    "A" -> ScoreGradeA
    "B" -> ScoreGradeB
    "C" -> ScoreGradeC
    "D" -> ScoreGradeD
    "E" -> ScoreGradeE
    else -> ScoreUnknown
}
