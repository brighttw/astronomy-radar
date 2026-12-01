package com.astronomyradar.app.ui.passport

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astronomyradar.app.data.local.ObservationLogEntity
import com.astronomyradar.app.data.local.ObservationPhotoStorage
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.data.model.DailyRadarSnapshot
import com.astronomyradar.app.data.model.EquipmentTier
import com.astronomyradar.app.data.model.PassportBadge
import com.astronomyradar.app.data.model.TonightTargetRecommendation
import com.astronomyradar.app.data.model.UserPreferences
import com.astronomyradar.app.data.remote.CelestialCatalog
import com.astronomyradar.app.data.remote.HttpClientProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.shredzone.commons.suncalc.MoonIllumination
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.roundToInt

@Immutable
data class PassportUiState(
    val prefs: UserPreferences = UserPreferences(),
    val recommendations: List<TonightTargetRecommendation> = emptyList(),
    val logs: List<ObservationLogEntity> = emptyList(),
    val badges: List<PassportBadge> = emptyList(),
    val uniqueLoggedCount: Int = 0,
    val totalCatalogSize: Int = CelestialCatalog.ALL_TARGETS.size,
    val selectedEquipment: EquipmentTier? = null,
    val onlyAboveHorizon: Boolean = false,
    val searchQuery: String = "",
    val currentCloudCover: Int? = null,
    val currentMoonIllum: Int = 0,
    val statusMessage: String? = null
)

class PassportViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = RadarDatabase.getInstance(application).radarDao()
    private val prefsRepo = UserPreferencesRepository(application)

    private val equipmentFilterFlow = MutableStateFlow<EquipmentTier?>(null)
    private val onlyAboveHorizonFlow = MutableStateFlow(false)
    private val searchQueryFlow = MutableStateFlow("")
    private val statusMessageFlow = MutableStateFlow<String?>(null)

    private data class FilterState(
        val equipment: EquipmentTier?,
        val onlyAboveHorizon: Boolean,
        val query: String,
        val statusMessage: String?
    )

    val uiState: StateFlow<PassportUiState> = combine(
        prefsRepo.preferencesFlow,
        dao.observeLatestSnapshot(),
        dao.observeObservationLogs(),
        combine(
            equipmentFilterFlow,
            onlyAboveHorizonFlow,
            searchQueryFlow,
            statusMessageFlow,
            ::FilterState
        )
    ) { prefs, snapshotEntity, logs, filters ->
        val snapshot = snapshotEntity?.let {
            runCatching {
                HttpClientProvider.json.decodeFromString<DailyRadarSnapshot>(it.payloadJson)
            }.getOrNull()
        }
        val zoneId = ZoneId.of("Asia/Taipei")
        val now = Instant.now()
        val moonIllum = snapshot?.localSky?.moonIlluminationPercent
            ?: (MoonIllumination.compute().on(now).execute().fraction * 100.0).roundToInt().coerceIn(0, 100)
        val cloudCover = snapshot?.localSky?.cloudCoverPercent
        val loggedIds = logs.map { it.targetId }.toSet()

        val allRecommendations = CelestialCatalog.computeTonightRecommendations(
            tonightDate = LocalDate.now(zoneId),
            now = now,
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            moonIlluminationPercent = moonIllum,
            cloudCoverPercent = cloudCover,
            loggedTargetIds = loggedIds,
            zoneId = zoneId
        )

        val filtered = allRecommendations.filter { rec ->
            val matchesEquip = filters.equipment == null || rec.target.minEquipment == filters.equipment
            val matchesHorizon = !filters.onlyAboveHorizon || rec.isCurrentlyAboveHorizon
            val q = filters.query.trim()
            val matchesQuery = q.isEmpty() ||
                rec.target.catalogCode.contains(q, ignoreCase = true) ||
                rec.target.nameZh.contains(q, ignoreCase = true) ||
                rec.target.nameEn.contains(q, ignoreCase = true) ||
                rec.target.constellationZh.contains(q, ignoreCase = true)
            matchesEquip && matchesHorizon && matchesQuery
        }

        val badges = CelestialCatalog.computePassportBadges(logs)

        PassportUiState(
            prefs = prefs,
            recommendations = filtered,
            logs = logs,
            badges = badges,
            uniqueLoggedCount = loggedIds.count { id -> CelestialCatalog.findById(id) != null },
            totalCatalogSize = CelestialCatalog.ALL_TARGETS.size,
            selectedEquipment = filters.equipment,
            onlyAboveHorizon = filters.onlyAboveHorizon,
            searchQuery = filters.query,
            currentCloudCover = cloudCover,
            currentMoonIllum = moonIllum,
            statusMessage = filters.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PassportUiState()
    )

    fun setEquipmentFilter(tier: EquipmentTier?) {
        equipmentFilterFlow.value = tier
    }

    fun toggleOnlyAboveHorizon() {
        onlyAboveHorizonFlow.value = !onlyAboveHorizonFlow.value
    }

    fun setSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun clearStatusMessage() {
        statusMessageFlow.value = null
    }

    fun saveObservationLog(
        targetId: String,
        targetName: String,
        targetCategory: String,
        equipment: String,
        notes: String,
        locationName: String,
        latitude: Double,
        longitude: Double,
        cloudCoverPercent: Int?,
        moonIlluminationPercent: Int?,
        targetAltitudeDeg: Int?,
        pickedPhotoUri: Uri?
    ) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val savedPhotoPath = if (pickedPhotoUri != null) {
                ObservationPhotoStorage.savePickedPhoto(ctx, pickedPhotoUri)
            } else {
                null
            }
            val entity = ObservationLogEntity(
                id = UUID.randomUUID().toString(),
                targetId = targetId,
                targetName = targetName,
                targetCategory = targetCategory,
                observedAtEpochMillis = System.currentTimeMillis(),
                locationName = locationName,
                latitude = latitude,
                longitude = longitude,
                equipment = equipment,
                notes = notes.trim(),
                cloudCoverPercent = cloudCoverPercent,
                moonIlluminationPercent = moonIlluminationPercent,
                targetAltitudeDeg = targetAltitudeDeg,
                photoPath = savedPhotoPath
            )
            dao.upsertObservationLog(entity)
            statusMessageFlow.value = "已記錄觀測打卡：$targetName"
        }
    }

    fun deleteObservationLog(log: ObservationLogEntity) {
        viewModelScope.launch {
            dao.deleteObservationLog(log.id)
            ObservationPhotoStorage.deletePhoto(log.photoPath)
            statusMessageFlow.value = "已刪除觀測紀錄：${log.targetName}"
        }
    }
}
