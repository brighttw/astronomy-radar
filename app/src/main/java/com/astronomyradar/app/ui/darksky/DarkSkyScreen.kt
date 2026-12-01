package com.astronomyradar.app.ui.darksky

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.data.model.DarkSkySpotForecast
import com.astronomyradar.app.data.model.DetailedHourlySkySlot
import com.astronomyradar.app.data.model.DewRiskLevel
import com.astronomyradar.app.data.model.NightSummary
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.ui.today.BadgeTone
import com.astronomyradar.app.ui.today.StatusBadge
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DarkSkyScreen(
    uiState: DarkSkyUiState,
    onSelectNight: (Int) -> Unit,
    onRefresh: () -> Unit,
    onAddCustomSpot: (name: String, region: String, lat: Double, lon: Double, elevationMeters: Int, bortleClass: Int) -> Unit,
    onDeleteCustomSpot: (String) -> Unit,
    onSetActiveLocation: (name: String, lat: Double, lon: Double) -> Unit,
    onToggleNightVision: () -> Unit,
    onOpenSettings: () -> Unit,
    onClearStatusMessage: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedForecastDetail by remember { mutableStateOf<DarkSkySpotForecast?>(null) }
    var showAddSpotDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    val snapshot = uiState.snapshot
    val currentForecast = snapshot?.currentLocationForecast
    val nightIdx = uiState.selectedNightIndex
    val rankedSpots = remember(snapshot, nightIdx) {
        snapshot?.spotForecasts.orEmpty().sortedByDescending { forecast ->
            forecast.nights.getOrNull(nightIdx)?.pkCompositeScore ?: -1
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
                            text = "暗空氣象 · 熱點 PK",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        val syncText = snapshot?.updatedAtEpochMillis?.let { epoch ->
                            val fmt = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Taipei"))
                            "Open-Meteo 7 晚分層雲量 · ${fmt.format(Instant.ofEpochMilli(epoch))}"
                        } ?: "載入 7 晚三層雲與暗空熱點..."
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
                            imageVector = if (uiState.prefs.nightVisionEnabled) Icons.Rounded.BrightnessHigh else Icons.Rounded.Brightness2,
                            contentDescription = "切換紅光護眼",
                            tint = if (uiState.prefs.nightVisionEnabled) ext.liveAccent else MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = !uiState.isRefreshing) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "更新氣象",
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(RadarSpacing.MD),
                verticalArrangement = Arrangement.spacedBy(RadarSpacing.MD)
            ) {
                if (uiState.isRefreshing) {
                    item(key = "ds_loading") {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surface
                        )
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    item(key = "ds_error") {
                        StatusBadge(
                            text = uiState.errorMessage,
                            tone = BadgeTone.Critical
                        )
                    }
                }

                // 7-Night Selector
                val nightOptions = currentForecast?.nights
                    ?: rankedSpots.firstOrNull()?.nights
                    ?: emptyList()
                if (nightOptions.isNotEmpty()) {
                    item(key = "night_selector") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                        ) {
                            itemsIndexed(nightOptions, key = { _, n -> n.dateIso }) { idx, night ->
                                FilterChip(
                                    selected = idx == nightIdx,
                                    onClick = { onSelectNight(idx) },
                                    label = {
                                        Text(
                                            text = "${night.dateLabel} ${night.weekdayLabel}",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                // Current Location Pro Weather Card
                if (currentForecast != null) {
                    val selectedNight = currentForecast.nights.getOrNull(nightIdx)
                        ?: currentForecast.nights.firstOrNull()
                    if (selectedNight != null) {
                        item(key = "current_pro_weather") {
                            CurrentProWeatherCard(
                                forecast = currentForecast,
                                night = selectedNight,
                                onOpenDetail = { selectedForecastDetail = currentForecast }
                            )
                        }
                    }
                }

                // PK Leaderboard Header
                item(key = "pk_header") {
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
                                imageVector = Icons.Rounded.Landscape,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "台灣暗空熱點 PK 排行",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        OutlinedButton(
                            onClick = { showAddSpotDialog = true },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                        ) {
                            Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(RadarSpacing.XXS))
                            Text("新增私房點", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                if (rankedSpots.isEmpty() && !uiState.isRefreshing) {
                    item(key = "pk_empty") {
                        Text(
                            text = "尚無暗空熱點氣象資料，請下拉更新。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    itemsIndexed(
                        items = rankedSpots,
                        key = { _, item -> item.spot.id }
                    ) { index, forecast ->
                        val night = forecast.nights.getOrNull(nightIdx) ?: forecast.nights.firstOrNull()
                        if (night != null) {
                            DarkSkyPkCard(
                                rank = index + 1,
                                forecast = forecast,
                                night = night,
                                onClick = { selectedForecastDetail = forecast }
                            )
                        }
                    }
                }

                item(key = "ds_bottom_spacer") {
                    Spacer(modifier = Modifier.height(RadarSpacing.XL))
                }
            }
        }
    }

    selectedForecastDetail?.let { detailForecast ->
        DarkSkySpotDetailSheet(
            forecast = detailForecast,
            initialNightIndex = nightIdx,
            onSetActiveLocation = {
                onSetActiveLocation(
                    detailForecast.spot.name,
                    detailForecast.spot.latitude,
                    detailForecast.spot.longitude
                )
                selectedForecastDetail = null
            },
            onDeleteCustomSpot = if (!detailForecast.spot.isBuiltIn && detailForecast.spot.id != "current_location") {
                {
                    onDeleteCustomSpot(detailForecast.spot.id)
                    selectedForecastDetail = null
                }
            } else null,
            onDismiss = { selectedForecastDetail = null }
        )
    }

    if (showAddSpotDialog) {
        AddCustomSpotDialog(
            currentLat = uiState.prefs.latitude,
            currentLon = uiState.prefs.longitude,
            onAdd = { name, region, lat, lon, elev, bortle ->
                onAddCustomSpot(name, region, lat, lon, elev, bortle)
                showAddSpotDialog = false
            },
            onDismiss = { showAddSpotDialog = false }
        )
    }
}

@Composable
private fun CurrentProWeatherCard(
    forecast: DarkSkySpotForecast,
    night: NightSummary,
    onOpenDetail: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val scoreColor = scoreColorFor(night.avgWeatherScore)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail)
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = ext.surfaceElevated),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(RadarSpacing.LG),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${forecast.spot.name} · ${night.dateLabel}分層氣象",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "最佳窗口：${night.bestWindowText}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.liveAccent
                    )
                }
                Text(
                    text = "${night.avgWeatherScore}",
                    style = MaterialTheme.typography.displayMedium,
                    color = scoreColor
                )
            }

            // Three cloud layer bars
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CloudLayerBar(label = "低雲（霧氣殺手）", percent = night.avgLowCloud)
                CloudLayerBar(label = "中雲", percent = night.avgMidCloud)
                CloudLayerBar(label = "高雲（薄卷雲）", percent = night.avgHighCloud)
            }

            // Dew risk & wind
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (dewLabel, dewTone) = dewRiskPresentation(night.maxDewRisk)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                ) {
                    StatusBadge(text = dewLabel, tone = dewTone)
                    night.minDewSpreadC?.let { spread ->
                        Text(
                            text = "露點差 ${"%.1f".format(spread)}°C",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                night.maxWindKmh?.let { wind ->
                    Text(
                        text = "風速 ${wind.toInt()} km/h",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 7-night mini bar trend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                forecast.nights.forEach { n ->
                    val barColor = scoreColorFor(n.avgWeatherScore)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${n.avgWeatherScore}",
                            style = MaterialTheme.typography.labelSmall,
                            color = barColor
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(28.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.7f)
                                    .height((n.avgWeatherScore.coerceIn(10, 100) * 0.28f).dp)
                                    .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                    .background(barColor)
                            )
                        }
                        Text(
                            text = n.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudLayerBar(label: String, percent: Int) {
    val ext = RadarTheme.extendedColors
    val barColor = when {
        percent <= 20 -> ext.optimalStatus
        percent <= 50 -> MaterialTheme.colorScheme.primary
        percent <= 75 -> ext.liveAccent
        else -> MaterialTheme.colorScheme.error
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(108.dp)
        )
        LinearProgressIndicator(
            progress = { (percent.coerceIn(0, 100) / 100f) },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surface
        )
        Text(
            text = "$percent%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(36.dp)
        )
    }
}

@Composable
private fun DarkSkyPkCard(
    rank: Int,
    forecast: DarkSkySpotForecast,
    night: NightSummary,
    onClick: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val spot = forecast.spot
    val scoreColor = scoreColorFor(night.pkCompositeScore)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (rank == 1) ext.optimalStatus.copy(alpha = 0.55f) else ext.border
        )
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
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
                ) {
                    StatusBadge(
                        text = "#$rank",
                        tone = if (rank == 1) BadgeTone.Optimal else BadgeTone.Neutral,
                        isPill = true
                    )
                    Column {
                        Text(
                            text = spot.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${spot.region} · ${spot.elevationMeters}m · Bortle ${spot.bortleClass}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${night.pkCompositeScore}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = scoreColor
                    )
                    Text(
                        text = "天候 ${night.avgWeatherScore}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "低/中/高雲 ${night.avgLowCloud}% / ${night.avgMidCloud}% / ${night.avgHighCloud}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                val (dewLabel, dewTone) = dewRiskPresentation(night.maxDewRisk)
                StatusBadge(text = dewLabel, tone = dewTone)
            }

            Text(
                text = "最佳窗口：${night.bestWindowText}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DarkSkySpotDetailSheet(
    forecast: DarkSkySpotForecast,
    initialNightIndex: Int,
    onSetActiveLocation: () -> Unit,
    onDeleteCustomSpot: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nightIndex by remember(forecast.spot.id, initialNightIndex) { mutableStateOf(initialNightIndex) }
    val night = forecast.nights.getOrNull(nightIndex) ?: forecast.nights.firstOrNull()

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
            Column {
                Text(
                    text = forecast.spot.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${forecast.spot.region} · 海拔 ${forecast.spot.elevationMeters}m · Bortle ${forecast.spot.bortleClass}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                itemsIndexed(forecast.nights, key = { _, n -> n.dateIso }) { idx, item ->
                    FilterChip(
                        selected = idx == nightIndex,
                        onClick = { nightIndex = idx },
                        label = { Text("${item.dateLabel}(${item.avgWeatherScore})") }
                    )
                }
            }

            if (night != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    CloudLayerBar("低雲", night.avgLowCloud)
                    CloudLayerBar("中雲", night.avgMidCloud)
                    CloudLayerBar("高雲", night.avgHighCloud)
                }

                HorizontalDivider(color = ext.border)

                Text(
                    text = "逐時分層雲量與露點預報",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                    items(night.hourlySlots, key = { it.epochMillis }) { slot ->
                        DetailedHourlyChip(slot)
                    }
                }
            }

            if (forecast.spot.id != "current_location") {
                Button(
                    onClick = onSetActiveLocation,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(RadarSpacing.XS))
                    Text("設為目前主觀測地（同步 4 分頁）")
                }
            }

            if (onDeleteCustomSpot != null) {
                OutlinedButton(
                    onClick = onDeleteCustomSpot,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(RadarSpacing.XS))
                    Text("刪除此自訂私房點", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun DetailedHourlyChip(slot: DetailedHourlySkySlot) {
    val ext = RadarTheme.extendedColors
    val color = scoreColorFor(slot.score)
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, ext.border),
        modifier = Modifier.width(78.dp)
    ) {
        Column(
            modifier = Modifier.padding(RadarSpacing.XS),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = slot.hourText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(text = "${slot.score}分", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = color)
            Text(text = "總${slot.totalCloudPercent}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = "低${slot.lowCloudPercent}/高${slot.highCloudPercent}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            slot.dewSpreadC?.let { spread ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = when (slot.dewRisk) {
                            DewRiskLevel.HIGH -> MaterialTheme.colorScheme.error
                            DewRiskLevel.MODERATE -> ext.liveAccent
                            DewRiskLevel.LOW -> ext.optimalStatus
                        },
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = "${"%.1f".format(spread)}°",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun AddCustomSpotDialog(
    currentLat: Double,
    currentLon: Double,
    onAdd: (name: String, region: String, lat: Double, lon: Double, elevation: Int, bortle: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var lonText by remember { mutableStateOf("") }
    var elevText by remember { mutableStateOf("500") }
    var bortleText by remember { mutableStateOf("4") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新增私房觀星點") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("地點名稱（如：五分山氣象站）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = region,
                    onValueChange = { region = it },
                    label = { Text("地區描述（選填）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("緯度") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lonText,
                        onValueChange = { lonText = it },
                        label = { Text("經度") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                TextButton(
                    onClick = {
                        latText = "%.4f".format(Locale.US, currentLat)
                        lonText = "%.4f".format(Locale.US, currentLon)
                    }
                ) {
                    Text("帶入目前主觀測地座標")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                    OutlinedTextField(
                        value = elevText,
                        onValueChange = { elevText = it },
                        label = { Text("海拔(m)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = bortleText,
                        onValueChange = { bortleText = it },
                        label = { Text("Bortle(1-9)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (errorMsg != null) {
                    Text(text = errorMsg!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = latText.toDoubleOrNull()
                    val lon = lonText.toDoubleOrNull()
                    val elev = elevText.toIntOrNull() ?: 0
                    val bortle = bortleText.toIntOrNull() ?: 4
                    when {
                        name.isBlank() -> errorMsg = "請輸入地點名稱"
                        lat == null || lat !in -90.0..90.0 -> errorMsg = "緯度需介於 -90 到 90"
                        lon == null || lon !in -180.0..180.0 -> errorMsg = "經度需介於 -180 到 180"
                        else -> onAdd(name, region, lat, lon, elev, bortle)
                    }
                }
            ) {
                Text("新增並查詢")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
private fun scoreColorFor(score: Int) = when {
    score >= 75 -> RadarTheme.extendedColors.optimalStatus
    score >= 55 -> MaterialTheme.colorScheme.primary
    score >= 35 -> RadarTheme.extendedColors.liveAccent
    else -> MaterialTheme.colorScheme.error
}

private fun dewRiskPresentation(risk: DewRiskLevel): Pair<String, BadgeTone> = when (risk) {
    DewRiskLevel.HIGH -> "結露高風險 · 務必開除霧帶" to BadgeTone.Critical
    DewRiskLevel.MODERATE -> "露水注意 · 留意鏡頭起霧" to BadgeTone.LiveAlert
    DewRiskLevel.LOW -> "乾爽 · 無結露風險" to BadgeTone.Optimal
}
