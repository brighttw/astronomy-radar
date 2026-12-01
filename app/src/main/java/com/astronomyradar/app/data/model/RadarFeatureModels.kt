package com.astronomyradar.app.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class DewRiskLevel {
    LOW,
    MODERATE,
    HIGH
}

@Immutable
@Serializable
data class DarkSkySpot(
    val id: String,
    val name: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val elevationMeters: Int,
    val bortleClass: Int,
    val isBuiltIn: Boolean
)

@Immutable
@Serializable
data class DetailedHourlySkySlot(
    val hourText: String,
    val epochMillis: Long,
    val totalCloudPercent: Int,
    val lowCloudPercent: Int,
    val midCloudPercent: Int,
    val highCloudPercent: Int,
    val temperatureC: Double?,
    val dewPointC: Double?,
    val dewSpreadC: Double?,
    val dewRisk: DewRiskLevel,
    val windSpeedKmh: Double?,
    val humidityPercent: Int?,
    val visibilityKm: Double?,
    val moonAltitudeDeg: Double,
    val moonIlluminationPercent: Int,
    val isAstronomicalNight: Boolean,
    val score: Int,
    val label: String
)

@Immutable
@Serializable
data class NightSummary(
    val dateIso: String,
    val dateLabel: String,
    val weekdayLabel: String,
    val avgWeatherScore: Int,
    val pkCompositeScore: Int,
    val peakScore: Int,
    val bestWindowText: String,
    val avgTotalCloud: Int,
    val avgLowCloud: Int,
    val avgMidCloud: Int,
    val avgHighCloud: Int,
    val minTempC: Double?,
    val minDewSpreadC: Double?,
    val maxDewRisk: DewRiskLevel,
    val maxWindKmh: Double?,
    val moonIlluminationPercent: Int,
    val hourlySlots: List<DetailedHourlySkySlot>
)

@Immutable
@Serializable
data class DarkSkySpotForecast(
    val spot: DarkSkySpot,
    val nights: List<NightSummary>,
    val updatedAtEpochMillis: Long
)

@Immutable
@Serializable
data class DarkSkyRadarSnapshot(
    val updatedAtEpochMillis: Long,
    val currentLocationForecast: DarkSkySpotForecast?,
    val spotForecasts: List<DarkSkySpotForecast>
)

enum class EquipmentTier(val labelZh: String) {
    NAKED_EYE("肉眼"),
    BINOCULARS("雙筒"),
    TELESCOPE("望遠鏡")
}

enum class CelestialCategory(val labelZh: String) {
    GALAXY("星系"),
    NEBULA("星雲"),
    OPEN_CLUSTER("疏散星團"),
    GLOBULAR_CLUSTER("球狀星團"),
    BRIGHT_STAR("亮星"),
    MILKY_WAY("銀河"),
    PLANET("行星"),
    MOON("月球"),
    SATELLITE("衛星")
}

@Immutable
data class SkyCatalogTarget(
    val id: String,
    val catalogCode: String,
    val nameZh: String,
    val nameEn: String,
    val constellationZh: String,
    val category: CelestialCategory,
    val raHours: Double,
    val decDeg: Double,
    val magnitude: Double,
    val minEquipment: EquipmentTier,
    val sizeArcmin: String,
    val tipZh: String
)

@Immutable
data class LiveSkyTargetPosition(
    val targetId: String,
    val code: String,
    val titleZh: String,
    val subtitle: String,
    val category: CelestialCategory,
    val altitudeDeg: Double,
    val azimuthDeg: Double,
    val directionText: String,
    val isAboveHorizon: Boolean,
    val magnitudeText: String,
    val tipZh: String,
    val isLiveMoving: Boolean = false
)

@Immutable
data class TonightTargetRecommendation(
    val target: SkyCatalogTarget,
    val currentAltDeg: Double,
    val currentAzDeg: Double,
    val maxTonightAltDeg: Int,
    val bestWindowText: String,
    val directionText: String,
    val isCurrentlyAboveHorizon: Boolean,
    val suitabilityScore: Int,
    val suitabilityLabel: String,
    val isLoggedBefore: Boolean
)

@Immutable
data class PassportBadge(
    val id: String,
    val titleZh: String,
    val description: String,
    val unlocked: Boolean,
    val progressCurrent: Int,
    val progressTarget: Int
)
