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
import com.offlinelabs.nutcracker.ui.navigation.AppNavHost
import com.offlinelabs.nutcracker.ui.navigation.AppNavigator
import com.offlinelabs.nutcracker.ui.navigation.LocalNavigator
import com.offlinelabs.nutcracker.ui.navigation.Screen
import com.offlinelabs.nutcracker.ui.navigation.rememberAppNavigator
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
import com.offlinelabs.nutcracker.ui.screens.workout.WorkoutSummaryScreen
import com.offlinelabs.nutcracker.ui.screens.exercise.ExerciseFlowController
import com.offlinelabs.nutcracker.ui.screens.exercise.ExerciseSearchScreen
import com.offlinelabs.nutcracker.ui.screens.exercise.LocalExerciseFlow
import com.offlinelabs.nutcracker.ui.screens.food.FoodFlowController
import com.offlinelabs.nutcracker.ui.screens.food.FoodSearchScreen
import com.offlinelabs.nutcracker.ui.screens.food.LocalFoodFlow
import com.offlinelabs.nutcracker.ui.screens.recipes.RecipeDetailsScreen
import com.offlinelabs.nutcracker.ui.screens.recipes.RecipeEditorScreen
import com.offlinelabs.nutcracker.ui.screens.recipes.RecipesScreen
import com.offlinelabs.nutcracker.ui.screens.help.HelpScreen
import com.offlinelabs.nutcracker.ui.screens.LegalDocScreen
import com.offlinelabs.nutcracker.ui.screens.LegalDocumentType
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
    
    // Held above the key() below: a theme change rebuilds the tree but must keep the user on the
    // same screen. Saveable, so rotation, a language change and process death keep the stack too.
    val navigator = rememberAppNavigator()
    // Also above the key(): Home's tab and day and the tutorial trigger must survive a theme change
    val homeState = rememberHomeUiState()

    // Use the theme mode as a key to force recomposition when theme changes
    key(currentThemeMode) {
        FoodLogTheme(
            darkTheme = settingsManager.isDarkTheme(context)
        ) {
            AppNavigation(settingsManager, navigator, homeState, openWorkoutSignal)
        }
    }
}

