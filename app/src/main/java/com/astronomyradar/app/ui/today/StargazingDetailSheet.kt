package com.astronomyradar.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.data.model.HourlySkySlot
import com.astronomyradar.app.data.model.LocalSkyObservation
import com.astronomyradar.app.data.model.PlanetVisibility
import com.astronomyradar.app.ui.CalendarExportHelper
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.worker.EventReminderScheduler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StargazingDetailSheet(
    sky: LocalSkyObservation,
    subscribedEventIds: Set<String>,
    onToggleReminder: (eventId: String, eventType: String, title: String, subtitle: String, eventEpochMillis: Long) -> Unit,
    onOpenSkyFinder: (String) -> Unit = {},
    onOpenDarkSkyTab: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = if (ext.isDark) ext.surfaceElevated else MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RadarSpacing.MD)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.MD)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${sky.cityName} · 深度觀星助手",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "月相 ${sky.moonPhaseName}（${sky.moonIlluminationPercent}%）· 入夜 ${sky.astronomicalTwilightEndText}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(RadarSpacing.XS))
                StatusBadge(
                    text = sky.stargazingRating.substringBefore("（"),
                    tone = BadgeTone.InfoEvent,
                    isPill = true
                )
            }

            if (sky.bestWindowText.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, ext.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(RadarSpacing.SM),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NightsStay,
                            contentDescription = null,
                            tint = ext.liveAccent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "今晚最佳觀星時段",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = sky.bestWindowText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ext.liveAccent
                            )
                        }
                    }
                }
            }

            // Hourly stargazing timeline
            Column {
                Text(
                    text = "逐時觀星指數（18:00–05:00）",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(RadarSpacing.XXS))
                Text(
                    text = "綜合雲量、天文黑夜、月光干擾、濕度與能見度評分（滿分 100）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (sky.hourlySlots.isEmpty()) {
                    Text(
                        text = "暫無逐時氣象資料",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS),
                        contentPadding = PaddingValues(end = RadarSpacing.XS)
                    ) {
                        items(items = sky.hourlySlots, key = { it.epochMillis }) { slot ->
                            HourlySlotBar(slot)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(RadarSpacing.SM))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenDarkSkyTab)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = RadarSpacing.SM, vertical = RadarSpacing.SM),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Landscape,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "查看 7 晚三層雲量、露點與台灣暗空熱點 PK →",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ext.border)

            // Five naked-eye planets
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = ext.liveAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "五大肉眼行星今晚可見度",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(RadarSpacing.XS))
                if (sky.planets.isEmpty()) {
                    Text(
                        text = "暫無行星計算資料",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                        sky.planets.forEach { planet ->
                            PlanetRow(
                                planet = planet,
                                onFindInSky = { onOpenSkyFinder("planet_${planet.nameZh}") }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ext.border)

            // ISS Passes with Reminder & Calendar
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.SatelliteAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "未來 24 小時 ISS 可見過境（前 15 分提醒）",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { onOpenSkyFinder("sat_iss") },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = "在尋星雷達追蹤 ISS",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(RadarSpacing.XS))
                if (sky.issPasses.isEmpty()) {
                    Text(
                        text = "未來 24 小時內無高仰角可見過境。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    sky.issPasses.forEach { pass ->
                        val eventId = "iss_${pass.startEpochMillis}"
                        val isSubscribed = subscribedEventIds.contains(eventId)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, ext.border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = RadarSpacing.SM, vertical = RadarSpacing.XS),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${pass.startTimeText}（約 ${pass.durationMinutes} 分）",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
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
                                            contentDescription = "設定過境提醒",
                                            tint = if (isSubscribed) ext.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant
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
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourlySlotBar(slot: HourlySkySlot) {
    val ext = RadarTheme.extendedColors
    val barColor = when {
        slot.score >= 75 -> ext.optimalStatus
        slot.score >= 55 -> MaterialTheme.colorScheme.primary
        slot.score >= 35 -> ext.liveAccent
        else -> MaterialTheme.colorScheme.error
    }
    val barHeightDp = (slot.score.coerceIn(10, 100) * 0.6f).dp

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, ext.border),
        modifier = Modifier.width(64.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = RadarSpacing.XS, horizontal = RadarSpacing.XXS),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${slot.score}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = barColor
            )
            Spacer(modifier = Modifier.height(RadarSpacing.XXS))
            Box(
                modifier = Modifier
                    .height(64.dp)
                    .width(18.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .width(14.dp)
                        .height(barHeightDp)
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(barColor)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = slot.hourText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "雲${slot.cloudCoverPercent}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (slot.moonAltitudeDeg > 0) "月干擾" else if (slot.isAstronomicalNight) "全黑" else "暮光",
                style = MaterialTheme.typography.labelSmall,
                color = if (slot.moonAltitudeDeg > 0) ext.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlanetRow(
    planet: PlanetVisibility,
    onFindInSky: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, ext.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = RadarSpacing.SM, vertical = RadarSpacing.XS),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = planet.symbol,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (planet.isVisibleTonight) ext.liveAccent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = planet.nameZh,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (planet.isVisibleTonight) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (planet.isVisibleTonight) {
                            "可見 ${planet.bestWindowText} · ${planet.directionText}方"
                        } else {
                            "今晚仰角不足或位於地平線下"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (planet.isVisibleTonight) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "最高 ${planet.maxAltitudeDeg}°",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = planet.magnitudeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.liveAccent
                        )
                    }
                    IconButton(
                        onClick = onFindInSky,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Explore,
                            contentDescription = "在尋星雷達定位${planet.nameZh}",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
