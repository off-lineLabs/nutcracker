package com.offlinelabs.nutcracker.data

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.offlinelabs.nutcracker.data.network.NetworkPolicy
import com.offlinelabs.nutcracker.ui.components.ExerciseNotesTab
import com.offlinelabs.nutcracker.data.workout.PaceMotion
import com.offlinelabs.nutcracker.data.workout.WorkoutSettingsDefaults
import java.util.Locale

enum class ThemeMode {
    LIGHT, DARK, SYSTEM
}

enum class AppLanguage {
    ENGLISH, PORTUGUESE, SPANISH
}

/** How the calories and the macros of the daily goal follow each other in the goals dialog. */
enum class GoalLinkMode {
    /** Calories drive the macros (Down arrow). Default. */
    KCAL_TO_MACROS,

    /** Macros drive the calories (Up arrow). A stored value that no longer exists reads as the default. */
    MACROS_TO_KCAL
}

/**
 * The thumb the user scrolls the Food and Exercise lists with. The rows' controls (wheels and
 * check-in box) go on the other side so scrolling doesn't nudge them.
 */
enum class ScrollHand {
    /** Scrolls with the right thumb: controls on the left. Default (most people are right-handed). */
    RIGHT,

    /** Scrolls with the left thumb: controls on the right. */
    LEFT
}

class SettingsManager(context: Context) {
    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
    
