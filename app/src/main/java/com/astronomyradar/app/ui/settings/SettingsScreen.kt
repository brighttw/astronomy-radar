package com.astronomyradar.app.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.data.local.UserPreferencesRepository.CategoryType
import com.astronomyradar.app.ui.RadarUiState
import com.astronomyradar.app.ui.theme.LocalRadarPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private data class CityPreset(val name: String, val lat: Double, val lon: Double)

private val TaiwanPresets = listOf(
    CityPreset("台北市", 25.0330, 121.5654),
    CityPreset("桃園市", 24.9936, 121.3010),
    CityPreset("台中市", 24.1477, 120.6736),
    CityPreset("台南市", 22.9999, 120.2269),
    CityPreset("高雄市", 22.6273, 120.3014),
    CityPreset("花蓮市", 23.9872, 121.6016),
    CityPreset("合歡山暗空公園", 24.1422, 121.2750)
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: RadarUiState,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onToggleDailyBriefing: (Boolean) -> Unit,
    onChangeBriefingTime: (Int, Int) -> Unit,
    onToggleHighPriorityAlerts: (Boolean) -> Unit,
    onToggleCategory: (CategoryType, Boolean) -> Unit,
    onUpdateLocation: (String, Double, Double) -> Unit,
    onUseCurrentGps: () -> Unit,
    onSendTestNotification: () -> Unit,
    onCancelReminder: (String) -> Unit,
    onBack: () -> Unit
) {
    val palette = LocalRadarPalette.current
    val prefs = uiState.prefs
    var showTimePicker by remember { mutableStateOf(false) }
    var customCity by remember(prefs.cityName) { mutableStateOf(prefs.cityName) }
    var customLat by remember(prefs.latitude) { mutableStateOf(prefs.latitude.toString()) }
    var customLon by remember(prefs.longitude) { mutableStateOf(prefs.longitude.toString()) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onUseCurrentGps()
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = { Text("雷達設定", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = palette.textPrimary)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!uiState.statusMessage.isNullOrBlank()) {
                Text(
                    text = uiState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.auroraCyan
                )
            }

            // Notification section
            SettingsCard("通知與排程") {
                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = onRequestNotificationPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.starGold, contentColor = palette.background),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("允許 Android 通知權限")
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                SettingSwitchRow(
                    title = "每日天文晨報",
                    subtitle = "每天定時抓取最新資料並推播摘要",
                    checked = prefs.dailyBriefingEnabled,
                    onCheckedChange = onToggleDailyBriefing
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("晨報發送時間", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
                        Text(
                            text = "%02d:%02d".format(prefs.briefingHour, prefs.briefingMinute),
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.starGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(onClick = { showTimePicker = true }) {
                        Text("更改時間")
                    }
                }

                SettingSwitchRow(
                    title = "高優先級重大警報",
                    subtitle = "偵測到 G3+ 強地磁暴或 6 小時內確定火箭發射時即時提醒",
                    checked = prefs.highPriorityAlertsEnabled,
                    onCheckedChange = onToggleHighPriorityAlerts
                )

                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSendTestNotification,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text("立即發送測試晨報通知")
                }
            }

            // Subscribed event reminders section
            SettingsCard("已訂閱事件提醒 (${uiState.reminders.size})") {
                if (uiState.reminders.isEmpty()) {
                    Text(
                        text = "尚未訂閱個別事件提醒。可在首頁或觀星詳情中點擊鈴鐺圖示一鍵訂閱。",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                } else {
                    val fmt = remember {
                        DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Taipei"))
                    }
                    uiState.reminders.forEach { reminder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reminder.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "提醒時間：${fmt.format(Instant.ofEpochMilli(reminder.triggerEpochMillis))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.auroraCyan
                                )
                            }
                            IconButton(onClick = { onCancelReminder(reminder.eventId) }) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "取消提醒",
                                    tint = palette.alertCoral
                                )
                            }
                        }
                    }
                }
            }

            // Content categories section
            SettingsCard("訂閱內容類別") {
                SettingSwitchRow(
                    title = "每日天文現象與 NASA APOD",
                    subtitle = "台北天文館、離線天象年曆、每日一天文圖",
                    checked = prefs.showPhenomenaAndApod,
                    onCheckedChange = { onToggleCategory(CategoryType.PHENOMENA_APOD, it) }
                )
                SettingSwitchRow(
                    title = "太空探索新聞",
                    subtitle = "Spaceflight News API 即時英文太空新聞",
                    checked = prefs.showSpaceNews,
                    onCheckedChange = { onToggleCategory(CategoryType.SPACE_NEWS, it) }
                )
                SettingSwitchRow(
                    title = "火箭發射排程",
                    subtitle = "Launch Library 2 全球發射倒數",
                    checked = prefs.showRocketLaunches,
                    onCheckedChange = { onToggleCategory(CategoryType.ROCKET_LAUNCHES, it) }
                )
                SettingSwitchRow(
                    title = "在地觀測與 ISS 過境",
                    subtitle = "日出日落、月相、今晚雲量與太空站過境",
                    checked = prefs.showLocalSky,
                    onCheckedChange = { onToggleCategory(CategoryType.LOCAL_SKY, it) }
                )
                SettingSwitchRow(
                    title = "太空天氣警報",
                    subtitle = "NOAA SWPC 太陽閃焰與地磁 Kp 指數",
                    checked = prefs.showSpaceWeather,
                    onCheckedChange = { onToggleCategory(CategoryType.SPACE_WEATHER, it) }
                )
            }

            // Location section
            SettingsCard("觀測地點設定") {
                Text(
                    text = "目前：${prefs.cityName} (${"%.4f".format(prefs.latitude)}, ${"%.4f".format(prefs.longitude)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.auroraCyan
                )
                Spacer(modifier = Modifier.height(8.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TaiwanPresets.forEach { preset ->
                        FilterChip(
                            selected = prefs.cityName == preset.name,
                            onClick = { onUpdateLocation(preset.name, preset.lat, preset.lon) },
                            label = { Text(preset.name) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null)
                    Spacer(modifier = Modifier.padding(4.dp))
                    Text("使用目前位置（單次前景定位）")
                }

                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = customCity,
                    onValueChange = { customCity = it },
                    label = { Text("自訂地點名稱") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customLat,
                        onValueChange = { customLat = it },
                        label = { Text("緯度") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customLon,
                        onValueChange = { customLon = it },
                        label = { Text("經度") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val lat = customLat.toDoubleOrNull()
                        val lon = customLon.toDoubleOrNull()
                        if (lat != null && lon != null && customCity.isNotBlank()) {
                            onUpdateLocation(customCity.trim(), lat, lon)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.starGold, contentColor = palette.background)
                ) {
                    Text("套用自訂座標")
                }
            }

            val context = androidx.compose.ui.platform.LocalContext.current
            val versionLabel = remember {
                runCatching {
                    val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                    "天文雷達 v${pInfo.versionName} (build ${pInfo.longVersionCode})"
                }.getOrDefault("天文雷達 v1.1.0")
            }
            Text(
                text = versionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = prefs.briefingHour,
            initialMinute = prefs.briefingMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        onChangeBriefingTime(timeState.hour, timeState.minute)
                        showTimePicker = false
                    }
                ) { Text("確定") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("取消") }
            },
            text = { TimePicker(state = timeState) }
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    val palette = LocalRadarPalette.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = palette.starGold)
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalRadarPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
