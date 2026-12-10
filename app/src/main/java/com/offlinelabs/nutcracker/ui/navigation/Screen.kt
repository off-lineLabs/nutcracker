package com.offlinelabs.nutcracker.ui.navigation

import java.net.URLDecoder
import java.net.URLEncoder

/**
 * A destination of the app's own back stack (see [AppNavigator]).
 *
 * Screens are plain data so they compare by value and can be saved as strings (no Parcelable needed).
 * To add a destination with arguments:
 *  1. add `data class RecipeDetails(val recipeId: Long) : Screen { override val route get() = "recipe"; override val args get() = listOf(recipeId.toString()) }`
 *  2. add `"recipe" -> RecipeDetails(args[0].toLong())` to [decode]
 *  3. add its branch to the `when` in `AppNavigation` (MainActivity.kt).
 */
sealed interface Screen {
    /** Stable, unique name used for saving. Never rename a shipped route. */
    val route: String

    /** Arguments as strings, in the order [decode] expects them. */
    val args: List<String> get() = emptyList()

    data object Dashboard : Screen { override val route get() = "dashboard" }
    data object Settings : Screen { override val route get() = "settings" }
    data object Analytics : Screen { override val route get() = "analytics" }
    data object Help : Screen { override val route get() = "help" }
    data object Workout : Screen { override val route get() = "workout" }

    companion object {
        private const val SEPARATOR = "|"

        /** One-line string form, restorable with [decode]. Arguments are URL-encoded. */
        fun encode(screen: Screen): String =
            (listOf(screen.route) + screen.args.map { URLEncoder.encode(it, "UTF-8") })
                .joinToString(SEPARATOR)

        /** Inverse of [encode]; null for an unknown route or malformed arguments. */
        fun decode(encoded: String): Screen? {
            val parts = encoded.split(SEPARATOR)
            val route = parts.first()
            @Suppress("UNUSED_VARIABLE") // used by destinations with arguments, added later
            val args = parts.drop(1).map { URLDecoder.decode(it, "UTF-8") }
            return try {
                when (route) {
                    "dashboard" -> Dashboard
                    "settings" -> Settings
                    "analytics" -> Analytics
                    "help" -> Help
                    "workout" -> Workout
                    else -> null
                }
            } catch (_: RuntimeException) {
                null // e.g. a missing or non-numeric argument
            }
        }
    }
}
