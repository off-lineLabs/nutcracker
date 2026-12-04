package com.offlinelabs.nutcracker

import com.offlinelabs.nutcracker.ui.screens.dashboard.shouldResetToToday
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DateResetTest {
    private val zone = ZoneId.of("UTC")
    private fun ms(h: Int, m: Int, day: Int = 10) =
        LocalDateTime.of(2026, 1, day, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun neverLeft_noReset() = assertFalse(shouldResetToToday(null, ms(12, 0), zone))
    @Test fun twentyNineMinutesSameDay_noReset() =
        assertFalse(shouldResetToToday(ms(12, 0), ms(12, 29), zone))
    @Test fun thirtyOneMinutes_reset() =
        assertTrue(shouldResetToToday(ms(12, 0), ms(12, 31), zone))
    @Test fun exactlyThirtyMinutes_reset() =
        assertTrue(shouldResetToToday(ms(12, 0), ms(12, 30), zone))
    @Test fun twoMinutesAcrossMidnight_reset() =
        assertTrue(shouldResetToToday(ms(23, 59), ms(0, 1, day = 11), zone))
}
