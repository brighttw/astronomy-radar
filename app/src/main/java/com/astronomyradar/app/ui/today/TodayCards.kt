package com.astronomyradar.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.ui.semantics.semantics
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
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.ui.theme.nightVisionImageColorFilter
import com.astronomyradar.app.worker.EventReminderScheduler
import java.time.Instant

@Composable
fun RadarSectionCard(
    title: String,
    icon: ImageVector,
    accentColor: Color,
    badgeText: String? = null,
    badgeTone: BadgeTone = BadgeTone.InfoEvent,
    provenance: SourceProvenance? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val ext = RadarTheme.extendedColors
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ext.isDark) 0.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(RadarSpacing.MD)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(RadarSpacing.XS))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!badgeText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(RadarSpacing.XS))
                    StatusBadge(
                        text = badgeText,
                        tone = badgeTone,
                        isPill = true
                    )
                }
            }
            Spacer(modifier = Modifier.height(RadarSpacing.SM))
            content()
            if (provenance != null) {
                Spacer(modifier = Modifier.height(RadarSpacing.SM))
                HorizontalDivider(color = ext.border)
                Spacer(modifier = Modifier.height(RadarSpacing.XS))
                val modeColor = when (provenance.mode) {
                    DataOriginMode.LIVE_API -> ext.optimalStatus
                    DataOriginMode.LOCAL_COMPUTED -> MaterialTheme.colorScheme.primary
                    DataOriginMode.BUILT_IN_CALENDAR -> ext.liveAccent
                    DataOriginMode.CACHED_FALLBACK -> MaterialTheme.colorScheme.error
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${provenance.originLabel} (${provenance.fetchedAtText})",
                        style = MaterialTheme.typography.labelSmall,
                        color = modeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(RadarSpacing.XS))
                    Text(
                        text = "查驗原站",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 32.dp)
                            .clickable { openInCustomTab(context, provenance.endpointUrl) }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ApodCard(apod: ApodItem, provenance: SourceProvenance? = null) {
    val context = LocalContext.current
    val ext = RadarTheme.extendedColors
    var expanded by remember { mutableStateOf(false) }

    RadarSectionCard(
        title = "NASA 每日一天文圖",
        icon = Icons.Rounded.PhotoCamera,
        accentColor = ext.liveAccent,
        badgeText = if (apod.isTraditionalChinese) "繁中鏡像" else "英文原版",
        badgeTone = if (apod.isTraditionalChinese) BadgeTone.Optimal else BadgeTone.InfoEvent,
        provenance = provenance
    ) {
        if (apod.imageUrl.isNotBlank() && apod.mediaType == "image") {
            AsyncImage(
                model = apod.imageUrl,
                contentDescription = apod.title,
                contentScale = ContentScale.Crop,
                colorFilter = if (ext.isNightVision) nightVisionImageColorFilter() else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { openInCustomTab(context, apod.sourceUrl) }
            )
            Spacer(modifier = Modifier.height(RadarSpacing.SM))
        }

        Text(
            text = apod.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(RadarSpacing.XXS))
        Text(
            text = apod.date,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(RadarSpacing.XS))
        Text(
            text = apod.explanation,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(if (expanded) "收合說明" else "展開完整說明")
            }
            TextButton(
                onClick = { openInCustomTab(context, apod.sourceUrl) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("開啟原站")
                Spacer(modifier = Modifier.width(RadarSpacing.XXS))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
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
    val ext = RadarTheme.extendedColors
    RadarSectionCard(
        title = "近期天文現象",
        icon = Icons.Rounded.AutoAwesome,
        accentColor = ext.liveAccent,
        badgeText = "${phenomena.size} 項",
        badgeTone = BadgeTone.InfoEvent,
        provenance = provenance
    ) {
        if (phenomena.isEmpty()) {
            Text(
                text = "目前尚無天象資料，請下拉重新整理。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@RadarSectionCard
        }

        phenomena.take(6).forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(modifier = Modifier.padding(vertical = RadarSpacing.XS), color = ext.border)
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
                        color = if (item.isHighlight) ext.liveAccent else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusBadge(
                        text = item.category,
                        tone = if (item.isHighlight) BadgeTone.LiveAlert else BadgeTone.InfoEvent
                    )
                    if (eventEpoch != null) {
                        IconButton(
                            onClick = {
                                onToggleReminder(
                                    eventId,
                                    EventReminderScheduler.TYPE_PHENOMENON,
                                    "今日天象：${item.title}",
                                    "${item.dateText} · ${item.description}",
                                    eventEpoch
                                )
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                                contentDescription = "設定天象提醒",
                                tint = if (isSubscribed) ext.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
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
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "加入行事曆",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.dateText} · ${item.sourceName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(RadarSpacing.XXS))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    val ext = RadarTheme.extendedColors
    RadarSectionCard(
        title = "在地觀測與 ISS 過境",
        icon = Icons.Rounded.NightsStay,
        accentColor = MaterialTheme.colorScheme.primary,
        badgeText = sky.cityName,
        badgeTone = BadgeTone.InfoEvent,
        provenance = provenance
    ) {
        Surface(
            color = ext.surfaceElevated,
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, ext.border),
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .clickable(onClick = onOpenDetail)
        ) {
            Column(modifier = Modifier.padding(RadarSpacing.SM)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "今晚觀星條件",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = sky.stargazingRating + (sky.cloudCoverPercent?.let { "（雲量 $it%）" } ?: ""),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (sky.bestWindowText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(RadarSpacing.XXS))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "最佳觀星時段",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = sky.bestWindowText,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ext.liveAccent
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "月相：${sky.moonPhaseName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "照明度 ${sky.moonIlluminationPercent}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.liveAccent
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("日出 ${sky.sunriseText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("日落 ${sky.sunsetText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("入夜 ${sky.astronomicalTwilightEndText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(RadarSpacing.XXS))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("月出 ${sky.moonriseText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("月落 ${sky.moonsetText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (sky.planets.isNotEmpty()) {
            val visiblePlanets = sky.planets.filter { it.isVisibleTonight }
            Spacer(modifier = Modifier.height(RadarSpacing.XS))
            Text(
                text = if (visiblePlanets.isNotEmpty()) {
                    "今晚可見行星（${visiblePlanets.size}/5）：${visiblePlanets.joinToString("、") { it.nameZh }}"
                } else {
                    "今晚五大肉眼行星暫不可見"
                },
                style = MaterialTheme.typography.labelSmall,
                color = ext.liveAccent
            )
        }

        Spacer(modifier = Modifier.height(RadarSpacing.XS))
        OutlinedButton(
            onClick = onOpenDetail,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = MaterialTheme.shapes.small,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
        ) {
            Text("展開逐時觀星曲線與行星表", color = MaterialTheme.colorScheme.primary)
        }

        Spacer(modifier = Modifier.height(RadarSpacing.SM))
        Text(
            text = "未來 24 小時 ISS 國際太空站可見過境",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        if (sky.issPasses.isEmpty()) {
            Text(
                text = "未來 24 小時內無高仰角可見過境（或受限於白天／地影）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "最高 ${pass.maxElevationDeg}°｜${pass.startDirection} → ${pass.endDirection}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (pass.startEpochMillis > 0L) {
                        IconButton(
                            onClick = {
                                onToggleReminder(
                                    eventId,
                                    EventReminderScheduler.TYPE_ISS_PASS,
                                    "ISS 國際太空站即將過境",
                                    "${pass.startTimeText} · 最高 ${pass.maxElevationDeg}°（${pass.startDirection} → ${pass.endDirection}）",
                                    pass.startEpochMillis
                                )
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                                contentDescription = "設定 ISS 過境提醒",
                                tint = if (isSubscribed) ext.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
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
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "加入行事曆",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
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
    val ext = RadarTheme.extendedColors
    val accent = if (weather.isHighAlert) MaterialTheme.colorScheme.error else ext.optimalStatus
    RadarSectionCard(
        title = "太空天氣監測",
        icon = Icons.Rounded.WbSunny,
        accentColor = accent,
        badgeText = if (weather.isHighAlert) "警報中" else "平靜",
        badgeTone = if (weather.isHighAlert) BadgeTone.Critical else BadgeTone.Optimal,
        provenance = provenance
    ) {
        Text(
            text = weather.statusText,
            style = MaterialTheme.typography.bodyMedium,
            color = if (weather.isHighAlert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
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
            Text(
                text = "最新地磁 Kp 指數",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${"%.1f".format(weather.kpIndex)} / 9.0",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        Spacer(modifier = Modifier.height(RadarSpacing.XXS))
        LinearProgressIndicator(
            progress = { (weather.kpIndex / 9.0).toFloat().coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
            color = accent,
            trackColor = ext.surfaceElevated
        )
    }
}

@Composable
private fun ScaleBadge(label: String, elevated: Boolean, modifier: Modifier = Modifier) {
    val ext = RadarTheme.extendedColors
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = if (elevated) ext.errorContainer else ext.surfaceElevated,
        border = BorderStroke(1.dp, if (elevated) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else ext.border)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (elevated) ext.onErrorContainer else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
    val ext = RadarTheme.extendedColors
    RadarSectionCard(
        title = "火箭發射排程",
        icon = Icons.Rounded.RocketLaunch,
        accentColor = ext.liveAccent,
        badgeText = "${launches.size} 場預定",
        badgeTone = BadgeTone.LiveAlert,
        provenance = provenance
    ) {
        if (launches.isEmpty()) {
            Text(
                text = "目前尚無排程資料。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@RadarSectionCard
        }

        launches.take(5).forEachIndexed { index, launch ->
            if (index > 0) {
                HorizontalDivider(modifier = Modifier.padding(vertical = RadarSpacing.XS), color = ext.border)
            }
            val launchEpoch = remember(launch.windowStartIso) {
                runCatching { Instant.parse(launch.windowStartIso).toEpochMilli() }.getOrNull()
            }
            val eventId = "launch_${launch.id}"
            val isSubscribed = subscribedEventIds.contains(eventId)
            val isGo = launch.statusAbbrev.equals("Go", ignoreCase = true)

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
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusBadge(
                        text = launch.statusAbbrev,
                        tone = if (isGo) BadgeTone.Optimal else BadgeTone.LiveAlert,
                        isPill = true
                    )
                    if (launchEpoch != null) {
                        IconButton(
                            onClick = {
                                onToggleReminder(
                                    eventId,
                                    EventReminderScheduler.TYPE_LAUNCH,
                                    "即將發射：${launch.name}",
                                    "${launch.provider} · ${launch.localTimeText}",
                                    launchEpoch
                                )
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (isSubscribed) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                                contentDescription = "設定發射提醒",
                                tint = if (isSubscribed) ext.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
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
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "加入行事曆",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${launch.provider} · ${launch.padName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = launch.localTimeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = launch.countdownText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ext.liveAccent
                    )
                }
            }
        }
    }
}

@Composable
fun SpaceNewsCard(news: List<SpaceNewsArticle>, provenance: SourceProvenance? = null) {
    val context = LocalContext.current
    val ext = RadarTheme.extendedColors
    RadarSectionCard(
        title = "太空探索新聞",
        icon = Icons.Rounded.Newspaper,
        accentColor = MaterialTheme.colorScheme.primary,
        badgeText = "${news.size} 則",
        badgeTone = BadgeTone.InfoEvent,
        provenance = provenance
    ) {
        if (news.isEmpty()) {
            Text(
                text = "目前尚無新聞資料。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@RadarSectionCard
        }

        news.take(8).forEachIndexed { index, article ->
            if (index > 0) {
                HorizontalDivider(modifier = Modifier.padding(vertical = RadarSpacing.SM), color = ext.border)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { openInCustomTab(context, article.url) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!article.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = article.imageUrl,
                        contentDescription = article.title,
                        contentScale = ContentScale.Crop,
                        colorFilter = if (ext.isNightVision) nightVisionImageColorFilter() else null,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                    Spacer(modifier = Modifier.width(RadarSpacing.SM))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = article.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(RadarSpacing.XXS))
                    Text(
                        text = "${article.newsSite} · ${article.publishedAtText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
