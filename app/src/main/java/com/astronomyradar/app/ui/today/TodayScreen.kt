package com.astronomyradar.app.ui.today

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.data.model.DailyRadarSnapshot
import com.astronomyradar.app.data.model.DataOriginMode
import com.astronomyradar.app.ui.RadarUiState
import com.astronomyradar.app.ui.openInCustomTab
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.worker.EventReminderScheduler
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    uiState: RadarUiState,
    onRefresh: () -> Unit,
    onToggleNightVision: () -> Unit,
    onToggleReminder: (eventId: String, eventType: String, title: String, subtitle: String, eventEpochMillis: Long) -> Unit,
    onClearStatusMessage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSkyFinder: (String) -> Unit = {},
    onOpenDarkSkyTab: () -> Unit = {},
    scrollToApodTick: Int = 0
) {
    val context = LocalContext.current
    val ext = RadarTheme.extendedColors
    val snapshot = uiState.snapshot
    val prefs = uiState.prefs
    val subscribedIds = remember(uiState.reminders) { uiState.reminders.map { it.eventId }.toSet() }
    var showStargazingSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    val heroData = remember(snapshot, prefs.showRocketLaunches, prefs.showPhenomenaAndApod, subscribedIds) {
        buildHeroCountdownData(snapshot, prefs.showRocketLaunches, prefs.showPhenomenaAndApod, subscribedIds)
    }

    LaunchedEffect(scrollToApodTick, snapshot?.apod, prefs.showPhenomenaAndApod) {
        if (scrollToApodTick > 0 && prefs.showPhenomenaAndApod && snapshot?.apod != null) {
            var apodIndex = 0
            if (uiState.isRefreshing) apodIndex++
            if (snapshot.provenances.isNotEmpty()) apodIndex++
            if (snapshot.sourceErrors.isNotEmpty()) apodIndex++
            if (heroData != null) apodIndex++
            if (prefs.showLocalSky || prefs.showSpaceWeather) apodIndex++
            if (prefs.showLocalSky && snapshot.localSky != null) apodIndex++
            listState.animateScrollToItem(apodIndex)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (prefs.nightVisionEnabled) "天文雷達 · 紅光護眼" else "天文雷達",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val syncText = snapshot?.updatedAtEpochMillis?.let { epoch ->
                            val fmt = DateTimeFormatter.ofPattern("MM/dd HH:mm")
                                .withZone(ZoneId.of("Asia/Taipei"))
                            "最後同步：${fmt.format(Instant.ofEpochMilli(epoch))}"
                        } ?: "準備同步今日太空與天象資訊..."
                        Text(
                            text = syncText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleNightVision) {
                        Icon(
                            imageVector = if (prefs.nightVisionEnabled) Icons.Rounded.BrightnessHigh else Icons.Rounded.Brightness2,
                            contentDescription = if (prefs.nightVisionEnabled) "切回深空模式" else "開啟紅光護眼模式",
                            tint = if (prefs.nightVisionEnabled) ext.liveAccent else MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = !uiState.isRefreshing) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "立即同步",
                            tint = ext.liveAccent
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "設定",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (snapshot == null && uiState.isRefreshing) {
                DashboardLoadingSkeleton(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(RadarSpacing.MD)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(RadarSpacing.MD),
                    verticalArrangement = Arrangement.spacedBy(RadarSpacing.MD)
                ) {
                    if (uiState.isRefreshing) {
                        item(key = "refresh_bar", contentType = "progress") {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surface
                            )
                        }
                    }

                    val provMap = snapshot?.provenances.orEmpty()
                    if (provMap.isNotEmpty()) {
                        val liveCount = provMap.values.count { it.mode == DataOriginMode.LIVE_API }
                        val totalCount = provMap.size
                        item(key = "provenance_banner", contentType = "banner") {
                            Surface(
                                color = ext.optimalContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, ext.optimalStatus.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = RadarSpacing.SM, vertical = RadarSpacing.XS),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = ext.onOptimalContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "資料驗證：$liveCount/$totalCount 模組為即時連線抓取（各卡片右下角可查驗原站）",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.onOptimalContainer
                                    )
                                }
                            }
                        }
                    }

                    if (!snapshot?.sourceErrors.isNullOrEmpty()) {
                        item(key = "error_banner", contentType = "banner") {
                            Surface(
                                color = ext.errorContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(RadarSpacing.SM),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = ext.onErrorContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "部分來源暫時離線（已顯示快取）：${snapshot?.sourceErrors?.joinToString("、")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.onErrorContainer
                                    )
                                }
                            }
                        }
                    }

                    // 1. Hero 倒數重點卡
                    if (heroData != null) {
                        item(key = "hero_countdown", contentType = "hero") {
                            HeroCountdownCard(
                                model = heroData.model,
                                onActionClick = {
                                    val epoch = heroData.model.targetEpochMillis
                                    if (epoch != null) {
                                        onToggleReminder(
                                            heroData.eventId,
                                            heroData.eventType,
                                            heroData.notificationTitle,
                                            heroData.notificationSubtitle,
                                            epoch
                                        )
                                    } else if (!heroData.fallbackUrl.isNullOrBlank()) {
                                        openInCustomTab(context, heroData.fallbackUrl)
                                    }
                                }
                            )
                        }
                    }

                    // 2. 2 欄數據小卡（Bento Grid）
                    if (snapshot != null && (prefs.showLocalSky || prefs.showSpaceWeather)) {
                        item(key = "bento_row_1", contentType = "bento_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
                            ) {
                                val sky = snapshot.localSky
                                val weather = snapshot.spaceWeather
                                if (prefs.showLocalSky && sky != null) {
                                    val scoreValue = sky.hourlySlots.firstOrNull()?.score?.toString()
                                        ?: sky.cloudCoverPercent?.let { "${100 - it}" }
                                        ?: "--"
                                    val cloudText = sky.cloudCoverPercent?.let { "雲量 $it% · " } ?: ""
                                    BentoMetricCard(
                                        icon = Icons.Rounded.NightsStay,
                                        label = "今晚觀星指數",
                                        value = scoreValue,
                                        unit = if (scoreValue != "--") "/100" else "",
                                        statusText = "$cloudText${sky.stargazingRating.substringBefore("（")}",
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        statusColor = ext.optimalStatus,
                                        onClick = { showStargazingSheet = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (prefs.showSpaceWeather && weather != null) {
                                    val kpColor = when {
                                        weather.isHighAlert -> MaterialTheme.colorScheme.error
                                        weather.kpIndex >= 4.0 -> ext.liveAccent
                                        else -> ext.optimalStatus
                                    }
                                    BentoMetricCard(
                                        icon = Icons.Rounded.WbSunny,
                                        label = "地磁 Kp 指數",
                                        value = "%.1f".format(weather.kpIndex),
                                        unit = "/9.0",
                                        statusText = if (weather.geomagneticStormScale > 0) {
                                            "G${weather.geomagneticStormScale} 地磁擾動"
                                        } else {
                                            "太空天氣平靜"
                                        },
                                        accentColor = kpColor,
                                        statusColor = kpColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        if (prefs.showLocalSky && snapshot.localSky != null) {
                            val sky = snapshot.localSky
                            item(key = "bento_row_2", contentType = "bento_row") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
                                ) {
                                    BentoMetricCard(
                                        icon = Icons.Rounded.DarkMode,
                                        label = "月相照明度",
                                        value = "${sky.moonIlluminationPercent}%",
                                        statusText = sky.moonPhaseName,
                                        accentColor = ext.liveAccent,
                                        statusColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        onClick = { showStargazingSheet = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                    val nextPass = sky.issPasses.firstOrNull()
                                    BentoMetricCard(
                                        icon = Icons.Rounded.SatelliteAlt,
                                        label = "24h ISS 過境",
                                        value = "${sky.issPasses.size}",
                                        unit = "次",
                                        statusText = nextPass?.let { "${it.startTimeText} · ${it.maxElevationDeg}°" }
                                            ?: "今日無高仰角過境",
                                        accentColor = MaterialTheme.colorScheme.primary,
                                        statusColor = if (nextPass != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        onClick = { showStargazingSheet = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // 3. 詳細觀測與發射卡片
                    if (prefs.showPhenomenaAndApod && snapshot?.apod != null) {
                        item(key = "apod_card", contentType = "section_card") {
                            ApodCard(snapshot.apod, provMap["apod"])
                        }
                    }

                    if (prefs.showPhenomenaAndApod && snapshot != null) {
                        item(key = "phenomena_card", contentType = "section_card") {
                            PhenomenaCard(
                                phenomena = snapshot.phenomena,
                                provenance = provMap["phenomena"],
                                subscribedEventIds = subscribedIds,
                                onToggleReminder = onToggleReminder
                            )
                        }
                    }

                    if (prefs.showLocalSky && snapshot?.localSky != null) {
                        item(key = "local_sky_card", contentType = "section_card") {
                            LocalSkyCard(
                                sky = snapshot.localSky,
                                provenance = provMap["local_sky"],
                                subscribedEventIds = subscribedIds,
                                onOpenDetail = { showStargazingSheet = true },
                                onToggleReminder = onToggleReminder
                            )
                        }
                    }

                    if (prefs.showSpaceWeather && snapshot?.spaceWeather != null) {
                        item(key = "space_weather_card", contentType = "section_card") {
                            SpaceWeatherCard(snapshot.spaceWeather, provMap["space_weather"])
                        }
                    }

                    if (prefs.showRocketLaunches && snapshot != null) {
                        item(key = "launches_card", contentType = "section_card") {
                            RocketLaunchesCard(
                                launches = snapshot.launches,
                                provenance = provMap["launches"],
                                subscribedEventIds = subscribedIds,
                                onToggleReminder = onToggleReminder
                            )
                        }
                    }

                    // 4. 新聞資訊流（News Feed）
                    if (prefs.showSpaceNews && snapshot != null) {
                        item(key = "news_header", contentType = "section_header") {
                            Spacer(modifier = Modifier.height(RadarSpacing.XS))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Newspaper,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "太空探索新聞",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                StatusBadge(
                                    text = "${snapshot.news.size} 則",
                                    tone = BadgeTone.InfoEvent,
                                    isPill = true
                                )
                            }
                        }

                        if (snapshot.news.isEmpty()) {
                            item(key = "news_empty", contentType = "empty") {
                                Text(
                                    text = "目前尚無新聞資料，請下拉重新整理。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(
                                items = snapshot.news.take(10),
                                key = { "news_${it.id}" },
                                contentType = { "news_feed_card" }
                            ) { article ->
                                NewsFeedCard(
                                    article = article,
                                    onClick = { openInCustomTab(context, article.url) }
                                )
                            }
                        }
                    }

                    item(key = "bottom_spacer", contentType = "spacer") {
                        Spacer(modifier = Modifier.height(RadarSpacing.XL))
                    }
                }
            }
        }
    }

    if (showStargazingSheet && snapshot?.localSky != null) {
        StargazingDetailSheet(
            sky = snapshot.localSky,
            subscribedEventIds = subscribedIds,
            onToggleReminder = onToggleReminder,
            onOpenSkyFinder = { targetId ->
                showStargazingSheet = false
                onOpenSkyFinder(targetId)
            },
            onOpenDarkSkyTab = {
                showStargazingSheet = false
                onOpenDarkSkyTab()
            },
            onDismiss = { showStargazingSheet = false }
        )
    }
}

private data class HeroCountdownData(
    val model: HeroCountdownModel,
    val eventId: String,
    val eventType: String,
    val notificationTitle: String,
    val notificationSubtitle: String,
    val fallbackUrl: String?
)

private fun buildHeroCountdownData(
    snapshot: DailyRadarSnapshot?,
    showLaunches: Boolean,
    showPhenomena: Boolean,
    subscribedIds: Set<String>
): HeroCountdownData? {
    if (snapshot == null) return null

    if (showLaunches && snapshot.launches.isNotEmpty()) {
        val nextLaunch = snapshot.launches.first()
        val epoch = runCatching { Instant.parse(nextLaunch.windowStartIso).toEpochMilli() }.getOrNull()
        val eventId = "launch_${nextLaunch.id}"
        val isSubscribed = subscribedIds.contains(eventId)
        val hoursLeft = nextLaunch.hoursUntilLaunch
        val isImminent = (hoursLeft != null && hoursLeft <= 6.0) ||
            nextLaunch.statusAbbrev.equals("Go", ignoreCase = true)

        return HeroCountdownData(
            model = HeroCountdownModel(
                badgeText = if (hoursLeft != null && hoursLeft <= 1.0) "LIVE · T-MINUS" else "NEXT LAUNCH · ${nextLaunch.statusAbbrev}",
                isLiveOrImminent = isImminent,
                eventTimeText = nextLaunch.localTimeText,
                title = nextLaunch.name,
                fallbackCountdownText = nextLaunch.countdownText,
                countdownUnitLabel = "DD : HH : MM / HH : MM : SS",
                targetEpochMillis = epoch,
                summaryText = "${nextLaunch.provider} · ${nextLaunch.padName}",
                actionLabel = if (isSubscribed) "已訂閱" else "提醒我",
                isSubscribed = isSubscribed
            ),
            eventId = eventId,
            eventType = EventReminderScheduler.TYPE_LAUNCH,
            notificationTitle = "即將發射：${nextLaunch.name}",
            notificationSubtitle = "${nextLaunch.provider} · ${nextLaunch.localTimeText}",
            fallbackUrl = nextLaunch.infoUrl
        )
    }

    if (showPhenomena && snapshot.phenomena.isNotEmpty()) {
        val highlight = snapshot.phenomena.firstOrNull { it.isHighlight } ?: snapshot.phenomena.first()
        val epoch = EventReminderScheduler.parsePhenomenonEpochMillis(highlight.dateText)
        val eventId = "phenom_${highlight.id}"
        val isSubscribed = subscribedIds.contains(eventId)

        return HeroCountdownData(
            model = HeroCountdownModel(
                badgeText = if (highlight.isHighlight) "焦點天象" else highlight.category,
                isLiveOrImminent = highlight.isHighlight,
                eventTimeText = highlight.dateText,
                title = highlight.title,
                fallbackCountdownText = highlight.dateText,
                countdownUnitLabel = highlight.sourceName,
                targetEpochMillis = epoch,
                summaryText = highlight.description,
                actionLabel = if (epoch != null) {
                    if (isSubscribed) "已訂閱" else "提醒我"
                } else {
                    "查看詳情"
                },
                isSubscribed = isSubscribed
            ),
            eventId = eventId,
            eventType = EventReminderScheduler.TYPE_PHENOMENON,
            notificationTitle = "今日天象：${highlight.title}",
            notificationSubtitle = "${highlight.dateText} · ${highlight.description}",
            fallbackUrl = highlight.sourceUrl
        )
    }

    return null
}

@Composable
private fun DashboardLoadingSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    val ext = RadarTheme.extendedColors

    Column(
        modifier = modifier.alpha(pulseAlpha),
        verticalArrangement = Arrangement.spacedBy(RadarSpacing.MD)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp),
            shape = MaterialTheme.shapes.large,
            color = ext.surfaceElevated,
            border = BorderStroke(1.dp, ext.border)
        ) {}

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
        ) {
            repeat(2) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(116.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.border)
                ) {}
            }
        }

        repeat(3) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.border)
            ) {}
        }

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text(
                text = "正在掃描今日天象與太空動態...",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
