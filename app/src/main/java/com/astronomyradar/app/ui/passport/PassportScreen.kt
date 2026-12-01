package com.astronomyradar.app.ui.passport

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.astronomyradar.app.data.local.ObservationLogEntity
import com.astronomyradar.app.data.model.EquipmentTier
import com.astronomyradar.app.data.model.PassportBadge
import com.astronomyradar.app.data.model.TonightTargetRecommendation
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.ui.theme.nightVisionImageColorFilter
import com.astronomyradar.app.ui.today.BadgeTone
import com.astronomyradar.app.ui.today.StatusBadge
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassportScreen(
    uiState: PassportUiState,
    onSelectEquipmentFilter: (EquipmentTier?) -> Unit,
    onToggleOnlyAboveHorizon: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFindTargetInSky: (String) -> Unit,
    onOpenLogSheet: (ObservationLogDraft) -> Unit,
    onDeleteLog: (ObservationLogEntity) -> Unit,
    onToggleNightVision: () -> Unit,
    onOpenSettings: () -> Unit,
    onClearStatusMessage: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var previewPhotoPath by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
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
                            text = "觀測護照 · 今晚必看",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${uiState.prefs.cityName} · 已收集 ${uiState.uniqueLoggedCount}/${uiState.totalCatalogSize} 個天體",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleNightVision) {
                        Icon(
                            imageVector = if (uiState.prefs.nightVisionEnabled) Icons.Rounded.BrightnessHigh else Icons.Rounded.Brightness2,
                            contentDescription = "切換紅光護眼",
                            tint = if (uiState.prefs.nightVisionEnabled) ext.liveAccent else MaterialTheme.colorScheme.primary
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("今晚推薦 (${uiState.recommendations.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("我的日誌 (${uiState.logs.size})") }
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(RadarSpacing.MD),
                    verticalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
                ) {
                    item(key = "passport_progress") {
                        PassportProgressCard(
                            collected = uiState.uniqueLoggedCount,
                            total = uiState.totalCatalogSize,
                            badges = uiState.badges
                        )
                    }

                    item(key = "target_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                            OutlinedTextField(
                                value = uiState.searchQuery,
                                onValueChange = onSearchQueryChange,
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                placeholder = { Text("搜尋 M42、仙女座、天狼星...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                                item {
                                    FilterChip(
                                        selected = uiState.selectedEquipment == null,
                                        onClick = { onSelectEquipmentFilter(null) },
                                        label = { Text("全部器材") }
                                    )
                                }
                                items(EquipmentTier.entries.toList()) { tier ->
                                    FilterChip(
                                        selected = uiState.selectedEquipment == tier,
                                        onClick = {
                                            onSelectEquipmentFilter(
                                                if (uiState.selectedEquipment == tier) null else tier
                                            )
                                        },
                                        label = { Text(tier.labelZh) }
                                    )
                                }
                                item {
                                    FilterChip(
                                        selected = uiState.onlyAboveHorizon,
                                        onClick = onToggleOnlyAboveHorizon,
                                        label = { Text("僅看地平線上") }
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = uiState.recommendations,
                        key = { it.target.id }
                    ) { rec ->
                        TargetRecommendationCard(
                            rec = rec,
                            onFind = { onFindTargetInSky(rec.target.id) },
                            onLog = {
                                onOpenLogSheet(
                                    ObservationLogDraft(
                                        targetId = rec.target.id,
                                        targetName = "${rec.target.catalogCode} ${rec.target.nameZh}",
                                        targetCategory = rec.target.category.labelZh,
                                        targetAltitudeDeg = rec.currentAltDeg.roundToInt()
                                    )
                                )
                            }
                        )
                    }

                    item(key = "rec_bottom_spacer") {
                        Spacer(modifier = Modifier.height(RadarSpacing.XL))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(RadarSpacing.MD),
                    verticalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
                ) {
                    if (uiState.logs.isEmpty()) {
                        item(key = "logs_empty") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, ext.border)
                            ) {
                                Column(
                                    modifier = Modifier.padding(RadarSpacing.LG),
                                    verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "尚未有觀測打卡紀錄",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "從「今晚推薦」或「尋星雷達」點擊「打卡記錄」，即可自動儲存當時的雲量、月相與仰角快照！",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(
                            items = uiState.logs,
                            key = { it.id }
                        ) { log ->
                            ObservationLogCard(
                                log = log,
                                onPreviewPhoto = { path -> previewPhotoPath = path },
                                onDelete = { onDeleteLog(log) }
                            )
                        }
                    }

                    item(key = "logs_bottom_spacer") {
                        Spacer(modifier = Modifier.height(RadarSpacing.XL))
                    }
                }
            }
        }
    }

    previewPhotoPath?.let { path ->
        Dialog(onDismissRequest = { previewPhotoPath = null }) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.border)
            ) {
                AsyncImage(
                    model = File(path),
                    contentDescription = "觀測紀錄照片放大預覽",
                    contentScale = ContentScale.Fit,
                    colorFilter = if (ext.isNightVision) nightVisionImageColorFilter() else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(RadarSpacing.XS)
                )
            }
        }
    }
}

