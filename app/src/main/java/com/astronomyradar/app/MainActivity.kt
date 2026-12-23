package com.astronomyradar.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.astronomyradar.app.ui.MainViewModel
import com.astronomyradar.app.ui.darksky.DarkSkyScreen
import com.astronomyradar.app.ui.darksky.DarkSkyViewModel
import com.astronomyradar.app.ui.finder.SkyFinderScreen
import com.astronomyradar.app.ui.finder.SkyFinderViewModel
import com.astronomyradar.app.ui.passport.ObservationLogDraft
import com.astronomyradar.app.ui.passport.ObservationLogSheet
import com.astronomyradar.app.ui.passport.PassportScreen
import com.astronomyradar.app.ui.passport.PassportViewModel
import com.astronomyradar.app.ui.settings.SettingsScreen
import com.astronomyradar.app.ui.theme.AstronomyRadarTheme
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.ui.today.TodayScreen
import com.astronomyradar.app.ui.update.AppUpdateDialog
import com.astronomyradar.app.update.ApkInstaller
import com.astronomyradar.app.update.AppUpdateViewModel
import java.io.File

private data class RadarNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val RADAR_TABS = listOf(
    RadarNavTab("today", "今日雷達", Icons.Rounded.Radar),
    RadarNavTab("dark_sky", "暗空氣象", Icons.Rounded.Landscape),
    RadarNavTab("finder", "尋星雷達", Icons.Rounded.Explore),
    RadarNavTab("passport", "觀測護照", Icons.Rounded.AutoAwesome)
)

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_OPEN_TARGET = "extra_open_target"
        const val OPEN_TARGET_APOD = "apod"
    }

    private var openApodRequestTick by mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getStringExtra(EXTRA_OPEN_TARGET) == OPEN_TARGET_APOD) {
            openApodRequestTick++
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getStringExtra(EXTRA_OPEN_TARGET) == OPEN_TARGET_APOD) {
            openApodRequestTick++
        }
        enableEdgeToEdge()
        setContent {
            val mainViewModel: MainViewModel = viewModel()
            val darkSkyViewModel: DarkSkyViewModel = viewModel()
            val skyFinderViewModel: SkyFinderViewModel = viewModel()
            val passportViewModel: PassportViewModel = viewModel()
            val appUpdateViewModel: AppUpdateViewModel = viewModel()

            val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
            val darkSkyState by darkSkyViewModel.uiState.collectAsStateWithLifecycle()
            val skyFinderState by skyFinderViewModel.uiState.collectAsStateWithLifecycle()
            val passportState by passportViewModel.uiState.collectAsStateWithLifecycle()
            val updateState by appUpdateViewModel.updateState.collectAsStateWithLifecycle()
            val showUpdateDialog by appUpdateViewModel.showDialog.collectAsStateWithLifecycle()
            val installTriggerPath by appUpdateViewModel.installTriggerPath.collectAsStateWithLifecycle()

            var pendingLogDraft by remember { mutableStateOf<ObservationLogDraft?>(null) }
            var isArFullscreen by remember { mutableStateOf(false) }

            AstronomyRadarTheme(nightVisionEnabled = uiState.prefs.nightVisionEnabled) {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val showBottomBar = RADAR_TABS.any { it.route == currentRoute } && !isArFullscreen
                val ext = RadarTheme.extendedColors

                LaunchedEffect(currentRoute) {
                    if (currentRoute != "finder" && isArFullscreen) {
                        isArFullscreen = false
                    }
                }

                var hasNotifPermission by remember {
                    mutableStateOf(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                        } else true
                    )
                }

                val notifLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    hasNotifPermission = granted
                }

                val unknownSourcesLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) {
                    appUpdateViewModel.onInstallPermissionReturned()
                }

                LaunchedEffect(installTriggerPath) {
                    val path = installTriggerPath ?: return@LaunchedEffect
                    ApkInstaller.launchInstaller(this@MainActivity, File(path))
                    appUpdateViewModel.consumeInstallTrigger()
                }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                fun navigateToTab(route: String) {
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                LaunchedEffect(openApodRequestTick) {
                    if (openApodRequestTick > 0) {
                        navigateToTab("today")
                    }
                }

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (showBottomBar) {
                            Column {
                                HorizontalDivider(color = ext.border)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ) {
                                    RADAR_TABS.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateToTab(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = tab.icon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = ext.infoContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { outerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "today",
                        modifier = if (isArFullscreen && currentRoute == "finder") Modifier else Modifier.padding(outerPadding)
                    ) {
                        composable("today") {
                            TodayScreen(
                                uiState = uiState,
                                onRefresh = { mainViewModel.refreshNow() },
                                onToggleNightVision = { mainViewModel.toggleNightVision() },
                                onToggleReminder = mainViewModel::toggleEventReminder,
                                onClearStatusMessage = mainViewModel::clearStatusMessage,
                                onOpenSettings = {
                                    mainViewModel.clearStatusMessage()
                                    navController.navigate("settings")
                                },
                                onOpenSkyFinder = { targetId ->
                                    skyFinderViewModel.selectTarget(targetId)
                                    navigateToTab("finder")
                                },
                                onOpenDarkSkyTab = {
                                    navigateToTab("dark_sky")
                                },
                                scrollToApodTick = openApodRequestTick
                            )
                        }
                        composable("dark_sky") {
                            DarkSkyScreen(
                                uiState = darkSkyState,
                                onSelectNight = darkSkyViewModel::selectNight,
                                onRefresh = { darkSkyViewModel.refreshForecasts(force = true) },
                                onAddCustomSpot = darkSkyViewModel::addCustomSpot,
                                onDeleteCustomSpot = darkSkyViewModel::deleteCustomSpot,
                                onSetActiveLocation = { name, lat, lon ->
                                    mainViewModel.updateLocation(name, lat, lon)
                                },
                                onToggleNightVision = { mainViewModel.toggleNightVision() },
                                onOpenSettings = { navController.navigate("settings") },
                                onClearStatusMessage = darkSkyViewModel::clearStatusMessage
                            )
                        }
                        composable("finder") {
                            SkyFinderScreen(
                                uiState = skyFinderState,
                                isArMode = isArFullscreen,
                                onArModeChange = { isArFullscreen = it },
                                onSelectTarget = skyFinderViewModel::selectTarget,
                                onLogTarget = { draft -> pendingLogDraft = draft },
                                onToggleNightVision = { mainViewModel.toggleNightVision() },
                                onOpenSettings = { navController.navigate("settings") },
                                onCalibrateZenith = skyFinderViewModel::calibrateZenith,
                                onAlignTargetToCenter = skyFinderViewModel::alignTargetToCenter,
                                onAdjustManualAlignment = skyFinderViewModel::adjustManualAlignment,
                                onCommitManualAlignment = skyFinderViewModel::commitManualAlignment,
                                onResetCalibration = skyFinderViewModel::resetCalibration,
                                onBackdropDimChange = skyFinderViewModel::setArBackdropDimAlpha
                            )
                        }
                        composable("passport") {
                            PassportScreen(
                                uiState = passportState,
                                onSelectEquipmentFilter = passportViewModel::setEquipmentFilter,
                                onToggleOnlyAboveHorizon = passportViewModel::toggleOnlyAboveHorizon,
                                onSearchQueryChange = passportViewModel::setSearchQuery,
                                onFindTargetInSky = { targetId ->
                                    skyFinderViewModel.selectTarget(targetId)
                                    navigateToTab("finder")
                                },
                                onOpenLogSheet = { draft -> pendingLogDraft = draft },
                                onDeleteLog = passportViewModel::deleteObservationLog,
                                onToggleNightVision = { mainViewModel.toggleNightVision() },
                                onOpenSettings = { navController.navigate("settings") },
                                onClearStatusMessage = passportViewModel::clearStatusMessage
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                uiState = uiState,
                                hasNotificationPermission = hasNotifPermission,
                                updateState = updateState,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onToggleDailyBriefing = mainViewModel::setDailyBriefingEnabled,
                                onChangeBriefingTime = mainViewModel::setBriefingTime,
                                onToggleHighPriorityAlerts = mainViewModel::setHighPriorityAlertsEnabled,
                                onToggleCategory = mainViewModel::setCategoryEnabled,
                                onUpdateLocation = mainViewModel::updateLocation,
                                onUseCurrentGps = mainViewModel::useCurrentDeviceLocation,
                                onSendTestNotification = mainViewModel::sendTestNotification,
                                onCancelReminder = mainViewModel::cancelEventReminder,
                                onCheckForUpdate = appUpdateViewModel::checkForUpdateManually,
                                onOpenUpdateDialog = appUpdateViewModel::openUpdateDialog,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }

                if (showUpdateDialog) {
                    AppUpdateDialog(
                        state = updateState,
                        onStartDownload = appUpdateViewModel::startDownload,
                        onCancelDownload = appUpdateViewModel::cancelDownload,
                        onRequestInstallPermission = {
                            runCatching {
                                unknownSourcesLauncher.launch(
                                    ApkInstaller.createUnknownSourcesSettingsIntent(this@MainActivity)
                                )
                            }
                        },
                        onInstallAgain = appUpdateViewModel::requestInstallAgain,
                        onSkipVersion = appUpdateViewModel::skipCurrentUpdate,
                        onDismiss = appUpdateViewModel::dismissDialog
                    )
                }

                pendingLogDraft?.let { draft ->
                    ObservationLogSheet(
                        draft = draft,
                        locationName = uiState.prefs.cityName,
                        cloudCoverPercent = passportState.currentCloudCover,
                        moonIlluminationPercent = passportState.currentMoonIllum,
                        onSave = { equipment, notes, photoUri ->
                            passportViewModel.saveObservationLog(
                                targetId = draft.targetId,
                                targetName = draft.targetName,
                                targetCategory = draft.targetCategory,
                                equipment = equipment,
                                notes = notes,
                                locationName = uiState.prefs.cityName,
                                latitude = uiState.prefs.latitude,
                                longitude = uiState.prefs.longitude,
                                cloudCoverPercent = passportState.currentCloudCover,
                                moonIlluminationPercent = passportState.currentMoonIllum,
                                targetAltitudeDeg = draft.targetAltitudeDeg,
                                pickedPhotoUri = photoUri
                            )
                            pendingLogDraft = null
                        },
                        onDismiss = { pendingLogDraft = null }
                    )
                }
            }
        }
    }
}
