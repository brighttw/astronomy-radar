package com.astronomyradar.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.astronomyradar.app.data.RadarSyncRepository
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.notification.RadarNotificationManager
import com.astronomyradar.app.widget.RadarGlanceWidgetUpdater

class AlertMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.current()
        if (!prefs.highPriorityAlertsEnabled) {
            return Result.success()
        }

        val dao = RadarDatabase.getInstance(applicationContext).radarDao()
        val repo = RadarSyncRepository(
            radarDao = dao,
            prefsRepo = prefsRepo,
            onSnapshotSaved = { RadarGlanceWidgetUpdater.updateAll(applicationContext) }
        )
        val snapshot = runCatching { repo.syncAll(prefs) }.getOrNull() ?: return Result.retry()

        val notifier = RadarNotificationManager(applicationContext)

        // 1. High geomagnetic / solar storm check
        val weather = snapshot.spaceWeather
        if (prefs.showSpaceWeather && weather != null && weather.isHighAlert) {
            if (!prefs.notifiedAlertIds.contains(weather.alertId)) {
                notifier.sendHighPriorityAlert(
                    alertId = weather.alertId,
                    title = "⚠️ 重大太空天氣警報（G${maxOf(weather.geomagneticStormScale, weather.forecastMaxGScale)} / Kp ${"%.1f".format(weather.kpIndex)}）",
                    message = weather.statusText
                )
                prefsRepo.markAlertNotified(weather.alertId)
            }
        }

        // 2. Confirmed rocket launch within 6 hours check
        if (prefs.showRocketLaunches) {
            val imminent = snapshot.launches.firstOrNull { launch ->
                val hours = launch.hoursUntilLaunch ?: return@firstOrNull false
                hours in 0.25..6.0 && launch.statusAbbrev.equals("Go", ignoreCase = true)
            }
            if (imminent != null) {
                val alertId = "launch_${imminent.id}"
                if (!prefs.notifiedAlertIds.contains(alertId)) {
                    notifier.sendHighPriorityAlert(
                        alertId = alertId,
                        title = "🚀 即將發射：${imminent.name}",
                        message = "${imminent.provider}・${imminent.localTimeText}（${imminent.countdownText}）"
                    )
                    prefsRepo.markAlertNotified(alertId)
                }
            }
        }

        return Result.success()
    }
}
