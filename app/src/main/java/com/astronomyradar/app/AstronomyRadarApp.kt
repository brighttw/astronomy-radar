package com.astronomyradar.app

import android.app.Application
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.notification.RadarNotificationManager
import com.astronomyradar.app.worker.DailyBriefingScheduler
import com.astronomyradar.app.worker.EventReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AstronomyRadarApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        RadarNotificationManager(this).ensureChannels()
        appScope.launch {
            val prefs = UserPreferencesRepository(this@AstronomyRadarApp).current()
            if (prefs.dailyBriefingEnabled) {
                DailyBriefingScheduler.scheduleDailyBriefing(
                    this@AstronomyRadarApp,
                    prefs.briefingHour,
                    prefs.briefingMinute
                )
            }
            if (prefs.highPriorityAlertsEnabled) {
                DailyBriefingScheduler.scheduleAlertMonitor(this@AstronomyRadarApp)
            }
            EventReminderScheduler.rescheduleAllActive(this@AstronomyRadarApp)
        }
    }
}
