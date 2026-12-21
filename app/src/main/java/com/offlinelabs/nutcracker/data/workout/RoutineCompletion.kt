package com.offlinelabs.nutcracker.data.workout

import com.offlinelabs.nutcracker.data.dao.LastRoutineCheckIn
import com.offlinelabs.nutcracker.data.dao.RoutineDayCompletion
import com.offlinelabs.nutcracker.data.dao.RoutineLastCheckIn

/** Whether [slotsDone] of [size] exercises counts as having done the routine (at least half; never for size 0). */
fun isRoutineDone(slotsDone: Int, size: Int): Boolean = size >= 1 && slotsDone * 2 >= size

/**
 * Per routine, the latest day on which at least half of its current exercises were done, with that
 * day's last check-in timestamp. A routine that never reached half is absent (counts as never).
 */
fun routineLastDoneCheckIns(days: List<RoutineDayCompletion>): List<RoutineLastCheckIn> =
    days.filter { isRoutineDone(it.slotsDone, it.size) }
        .groupBy { it.routineId }
        .map { (routineId, list) ->
            val best = list.maxWith(compareBy<RoutineDayCompletion>({ it.logDate }, { it.lastDateTime }))
            RoutineLastCheckIn(routineId, best.lastDateTime)
        }

/**
 * The banner routine: on the most recent day with any routine check-in, the routine with the highest
 * completion share; ties go to more slots done, then to the later last check-in time. No threshold.
 */
fun lastWorkoutOfDays(days: List<RoutineDayCompletion>): LastRoutineCheckIn? {
    val valid = days.filter { it.size >= 1 && it.slotsDone >= 1 }
    val latestDate = valid.maxOfOrNull { it.logDate } ?: return null
    val best = valid.filter { it.logDate == latestDate }.maxWithOrNull(
        Comparator { a, b ->
            // slotsDone/size compared by cross-multiplication
            val share = (a.slotsDone.toLong() * b.size).compareTo(b.slotsDone.toLong() * a.size)
            if (share != 0) share
            else {
                val done = a.slotsDone.compareTo(b.slotsDone)
                if (done != 0) done else a.lastDateTime.compareTo(b.lastDateTime)
            }
        }
    ) ?: return null
    return LastRoutineCheckIn(
        routineId = best.routineId,
        routineName = best.routineName,
        gymId = best.gymId,
        gymName = best.gymName,
        gymUnit = best.gymUnit,
        logDateTime = best.lastDateTime
    )
}