    // Theme state
    var currentThemeMode by mutableStateOf(getStoredThemeMode())
        private set
    
    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_TERMS_AGREED = "terms_agreed"
        private const val KEY_TERMS_AGREED_TIMESTAMP = "terms_agreed_timestamp"
        private const val KEY_TUTORIAL_COMPLETED = "tutorial_completed"
        private const val KEY_GOAL_LINK_MODE = "goal_link_mode"
        private const val KEY_LAST_SELECTED_GYM_ID = "last_selected_gym_id"
        private const val KEY_MEAL_LIST_SORT = "meal_list_sort"
        private const val KEY_MEAL_LIST_GROUPING = "meal_list_grouping"
        private const val KEY_EXERCISE_LIST_SORT = "exercise_list_sort"
        private const val KEY_EXERCISE_LIST_GROUPING = "exercise_list_grouping"
        private const val KEY_MEAL_LIST_DESCENDING = "meal_list_descending"
        private const val KEY_EXERCISE_LIST_DESCENDING = "exercise_list_descending"
        private const val KEY_SCROLL_HAND = "scroll_hand"
        private const val KEY_OFFLINE_MODE = "offline_mode"
        private const val KEY_CLOUD_BACKUP = com.offlinelabs.nutcracker.backup.BackupPolicy.KEY_CLOUD_BACKUP
        private const val KEY_WORKOUT_REST_SECONDS = "workout_rest_seconds"
        private const val KEY_WORKOUT_AUTO_START = "workout_auto_start"
        private const val KEY_WORKOUT_SOUND = "workout_sound"
        private const val KEY_WORKOUT_VIBRATE = "workout_vibrate"
        private const val KEY_WORKOUT_KEEP_SCREEN_ON = "workout_keep_screen_on"
    private const val KEY_WORKOUT_NOTIFICATION_ASKED = "workout_notification_permission_asked"
        private const val KEY_WORKOUT_TEMPO_UP = "workout_tempo_up_seconds"
        private const val KEY_WORKOUT_TEMPO_DOWN = "workout_tempo_down_seconds"
        private const val KEY_WORKOUT_HOLD_TOP = "workout_hold_top_seconds"
        private const val KEY_WORKOUT_HOLD_BOTTOM = "workout_hold_bottom_seconds"
        private const val KEY_WORKOUT_PACE_MOTION = "workout_pace_motion"
        private const val KEY_EXERCISE_NOTES_TAB = "exercise_notes_tab"
    }

    private inline fun <reified E : Enum<E>> enumPref(key: String, default: E): E =
        enumValues<E>().firstOrNull { it.name == prefs.getString(key, null) } ?: default

    private fun putEnumPref(key: String, value: Enum<*>) = prefs.edit().putString(key, value.name).apply()

    /** Order and grouping of the Food tab list (alphabetical, ungrouped until changed). */
    var mealListSort: ListSort
        get() = enumPref(KEY_MEAL_LIST_SORT, ListSort.ALPHABETICAL)
        set(value) = putEnumPref(KEY_MEAL_LIST_SORT, value)
    var mealListGrouping: MealGrouping
        get() = enumPref(KEY_MEAL_LIST_GROUPING, MealGrouping.NONE)
        set(value) = putEnumPref(KEY_MEAL_LIST_GROUPING, value)
    /** Sort direction of the Food list; defaults to the sort's own default. */
    var mealListDescending: Boolean
        get() = prefs.getBoolean(KEY_MEAL_LIST_DESCENDING, mealListSort.defaultDescending)
        set(value) = prefs.edit().putBoolean(KEY_MEAL_LIST_DESCENDING, value).apply()

    /** Order and grouping of the Exercise tab list (alphabetical, grouped by gym until changed). */
    var exerciseListSort: ListSort
        get() = enumPref(KEY_EXERCISE_LIST_SORT, ListSort.ALPHABETICAL)
        set(value) = putEnumPref(KEY_EXERCISE_LIST_SORT, value)
    var exerciseListGrouping: ExerciseGrouping
        get() = enumPref(KEY_EXERCISE_LIST_GROUPING, ExerciseGrouping.GYM)
        set(value) = putEnumPref(KEY_EXERCISE_LIST_GROUPING, value)
    var exerciseListDescending: Boolean
        get() = prefs.getBoolean(KEY_EXERCISE_LIST_DESCENDING, exerciseListSort.defaultDescending)
        set(value) = prefs.edit().putBoolean(KEY_EXERCISE_LIST_DESCENDING, value).apply()

    // Workout mode settings (global, remembered; changed on the workout screen)
    var workoutRestSeconds: Int
        get() = WorkoutSettingsDefaults.clampRest(prefs.getInt(KEY_WORKOUT_REST_SECONDS, WorkoutSettingsDefaults.REST_SECONDS))
        set(value) = prefs.edit().putInt(KEY_WORKOUT_REST_SECONDS, WorkoutSettingsDefaults.clampRest(value)).apply()
    var workoutAutoStart: Boolean
        get() = prefs.getBoolean(KEY_WORKOUT_AUTO_START, WorkoutSettingsDefaults.AUTO_START)
        set(value) = prefs.edit().putBoolean(KEY_WORKOUT_AUTO_START, value).apply()
    var workoutSound: Boolean
        get() = prefs.getBoolean(KEY_WORKOUT_SOUND, WorkoutSettingsDefaults.SOUND)
        set(value) = prefs.edit().putBoolean(KEY_WORKOUT_SOUND, value).apply()
    var workoutVibrate: Boolean
        get() = prefs.getBoolean(KEY_WORKOUT_VIBRATE, WorkoutSettingsDefaults.VIBRATE)
        set(value) = prefs.edit().putBoolean(KEY_WORKOUT_VIBRATE, value).apply()
    var workoutKeepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_WORKOUT_KEEP_SCREEN_ON, WorkoutSettingsDefaults.KEEP_SCREEN_ON)
        set(value) = prefs.edit().putBoolean(KEY_WORKOUT_KEEP_SCREEN_ON, value).apply()
    /** The notifications permission was requested once for workout mode (don't nag). */
    var workoutNotificationPermissionAsked: Boolean
        get() = prefs.getBoolean(KEY_WORKOUT_NOTIFICATION_ASKED, false)
        set(value) = prefs.edit().putBoolean(KEY_WORKOUT_NOTIFICATION_ASKED, value).apply()
    var workoutTempoUpSeconds: Int
        get() = WorkoutSettingsDefaults.clampTempo(prefs.getInt(KEY_WORKOUT_TEMPO_UP, WorkoutSettingsDefaults.TEMPO_SECONDS))
        set(value) = prefs.edit().putInt(KEY_WORKOUT_TEMPO_UP, WorkoutSettingsDefaults.clampTempo(value)).apply()
    var workoutTempoDownSeconds: Int
        get() = WorkoutSettingsDefaults.clampTempo(prefs.getInt(KEY_WORKOUT_TEMPO_DOWN, WorkoutSettingsDefaults.TEMPO_SECONDS))
        set(value) = prefs.edit().putInt(KEY_WORKOUT_TEMPO_DOWN, WorkoutSettingsDefaults.clampTempo(value)).apply()
    var workoutHoldTopSeconds: Int
        get() = WorkoutSettingsDefaults.clampHold(prefs.getInt(KEY_WORKOUT_HOLD_TOP, WorkoutSettingsDefaults.HOLD_SECONDS))
        set(value) = prefs.edit().putInt(KEY_WORKOUT_HOLD_TOP, WorkoutSettingsDefaults.clampHold(value)).apply()
    var workoutHoldBottomSeconds: Int
        get() = WorkoutSettingsDefaults.clampHold(prefs.getInt(KEY_WORKOUT_HOLD_BOTTOM, WorkoutSettingsDefaults.HOLD_SECONDS))
        set(value) = prefs.edit().putInt(KEY_WORKOUT_HOLD_BOTTOM, WorkoutSettingsDefaults.clampHold(value)).apply()
    var workoutPaceMotion: PaceMotion
        get() = enumPref(KEY_WORKOUT_PACE_MOTION, WorkoutSettingsDefaults.PACE_MOTION)
        set(value) = putEnumPref(KEY_WORKOUT_PACE_MOTION, value)

    /** Whether an exercise's notes card opens on its notes or on its journal: the last one used. */
    var exerciseNotesTab: ExerciseNotesTab
        get() = enumPref(KEY_EXERCISE_NOTES_TAB, ExerciseNotesTab.NOTES)
        set(value) = putEnumPref(KEY_EXERCISE_NOTES_TAB, value)

    /** Which thumb scrolls the lists (observable, so the lists follow a change right away). */
    var scrollHand by mutableStateOf(enumPref(KEY_SCROLL_HAND, ScrollHand.RIGHT))
        private set

    fun updateScrollHand(hand: ScrollHand) {
        scrollHand = hand
        putEnumPref(KEY_SCROLL_HAND, hand)
    }

    /**
     * "Fully offline" mode: blocks every internet connection the app itself makes. Off by default.
     * Observable, and mirrored into [NetworkPolicy] so network code sees changes at once.
     */
    var offlineMode by mutableStateOf(prefs.getBoolean(KEY_OFFLINE_MODE, false).also { NetworkPolicy.isOffline = it })
        private set

    fun updateOfflineMode(enabled: Boolean) {
        offlineMode = enabled
        NetworkPolicy.isOffline = enabled
        prefs.edit().putBoolean(KEY_OFFLINE_MODE, enabled).apply()
    }

    /**
     * Android backup (Auto Backup to the user's Google account and device-to-device transfer). Off by
     * default; read by [com.offlinelabs.nutcracker.backup.AppBackupAgent] straight from the same prefs.
     */
    var cloudBackupEnabled by mutableStateOf(prefs.getBoolean(KEY_CLOUD_BACKUP, false))
        private set

    fun updateCloudBackup(enabled: Boolean) {
        cloudBackupEnabled = enabled
        prefs.edit().putBoolean(KEY_CLOUD_BACKUP, enabled).apply()
        // Ask Android to schedule a backup run so the new choice is picked up
        android.app.backup.BackupManager(appContext).dataChanged()
    }

    /** Last gym picked in the Exercise tab dropdown; null means "All gyms". */
    var lastSelectedGymId: Long?
        get() = if (prefs.contains(KEY_LAST_SELECTED_GYM_ID)) prefs.getLong(KEY_LAST_SELECTED_GYM_ID, 0L) else null
        set(value) {
            prefs.edit().apply {
                if (value == null) remove(KEY_LAST_SELECTED_GYM_ID) else putLong(KEY_LAST_SELECTED_GYM_ID, value)
            }.apply()
        }

    /** Last chosen link mode of the goals dialog; [GoalLinkMode.KCAL_TO_MACROS] until the user changes it. */
    var goalLinkMode: GoalLinkMode
        get() = GoalLinkMode.entries.firstOrNull { it.name == prefs.getString(KEY_GOAL_LINK_MODE, null) }
            ?: GoalLinkMode.KCAL_TO_MACROS
        set(value) {
            prefs.edit().putString(KEY_GOAL_LINK_MODE, value.name).apply()
        }
    
    private fun getStoredThemeMode(): ThemeMode {
        val stored = prefs.getString(KEY_THEME_MODE, null)
        return when (stored) {
            "LIGHT" -> ThemeMode.LIGHT
            "DARK" -> ThemeMode.DARK
            "SYSTEM" -> ThemeMode.SYSTEM
            else -> ThemeMode.DARK // Default to dark theme
        }
    }
    
    fun setThemeMode(themeMode: ThemeMode) {
        this.currentThemeMode = themeMode
        prefs.edit().putString(KEY_THEME_MODE, themeMode.name).apply()
        // Debug log
        com.offlinelabs.nutcracker.util.logger.AppLogger.d("SettingsManager", "Theme changed to: $themeMode")
    }
    
    /**
     * Returns the current app language based on the system's current locale.
     * This is now derived from Locale.getDefault() which reflects the per-app language
     * set via LocaleManager (API 33+) or AppCompatDelegate (API <33).
     * No longer stored in SharedPreferences.
     */
    val currentAppLanguage: AppLanguage
        get() {
            val systemLocale = Locale.getDefault()
            return when (systemLocale.language) {
                "es" -> AppLanguage.SPANISH
                "pt" -> AppLanguage.PORTUGUESE
                else -> AppLanguage.ENGLISH
            }
        }
    
    fun isDarkTheme(context: Context): Boolean {
        return when (currentThemeMode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> {
                val nightModeFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                nightModeFlags == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }
    
    fun hasAgreedToTerms(): Boolean {
        return prefs.getBoolean(KEY_TERMS_AGREED, false)
    }
    
    fun getTermsAgreementTimestamp(): Long {
        return prefs.getLong(KEY_TERMS_AGREED_TIMESTAMP, 0L)
    }
    
    fun setTermsAgreed() {
        val currentTime = System.currentTimeMillis()
        prefs.edit()
            .putBoolean(KEY_TERMS_AGREED, true)
            .putLong(KEY_TERMS_AGREED_TIMESTAMP, currentTime)
            .apply()
    }
    
    fun hasCompletedTutorial(): Boolean {
        return prefs.getBoolean(KEY_TUTORIAL_COMPLETED, false)
    }
    
    fun setTutorialCompleted() {
        prefs.edit()
            .putBoolean(KEY_TUTORIAL_COMPLETED, true)
            .apply()
    }
}
