package com.astronomyradar.app.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.astronomyradar.app.data.local.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val prefs = UserPreferencesRepository(context).current()
                    if (prefs.dailyBriefingEnabled) {
                        DailyBriefingScheduler.scheduleDailyBriefing(
                            context,
                            prefs.briefingHour,
                            prefs.briefingMinute
                        )
                    }
                    if (prefs.highPriorityAlertsEnabled) {
                        DailyBriefingScheduler.scheduleAlertMonitor(context)
                    }
                    EventReminderScheduler.rescheduleAllActive(context)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
