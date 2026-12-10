package com.offlinelabs.nutcracker

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.offlinelabs.nutcracker.data.SettingsManager
import com.offlinelabs.nutcracker.ui.screens.dashboard.shouldResetToToday
import java.time.ZoneId
import com.offlinelabs.nutcracker.ui.screens.dashboard.DashboardScreen
import com.offlinelabs.nutcracker.ui.screens.settings.SettingsScreen
import com.offlinelabs.nutcracker.ui.screens.analytics.AnalyticsScreen
import com.offlinelabs.nutcracker.ui.screens.analytics.AnalyticsSection
import com.offlinelabs.nutcracker.ui.screens.dashboard.DASHBOARD_PAGE_EXERCISE
import com.offlinelabs.nutcracker.ui.screens.dashboard.DASHBOARD_PAGE_HOME
import com.offlinelabs.nutcracker.ui.screens.workout.WorkoutScreen
import com.offlinelabs.nutcracker.ui.screens.help.HelpScreen
import com.offlinelabs.nutcracker.ui.screens.terms.TermsOfUseDialog
import com.offlinelabs.nutcracker.ui.theme.FoodLogTheme
import com.offlinelabs.nutcracker.ui.theme.windowBackgroundArgb
import com.offlinelabs.nutcracker.workout.WorkoutNotifications

class MainActivity : AppCompatActivity() {
    /** Bumped when the workout notification asks to open the workout screen. */
    private var openWorkoutSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Only a fresh launch: a recreated activity (rotation, process restore) must not re-navigate
        if (savedInstanceState == null) consumeOpenWorkout(intent)
        // The XML theme follows the system night mode; repaint the window background in the
        // in-app theme's colour before the first frame so a differing choice doesn't flash.
        val settingsManager = (application as FoodLogApplication).settingsManager
        window.setBackgroundDrawable(ColorDrawable(windowBackgroundArgb(settingsManager.isDarkTheme(this))))
        enableEdgeToEdge()
        setContent {
            AppContent(openWorkoutSignal)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeOpenWorkout(intent)
    }

    private fun consumeOpenWorkout(intent: Intent?) {
        if (intent?.getBooleanExtra(WorkoutNotifications.EXTRA_OPEN_WORKOUT, false) == true) {
            intent.removeExtra(WorkoutNotifications.EXTRA_OPEN_WORKOUT)
            openWorkoutSignal++
        }
    }
}

@Composable
fun AppContent(openWorkoutSignal: Int = 0) {
    val context = LocalContext.current
    val settingsManager = (context.applicationContext as FoodLogApplication).settingsManager
    
    // Directly observe the mutable state from SettingsManager
    val currentThemeMode = settingsManager.currentThemeMode
    
    // Use the theme mode as a key to force recomposition when theme changes
    key(currentThemeMode) {
        FoodLogTheme(
            darkTheme = settingsManager.isDarkTheme(context)
        ) {
            AppNavigation(settingsManager, openWorkoutSignal)
        }
    }
}

