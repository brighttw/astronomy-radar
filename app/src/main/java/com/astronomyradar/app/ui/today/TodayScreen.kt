package com.astronomyradar.app.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness2
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.data.model.DataOriginMode
import com.astronomyradar.app.ui.RadarUiState
import com.astronomyradar.app.ui.theme.LocalRadarPalette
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
    onOpenSettings: () -> Unit
) {
    val palette = LocalRadarPalette.current
    val snapshot = uiState.snapshot
    val prefs = uiState.prefs
    val subscribedIds = remember(uiState.reminders) { uiState.reminders.map { it.eventId }.toSet() }
    var showStargazingSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            onClearStatusMessage()
        }
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (prefs.nightVisionEnabled) "天文雷達 · 紅光護眼" else "天文雷達",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary
                        )
                        val syncText = snapshot?.updatedAtEpochMillis?.let { epoch ->
                            val fmt = DateTimeFormatter.ofPattern("MM/dd HH:mm")
                                .withZone(ZoneId.of("Asia/Taipei"))
                            "最後同步：${fmt.format(Instant.ofEpochMilli(epoch))}"
                        } ?: "準備同步今日太空與天象資訊..."
                        Text(
                            text = syncText,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onToggleNightVision) {
                        Icon(
                            imageVector = if (prefs.nightVisionEnabled) Icons.Default.BrightnessHigh else Icons.Default.Brightness2,
                            contentDescription = if (prefs.nightVisionEnabled) "切回深空模式" else "開啟紅光護眼模式",
                            tint = if (prefs.nightVisionEnabled) palette.starGold else palette.auroraCyan
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = !uiState.isRefreshing) {
                        Icon(Icons.Default.Refresh, contentDescription = "立即同步", tint = palette.starGold)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "設定", tint = palette.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background)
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
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = palette.starGold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("正在掃描今日天象與太空動態...", color = palette.textSecondary)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (uiState.isRefreshing) {
                        item {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = palette.auroraCyan,
                                trackColor = palette.surface
                            )
                        }
                    }

                    val provMap = snapshot?.provenances.orEmpty()
                    if (provMap.isNotEmpty()) {
                        val liveCount = provMap.values.count { it.mode == DataOriginMode.LIVE_API }
                        val totalCount = provMap.size
                        item {
                            Surface(
                                color = palette.emeraldOk.copy(alpha = 0.12f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        text = "● 資料驗證：$liveCount/$totalCount 模組為即時連線抓取（點擊各卡片右下角「查驗原站 ↗」可比對原始資料）",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.emeraldOk
                                    )
                                }
                            }
                        }
                    }

                    if (!snapshot?.sourceErrors.isNullOrEmpty()) {
                        item {
                            Surface(
                                color = palette.alertCoral.copy(alpha = 0.14f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "部分來源暫時離線（已顯示快取）：${snapshot?.sourceErrors?.joinToString("、")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.alertCoral
                                    )
                                }
                            }
                        }
                    }

                    if (prefs.showPhenomenaAndApod && snapshot?.apod != null) {
                        item { ApodCard(snapshot.apod, provMap["apod"]) }
                    }

                    if (prefs.showPhenomenaAndApod && snapshot != null) {
                        item {
                            PhenomenaCard(
                                phenomena = snapshot.phenomena,
                                provenance = provMap["phenomena"],
                                subscribedEventIds = subscribedIds,
                                onToggleReminder = onToggleReminder
                            )
                        }
                    }

                    if (prefs.showLocalSky && snapshot?.localSky != null) {
                        item {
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
                        item { SpaceWeatherCard(snapshot.spaceWeather, provMap["space_weather"]) }
                    }

                    if (prefs.showRocketLaunches && snapshot != null) {
                        item {
                            RocketLaunchesCard(
                                launches = snapshot.launches,
                                provenance = provMap["launches"],
                                subscribedEventIds = subscribedIds,
                                onToggleReminder = onToggleReminder
                            )
                        }
                    }

                    if (prefs.showSpaceNews && snapshot != null) {
                        item { SpaceNewsCard(snapshot.news, provMap["news"]) }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showStargazingSheet && snapshot?.localSky != null) {
        StargazingDetailSheet(
            sky = snapshot.localSky,
            subscribedEventIds = subscribedIds,
            onToggleReminder = onToggleReminder,
            onDismiss = { showStargazingSheet = false }
        )
    }
}
