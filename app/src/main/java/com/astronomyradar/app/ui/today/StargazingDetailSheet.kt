package com.astronomyradar.app.ui.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SatelliteAlt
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
import com.astronomyradar.app.ui.theme.LocalRadarPalette
import com.astronomyradar.app.worker.EventReminderScheduler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StargazingDetailSheet(
    sky: LocalSkyObservation,
    subscribedEventIds: Set<String>,
    onToggleReminder: (eventId: String, eventType: String, title: String, subtitle: String, eventEpochMillis: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalRadarPalette.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${sky.cityName} · 深度觀星助手",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "月相 ${sky.moonPhaseName}（${sky.moonIlluminationPercent}%）· 入夜 ${sky.astronomicalTwilightEndText}",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.textSecondary
                    )
                }
                Surface(
                    color = palette.auroraCyan.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = sky.stargazingRating.substringBefore("（"),
                        color = palette.auroraCyan,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (sky.bestWindowText.isNotBlank()) {
                Surface(
                    color = palette.surfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.NightsStay, contentDescription = null, tint = palette.starGold)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("今晚最佳觀星時段", style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
                            Text(
                                text = sky.bestWindowText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.starGold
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
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "綜合雲量、天文黑夜、月光干擾、濕度與能見度評分（滿分 100）",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (sky.hourlySlots.isEmpty()) {
                    Text("暫無逐時氣象資料", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(sky.hourlySlots) { slot ->
                            HourlySlotBar(slot)
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // Five naked-eye planets
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Public, contentDescription = null, tint = palette.starGold, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "五大肉眼行星今晚可見度",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (sky.planets.isEmpty()) {
                    Text("暫無行星計算資料", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sky.planets.forEach { planet ->
                            PlanetRow(planet)
                        }
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // ISS Passes with Reminder & Calendar
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SatelliteAlt, contentDescription = null, tint = palette.auroraCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "未來 24 小時 ISS 可見過境（前 15 分提醒）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (sky.issPasses.isEmpty()) {
                    Text(
                        text = "未來 24 小時內無高仰角可見過境。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                } else {
                    sky.issPasses.forEach { pass ->
                        val eventId = "iss_${pass.startEpochMillis}"
                        val isSubscribed = subscribedEventIds.contains(eventId)
                        Surface(
                            color = palette.surfaceElevated,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${pass.startTimeText}（約 ${pass.durationMinutes} 分）",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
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
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (isSubscribed) Icons.Default.NotificationsActive else Icons.Default.Notifications,
                                            contentDescription = "設定過境提醒",
                                            tint = if (isSubscribed) palette.starGold else palette.textSecondary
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
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = "加入行事曆",
                                            tint = palette.auroraCyan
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
    val palette = LocalRadarPalette.current
    val barColor = when {
        slot.score >= 75 -> palette.emeraldOk
        slot.score >= 55 -> palette.auroraCyan
        slot.score >= 35 -> palette.starGold
        else -> palette.alertCoral
    }
    val barHeightDp = (slot.score.coerceIn(10, 100) * 0.6f).dp

    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.width(64.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "${slot.score}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = barColor
            )
            Spacer(modifier = Modifier.height(4.dp))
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
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )
            Text(
                text = "雲${slot.cloudCoverPercent}%",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary
            )
            Text(
                text = if (slot.moonAltitudeDeg > 0) "月干擾" else if (slot.isAstronomicalNight) "全黑" else "暮光",
                style = MaterialTheme.typography.labelSmall,
                color = if (slot.moonAltitudeDeg > 0) palette.starGold else palette.textSecondary
            )
        }
    }
}

@Composable
private fun PlanetRow(planet: PlanetVisibility) {
    val palette = LocalRadarPalette.current
    Surface(
        color = palette.surfaceElevated,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(
                    text = planet.symbol,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (planet.isVisibleTonight) palette.starGold else palette.textSecondary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = planet.nameZh,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (planet.isVisibleTonight) palette.textPrimary else palette.textSecondary
                    )
                    Text(
                        text = if (planet.isVisibleTonight) {
                            "可見 ${planet.bestWindowText} · ${planet.directionText}方"
                        } else {
                            "今晚仰角不足或位於地平線下"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
            if (planet.isVisibleTonight) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "最高 ${planet.maxAltitudeDeg}°",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.auroraCyan
                    )
                    Text(
                        text = planet.magnitudeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.starGold
                    )
                }
            }
        }
    }
}
