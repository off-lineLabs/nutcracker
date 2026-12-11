package com.offlinelabs.nutcracker.ui.navigation

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigatorTest {

    @Test
    fun startsOnDashboardAndCannotGoBack() {
        val nav = AppNavigator()
        assertEquals(Screen.Dashboard, nav.current)
        assertFalse(nav.canGoBack)
        assertFalse(nav.back())
        assertEquals(listOf<Screen>(Screen.Dashboard), nav.backStack)
    }

    @Test
    fun navigatePushesAndBackPops() {
        val nav = AppNavigator()
        nav.navigate(Screen.Settings)
        assertEquals(Screen.Settings, nav.current)
        assertFalse(nav.lastChangeWasBack)
        assertTrue(nav.back())
        assertEquals(Screen.Dashboard, nav.current)
        assertTrue(nav.lastChangeWasBack)
    }

    @Test
    fun navigatingToCurrentScreenIsIgnored() {
        val nav = AppNavigator()
        nav.navigate(Screen.Workout)
        nav.navigate(Screen.Workout)
        assertEquals(listOf(Screen.Dashboard, Screen.Workout), nav.backStack)
    }

    @Test
    fun popToKeepsTargetOnTop() {
        val nav = AppNavigator(listOf(Screen.Dashboard, Screen.Settings, Screen.Help))
        assertTrue(nav.popTo(Screen.Dashboard))
        assertEquals(listOf<Screen>(Screen.Dashboard), nav.backStack)
        assertFalse(nav.popTo(Screen.Analytics))
    }

    @Test
    fun popToInclusiveRemovesTarget() {
        val nav = AppNavigator(listOf(Screen.Dashboard, Screen.Settings, Screen.Help))
        assertTrue(nav.popTo(Screen.Settings, inclusive = true))
        assertEquals(listOf<Screen>(Screen.Dashboard), nav.backStack)
    }

    @Test
    fun popToRootInclusiveNeverEmptiesTheStack() {
        val nav = AppNavigator(listOf(Screen.Dashboard, Screen.Help))
        nav.popTo(Screen.Dashboard, inclusive = true)
        assertEquals(listOf<Screen>(Screen.Dashboard), nav.backStack)
    }

    @Test
    fun navigateSingleTopDoesNotDuplicate() {
        val nav = AppNavigator()
        nav.navigateSingleTop(Screen.Workout)
        nav.navigate(Screen.Help)
        nav.navigateSingleTop(Screen.Workout)
        assertEquals(listOf(Screen.Dashboard, Screen.Workout), nav.backStack)
    }

    @Test
    fun replaceAllLeavesSingleEntry() {
        val nav = AppNavigator(listOf(Screen.Dashboard, Screen.Settings))
        nav.replaceAll(Screen.Help)
        assertEquals(listOf<Screen>(Screen.Help), nav.backStack)
        assertNull(nav.previous)
    }

    @Test
    fun emptyInitialFallsBackToDashboard() {
        assertEquals(listOf<Screen>(Screen.Dashboard), AppNavigator(emptyList()).backStack)
    }

    @Test
    fun saverRoundTripKeepsTheStack() {
        val nav = AppNavigator(listOf(Screen.Dashboard, Screen.Settings, Screen.Analytics))
        val saved = with(AppNavigator.Saver) { SaverScope { true }.save(nav) }!!
        val restored = AppNavigator.Saver.restore(saved)!!
        assertEquals(nav.backStack, restored.backStack)
    }

    @Test
    fun restoreSkipsUnknownRoutes() {
        val restored = AppNavigator.Saver.restore(arrayListOf("dashboard", "gone", "help"))!!
        assertEquals(listOf(Screen.Dashboard, Screen.Help), restored.backStack)
        assertEquals(listOf<Screen>(Screen.Dashboard), AppNavigator.Saver.restore(arrayListOf("gone"))!!.backStack)
    }

    @Test
    fun everyScreenEncodesAndDecodes() {
        listOf(
            Screen.Dashboard, Screen.Settings, Screen.Analytics, Screen.Help, Screen.Workout,
            Screen.FoodSearch, Screen.ExerciseSearch, Screen.Recipes, Screen.RecipeDetails(42L),
            Screen.RecipeEditor(), Screen.RecipeEditor(7L), Screen.LegalDoc("terms"), Screen.LegalDoc("privacy")
        ).forEach {
            assertEquals(it, Screen.decode(Screen.encode(it)))
        }
        assertNull(Screen.decode("nope"))
    }

    @Test
    fun recipeScreensRejectMissingOrBadArguments() {
        assertNull(Screen.decode("recipe"))
        assertNull(Screen.decode("recipe|abc"))
        assertNull(Screen.decode("recipeeditor|x"))
        assertEquals(Screen.RecipeEditor(null), Screen.decode("recipeeditor"))
        // The exercise search takes no arguments; a route that just looks similar is unknown
        assertEquals(Screen.ExerciseSearch, Screen.decode("exercisesearch"))
        assertNull(Screen.decode("exercisesearc"))
    }

    @Test
    fun foodFlowStackSurvivesSaveAndPopsBackToDashboard() {
        val navigator = AppNavigator()
        navigator.navigate(Screen.Recipes)
        navigator.navigate(Screen.RecipeDetails(3L))
        navigator.navigate(Screen.RecipeEditor(3L))
        val restored = AppNavigator.Saver.restore(arrayListOf("dashboard", "recipes", "recipe|3", "recipeeditor|3"))!!
        assertEquals(navigator.backStack, restored.backStack)
        restored.back()
        assertEquals(Screen.RecipeDetails(3L), restored.current)
        assertEquals(true, restored.popTo(Screen.Dashboard))
        assertEquals(listOf<Screen>(Screen.Dashboard), restored.backStack)
    }
}
