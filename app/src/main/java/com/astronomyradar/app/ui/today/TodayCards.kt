package com.astronomyradar.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.astronomyradar.app.data.model.ApodItem
import com.astronomyradar.app.data.model.AstroPhenomenon
import com.astronomyradar.app.data.model.DataOriginMode
import com.astronomyradar.app.data.model.LocalSkyObservation
import com.astronomyradar.app.data.model.RocketLaunch
import com.astronomyradar.app.data.model.SourceProvenance
import com.astronomyradar.app.data.model.SpaceNewsArticle
import com.astronomyradar.app.data.model.SpaceWeatherSummary
import com.astronomyradar.app.ui.CalendarExportHelper
import com.astronomyradar.app.ui.openInCustomTab
import com.astronomyradar.app.ui.theme.LocalRadarPalette
import com.astronomyradar.app.ui.theme.nightVisionImageColorFilter
import com.astronomyradar.app.worker.EventReminderScheduler
import java.time.Instant

@Composable
fun RadarSectionCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    badgeText: String? = null,
    provenance: SourceProvenance? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRadarPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = accentColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = accentColor,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
            if (provenance != null) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = palette.border)
                Spacer(modifier = Modifier.height(8.dp))
                val modeColor = when (provenance.mode) {
                    DataOriginMode.LIVE_API -> palette.emeraldOk
                    DataOriginMode.LOCAL_COMPUTED -> palette.auroraCyan
                    DataOriginMode.BUILT_IN_CALENDAR -> palette.starGold
                    DataOriginMode.CACHED_FALLBACK -> palette.alertCoral
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "● ${provenance.originLabel} (${provenance.fetchedAtText})",
                        style = MaterialTheme.typography.labelSmall,
                        color = modeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "查驗原站 ↗",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.auroraCyan,
                        modifier = Modifier.clickable {
                            openInCustomTab(context, provenance.endpointUrl)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ApodCard(apod: ApodItem, provenance: SourceProvenance? = null) {
    val context = LocalContext.current
    val palette = LocalRadarPalette.current
    var expanded by remember { mutableStateOf(false) }

    RadarSectionCard(
        title = "NASA 每日一天文圖",
        icon = Icons.Default.PhotoCamera,
        accentColor = palette.starGold,
        badgeText = if (apod.isTraditionalChinese) "繁中鏡像" else "英文原版",
        provenance = provenance
    ) {
        if (apod.imageUrl.isNotBlank() && apod.mediaType == "image") {
            AsyncImage(
                model = apod.imageUrl,
                contentDescription = apod.title,
                contentScale = ContentScale.Crop,
                colorFilter = if (palette.isNightVision) nightVisionImageColorFilter() else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { openInCustomTab(context, apod.sourceUrl) }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        Text(
            text = apod.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = apod.date,
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = apod.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary,
            maxLines = if (expanded) 30 else 4,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(if (expanded) "收合說明" else "展開完整說明")
            }
            TextButton(onClick = { openInCustomTab(context, apod.sourceUrl) }) {
                Text("開啟原站")
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun PhenomenaCard(
    phenomena: List<AstroPhenomenon>,
    provenance: SourceProvenance? = null,
    subscribedEventIds: Set<String> = emptySet(),
    onToggleReminder: (eventId: String, eventType: String, title: String, subtitle: String, eventEpochMillis: Long) -> Unit = { _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val palette = LocalRadarPalette.current
    RadarSectionCard(
        title = "近期天文現象",
        icon = Icons.Default.AutoAwesome,
        accentColor = palette.starGold,
        badgeText = "${phenomena.size} 項",
        provenance = provenance
    ) {
        if (phenomena.isEmpty()) {
            Text("目前尚無天象資料，請下拉重新整理。", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            return@RadarSectionCard
        }

        phenomena.take(6).forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = palette.border)
            }
            val eventEpoch = remember(item.dateText) {
                EventReminderScheduler.parsePhenomenonEpochMillis(item.dateText)
            }
            val eventId = "phenom_${item.id}"
            val isSubscribed = subscribedEventIds.contains(eventId)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { mod ->
                        if (!item.sourceUrl.isNullOrBlank()) {
                            mod.clickable { openInCustomTab(context, item.sourceUrl) }
                        } else mod
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.isHighlight) palette.starGold else palette.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.auroraCyan
                    )
                    if (eventEpoch != null) {
                        IconButton(
                            onClick = {
                                onToggleReminder(
                                    eventId,
                                    EventReminderScheduler.TYPE_PHENOMENON,
                                    "✨ 今日天象：${item.title}",
                                    "${item.dateText} · ${item.description}",
                                    eventEpoch
                                )
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                contentDescription = "設定天象提醒",
                                tint = if (isSubscribed) palette.starGold else palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                CalendarExportHelper.exportToCalendar(
                                    context = context,
                                    title = item.title,
                                    description = "${item.category}｜${item.description}",
                                    startEpochMillis = eventEpoch,
                                    endEpochMillis = eventEpoch + 2 * 3600_000L
                                )
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "加入行事曆",
                                tint = palette.auroraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.dateText}・${item.sourceName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun LocalSkyCard(
    sky: LocalSkyObservation,
    provenance: SourceProvenance? = null,
    subscribedEventIds: Set<String> = emptySet(),
    onOpenDetail: () -> Unit = {},
    onToggleReminder: (eventId: String, eventType: String, title: String, subtitle: String, eventEpochMillis: Long) -> Unit = { _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val palette = LocalRadarPalette.current
    RadarSectionCard(
        title = "在地觀測與 ISS 過境",
        icon = Icons.Default.NightsStay,
        accentColor = palette.auroraCyan,
        badgeText = sky.cityName,
        provenance = provenance
    ) {
        Surface(
            color = palette.surfaceElevated,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenDetail)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("今晚觀星條件", style = MaterialTheme.typography.labelMedium, color = palette.textSecondary)
                    Text(
                        text = sky.stargazingRating + (sky.cloudCoverPercent?.let { "（雲量 $it%）" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.auroraCyan
                    )
                }
                if (sky.bestWindowText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("最佳觀星時段", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        Text(
                            text = sky.bestWindowText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.starGold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("月相：${sky.moonPhaseName}", style = MaterialTheme.typography.bodySmall, color = palette.textPrimary)
                    Text("照明度 ${sky.moonIlluminationPercent}%", style = MaterialTheme.typography.bodySmall, color = palette.starGold)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("日出 ${sky.sunriseText}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            Text("日落 ${sky.sunsetText}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            Text("完全入夜 ${sky.astronomicalTwilightEndText}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("月出 ${sky.moonriseText}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            Text("月落 ${sky.moonsetText}", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
        }

        if (sky.planets.isNotEmpty()) {
            val visiblePlanets = sky.planets.filter { it.isVisibleTonight }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (visiblePlanets.isNotEmpty()) {
                    "今晚可見行星（${visiblePlanets.size}/5）：${visiblePlanets.joinToString("、") { "${it.symbol}${it.nameZh}" }}"
                } else {
                    "今晚五大肉眼行星暫不可見"
                },
                style = MaterialTheme.typography.labelSmall,
                color = palette.starGold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenDetail,
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, palette.auroraCyan.copy(alpha = 0.5f))
        ) {
            Text("展開逐時觀星曲線與行星表 ▸", color = palette.auroraCyan)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "未來 24 小時 ISS 國際太空站可見過境",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (sky.issPasses.isEmpty()) {
            Text(
                text = "未來 24 小時內無高仰角可見過境（或受限於白天／地影）。",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        } else {
            sky.issPasses.forEach { pass ->
                val eventId = "iss_${pass.startEpochMillis}"
                val isSubscribed = subscribedEventIds.contains(eventId)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${pass.startTimeText}（約 ${pass.durationMinutes} 分）",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "最高 ${pass.maxElevationDeg}°｜${pass.startDirection} → ${pass.endDirection}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.auroraCyan
                        )
                    }
                    if (pass.startEpochMillis > 0L) {
                        IconButton(
                            onClick = {
                                onToggleReminder(
                                    eventId,
                                    EventReminderScheduler.TYPE_ISS_PASS,
                                    "🛰️ ISS 國際太空站即將過境",
                                    "${pass.startTimeText} · 最高 ${pass.maxElevationDeg}°（${pass.startDirection} → ${pass.endDirection}）",
                                    pass.startEpochMillis
                                )
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                contentDescription = "設定 ISS 過境提醒",
                                tint = if (isSubscribed) palette.starGold else palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                CalendarExportHelper.exportToCalendar(
                                    context = context,
                                    title = "ISS 國際太空站可見過境（最高 ${pass.maxElevationDeg}°）",
                                    description = "方向：${pass.startDirection} → ${pass.endDirection}，持續約 ${pass.durationMinutes} 分鐘",
                                    startEpochMillis = pass.startEpochMillis,
                                    endEpochMillis = pass.startEpochMillis + pass.durationMinutes * 60_000L,
                                    location = sky.cityName
                                )
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "加入行事曆",
                                tint = palette.auroraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SpaceWeatherCard(weather: SpaceWeatherSummary, provenance: SourceProvenance? = null) {
    val palette = LocalRadarPalette.current
    val accent = if (weather.isHighAlert) palette.alertCoral else palette.emeraldOk
    RadarSectionCard(
        title = "太空天氣監測",
        icon = Icons.Default.WbSunny,
        accentColor = accent,
        badgeText = if (weather.isHighAlert) "警報中" else "平靜",
        provenance = provenance
    ) {
        Text(
            text = weather.statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (weather.isHighAlert) palette.alertCoral else palette.textPrimary,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScaleBadge("無線電 R${weather.radioBlackoutScale}", weather.radioBlackoutScale >= 2, Modifier.weight(1f))
            ScaleBadge("輻射風暴 S${weather.solarRadiationScale}", weather.solarRadiationScale >= 2, Modifier.weight(1f))
            ScaleBadge("地磁暴 G${weather.geomagneticStormScale}", weather.geomagneticStormScale >= 2, Modifier.weight(1f))
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("最新地磁 Kp 指數", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
            Text(
                text = "${"%.1f".format(weather.kpIndex)} / 9.0",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (weather.kpIndex / 9.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = accent,
            trackColor = palette.surfaceElevated
        )
    }
}

@Composable
private fun ScaleBadge(label: String, elevated: Boolean, modifier: Modifier = Modifier) {
    val palette = LocalRadarPalette.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (elevated) palette.alertCoral.copy(alpha = 0.16f) else palette.surfaceElevated
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (elevated) palette.alertCoral else palette.textPrimary,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        )
    }
}

@Composable
fun RocketLaunchesCard(
    launches: List<RocketLaunch>,
    provenance: SourceProvenance? = null,
    subscribedEventIds: Set<String> = emptySet(),
    onToggleReminder: (eventId: String, eventType: String, title: String, subtitle: String, eventEpochMillis: Long) -> Unit = { _, _, _, _, _ -> }
) {
    val context = LocalContext.current
    val palette = LocalRadarPalette.current
    RadarSectionCard(
        title = "火箭發射排程",
        icon = Icons.Default.RocketLaunch,
        accentColor = palette.starGold,
        badgeText = "${launches.size} 場預定",
        provenance = provenance
    ) {
        if (launches.isEmpty()) {
            Text("目前尚無排程資料。", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            return@RadarSectionCard
        }

        launches.take(5).forEachIndexed { index, launch ->
            if (index > 0) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = palette.border)
            }
            val launchEpoch = remember(launch.windowStartIso) {
                runCatching { Instant.parse(launch.windowStartIso).toEpochMilli() }.getOrNull()
            }
            val eventId = "launch_${launch.id}"
            val isSubscribed = subscribedEventIds.contains(eventId)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { mod ->
                        if (!launch.infoUrl.isNullOrBlank()) {
                            mod.clickable { openInCustomTab(context, launch.infoUrl) }
                        } else mod
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = launch.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    AssistChip(
                        onClick = { launch.infoUrl?.let { openInCustomTab(context, it) } },
                        label = { Text(launch.statusAbbrev, style = MaterialTheme.typography.labelSmall) },
                        colors = AssistChipDefaults.assistChipColors(
                            labelColor = if (launch.statusAbbrev.equals("Go", true)) palette.emeraldOk else palette.starGold
                        )
                    )
                    if (launchEpoch != null) {
                        IconButton(
                            onClick = {
                                onToggleReminder(
                                    eventId,
                                    EventReminderScheduler.TYPE_LAUNCH,
                                    "🚀 即將發射：${launch.name}",
                                    "${launch.provider}・${launch.localTimeText}",
                                    launchEpoch
                                )
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                contentDescription = "設定發射提醒",
                                tint = if (isSubscribed) palette.starGold else palette.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                CalendarExportHelper.exportToCalendar(
                                    context = context,
                                    title = "火箭發射：${launch.name}",
                                    description = "${launch.provider}｜${launch.padName}（狀態：${launch.statusName}）",
                                    startEpochMillis = launchEpoch,
                                    endEpochMillis = launchEpoch + 60 * 60_000L,
                                    location = launch.padName
                                )
                            },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "加入行事曆",
                                tint = palette.auroraCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${launch.provider}・${launch.padName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(launch.localTimeText, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                    Text(
                        text = launch.countdownText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.starGold
                    )
                }
            }
        }
    }
}

@Composable
fun SpaceNewsCard(news: List<SpaceNewsArticle>, provenance: SourceProvenance? = null) {
    val context = LocalContext.current
    val palette = LocalRadarPalette.current
    RadarSectionCard(
        title = "太空探索新聞",
        icon = Icons.Default.Newspaper,
        accentColor = palette.auroraCyan,
        badgeText = "${news.size} 則",
        provenance = provenance
    ) {
        if (news.isEmpty()) {
            Text("目前尚無新聞資料。", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
            return@RadarSectionCard
        }

        news.take(8).forEachIndexed { index, article ->
            if (index > 0) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp), color = palette.border)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { openInCustomTab(context, article.url) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!article.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (palette.isNightVision) nightVisionImageColorFilter() else null,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${article.newsSite}・${article.publishedAtText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.auroraCyan
                    )
                }
            }
        }
    }
}
