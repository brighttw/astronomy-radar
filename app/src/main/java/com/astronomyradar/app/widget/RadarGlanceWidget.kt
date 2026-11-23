package com.astronomyradar.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.astronomyradar.app.MainActivity
import com.astronomyradar.app.data.RadarSyncRepository
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.data.model.DailyRadarSnapshot
import com.astronomyradar.app.data.remote.HttpClientProvider

object RadarGlanceWidgetUpdater {
    suspend fun updateAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        val ids = manager.getGlanceIds(RadarGlanceWidget::class.java)
        val widget = RadarGlanceWidget()
        ids.forEach { id ->
            widget.update(context, id)
        }
    }
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val dao = RadarDatabase.getInstance(context).radarDao()
        val prefsRepo = UserPreferencesRepository(context)
        val repo = RadarSyncRepository(
            radarDao = dao,
            prefsRepo = prefsRepo,
            onSnapshotSaved = { RadarGlanceWidgetUpdater.updateAll(context) }
        )
        runCatching { repo.syncAll() }
        RadarGlanceWidget().update(context, glanceId)
    }
}

class RadarGlanceWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_SIZE = DpSize(130.dp, 110.dp)
        private val EXPANDED_SIZE = DpSize(240.dp, 110.dp)

        private val BgColor = ColorProvider(Color(0xFF090E1A))
        private val CardColor = ColorProvider(Color(0xFF131B2E))
        private val GoldColor = ColorProvider(Color(0xFFF5C451))
        private val CyanColor = ColorProvider(Color(0xFF4DD0E1))
        private val TextPrimaryColor = ColorProvider(Color(0xFFF1F5F9))
        private val TextSecondaryColor = ColorProvider(Color(0xFF94A3B8))
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, EXPANDED_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = runCatching {
            val entity = RadarDatabase.getInstance(context).radarDao().getLatestSnapshot()
            entity?.let {
                HttpClientProvider.json.decodeFromString<DailyRadarSnapshot>(it.payloadJson)
            }
        }.getOrNull()

        provideContent {
            val size = LocalSize.current
            val isExpanded = size.width >= EXPANDED_SIZE.width
            WidgetContent(snapshot = snapshot, isExpanded = isExpanded)
        }
    }

    @Composable
    private fun WidgetContent(snapshot: DailyRadarSnapshot?, isExpanded: Boolean) {
        val sky = snapshot?.localSky
        val weather = snapshot?.spaceWeather
        val nextIss = sky?.issPasses?.firstOrNull()
        val nextLaunch = snapshot?.launches?.firstOrNull()

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(BgColor)
                .cornerRadius(16.dp)
                .padding(12.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (sky != null) "✨ ${sky.cityName}" else "✨ 天文雷達",
                    style = TextStyle(color = GoldColor, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier.defaultWeight()
                )
                if (isExpanded) {
                    Text(
                        text = "↻ 更新",
                        style = TextStyle(color = CyanColor, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        modifier = GlanceModifier
                            .background(CardColor)
                            .cornerRadius(8.dp)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .clickable(actionRunCallback<RefreshWidgetAction>())
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            if (sky == null) {
                Text(
                    text = "點擊開啟 App 同步今日觀星資訊",
                    style = TextStyle(color = TextSecondaryColor, fontSize = 12.sp)
                )
            } else {
                Text(
                    text = "觀星：${sky.stargazingRating.substringBefore("（")}" +
                        (sky.cloudCoverPercent?.let { " · 雲量 $it%" } ?: ""),
                    style = TextStyle(color = TextPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )

                if (sky.bestWindowText.isNotBlank()) {
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Text(
                        text = "最佳：${sky.bestWindowText}",
                        style = TextStyle(color = CyanColor, fontSize = 11.sp),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.height(3.dp))
                Text(
                    text = "🌙 ${sky.moonPhaseName}（${sky.moonIlluminationPercent}%）",
                    style = TextStyle(color = TextSecondaryColor, fontSize = 11.sp),
                    maxLines = 1
                )

                if (isExpanded) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        val eventText = when {
                            nextIss != null -> "🛰️ ISS ${nextIss.startTimeText}（${nextIss.maxElevationDeg}°）"
                            nextLaunch != null -> "🚀 ${nextLaunch.countdownText}"
                            else -> "✨ 暫無近期發射或過境"
                        }
                        Text(
                            text = eventText,
                            style = TextStyle(color = GoldColor, fontSize = 11.sp),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        if (weather != null) {
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Text(
                                text = "Kp ${"%.1f".format(weather.kpIndex)} G${weather.geomagneticStormScale}",
                                style = TextStyle(color = CyanColor, fontSize = 11.sp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