@Composable
private fun PassportProgressCard(
    collected: Int,
    total: Int,
    badges: List<PassportBadge>
) {
    val ext = RadarTheme.extendedColors
    val progress = if (total > 0) (collected.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ext.surfaceElevated),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(RadarSpacing.MD),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
        ) {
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
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = ext.liveAccent
                    )
                    Text(
                        text = "精選星表收集進度",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "$collected / $total",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = ext.optimalStatus,
                trackColor = MaterialTheme.colorScheme.surface
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                items(badges, key = { it.id }) { badge ->
                    Surface(
                        color = if (badge.unlocked) ext.optimalContainer else MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            1.dp,
                            if (badge.unlocked) ext.optimalStatus.copy(alpha = 0.5f) else ext.border
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (badge.unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (badge.unlocked) ext.optimalStatus else ext.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Column {
                                Text(
                                    text = badge.titleZh,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (badge.unlocked) ext.onOptimalContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${badge.progressCurrent}/${badge.progressTarget}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (badge.unlocked) ext.optimalStatus else ext.textMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetRecommendationCard(
    rec: TonightTargetRecommendation,
    onFind: () -> Unit,
    onLog: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val t = rec.target
    val tone = when {
        rec.suitabilityScore >= 80 -> BadgeTone.Optimal
        rec.suitabilityScore >= 55 -> BadgeTone.InfoEvent
        rec.suitabilityScore > 0 -> BadgeTone.LiveAlert
        else -> BadgeTone.Neutral
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (rec.isLoggedBefore) ext.optimalStatus.copy(alpha = 0.45f) else ext.border)
    ) {
        Column(
            modifier = Modifier.padding(RadarSpacing.MD),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                    ) {
                        Text(
                            text = "${t.catalogCode} · ${t.nameZh}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (rec.isLoggedBefore) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "已打卡",
                                tint = ext.optimalStatus,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "${t.constellationZh} · ${t.category.labelZh} · ${t.minEquipment.labelZh} · ${"%.1f".format(t.magnitude)} 等",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusBadge(text = rec.suitabilityLabel, tone = tone, isPill = true)
            }

            Text(
                text = "目前仰角 ${rec.currentAltDeg.roundToInt()}°（${rec.directionText}方）· 今晚最佳 ${rec.bestWindowText}（最高 ${rec.maxTonightAltDeg}°）",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = t.tipZh,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
            ) {
                OutlinedButton(
                    onClick = onFind,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("雷達尋星")
                }
                Button(
                    onClick = onLog,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("打卡記錄")
                }
            }
        }
    }
}

@Composable
private fun ObservationLogCard(
    log: ObservationLogEntity,
    onPreviewPhoto: (String) -> Unit,
    onDelete: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val timeText = remember(log.observedAtEpochMillis) {
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm")
            .withZone(ZoneId.of("Asia/Taipei"))
            .format(Instant.ofEpochMilli(log.observedAtEpochMillis))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border)
    ) {
        Column(
            modifier = Modifier.padding(RadarSpacing.MD),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.targetName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$timeText · ${log.locationName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "刪除觀測紀錄",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            val cloudText = log.cloudCoverPercent?.let { "雲量 $it%" } ?: "雲量未錄"
            val moonText = log.moonIlluminationPercent?.let { "月相 $it%" } ?: ""
            val altText = log.targetAltitudeDeg?.let { "仰角 $it°" } ?: ""
            val snapshotSummary = listOf(log.equipment, cloudText, moonText, altText)
                .filter { it.isNotBlank() }
                .joinToString(" · ")

            StatusBadge(text = snapshotSummary, tone = BadgeTone.InfoEvent)

            if (log.notes.isNotBlank()) {
                Text(
                    text = log.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (!log.photoPath.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onPreviewPhoto(log.photoPath) }
                ) {
                    AsyncImage(
                        model = File(log.photoPath),
                        contentDescription = "觀測紀錄附圖",
                        contentScale = ContentScale.Crop,
                        colorFilter = if (ext.isNightVision) nightVisionImageColorFilter() else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                    )
                }
            }
        }
    }
}
