package com.astronomyradar.app.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

object DailyBriefingScheduler {

    private const val DAILY_BRIEFING_WORK_NAME = "astronomy_radar_daily_briefing"
    private const val ALERT_MONITOR_WORK_NAME = "astronomy_radar_alert_monitor"

    fun computeInitialDelayMillis(
        now: ZonedDateTime,
        targetHour: Int,
        targetMinute: Int
    ): Long {
        var nextRun = now.withHour(targetHour)
            .withMinute(targetMinute)
            .withSecond(0)
            .withNano(0)
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1)
        }
        return Duration.between(now, nextRun).toMillis().coerceAtLeast(1_000L)
    }

    fun scheduleDailyBriefing(context: Context, hour: Int, minute: Int) {
        val now = ZonedDateTime.now(ZoneId.of("Asia/Taipei"))
        val delayMs = computeInitialDelayMillis(now, hour, minute)

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<DailyBriefingWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            DAILY_BRIEFING_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelDailyBriefing(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(DAILY_BRIEFING_WORK_NAME)
    }

    fun scheduleAlertMonitor(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<AlertMonitorWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            ALERT_MONITOR_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelAlertMonitor(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(ALERT_MONITOR_WORK_NAME)
    }
}