@Composable
fun AppNavigation(
    settingsManager: SettingsManager,
    navigator: AppNavigator,
    homeState: HomeUiState,
    openWorkoutSignal: Int = 0
) {
    val context = LocalContext.current
    val database = (context.applicationContext as FoodLogApplication).database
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
                        homeState.dashboardEpochDay = null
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
    // (handledOpenWorkoutSignal lives on the navigator so a theme-change rebuild doesn't replay it)
    LaunchedEffect(openWorkoutSignal) {
        if (openWorkoutSignal > navigator.handledOpenWorkoutSignal) {
            navigator.handledOpenWorkoutSignal = openWorkoutSignal
            homeState.dashboardPage = DASHBOARD_PAGE_EXERCISE
            // Workout sits directly on the dashboard, once
            if (!navigator.popTo(Screen.Workout)) {
                navigator.popTo(Screen.Dashboard)
                navigator.navigate(Screen.Workout)
            }
        }
    }

    // Check if user has agreed to terms - use state to track changes
    var hasAgreedToTerms by remember { mutableStateOf(settingsManager.hasAgreedToTerms()) }

    // The tutorial starts once the terms are accepted (at launch, or right after Accept), and is
    // armed only once per session: a rebuild (theme change) must not re-arm an unfinished tutorial.
    LaunchedEffect(hasAgreedToTerms) {
        if (hasAgreedToTerms && !homeState.tutorialArmed) {
            homeState.tutorialArmed = true
            if (!settingsManager.hasCompletedTutorial()) homeState.shouldShowTutorial = true
        }
    }
    
    // The food search and recipe screens log and save through this; it outlives each of them
    val foodFlowScope = rememberCoroutineScope()
    val foodFlow = remember(context) { FoodFlowController(context, foodFlowScope) }
    // Hands the exercise database search result back to the dashboard
    val exerciseFlow = remember { ExerciseFlowController() }
    // Read in composition (not inside SideEffect) so a day change recomposes and updates the date
    val selectedEpochDay = homeState.dashboardEpochDay
    SideEffect {
        foodFlow.selectedDate = selectedEpochDay?.let { java.time.LocalDate.ofEpochDay(it) } ?: java.time.LocalDate.now()
    }

    // AppNavHost owns system Back (incl. predictive back); Back on the dashboard leaves the app.
    if (!hasAgreedToTerms) {
        // First launch: the terms fill the screen and can't be skipped. No nav host, so system Back leaves the app.
        LegalDocScreen(
            documentType = LegalDocumentType.TERMS,
            onBackClick = {},
            onAccept = {
                settingsManager.setTermsAgreed()
                hasAgreedToTerms = true
            }
        )
    } else CompositionLocalProvider(LocalNavigator provides navigator, LocalFoodFlow provides foodFlow, LocalExerciseFlow provides exerciseFlow) {
    AppNavHost(navigator) { screen ->
    when (screen) {
        Screen.Dashboard -> DashboardScreen(
            onNavigateToSettings = { navigator.navigate(Screen.Settings) },
            onNavigateToAnalytics = { fromExerciseTab ->
                homeState.analyticsSection = if (fromExerciseTab) AnalyticsSection.EXERCISE else AnalyticsSection.NUTRITION
                navigator.navigate(Screen.Analytics)
            },
            initialPage = homeState.dashboardPage,
            initialDate = homeState.dashboardEpochDay?.let { java.time.LocalDate.ofEpochDay(it) },
            onPageChanged = { homeState.dashboardPage = it },
            onDateChanged = { homeState.dashboardEpochDay = it.toEpochDay() },
            resetToTodaySignal = resetToTodaySignal,
            onNavigateToHelp = { navigator.navigate(Screen.Help) },
            onNavigateToWorkout = {
                // Back from the workout lands on the Exercise tab; the workout keeps running
                homeState.dashboardPage = DASHBOARD_PAGE_EXERCISE
                navigator.navigate(Screen.Workout)
            },
            isDarkTheme = settingsManager.isDarkTheme(LocalContext.current),
            settingsManager = settingsManager,
            // The dashboard is only composed once the terms are accepted
            shouldShowTutorial = homeState.shouldShowTutorial,
            onTutorialCompleted = { homeState.shouldShowTutorial = false }
        )
        Screen.Workout -> WorkoutScreen(
            onNavigateBack = { navigator.back() },
            // Back from the summary must land on the dashboard, never in the finished workout
            onFinished = { sessionId ->
                homeState.dashboardPage = DASHBOARD_PAGE_EXERCISE
                navigator.popTo(Screen.Dashboard)
                navigator.navigate(Screen.WorkoutSummary(sessionId))
            }
        )
        is Screen.WorkoutSummary -> WorkoutSummaryScreen(
            sessionId = screen.sessionId,
            onDone = { navigator.popTo(Screen.Dashboard) },
            onBack = { navigator.back() }
        )
        Screen.FoodSearch -> FoodSearchScreen(foodFlow, navigator)
        Screen.ExerciseSearch -> ExerciseSearchScreen(exerciseFlow, navigator)
        Screen.Recipes -> RecipesScreen(foodFlow, navigator)
        is Screen.RecipeDetails -> RecipeDetailsScreen(screen.recipeId, foodFlow, navigator)
        is Screen.RecipeEditor -> RecipeEditorScreen(screen.recipeId, foodFlow, navigator)
        Screen.Settings -> SettingsScreen(
            onNavigateBack = { navigator.back() },
            settingsManager = settingsManager,
            database = database
        )
        Screen.Analytics -> AnalyticsScreen(
            onNavigateBack = { navigator.back() },
            initialSection = homeState.analyticsSection,
            isDarkTheme = settingsManager.isDarkTheme(context)
        )
        is Screen.LegalDoc -> LegalDocScreen(
            documentType = LegalDocumentType.fromKey(screen.doc) ?: LegalDocumentType.TERMS,
            onBackClick = { navigator.back() }
        )
        Screen.Help -> HelpScreen(
            onNavigateBack = { navigator.back() },
            isDarkTheme = settingsManager.isDarkTheme(context),
            // The tab Help was opened from lists its questions first
            focusPage = homeState.dashboardPage,
            onReplayTutorial = { 
                // The tutorial spotlights Home elements
                homeState.dashboardPage = DASHBOARD_PAGE_HOME
                navigator.popTo(Screen.Dashboard)
                homeState.shouldShowTutorial = true
            }
        )
    }
    }
    }
}

@Preview
@Composable
fun DefaultPreview() {
    FoodLogTheme {
        // Preview doesn't need settings manager
    }
}

/**
 * UI state of the app shell that must outlive the theme-keyed rebuild in [AppContent]: the dashboard's
 * tab and day, the analytics section and the tutorial trigger.
 */
@Stable
class HomeUiState(
    dashboardPage: Int = DASHBOARD_PAGE_HOME,
    dashboardEpochDay: Long? = null,
    analyticsSection: AnalyticsSection = AnalyticsSection.NUTRITION,
    shouldShowTutorial: Boolean = false,
    tutorialArmed: Boolean = false
) {
    var dashboardPage by mutableIntStateOf(dashboardPage)
    var dashboardEpochDay by mutableStateOf(dashboardEpochDay)
    var analyticsSection by mutableStateOf(analyticsSection)
    var shouldShowTutorial by mutableStateOf(shouldShowTutorial)
    /** True once the first-run tutorial has been offered in this install session. */
    var tutorialArmed by mutableStateOf(tutorialArmed)

    companion object {
        val Saver = androidx.compose.runtime.saveable.listSaver<HomeUiState, Any>(
            save = { listOf(it.dashboardPage, it.dashboardEpochDay ?: Long.MIN_VALUE, it.analyticsSection.name, it.shouldShowTutorial, it.tutorialArmed) },
            restore = {
                HomeUiState(
                    it[0] as Int, (it[1] as Long).takeIf { d -> d != Long.MIN_VALUE }, AnalyticsSection.valueOf(it[2] as String),
                    it[3] as Boolean, it[4] as Boolean
                )
            }
        )
    }
}

@Composable
fun rememberHomeUiState(): HomeUiState = rememberSaveable(saver = HomeUiState.Saver) { HomeUiState() }
