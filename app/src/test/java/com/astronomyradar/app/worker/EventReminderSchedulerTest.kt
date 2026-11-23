package com.astronomyradar.app.worker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class EventReminderSchedulerTest {

    private val zone = ZoneId.of("Asia/Taipei")

    @Test
    fun `ISS pass schedules 15 minutes before event`() {
        val now = ZonedDateTime.of(2026, 11, 23, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
        val event = ZonedDateTime.of(2026, 11, 23, 19, 30, 0, 0, zone).toInstant().toEpochMilli()
        val trigger = EventReminderScheduler.computeTriggerEpochMillis(
            EventReminderScheduler.TYPE_ISS_PASS,
            event,
            now,
            zone
        )
        assertNotNull(trigger)
        assertEquals(event - 15 * 60_000L, trigger)
    }

    @Test
    fun `rocket launch schedules 30 minutes before event`() {
        val now = ZonedDateTime.of(2026, 11, 23, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val event = ZonedDateTime.of(2026, 11, 23, 14, 0, 0, 0, zone).toInstant().toEpochMilli()
        val trigger = EventReminderScheduler.computeTriggerEpochMillis(
            EventReminderScheduler.TYPE_LAUNCH,
            event,
            now,
            zone
        )
        assertNotNull(trigger)
        assertEquals(event - 30 * 60_000L, trigger)
    }

    @Test
    fun `phenomenon schedules at 08_00 on event day when future`() {
        val now = ZonedDateTime.of(2026, 11, 23, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val event = ZonedDateTime.of(2026, 11, 25, 20, 0, 0, 0, zone).toInstant().toEpochMilli()
        val expected = ZonedDateTime.of(2026, 11, 25, 8, 0, 0, 0, zone).toInstant().toEpochMilli()
        val trigger = EventReminderScheduler.computeTriggerEpochMillis(
            EventReminderScheduler.TYPE_PHENOMENON,
            event,
            now,
            zone
        )
        assertEquals(expected, trigger)
    }

    @Test
    fun `past event returns null`() {
        val now = ZonedDateTime.of(2026, 11, 23, 18, 0, 0, 0, zone).toInstant().toEpochMilli()
        val event = ZonedDateTime.of(2026, 11, 23, 17, 0, 0, 0, zone).toInstant().toEpochMilli()
        val trigger = EventReminderScheduler.computeTriggerEpochMillis(
            EventReminderScheduler.TYPE_ISS_PASS,
            event,
            now,
            zone
        )
        assertNull(trigger)
    }

    @Test
    fun `parsePhenomenonEpochMillis parses full date`() {
        val epoch = EventReminderScheduler.parsePhenomenonEpochMillis("2026-12-14", zone)
        val expected = ZonedDateTime.of(2026, 12, 14, 20, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(expected, epoch)
    }
}
