package com.offlinelabs.nutcracker.data.workout

/** Defaults and valid ranges of the workout settings (pure, so they can be unit tested). */
object WorkoutSettingsDefaults {
    const val REST_SECONDS = 90
    val REST_RANGE = 5..3600
    const val AUTO_START = false
    const val SOUND = true
    const val VIBRATE = true
    const val KEEP_SCREEN_ON = true
    const val TEMPO_SECONDS = 2
    val TEMPO_RANGE = 1..10

    fun clampRest(seconds: Int): Int = seconds.coerceIn(REST_RANGE)
    fun clampTempo(seconds: Int): Int = seconds.coerceIn(TEMPO_RANGE)
}
