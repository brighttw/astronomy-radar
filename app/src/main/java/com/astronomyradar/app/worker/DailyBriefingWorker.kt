package com.astronomyradar.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.astronomyradar.app.data.RadarSyncRepository
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.notification.RadarNotificationManager
import com.astronomyradar.app.widget.RadarGlanceWidgetUpdater

class DailyBriefingWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.current()

        if (!prefs.dailyBriefingEnabled) {
            return Result.success()
        }

        val dao = RadarDatabase.getInstance(applicationContext).radarDao()
        val repo = RadarSyncRepository(
            radarDao = dao,
            prefsRepo = prefsRepo,
            onSnapshotSaved = { RadarGlanceWidgetUpdater.updateAll(applicationContext) }
        )

        val snapshot = runCatching { repo.syncAll(prefs) }.getOrNull()
        if (snapshot != null) {
            RadarNotificationManager(applicationContext).sendDailyBriefing(snapshot, prefs)
        }

        // Reschedule for tomorrow at the user's configured time
        DailyBriefingScheduler.scheduleDailyBriefing(
            applicationContext,
            prefs.briefingHour,
            prefs.briefingMinute
        )

        return Result.success()
    }
}
