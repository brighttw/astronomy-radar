package com.astronomyradar.app.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.notification.RadarNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class EventReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val eventId = intent?.getStringExtra(EventReminderScheduler.EXTRA_EVENT_ID) ?: return
        val title = intent.getStringExtra(EventReminderScheduler.EXTRA_TITLE) ?: "天文雷達事件提醒"
        val message = intent.getStringExtra(EventReminderScheduler.EXTRA_MESSAGE) ?: "您訂閱的天文事件即將開始！"

        RadarNotificationManager(context).sendHighPriorityAlert(
            alertId = "reminder_$eventId",
            title = title,
            message = message
        )

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                RadarDatabase.getInstance(context).radarDao().deleteReminder(eventId)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
