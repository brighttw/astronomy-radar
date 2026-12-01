package com.astronomyradar.app.ui.darksky

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astronomyradar.app.data.local.CustomDarkSkySpotEntity
import com.astronomyradar.app.data.local.DarkSkyCacheEntity
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.data.model.DarkSkyRadarSnapshot
import com.astronomyradar.app.data.model.DarkSkySpot
import com.astronomyradar.app.data.model.UserPreferences
import com.astronomyradar.app.data.remote.DarkSkyPresets
import com.astronomyradar.app.data.remote.DarkSkyRadarDataSource
import com.astronomyradar.app.data.remote.HttpClientProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@Immutable
data class DarkSkyUiState(
    val snapshot: DarkSkyRadarSnapshot? = null,
    val prefs: UserPreferences = UserPreferences(),
    val selectedNightIndex: Int = 0,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null
)

class DarkSkyViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = RadarDatabase.getInstance(application).radarDao()
    private val prefsRepo = UserPreferencesRepository(application)
    private val dataSource = DarkSkyRadarDataSource()

    private val selectedNightFlow = MutableStateFlow(0)
    private val isRefreshingFlow = MutableStateFlow(false)
    private val errorMessageFlow = MutableStateFlow<String?>(null)
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    private var lastFetchSignature: String? = null

    private data class ControlState(
        val nightIndex: Int,
        val isRefreshing: Boolean,
        val errorMessage: String?,
        val statusMessage: String?
    )

    val uiState: StateFlow<DarkSkyUiState> = combine(
        dao.observeDarkSkyCache(),
        prefsRepo.preferencesFlow,
        combine(
            selectedNightFlow,
            isRefreshingFlow,
            errorMessageFlow,
            statusMessageFlow,
            ::ControlState
        )
    ) { cacheEntity, prefs, ctrl ->
        val decoded = cacheEntity?.let {
            runCatching {
                HttpClientProvider.json.decodeFromString<DarkSkyRadarSnapshot>(it.payloadJson)
            }.getOrNull()
        }
        DarkSkyUiState(
            snapshot = decoded,
            prefs = prefs,
            selectedNightIndex = ctrl.nightIndex.coerceIn(0, 6),
            isRefreshing = ctrl.isRefreshing,
            errorMessage = ctrl.errorMessage,
            statusMessage = ctrl.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DarkSkyUiState()
    )

    init {
        viewModelScope.launch {
            combine(
                prefsRepo.preferencesFlow,
                dao.observeCustomSpots()
            ) { prefs, customSpots ->
                "${prefs.cityName}:${prefs.latitude}:${prefs.longitude}:${customSpots.size}"
            }.collect { signature ->
                val cache = dao.getDarkSkyCache()
                val ageMs = cache?.let { System.currentTimeMillis() - it.updatedAtEpochMillis } ?: Long.MAX_VALUE
                val ttlMs = 30 * 60 * 1000L
                if (signature != lastFetchSignature || ageMs > ttlMs) {
                    lastFetchSignature = signature
                    refreshForecasts(force = true)
                }
            }
        }
    }

    fun selectNight(index: Int) {
        selectedNightFlow.value = index.coerceIn(0, 6)
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }

    fun refreshForecasts(force: Boolean = true) {
        if (isRefreshingFlow.value) return
        viewModelScope.launch {
            isRefreshingFlow.value = true
            errorMessageFlow.value = null
            runCatching {
                val prefs = prefsRepo.current()
                val customEntities = dao.getCustomSpots()
                val currentSpot = DarkSkySpot(
                    id = "current_location",
                    name = prefs.cityName,
                    region = "目前設定位置",
                    latitude = prefs.latitude,
                    longitude = prefs.longitude,
                    elevationMeters = 0,
                    bortleClass = 6,
                    isBuiltIn = false
                )
                val customSpots = customEntities.map {
                    DarkSkySpot(
                        id = it.id,
                        name = it.name,
                        region = it.region,
                        latitude = it.latitude,
                        longitude = it.longitude,
                        elevationMeters = it.elevationMeters,
                        bortleClass = it.bortleClass,
                        isBuiltIn = false
                    )
                }
                val pkSpots = DarkSkyPresets.BUILT_IN_SPOTS + customSpots
                val snapshot = dataSource.fetchAllForecasts(currentSpot, pkSpots)
                val json = HttpClientProvider.json.encodeToString(DarkSkyRadarSnapshot.serializer(), snapshot)
                dao.upsertDarkSkyCache(
                    DarkSkyCacheEntity(
                        id = 1,
                        payloadJson = json,
                        updatedAtEpochMillis = snapshot.updatedAtEpochMillis
                    )
                )
            }.onFailure {
                errorMessageFlow.value = "暗空氣象更新失敗，目前顯示最近一次快取資料。"
            }
            isRefreshingFlow.value = false
        }
    }

    fun addCustomSpot(
        name: String,
        region: String,
        latitude: Double,
        longitude: Double,
        elevationMeters: Int,
        bortleClass: Int
    ) {
        viewModelScope.launch {
            val entity = CustomDarkSkySpotEntity(
                id = "custom_${UUID.randomUUID()}",
                name = name.trim(),
                region = region.trim().ifEmpty { "自訂私房景點" },
                latitude = latitude,
                longitude = longitude,
                elevationMeters = elevationMeters.coerceIn(0, 5000),
                bortleClass = bortleClass.coerceIn(1, 9),
                createdAtEpochMillis = System.currentTimeMillis()
            )
            dao.upsertCustomSpot(entity)
            statusMessageFlow.value = "已新增私房觀星點：${entity.name}"
        }
    }

    fun deleteCustomSpot(id: String) {
        viewModelScope.launch {
            dao.deleteCustomSpot(id)
            statusMessageFlow.value = "已移除自訂觀星點"
        }
    }
}
