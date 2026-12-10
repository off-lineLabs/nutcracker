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
        listOf(Screen.Dashboard, Screen.Settings, Screen.Analytics, Screen.Help, Screen.Workout).forEach {
            assertEquals(it, Screen.decode(Screen.encode(it)))
        }
        assertNull(Screen.decode("nope"))
    }
}
