package com.astronomyradar.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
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
import com.astronomyradar.app.data.local.RadarSnapshotEntity
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.data.model.ApodItem
import com.astronomyradar.app.data.model.DailyRadarSnapshot
import com.astronomyradar.app.data.remote.ApodDataSource
import com.astronomyradar.app.data.remote.HttpClientProvider
import com.astronomyradar.app.ui.theme.AmberAlert
import com.astronomyradar.app.ui.theme.AmberAlertContainer
import com.astronomyradar.app.ui.theme.AmberAlertContainerLight
import com.astronomyradar.app.ui.theme.AmberAlertLight
import com.astronomyradar.app.ui.theme.DaylightBg
import com.astronomyradar.app.ui.theme.DaylightBorder
import com.astronomyradar.app.ui.theme.DaylightSurface
import com.astronomyradar.app.ui.theme.DaylightSurfaceElevated
import com.astronomyradar.app.ui.theme.DeepSpaceBg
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

class RefreshApodWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val dao = RadarDatabase.getInstance(context).radarDao()
        val prefsRepo = UserPreferencesRepository(context)
        val prefs = runCatching { prefsRepo.current() }.getOrNull()
        val repo = RadarSyncRepository(
            radarDao = dao,
            prefsRepo = prefsRepo,
            onSnapshotSaved = { RadarGlanceWidgetUpdater.updateAll(context) }
        )

        var snapshot = runCatching { repo.syncAll() }.getOrNull()
        if (prefs != null && !prefs.showPhenomenaAndApod) {
            val freshApod = runCatching { ApodDataSource().fetchTodayApod() }.getOrNull()
            if (freshApod != null) {
                val baseSnapshot = snapshot ?: repo.getLatestSnapshot()
                val updated = (baseSnapshot ?: DailyRadarSnapshot(updatedAtEpochMillis = System.currentTimeMillis()))
                    .copy(
                        apod = freshApod,
                        updatedAtEpochMillis = System.currentTimeMillis()
                    )
                val encoded = HttpClientProvider.json.encodeToString(DailyRadarSnapshot.serializer(), updated)
                dao.upsertSnapshot(
                    RadarSnapshotEntity(
                        id = 1,
                        payloadJson = encoded,
                        updatedAtEpochMillis = updated.updatedAtEpochMillis
                    )
                )
                snapshot = updated
            }
        }

        val apod = snapshot?.apod
        if (apod != null && apod.mediaType == "image" && apod.imageUrl.isNotBlank()) {
            ApodWidgetImageCache.prefetchIfNeeded(context, apod.imageUrl)
        }

        ApodGlanceWidget().update(context, glanceId)
        RadarGlanceWidgetUpdater.updateAll(context)
    }
}

private data class ApodWidgetPalette(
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
    val textPrimary: ColorProvider,
    val textSecondary: ColorProvider,
    val overlayPillBg: ColorProvider,
    val overlayTextPrimary: ColorProvider,
    val overlayTextSecondary: ColorProvider,
    val overlayAccent: ColorProvider,
    val isNightVision: Boolean
)

class ApodGlanceWidget : GlanceAppWidget() {

    companion object {
        private val COMPACT_SIZE = DpSize(130.dp, 110.dp)
        private val MEDIUM_SIZE = DpSize(240.dp, 110.dp)
        private val LARGE_SIZE = DpSize(240.dp, 210.dp)

        private val AdaptivePalette = ApodWidgetPalette(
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
            textPrimary = ColorProvider(day = TextPrimaryLight, night = TextPrimaryDark),
            textSecondary = ColorProvider(day = TextSecondaryLight, night = TextSecondaryDark),
            overlayPillBg = ColorProvider(Color(0xA6090D16)),
            overlayTextPrimary = ColorProvider(Color(0xFFF8FAFC)),
            overlayTextSecondary = ColorProvider(Color(0xFFCBD5E1)),
            overlayAccent = ColorProvider(NebulaCyan),
            isNightVision = false
        )

        private val NightVisionPalette = ApodWidgetPalette(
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
            textPrimary = ColorProvider(NightVisionTextPrimary),
            textSecondary = ColorProvider(NightVisionTextSecondary),
            overlayPillBg = ColorProvider(Color(0xBF000000)),
            overlayTextPrimary = ColorProvider(NightVisionTextPrimary),
            overlayTextSecondary = ColorProvider(NightVisionTextSecondary),
            overlayAccent = ColorProvider(NightVisionPrimary),
            isNightVision = true
        )
    }

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(COMPACT_SIZE, MEDIUM_SIZE, LARGE_SIZE)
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

