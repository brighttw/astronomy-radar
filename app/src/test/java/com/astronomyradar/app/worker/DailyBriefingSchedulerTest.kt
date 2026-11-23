package com.astronomyradar.app.worker

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class DailyBriefingSchedulerTest {

    private val zone = ZoneId.of("Asia/Taipei")

    @Test
    fun computeInitialDelayMillis_sameDayLaterTime() {
        val now = ZonedDateTime.of(2026, 11, 23, 7, 30, 0, 0, zone)
        val delay = DailyBriefingScheduler.computeInitialDelayMillis(now, 8, 0)
        assertEquals(30 * 60 * 1000L, delay)
    }

    @Test
    fun computeInitialDelayMillis_nextDayWhenPassed() {
        val now = ZonedDateTime.of(2026, 11, 23, 9, 0, 0, 0, zone)
        val delay = DailyBriefingScheduler.computeInitialDelayMillis(now, 8, 0)
        assertEquals(23 * 60 * 60 * 1000L, delay)
    }
}
