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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.BuildConfig
import com.astronomyradar.app.data.local.UserPreferencesRepository.CategoryType
import com.astronomyradar.app.ui.RadarUiState
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.update.AppUpdateUiState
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
    updateState: AppUpdateUiState,
    onRequestNotificationPermission: () -> Unit,
    onToggleDailyBriefing: (Boolean) -> Unit,
    onChangeBriefingTime: (Int, Int) -> Unit,
    onToggleHighPriorityAlerts: (Boolean) -> Unit,
    onToggleCategory: (CategoryType, Boolean) -> Unit,
    onUpdateLocation: (String, Double, Double) -> Unit,
    onUseCurrentGps: () -> Unit,
    onSendTestNotification: () -> Unit,
    onCancelReminder: (String) -> Unit,
    onCheckForUpdate: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onBack: () -> Unit
) {
    val ext = RadarTheme.extendedColors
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
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "雷達設定",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(RadarSpacing.MD),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.MD)
        ) {
            if (!uiState.statusMessage.isNullOrBlank()) {
                Text(
                    text = uiState.statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Notification section
            SettingsCard("通知與排程") {
                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Button(
                        onClick = onRequestNotificationPermission,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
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
                        .padding(vertical = RadarSpacing.XS),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "晨報發送時間",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "%02d:%02d".format(prefs.briefingHour, prefs.briefingMinute),
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.liveAccent,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("更改時間")
                    }
                }

                SettingSwitchRow(
                    title = "高優先級重大警報",
                    subtitle = "偵測到 G3+ 強地磁暴或 6 小時內確定火箭發射時即時提醒",
                    checked = prefs.highPriorityAlertsEnabled,
                    onCheckedChange = onToggleHighPriorityAlerts
                )

                Spacer(modifier = Modifier.height(RadarSpacing.XS))
                OutlinedButton(
                    onClick = onSendTestNotification,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(RadarSpacing.XS))
                    Text("立即發送測試晨報通知")
                }
            }

            // Subscribed event reminders section
            SettingsCard("已訂閱事件提醒 (${uiState.reminders.size})") {
                if (uiState.reminders.isEmpty()) {
                    Text(
                        text = "尚未訂閱個別事件提醒。可在首頁或觀星詳情中點擊鈴鐺圖示一鍵訂閱。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val fmt = remember {
                        DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Taipei"))
                    }
                    uiState.reminders.forEach { reminder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = RadarSpacing.XXS),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reminder.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "提醒時間：${fmt.format(Instant.ofEpochMilli(reminder.triggerEpochMillis))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { onCancelReminder(reminder.eventId) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "取消提醒",
                                    tint = MaterialTheme.colorScheme.error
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
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(RadarSpacing.XS))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS),
                    verticalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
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
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(RadarSpacing.XS))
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
                Spacer(modifier = Modifier.height(RadarSpacing.XS))
                Row(horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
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
                Spacer(modifier = Modifier.height(RadarSpacing.XS))
                Button(
                    onClick = {
                        val lat = customLat.toDoubleOrNull()
                        val lon = customLon.toDoubleOrNull()
                        if (lat != null && lon != null && customCity.isNotBlank()) {
                            onUpdateLocation(customCity.trim(), lat, lon)
                        }
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("套用自訂座標")
                }
            }

            // App update section
            SettingsCard("應用程式更新") {
                Text(
                    text = "目前版本：v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val statusText = when (updateState) {
                    AppUpdateUiState.Idle -> "啟動時每日最多自動檢查一次"
                    AppUpdateUiState.Checking -> "正在檢查 GitHub Releases 最新版本…"
                    is AppUpdateUiState.UpToDate -> {
                        val fmt = remember {
                            DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ZoneId.of("Asia/Taipei"))
                        }
                        "目前已是最新版本（檢查時間：${fmt.format(Instant.ofEpochMilli(updateState.checkedAtEpochMillis))}）"
                    }
                    AppUpdateUiState.NoReleasePublished -> "目前 GitHub 尚未發佈正式 Release 版本"
                    is AppUpdateUiState.Available -> "發現新版本 v${updateState.manifest.versionName} 可供更新"
                    is AppUpdateUiState.Downloading -> "正在下載 v${updateState.manifest.versionName}…"
                    is AppUpdateUiState.Verifying -> "正在驗證更新檔完整性 (SHA-256)…"
                    is AppUpdateUiState.NeedInstallPermission -> "下載完成，等待允許安裝未知應用程式權限"
                    is AppUpdateUiState.ReadyToInstall -> "更新檔已就緒，可開啟系統安裝器升級"
                    is AppUpdateUiState.Error -> updateState.message
                }
                val statusColor = when (updateState) {
                    is AppUpdateUiState.Available,
                    is AppUpdateUiState.ReadyToInstall -> MaterialTheme.colorScheme.primary
                    is AppUpdateUiState.NeedInstallPermission -> MaterialTheme.colorScheme.secondary
                    is AppUpdateUiState.Error -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Spacer(modifier = Modifier.height(RadarSpacing.XXS))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor
                )

                Spacer(modifier = Modifier.height(10.dp))
                val hasActiveUpdate = updateState is AppUpdateUiState.Available ||
                    updateState is AppUpdateUiState.Downloading ||
                    updateState is AppUpdateUiState.Verifying ||
                    updateState is AppUpdateUiState.NeedInstallPermission ||
                    updateState is AppUpdateUiState.ReadyToInstall
                if (hasActiveUpdate) {
                    val buttonText = when (updateState) {
                        is AppUpdateUiState.Available -> "查看新版本 v${updateState.manifest.versionName}"
                        is AppUpdateUiState.Downloading,
                        is AppUpdateUiState.Verifying -> "檢視下載進度"
                        is AppUpdateUiState.NeedInstallPermission -> "前往授權並安裝"
                        is AppUpdateUiState.ReadyToInstall -> "開啟系統安裝器"
                        else -> "查看更新"
                    }
                    Button(
                        onClick = onOpenUpdateDialog,
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(RadarSpacing.XS))
                        Text(buttonText)
                    }
                } else {
                    val isChecking = updateState is AppUpdateUiState.Checking
                    OutlinedButton(
                        onClick = onCheckForUpdate,
                        enabled = !isChecking,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        if (isChecking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(RadarSpacing.XS))
                            Text("檢查中…")
                        } else {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(RadarSpacing.XS))
                            Text("檢查更新")
                        }
                    }
                }
            }

            val context = LocalContext.current
            val versionLabel = remember {
                runCatching {
                    val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                    "天文雷達 v${pInfo.versionName} (build ${pInfo.longVersionCode})"
                }.getOrDefault("天文雷達 v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
            }
            Text(
                text = versionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
    val ext = RadarTheme.extendedColors
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ext.isDark) 0.dp else 1.dp)
    ) {
        Column(modifier = Modifier.padding(RadarSpacing.MD)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = RadarSpacing.SM)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
