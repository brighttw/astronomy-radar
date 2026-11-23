package com.astronomyradar.app.ui

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.location.Location
import android.location.LocationManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astronomyradar.app.data.RadarSyncRepository
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.data.local.UserPreferencesRepository.CategoryType
import com.astronomyradar.app.data.model.DailyRadarSnapshot
import com.astronomyradar.app.data.model.UserPreferences
import com.astronomyradar.app.notification.RadarNotificationManager
import com.astronomyradar.app.worker.DailyBriefingScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RadarUiState(
    val snapshot: DailyRadarSnapshot? = null,
    val prefs: UserPreferences = UserPreferences(),
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val dao = RadarDatabase.getInstance(application).radarDao()
    private val repository = RadarSyncRepository(dao, prefsRepo)
    private val notifier = RadarNotificationManager(application)

    private val isRefreshingFlow = MutableStateFlow(false)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RadarUiState> = combine(
        repository.observeLatestSnapshot(),
        prefsRepo.preferencesFlow,
        isRefreshingFlow,
        statusMessageFlow
    ) { snapshot, prefs, refreshing, msg ->
        RadarUiState(
            snapshot = snapshot,
            prefs = prefs,
            isRefreshing = refreshing,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RadarUiState()
    )

    init {
        refreshNow()
    }

    fun refreshNow() {
        if (isRefreshingFlow.value) return
        viewModelScope.launch {
            isRefreshingFlow.value = true
            statusMessageFlow.value = null
            runCatching {
                repository.syncAll()
            }.onFailure {
                statusMessageFlow.value = "部分連線失敗，已保留離線快取。"
            }
            isRefreshingFlow.value = false
        }
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }

    fun setDailyBriefingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setDailyBriefingEnabled(enabled)
            val prefs = prefsRepo.current()
            val ctx = getApplication<Application>()
            if (enabled) {
                DailyBriefingScheduler.scheduleDailyBriefing(ctx, prefs.briefingHour, prefs.briefingMinute)
            } else {
                DailyBriefingScheduler.cancelDailyBriefing(ctx)
            }
        }
    }

    fun setBriefingTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            prefsRepo.setBriefingTime(hour, minute)
            val prefs = prefsRepo.current()
            if (prefs.dailyBriefingEnabled) {
                DailyBriefingScheduler.scheduleDailyBriefing(getApplication(), hour, minute)
            }
        }
    }

    fun setHighPriorityAlertsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setHighPriorityAlertsEnabled(enabled)
            val ctx = getApplication<Application>()
            if (enabled) {
                DailyBriefingScheduler.scheduleAlertMonitor(ctx)
            } else {
                DailyBriefingScheduler.cancelAlertMonitor(ctx)
            }
        }
    }

    fun setCategoryEnabled(category: CategoryType, enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setCategoryEnabled(category, enabled)
            refreshNow()
        }
    }

    fun updateLocation(cityName: String, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            prefsRepo.setLocation(cityName, latitude, longitude)
            statusMessageFlow.value = "已更新觀測位置：$cityName"
            refreshNow()
        }
    }

    @SuppressLint("MissingPermission")
    fun useCurrentDeviceLocation() {
        val ctx = getApplication<Application>()
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
        var best: Location? = null
        for (p in providers) {
            val loc = runCatching { lm.getLastKnownLocation(p) }.getOrNull()
            if (loc != null && (best == null || loc.time > best.time)) {
                best = loc
            }
        }
        if (best != null) {
            updateLocation(
                cityName = "目前位置 (${"%.2f".format(best.latitude)}, ${"%.2f".format(best.longitude)})",
                latitude = best.latitude,
                longitude = best.longitude
            )
        } else {
            statusMessageFlow.value = "無法取得裝置最後位置，請手動選擇城市或稍後再試。"
        }
    }

    fun sendTestNotification() {
        viewModelScope.launch {
            if (!notifier.hasNotificationPermission()) {
                statusMessageFlow.value = "請先允許通知權限後再測試。"
                return@launch
            }
            val currentPrefs = prefsRepo.current()
            val snapshot = uiState.value.snapshot ?: runCatching { repository.syncAll(currentPrefs) }.getOrNull()
            if (snapshot != null) {
                notifier.sendDailyBriefing(snapshot, currentPrefs, isTest = true)
                statusMessageFlow.value = "已發送測試晨報通知！"
            } else {
                statusMessageFlow.value = "尚無資料可發送，請先確認網路連線。"
            }
        }
    }
}