        val apod = snapshot?.apod
        val bitmap = if (apod != null && apod.mediaType == "image" && apod.imageUrl.isNotBlank()) {
            ApodWidgetImageCache.loadBitmapForWidget(
                context = context,
                imageUrl = apod.imageUrl,
                nightVision = nightVision,
                allowNetworkFetch = true
            )
        } else {
            null
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_OPEN_TARGET, MainActivity.OPEN_TARGET_APOD)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        provideContent {
            val size = LocalSize.current
            val isMediumOrWider = size.width >= MEDIUM_SIZE.width
            val isLarge = size.width >= LARGE_SIZE.width && size.height >= LARGE_SIZE.height
            val palette = if (nightVision) NightVisionPalette else AdaptivePalette

            ApodWidgetContent(
                apod = apod,
                bitmap = bitmap,
                isMediumOrWider = isMediumOrWider,
                isLarge = isLarge,
                palette = palette,
                openAppIntent = openAppIntent
            )
        }
    }

    @Composable
    private fun ApodWidgetContent(
        apod: ApodItem?,
        bitmap: Bitmap?,
        isMediumOrWider: Boolean,
        isLarge: Boolean,
        palette: ApodWidgetPalette,
        openAppIntent: Intent
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(palette.border)
                .cornerRadius(20.dp)
                .padding(1.dp)
                .clickable(actionStartActivity(openAppIntent))
        ) {
            if (apod != null && bitmap != null) {
                PhotoModeContent(
                    apod = apod,
                    bitmap = bitmap,
                    isMediumOrWider = isMediumOrWider,
                    isLarge = isLarge,
                    palette = palette
                )
            } else {
                FallbackCardContent(
                    apod = apod,
                    isMediumOrWider = isMediumOrWider,
                    isLarge = isLarge,
                    palette = palette
                )
            }
        }
    }

    @Composable
    private fun PhotoModeContent(
        apod: ApodItem,
        bitmap: Bitmap,
        isMediumOrWider: Boolean,
        isLarge: Boolean,
        palette: ApodWidgetPalette
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(if (palette.isNightVision) ColorProvider(NightVisionBg) else ColorProvider(DeepSpaceBg))
                .cornerRadius(19.dp)
        ) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = apod.title,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(19.dp)
            )

            Column(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.Top
            ) {
                // Top overlay bar
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(if (isMediumOrWider) 10.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = GlanceModifier
                            .background(palette.overlayPillBg)
                            .cornerRadius(8.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_widget_photo_camera),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(palette.overlayAccent),
                            modifier = GlanceModifier.size(12.dp)
                        )
                        Spacer(modifier = GlanceModifier.width(5.dp))
                        Text(
                            text = when {
                                isLarge -> "NASA 每日一天文圖"
                                isMediumOrWider -> "每日一天文圖"
                                else -> "APOD"
                            },
                            style = TextStyle(
                                color = palette.overlayTextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.defaultWeight())

                    if (isMediumOrWider) {
                        Box(
                            modifier = GlanceModifier
                                .background(palette.overlayPillBg)
                                .cornerRadius(8.dp)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .clickable(actionRunCallback<RefreshApodWidgetAction>()),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                provider = ImageProvider(R.drawable.ic_widget_refresh),
                                contentDescription = "立即同步",
                                colorFilter = ColorFilter.tint(palette.overlayAccent),
                                modifier = GlanceModifier.size(14.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.defaultWeight())

                // Bottom scrim overlay with title, date, and optional explanation
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(
                            ImageProvider(
                                if (palette.isNightVision) {
                                    R.drawable.bg_apod_widget_scrim_night
                                } else {
                                    R.drawable.bg_apod_widget_scrim
                                }
                            )
                        )
                        .padding(
                            start = if (isMediumOrWider) 12.dp else 10.dp,
                            end = if (isMediumOrWider) 12.dp else 10.dp,
                            top = 24.dp,
                            bottom = if (isMediumOrWider) 10.dp else 8.dp
                        )
                ) {
                    Text(
                        text = apod.title,
                        style = TextStyle(
                            color = palette.overlayTextPrimary,
                            fontSize = when {
                                isLarge -> 15.sp
                                isMediumOrWider -> 14.sp
                                else -> 12.sp
                            },
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = if (isLarge) 2 else 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = apod.date,
                        style = TextStyle(
                            color = palette.overlayTextSecondary,
                            fontSize = if (isMediumOrWider) 11.sp else 10.sp
                        ),
                        maxLines = 1
                    )
                    if (isLarge && apod.explanation.isNotBlank()) {
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = apod.explanation,
                            style = TextStyle(
                                color = palette.overlayTextSecondary,
                                fontSize = 11.sp
                            ),
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun FallbackCardContent(
        apod: ApodItem?,
        isMediumOrWider: Boolean,
        isLarge: Boolean,
        palette: ApodWidgetPalette
    ) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(palette.background)
                .cornerRadius(19.dp)
                .padding(if (isMediumOrWider) 14.dp else 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_widget_photo_camera),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(palette.primary),
                    modifier = GlanceModifier.size(16.dp)
                )
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = if (isMediumOrWider) "每日一天文圖" else "APOD",
                    style = TextStyle(
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight()
                )

                if (apod != null && isMediumOrWider) {
                    val badgeLabel = if (apod.mediaType != "image") "今日為影片" else "離線圖說"
                    Text(
                        text = badgeLabel,
                        style = TextStyle(
                            color = palette.onLiveContainer,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier
                            .background(palette.liveContainer)
                            .cornerRadius(8.dp)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                }

                Box(
                    modifier = GlanceModifier
                        .background(palette.surfaceElevated)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .clickable(actionRunCallback<RefreshApodWidgetAction>()),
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

            Spacer(modifier = GlanceModifier.height(8.dp))

            if (apod == null) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(palette.surface)
                        .cornerRadius(14.dp)
                        .padding(12.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "點擊開啟 App 或重新整理載入今日天文圖",
                        style = TextStyle(color = palette.textSecondary, fontSize = 12.sp)
                    )
                }
            } else {
                Column(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .background(palette.surface)
                        .cornerRadius(14.dp)
                        .padding(10.dp)
                ) {
                    Text(
                        text = apod.title,
                        style = TextStyle(
                            color = palette.textPrimary,
                            fontSize = if (isMediumOrWider) 14.sp else 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = if (isLarge) 2 else 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = apod.date,
                        style = TextStyle(
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        ),
                        maxLines = 1
                    )
                    if (apod.explanation.isNotBlank()) {
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = apod.explanation,
                            style = TextStyle(
                                color = palette.textSecondary,
                                fontSize = 11.sp
                            ),
                            maxLines = if (isLarge) 4 else 2
                        )
                    }
                }
            }
        }
    }
}
