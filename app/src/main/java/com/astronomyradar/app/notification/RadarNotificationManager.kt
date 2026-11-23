package com.astronomyradar.app.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.astronomyradar.app.MainActivity
import com.astronomyradar.app.R
import com.astronomyradar.app.data.model.DailyRadarSnapshot
import com.astronomyradar.app.data.model.UserPreferences
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class RadarNotificationManager(private val context: Context) {

    companion object {
        const val CHANNEL_DAILY_BRIEFING = "daily_briefing"
        const val CHANNEL_HIGH_PRIORITY = "high_priority_alerts"
        private const val NOTIF_ID_DAILY = 1001
        private const val NOTIF_ID_ALERT_BASE = 2000
    }

    fun ensureChannels() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val dailyChannel = NotificationChannel(
            CHANNEL_DAILY_BRIEFING,
            "每日天文晨報",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "每天定時推播今日天象、APOD、火箭發射、太空天氣與在地觀星摘要"
        }

        val alertChannel = NotificationChannel(
            CHANNEL_HIGH_PRIORITY,
            "重大天象與發射警報",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "強烈地磁暴 (G3+) 或即將進行的確定火箭發射即時提醒"
        }

        manager.createNotificationChannel(dailyChannel)
        manager.createNotificationChannel(alertChannel)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun sendDailyBriefing(snapshot: DailyRadarSnapshot, prefs: UserPreferences, isTest: Boolean = false) {
        if (!hasNotificationPermission()) return
        ensureChannels()

        val dateStr = LocalDate.now(ZoneId.of("Asia/Taipei"))
            .format(DateTimeFormatter.ofPattern("MM/dd"))

        val lines = mutableListOf<String>()

        if (prefs.showPhenomenaAndApod) {
            snapshot.apod?.let { lines.add("📷 APOD：${it.title}") }
            val highlight = snapshot.phenomena.firstOrNull { it.isHighlight } ?: snapshot.phenomena.firstOrNull()
            highlight?.let { lines.add("✨ 天象：${it.title}（${it.dateText}）") }
        }

        if (prefs.showLocalSky) {
            snapshot.localSky?.let { sky ->
                val issHint = sky.issPasses.firstOrNull()?.let { "｜ISS ${it.startTimeText}" } ?: ""
                lines.add("🌙 ${sky.cityName}：${sky.moonPhaseName}・觀星${sky.stargazingRating}$issHint")
            }
        }

        if (prefs.showRocketLaunches) {
            val nextLaunch = snapshot.launches.firstOrNull()
            nextLaunch?.let { lines.add("🚀 發射：${it.name}（${it.countdownText}）") }
        }

        if (prefs.showSpaceWeather) {
            snapshot.spaceWeather?.let { sw ->
                lines.add("☀️ 太空天氣：Kp ${"%.1f".format(sw.kpIndex)}（G${sw.geomagneticStormScale}）")
            }
        }

        if (prefs.showSpaceNews && snapshot.news.isNotEmpty()) {
            lines.add("📰 頭條：${snapshot.news.first().title}")
        }

        val bodyText = if (lines.isEmpty()) {
            "今日天文與太空雷達已更新，點擊查看完整資訊。"
        } else {
            lines.joinToString("\n")
        }

        val summaryTitle = if (isTest) {
            "【測試通知】$dateStr 天文雷達晨報"
        } else {
            "$dateStr 今日天文雷達晨報"
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_BRIEFING)
            .setSmallIcon(R.drawable.ic_radar_launcher)
            .setContentTitle(summaryTitle)
            .setContentText(lines.firstOrNull() ?: bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIF_ID_DAILY, notification)
    }

    fun sendHighPriorityAlert(alertId: String, title: String, message: String) {
        if (!hasNotificationPermission()) return
        ensureChannels()

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            alertId.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_HIGH_PRIORITY)
            .setSmallIcon(R.drawable.ic_radar_launcher)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context)
            .notify(NOTIF_ID_ALERT_BASE + (alertId.hashCode() and 0x3FF), notification)
    }
}
