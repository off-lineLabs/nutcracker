package com.offlinelabs.nutcracker.ui.components.workout

import com.offlinelabs.nutcracker.data.model.Gym
import com.offlinelabs.nutcracker.data.model.Routine

/** Elapsed time as "mm:ss", or "h:mm:ss" from one hour on. Negative values count as zero. */
fun formatElapsed(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L)) / 1000L
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(java.util.Locale.ROOT, hours, minutes, seconds)
    } else {
        "%02d:%02d".format(java.util.Locale.ROOT, minutes, seconds)
    }
}

/** How a routine's last check-in is worded; the picker maps each case to a string resource. */
sealed interface RelativeDay {
    data object Never : RelativeDay
    data object Today : RelativeDay
    data object Yesterday : RelativeDay
    data class DaysAgo(val days: Int) : RelativeDay
}

/** Picks the wording for [daysSince] (null = never done). */
fun relativeDay(daysSince: Int?): RelativeDay = when {
    daysSince == null -> RelativeDay.Never
    daysSince <= 0 -> RelativeDay.Today
    daysSince == 1 -> RelativeDay.Yesterday
    else -> RelativeDay.DaysAgo(daysSince)
}

/** Routines of one gym; [gym] is null for routines whose gym isn't in the visible list. */
data class RoutineGymGroup(val gym: Gym?, val routines: List<Routine>)

/**
 * Groups [routines] under their gym, gyms in the order of [gyms] and routines in their given
 * order. Gyms without routines are left out; routines of unknown gyms go last in a group with no gym.
 */
fun groupRoutinesByGym(routines: List<Routine>, gyms: List<Gym>): List<RoutineGymGroup> {
    val known = gyms.mapNotNull { gym ->
        routines.filter { it.gymId == gym.id }.takeIf { it.isNotEmpty() }?.let { RoutineGymGroup(gym, it) }
    }
    val knownIds = gyms.map { it.id }.toSet()
    val orphans = routines.filter { it.gymId !in knownIds }
    return if (orphans.isEmpty()) known else known + RoutineGymGroup(null, orphans)
}
