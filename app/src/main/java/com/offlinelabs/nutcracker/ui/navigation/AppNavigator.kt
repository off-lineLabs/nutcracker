package com.offlinelabs.nutcracker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * The app's own back stack. The bottom entry is never popped: [back] returns false there so the
 * caller can let the system leave the app.
 */
class AppNavigator(initial: List<Screen> = listOf(Screen.Dashboard)) {
    var backStack: List<Screen> by mutableStateOf(initial.ifEmpty { listOf(Screen.Dashboard) })
        private set

    /** True when the last change moved backwards; the transition picks its direction from this. */
    var lastChangeWasBack: Boolean = false
        internal set

    /** Highest "open workout" notification signal already acted on (not saved: the signal restarts at 0). */
    var handledOpenWorkoutSignal: Int = 0

    val current: Screen get() = backStack.last()
    val canGoBack: Boolean get() = backStack.size > 1

    /** The entry [back] would reveal, or null on the root. */
    val previous: Screen? get() = backStack.getOrNull(backStack.size - 2)

    /** Pushes [screen]; a no-op when it is already the current screen. */
    fun navigate(screen: Screen) {
        if (screen == current) return
        lastChangeWasBack = false
        backStack = backStack + screen
    }

    /** Shows [screen] once: pops back to it if it is already in the stack, otherwise pushes it. */
    fun navigateSingleTop(screen: Screen) {
        if (!popTo(screen)) navigate(screen)
    }

    /** Pops one entry. Returns false (and changes nothing) on the root. */
    fun back(): Boolean {
        if (!canGoBack) return false
        lastChangeWasBack = true
        backStack = backStack.dropLast(1)
        return true
    }

    /** Pops until [screen] is on top (or removes it too when [inclusive]). False if it isn't in the stack. */
    fun popTo(screen: Screen, inclusive: Boolean = false): Boolean {
        val index = backStack.lastIndexOf(screen)
        if (index < 0) return false
        val keep = if (inclusive) index else index + 1
        if (keep == backStack.size) return true
        if (keep == 0) {
            replaceAll(Screen.Dashboard)
            return true
        }
        lastChangeWasBack = true
        backStack = backStack.take(keep)
        return true
    }

    /** Clears the stack and makes [screen] the only entry. */
    fun replaceAll(screen: Screen) {
        lastChangeWasBack = true
        backStack = listOf(screen)
    }

    companion object {
        /** Saves the stack as a list of strings, so it survives rotation, process death and recreation. */
        val Saver: Saver<AppNavigator, Any> = Saver(
            save = { navigator -> ArrayList(navigator.backStack.map { Screen.encode(it) }) },
            restore = { saved ->
                @Suppress("UNCHECKED_CAST")
                val screens = (saved as List<String>).mapNotNull { Screen.decode(it) }
                AppNavigator(screens)
            }
        )
    }
}

@Composable
fun rememberAppNavigator(): AppNavigator = rememberSaveable(saver = AppNavigator.Saver) { AppNavigator() }

/** Lets deep screens navigate without callback chains. Provided by `AppNavigation`. */
val LocalNavigator = compositionLocalOf<AppNavigator> {
    error("No AppNavigator provided")
}
