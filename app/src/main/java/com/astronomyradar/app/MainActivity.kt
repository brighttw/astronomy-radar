package com.astronomyradar.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.astronomyradar.app.ui.MainViewModel
import com.astronomyradar.app.ui.settings.SettingsScreen
import com.astronomyradar.app.ui.theme.AstronomyRadarTheme
import com.astronomyradar.app.ui.today.TodayScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            AstronomyRadarTheme(nightVisionEnabled = uiState.prefs.nightVisionEnabled) {
                val navController = rememberNavController()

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

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                NavHost(navController = navController, startDestination = "today") {
                    composable("today") {
                        TodayScreen(
                            uiState = uiState,
                            onRefresh = { viewModel.refreshNow() },
                            onToggleNightVision = { viewModel.toggleNightVision() },
                            onToggleReminder = viewModel::toggleEventReminder,
                            onClearStatusMessage = viewModel::clearStatusMessage,
                            onOpenSettings = {
                                viewModel.clearStatusMessage()
                                navController.navigate("settings")
                            }
                        )
                    }
                    composable("settings") {
                        SettingsScreen(
                            uiState = uiState,
                            hasNotificationPermission = hasNotifPermission,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onToggleDailyBriefing = viewModel::setDailyBriefingEnabled,
                            onChangeBriefingTime = viewModel::setBriefingTime,
                            onToggleHighPriorityAlerts = viewModel::setHighPriorityAlertsEnabled,
                            onToggleCategory = viewModel::setCategoryEnabled,
                            onUpdateLocation = viewModel::updateLocation,
                            onUseCurrentGps = viewModel::useCurrentDeviceLocation,
                            onSendTestNotification = viewModel::sendTestNotification,
                            onCancelReminder = viewModel::cancelEventReminder,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