@Composable
fun AppNavigation(settingsManager: SettingsManager, openWorkoutSignal: Int = 0) {
    val context = LocalContext.current
    val database = (context.applicationContext as FoodLogApplication).database
    // Saveable so rotation or a language change (activity recreation) keeps the user on the same screen
    var currentScreen by rememberSaveable { mutableStateOf("dashboard") }
    var shouldShowTutorial by rememberSaveable { mutableStateOf(false) }
    // Dashboard tab and day survive a trip to analytics/settings/help (the dashboard leaves composition)
    var dashboardPage by rememberSaveable { mutableIntStateOf(DASHBOARD_PAGE_HOME) }
    var dashboardEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var analyticsSection by rememberSaveable { mutableStateOf(AnalyticsSection.NUTRITION) }
    // When the app was last backgrounded; after 30+ min or a new day the dashboard returns to today
    var leftAtMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var resetToTodaySignal by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> leftAtMillis = System.currentTimeMillis()
                Lifecycle.Event.ON_START -> {
                    if (shouldResetToToday(leftAtMillis, System.currentTimeMillis(), ZoneId.systemDefault())) {
                        dashboardEpochDay = null
                        resetToTodaySignal++
                    }
                    leftAtMillis = null
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    
    // The workout notification was tapped: same destination as the dashboard's Resume button
    LaunchedEffect(openWorkoutSignal) {
        if (openWorkoutSignal > 0) {
            dashboardPage = DASHBOARD_PAGE_EXERCISE
            currentScreen = "workout"
        }
    }

    // Check if user has agreed to terms - use state to track changes
    var hasAgreedToTerms by remember { mutableStateOf(settingsManager.hasAgreedToTerms()) }
    var showTermsDialog by remember { mutableStateOf(!hasAgreedToTerms) }
    
    // Check tutorial completion status only after terms have been agreed
    // This only runs on initial composition if terms are already agreed
    LaunchedEffect(Unit) {
        if (hasAgreedToTerms) {
            val hasCompleted = settingsManager.hasCompletedTutorial()
            if (!hasCompleted) {
                shouldShowTutorial = true
            }
        }
    }
    
    // Handle system back button
    BackHandler(enabled = currentScreen == "settings" || currentScreen == "analytics" || currentScreen == "help" || currentScreen == "workout") {
        currentScreen = "dashboard"
    }
    
    // Show dashboard (and other screens) as background
    when (currentScreen) {
        "dashboard" -> DashboardScreen(
            onNavigateToSettings = { currentScreen = "settings" },
            onNavigateToAnalytics = { fromExerciseTab ->
                analyticsSection = if (fromExerciseTab) AnalyticsSection.EXERCISE else AnalyticsSection.NUTRITION
                currentScreen = "analytics"
            },
            initialPage = dashboardPage,
            initialDate = dashboardEpochDay?.let { java.time.LocalDate.ofEpochDay(it) },
            onPageChanged = { dashboardPage = it },
            onDateChanged = { dashboardEpochDay = it.toEpochDay() },
            resetToTodaySignal = resetToTodaySignal,
            onNavigateToHelp = { currentScreen = "help" },
            onNavigateToWorkout = {
                // Back from the workout lands on the Exercise tab; the workout keeps running
                dashboardPage = DASHBOARD_PAGE_EXERCISE
                currentScreen = "workout"
            },
            isDarkTheme = settingsManager.isDarkTheme(LocalContext.current),
            settingsManager = settingsManager,
            // Only show tutorial if terms are agreed and tutorial flag is set
            shouldShowTutorial = shouldShowTutorial && hasAgreedToTerms && !showTermsDialog,
            onTutorialCompleted = { shouldShowTutorial = false }
        )
        "workout" -> WorkoutScreen(onNavigateBack = { currentScreen = "dashboard" })
        "settings" -> SettingsScreen(
            onNavigateBack = { currentScreen = "dashboard" },
            settingsManager = settingsManager,
            database = database
        )
        "analytics" -> AnalyticsScreen(
            onNavigateBack = { currentScreen = "dashboard" },
            initialSection = analyticsSection,
            isDarkTheme = settingsManager.isDarkTheme(context)
        )
        "help" -> HelpScreen(
            onNavigateBack = { currentScreen = "dashboard" },
            isDarkTheme = settingsManager.isDarkTheme(context),
            // The tab Help was opened from lists its questions first
            focusPage = dashboardPage,
            onReplayTutorial = { 
                // The tutorial spotlights Home elements
                dashboardPage = DASHBOARD_PAGE_HOME
                currentScreen = "dashboard"
                shouldShowTutorial = true
            }
        )
    }
    
    // Show terms dialog overlay if user hasn't agreed yet
    if (showTermsDialog) {
        TermsOfUseDialog(
            settingsManager = settingsManager,
            onTermsAgreed = { 
                hasAgreedToTerms = true
                showTermsDialog = false
                // After terms are agreed, check if tutorial should be shown
                val hasCompleted = settingsManager.hasCompletedTutorial()
                if (!hasCompleted) {
                    shouldShowTutorial = true
                }
            }
        )
    }
}

@Preview
@Composable
fun DefaultPreview() {
    FoodLogTheme {
        // Preview doesn't need settings manager
    }
}
