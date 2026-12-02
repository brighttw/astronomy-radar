package com.astronomyradar.app.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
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
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.astronomyradar.app.MainActivity
import com.astronomyradar.app.R
import com.astronomyradar.app.data.RadarSyncRepository
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.data.model.DailyRadarSnapshot
import com.astronomyradar.app.data.remote.HttpClientProvider
import com.astronomyradar.app.ui.theme.AlertCoral
import com.astronomyradar.app.ui.theme.AlertCoralLight
import com.astronomyradar.app.ui.theme.AmberAlert
import com.astronomyradar.app.ui.theme.AmberAlertContainer
import com.astronomyradar.app.ui.theme.AmberAlertContainerLight
import com.astronomyradar.app.ui.theme.AmberAlertLight
import com.astronomyradar.app.ui.theme.DaylightBg
import com.astronomyradar.app.ui.theme.DaylightBorder
import com.astronomyradar.app.ui.theme.DaylightSurface
import com.astronomyradar.app.ui.theme.DaylightSurfaceElevated
import com.astronomyradar.app.ui.theme.DeepSpaceBg
import com.astronomyradar.app.ui.theme.EmeraldOptimal
import com.astronomyradar.app.ui.theme.EmeraldOptimalLight
import com.astronomyradar.app.ui.theme.NebulaCyan
import com.astronomyradar.app.ui.theme.NebulaCyanContainer
import com.astronomyradar.app.ui.theme.NebulaCyanContainerLight
import com.astronomyradar.app.ui.theme.NebulaCyanLight
import com.astronomyradar.app.ui.theme.NebulaSurface
import com.astronomyradar.app.ui.theme.NebulaSurfaceElevated
import com.astronomyradar.app.ui.theme.NightVisionAlert
import com.astronomyradar.app.ui.theme.NightVisionBg
import com.astronomyradar.app.ui.theme.NightVisionBorder
import com.astronomyradar.app.ui.theme.NightVisionExtendedColors
import com.astronomyradar.app.ui.theme.NightVisionPrimary
import com.astronomyradar.app.ui.theme.NightVisionSurface
import com.astronomyradar.app.ui.theme.NightVisionSurfaceElevated
import com.astronomyradar.app.ui.theme.NightVisionTextPrimary
import com.astronomyradar.app.ui.theme.NightVisionTextSecondary
import com.astronomyradar.app.ui.theme.OnAmberAlertContainerLight
import com.astronomyradar.app.ui.theme.OnNebulaCyanContainerLight
import com.astronomyradar.app.ui.theme.StarlightBorder
import com.astronomyradar.app.ui.theme.TextPrimaryDark
import com.astronomyradar.app.ui.theme.TextPrimaryLight
import com.astronomyradar.app.ui.theme.TextSecondaryDark
import com.astronomyradar.app.ui.theme.TextSecondaryLight
import kotlinx.coroutines.flow.first

