package com.astronomyradar.app.worker

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.ScheduledReminderEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

object EventReminderScheduler {

    const val TYPE_ISS_PASS = "ISS_PASS"
    const val TYPE_LAUNCH = "ROCKET_LAUNCH"
    const val TYPE_PHENOMENON = "PHENOMENON"

    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_MESSAGE = "extra_message"

    private const val MIN_LEAD_CHECK_MS = 30_000L

    /**
     * Computes the smart default trigger epoch millis for an event:
     * - ISS pass: 15 minutes before pass start
     * - Rocket launch: 30 minutes before launch window
     * - Phenomenon: 08:00 AM on the event day (or 2 minutes from now if already past 08:00 today and event is later today)
     * Returns null if the trigger time is already in the past.
     */
    fun computeTriggerEpochMillis(
        eventType: String,
        eventEpochMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.of("Asia/Taipei")
    ): Long? {
        if (eventEpochMillis <= nowMillis) return null
        val trigger = when (eventType) {
            TYPE_ISS_PASS -> eventEpochMillis - 15 * 60 * 1000L
            TYPE_LAUNCH -> eventEpochMillis - 30 * 60 * 1000L
            TYPE_PHENOMENON -> {
                val eventDate = Instant.ofEpochMilli(eventEpochMillis).atZone(zoneId).toLocalDate()
                val eightAm = ZonedDateTime.of(eventDate, LocalTime.of(8, 0), zoneId).toInstant().toEpochMilli()
                if (eightAm > nowMillis + MIN_LEAD_CHECK_MS) eightAm else eventEpochMillis - 30 * 60 * 1000L
            }
            else -> eventEpochMillis - 15 * 60 * 1000L
        }
        return if (trigger > nowMillis + MIN_LEAD_CHECK_MS) trigger else null
    }

    /**
     * Parses common phenomenon date formats (e.g. "2026-11-24", "11/24", "2026/12/14")
     * into an evening epoch millis (20:00 local time) for reminders and calendar export.
     */
    fun parsePhenomenonEpochMillis(
        dateText: String,
        zoneId: ZoneId = ZoneId.of("Asia/Taipei")
    ): Long? {
        val fullDateRegex = Regex("""(\d{4})[-/](\d{1,2})[-/](\d{1,2})""")
        val shortDateRegex = Regex("""(\d{1,2})[-/](\d{1,2})""")
        val nowDate = LocalDate.now(zoneId)

        val date: LocalDate? = fullDateRegex.find(dateText)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return@let null
            val mo = m.groupValues[2].toIntOrNull() ?: return@let null
            val d = m.groupValues[3].toIntOrNull() ?: return@let null
            runCatching { LocalDate.of(y, mo, d) }.getOrNull()
        } ?: shortDateRegex.find(dateText)?.let { m ->
            val mo = m.groupValues[1].toIntOrNull() ?: return@let null
            val d = m.groupValues[2].toIntOrNull() ?: return@let null
            runCatching {
                var candidate = LocalDate.of(nowDate.year, mo, d)
                if (candidate.isBefore(nowDate.minusDays(7))) {
                    candidate = candidate.plusYears(1)
                }
                candidate
            }.getOrNull()
        }

        return date?.let { ZonedDateTime.of(it, LocalTime.of(20, 0), zoneId).toInstant().toEpochMilli() }
    }

    suspend fun scheduleReminder(
        context: Context,
        eventId: String,
        eventType: String,
        title: String,
        subtitle: String,
        eventEpochMillis: Long
    ): Boolean {
        val now = System.currentTimeMillis()
        val triggerMillis = computeTriggerEpochMillis(eventType, eventEpochMillis, now) ?: return false

        val entity = ScheduledReminderEntity(
            eventId = eventId,
            eventType = eventType,
            title = title,
            subtitle = subtitle,
            eventEpochMillis = eventEpochMillis,
            triggerEpochMillis = triggerMillis,
            createdAtEpochMillis = now
        )
        RadarDatabase.getInstance(context).radarDao().upsertReminder(entity)
        scheduleAlarm(context, entity)
        return true
    }

    suspend fun cancelReminder(context: Context, eventId: String) {
        RadarDatabase.getInstance(context).radarDao().deleteReminder(eventId)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(buildPendingIntent(context, eventId, "", ""))
    }

    suspend fun rescheduleAllActive(context: Context) {
        val dao = RadarDatabase.getInstance(context).radarDao()
        val now = System.currentTimeMillis()
        dao.deleteExpiredReminders(now)
        val active = dao.getActiveReminders(now)
        active.forEach { scheduleAlarm(context, it) }
    }

    private fun scheduleAlarm(context: Context, entity: ScheduledReminderEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(
            context = context,
            eventId = entity.eventId,
            title = entity.title,
            message = entity.subtitle
        )
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            entity.triggerEpochMillis,
            pendingIntent
        )
    }

    private fun buildPendingIntent(
        context: Context,
        eventId: String,
        title: String,
        message: String
    ): PendingIntent {
        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            action = "com.astronomyradar.app.ACTION_EVENT_REMINDER"
            putExtra(EXTRA_EVENT_ID, eventId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_MESSAGE, message)
        }
        return PendingIntent.getBroadcast(
            context,
            eventId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