object RadarGlanceWidgetUpdater {
    suspend fun updateAll(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        runCatching {
            val ids = manager.getGlanceIds(RadarGlanceWidget::class.java)
            val widget = RadarGlanceWidget()
            ids.forEach { id ->
                widget.update(context, id)
            }
        }
        runCatching {
            val apodIds = manager.getGlanceIds(ApodGlanceWidget::class.java)
            if (apodIds.isNotEmpty()) {
                val snapshot = runCatching {
                    val entity = RadarDatabase.getInstance(context).radarDao().getLatestSnapshot()
                    entity?.let {
                        HttpClientProvider.json.decodeFromString<DailyRadarSnapshot>(it.payloadJson)
                    }
                }.getOrNull()
                val apod = snapshot?.apod
                if (apod != null && apod.mediaType == "image" && apod.imageUrl.isNotBlank()) {
                    ApodWidgetImageCache.prefetchIfNeeded(context, apod.imageUrl)
                }
                val apodWidget = ApodGlanceWidget()
                apodIds.forEach { id ->
                    apodWidget.update(context, id)
                }
            }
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

private data class WidgetColorPalette(
    val background: ColorProvider,
    val surface: ColorProvider,
    val surfaceElevated: ColorProvider,
    val border: ColorProvider,
    val primary: ColorProvider,
    val infoContainer: ColorProvider,
    val onInfoContainer: ColorProvider,
    val liveAlert: ColorProvider,
    val liveContainer: ColorProvider,
    val onLiveContainer: ColorProvider,
    val optimal: ColorProvider,
    val critical: ColorProvider,
    val textPrimary: ColorProvider,
    val textSecondary: ColorProvider
)

class RadarGlanceWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_SIZE = DpSize(130.dp, 110.dp)
        private val EXPANDED_SIZE = DpSize(240.dp, 110.dp)

        private val AdaptivePalette = WidgetColorPalette(
            background = ColorProvider(day = DaylightBg, night = DeepSpaceBg),
            surface = ColorProvider(day = DaylightSurface, night = NebulaSurface),
            surfaceElevated = ColorProvider(day = DaylightSurfaceElevated, night = NebulaSurfaceElevated),
            border = ColorProvider(day = DaylightBorder, night = StarlightBorder),
            primary = ColorProvider(day = NebulaCyanLight, night = NebulaCyan),
            infoContainer = ColorProvider(day = NebulaCyanContainerLight, night = NebulaCyanContainer),
            onInfoContainer = ColorProvider(day = OnNebulaCyanContainerLight, night = NebulaCyan),
            liveAlert = ColorProvider(day = AmberAlertLight, night = AmberAlert),
            liveContainer = ColorProvider(day = AmberAlertContainerLight, night = AmberAlertContainer),
            onLiveContainer = ColorProvider(day = OnAmberAlertContainerLight, night = AmberAlert),
            optimal = ColorProvider(day = EmeraldOptimalLight, night = EmeraldOptimal),
            critical = ColorProvider(day = AlertCoralLight, night = AlertCoral),
            textPrimary = ColorProvider(day = TextPrimaryLight, night = TextPrimaryDark),
            textSecondary = ColorProvider(day = TextSecondaryLight, night = TextSecondaryDark)
        )

        private val NightVisionPalette = WidgetColorPalette(
            background = ColorProvider(NightVisionBg),
            surface = ColorProvider(NightVisionSurface),
            surfaceElevated = ColorProvider(NightVisionSurfaceElevated),
            border = ColorProvider(NightVisionBorder),
            primary = ColorProvider(NightVisionPrimary),
            infoContainer = ColorProvider(NightVisionExtendedColors.infoContainer),
            onInfoContainer = ColorProvider(NightVisionTextPrimary),
            liveAlert = ColorProvider(NightVisionAlert),
            liveContainer = ColorProvider(NightVisionExtendedColors.liveContainer),
            onLiveContainer = ColorProvider(NightVisionAlert),
            optimal = ColorProvider(NightVisionExtendedColors.optimalStatus),
            critical = ColorProvider(NightVisionAlert),
            textPrimary = ColorProvider(NightVisionTextPrimary),
            textSecondary = ColorProvider(NightVisionTextSecondary)
        )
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

        val nightVision = runCatching {
            UserPreferencesRepository(context).preferencesFlow.first().nightVisionEnabled
        }.getOrDefault(false)

        provideContent {
            val size = LocalSize.current
            val isExpanded = size.width >= EXPANDED_SIZE.width
            val palette = if (nightVision) NightVisionPalette else AdaptivePalette
            WidgetContent(
                snapshot = snapshot,
                isExpanded = isExpanded,
                palette = palette
            )
        }
    }

    @Composable
    private fun WidgetContent(
        snapshot: DailyRadarSnapshot?,
        isExpanded: Boolean,
        palette: WidgetColorPalette
    ) {
        val sky = snapshot?.localSky
        val weather = snapshot?.spaceWeather
        val nextIss = sky?.issPasses?.firstOrNull()
        val nextLaunch = snapshot?.launches?.firstOrNull()

        // 外層 1.dp 邊框容器，對應 DESIGN.md 卡片 1.dp 邊框與 20.dp 圓角
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(palette.border)
                .cornerRadius(20.dp)
                .padding(1.dp)
                .clickable(actionStartActivity<MainActivity>())
        ) {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(palette.background)
                    .cornerRadius(19.dp)
                    .padding(if (isExpanded) 14.dp else 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Header Row
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_nights_stay),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(palette.primary),
                        modifier = GlanceModifier.size(16.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = sky?.cityName ?: "天文雷達",
                        style = TextStyle(
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )

                    if (sky != null && isExpanded) {
                        val ratingLabel = sky.stargazingRating.substringBefore("（")
                        Text(
                            text = ratingLabel,
                            style = TextStyle(
                                color = palette.onInfoContainer,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier
                                .background(palette.infoContainer)
                                .cornerRadius(8.dp)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                    }

                    if (isExpanded) {
                        Box(
                            modifier = GlanceModifier
                                .background(palette.surfaceElevated)
                                .cornerRadius(8.dp)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .clickable(actionRunCallback<RefreshWidgetAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_refresh),
                                contentDescription = "立即同步",
                                colorFilter = ColorFilter.tint(palette.primary),
                                modifier = GlanceModifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                if (sky == null) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(palette.surface)
                            .cornerRadius(14.dp)
                            .padding(12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = "點擊開啟 App 同步今日觀星資訊",
                            style = TextStyle(color = palette.textSecondary, fontSize = 12.sp)
                        )
                    }
                } else if (isExpanded) {
                    // Expanded Bento Grid (2 columns)
                    Row(modifier = GlanceModifier.fillMaxWidth()) {
                        // Left Bento: 觀星條件 & 雲量
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .background(palette.surface)
                                .cornerRadius(14.dp)
                                .padding(10.dp)
                        ) {
                            val scoreText = sky.hourlySlots.firstOrNull()?.score?.toString()
                                ?: sky.cloudCoverPercent?.let { "${100 - it}" }
                                ?: "--"
                            Text(
                                text = "觀星指數",
                                style = TextStyle(color = palette.textSecondary, fontSize = 11.sp),
                                maxLines = 1
                            )
                            Text(
                                text = if (scoreText != "--") "$scoreText /100" else "--",
                                style = TextStyle(
                                    color = palette.primary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            val cloudOrWindow = sky.cloudCoverPercent?.let { "雲量 $it%" }
                                ?: sky.bestWindowText.ifBlank { sky.moonPhaseName }
                            Text(
                                text = cloudOrWindow,
                                style = TextStyle(color = palette.textSecondary, fontSize = 11.sp),
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = GlanceModifier.width(8.dp))

                        // Right Bento: 地磁 Kp 或 月相
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .background(palette.surface)
                                .cornerRadius(14.dp)
                                .padding(10.dp)
                        ) {
                            if (weather != null) {
                                val kpColor = when {
                                    weather.isHighAlert -> palette.critical
                                    weather.kpIndex >= 4.0 -> palette.liveAlert
                                    else -> palette.optimal
                                }
                                Text(
                                    text = "地磁 Kp 指數",
                                    style = TextStyle(color = palette.textSecondary, fontSize = 11.sp),
                                    maxLines = 1
                                )
                                Text(
                                    text = "%.1f".format(weather.kpIndex),
                                    style = TextStyle(
                                        color = kpColor,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = "月相 ${sky.moonIlluminationPercent}%",
                                    style = TextStyle(color = palette.textSecondary, fontSize = 11.sp),
                                    maxLines = 1
                                )
                            } else {
                                Text(
                                    text = "月相照明度",
                                    style = TextStyle(color = palette.textSecondary, fontSize = 11.sp),
                                    maxLines = 1
                                )
                                Text(
                                    text = "${sky.moonIlluminationPercent}%",
                                    style = TextStyle(
                                        color = palette.liveAlert,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = sky.moonPhaseName,
                                    style = TextStyle(color = palette.textSecondary, fontSize = 11.sp),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(8.dp))

                    // Bottom Live Event Strip
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(palette.liveContainer)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isLaunch = nextIss == null && nextLaunch != null
                        Image(
                            provider = ImageProvider(
                                if (isLaunch) R.drawable.ic_widget_rocket else R.drawable.ic_widget_satellite
                            ),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(palette.onLiveContainer),
                            modifier = GlanceModifier.size(14.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        val eventText = when {
                            nextIss != null -> "ISS 過境 ${nextIss.startTimeText}（${nextIss.maxElevationDeg}°）"
                            nextLaunch != null -> "${nextLaunch.name} · ${nextLaunch.countdownText}"
                            else -> "今晚最佳時段 ${sky.bestWindowText.ifBlank { sky.astronomicalTwilightEndText }}"
                        }
                        Text(
                            text = eventText,
                            style = TextStyle(
                                color = palette.onLiveContainer,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                    }
                } else {
                    // Compact 2x2 Layout
                    Column(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(palette.surface)
                            .cornerRadius(12.dp)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = sky.stargazingRating.substringBefore("（") +
                                (sky.cloudCoverPercent?.let { " · $it%" } ?: ""),
                            style = TextStyle(
                                color = palette.primary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = "月相 ${sky.moonIlluminationPercent}% · ${sky.moonPhaseName}",
                            style = TextStyle(color = palette.textSecondary, fontSize = 11.sp),
                            maxLines = 1
                        )
                        if (nextIss != null || nextLaunch != null) {
                            Spacer(modifier = GlanceModifier.height(4.dp))
                            Text(
                                text = nextIss?.let { "ISS ${it.startTimeText}" }
                                    ?: nextLaunch!!.countdownText,
                                style = TextStyle(
                                    color = palette.liveAlert,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
