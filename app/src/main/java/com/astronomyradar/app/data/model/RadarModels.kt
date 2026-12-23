package com.astronomyradar.app.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ApodItem(
    val date: String,
    val title: String,
    val explanation: String,
    val imageUrl: String,
    val mediaType: String = "image",
    val sourceUrl: String,
    val isTraditionalChinese: Boolean
)

@Serializable
data class AstroPhenomenon(
    val id: String,
    val title: String,
    val dateText: String,
    val category: String,
    val description: String,
    val sourceName: String,
    val sourceUrl: String? = null,
    val isHighlight: Boolean = false
)

@Serializable
data class RocketLaunch(
    val id: String,
    val name: String,
    val provider: String,
    val padName: String,
    val windowStartIso: String,
    val localTimeText: String,
    val countdownText: String,
    val statusAbbrev: String,
    val statusName: String,
    val infoUrl: String? = null,
    val hoursUntilLaunch: Double? = null
)

@Serializable
data class SpaceWeatherSummary(
    val radioBlackoutScale: Int,
    val solarRadiationScale: Int,
    val geomagneticStormScale: Int,
    val kpIndex: Double,
    val forecastMaxGScale: Int,
    val statusText: String,
    val isHighAlert: Boolean,
    val alertId: String,
    val updatedAtText: String
)

@Serializable
data class IssPass(
    val startTimeText: String,
    val durationMinutes: Int,
    val maxElevationDeg: Int,
    val startDirection: String,
    val endDirection: String,
    val startEpochMillis: Long = 0L
)

@Serializable
data class HourlySkySlot(
    val hourText: String,
    val epochMillis: Long,
    val cloudCoverPercent: Int,
    val humidityPercent: Int?,
    val visibilityKm: Double?,
    val moonAltitudeDeg: Double,
    val moonIlluminationPercent: Int,
    val isAstronomicalNight: Boolean,
    val score: Int,
    val label: String
)

@Serializable
data class PlanetVisibility(
    val nameZh: String,
    val symbol: String,
    val isVisibleTonight: Boolean,
    val riseTimeText: String,
    val setTimeText: String,
    val maxAltitudeDeg: Int,
    val bestWindowText: String,
    val directionText: String,
    val magnitudeText: String
)

@Serializable
data class LocalSkyObservation(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val sunriseText: String,
    val sunsetText: String,
    val astronomicalTwilightEndText: String,
    val moonPhaseName: String,
    val moonIlluminationPercent: Int,
    val moonriseText: String,
    val moonsetText: String,
    val cloudCoverPercent: Int?,
    val stargazingRating: String,
    val issPasses: List<IssPass>,
    val bestWindowText: String = "",
    val hourlySlots: List<HourlySkySlot> = emptyList(),
    val planets: List<PlanetVisibility> = emptyList()
)

@Serializable
data class SpaceNewsArticle(
    val id: Long,
    val title: String,
    val newsSite: String,
    val publishedAtText: String,
    val summary: String,
    val url: String,
    val imageUrl: String?
)

@Serializable
enum class DataOriginMode {
    LIVE_API,
    LOCAL_COMPUTED,
    BUILT_IN_CALENDAR,
    CACHED_FALLBACK
}

@Serializable
data class SourceProvenance(
    val sourceKey: String,
    val title: String,
    val originLabel: String,
    val mode: DataOriginMode,
    val endpointUrl: String,
    val fetchedAtText: String,
    val detail: String
)

@Serializable
data class DailyRadarSnapshot(
    val updatedAtEpochMillis: Long,
    val apod: ApodItem? = null,
    val phenomena: List<AstroPhenomenon> = emptyList(),
    val launches: List<RocketLaunch> = emptyList(),
    val spaceWeather: SpaceWeatherSummary? = null,
    val localSky: LocalSkyObservation? = null,
    val news: List<SpaceNewsArticle> = emptyList(),
    val sourceErrors: List<String> = emptyList(),
    val provenances: Map<String, SourceProvenance> = emptyMap()
)

data class UserPreferences(
    val dailyBriefingEnabled: Boolean = true,
    val briefingHour: Int = 8,
    val briefingMinute: Int = 0,
    val highPriorityAlertsEnabled: Boolean = true,
    val showPhenomenaAndApod: Boolean = true,
    val showSpaceNews: Boolean = true,
    val showRocketLaunches: Boolean = true,
    val showLocalSky: Boolean = true,
    val showSpaceWeather: Boolean = true,
    val cityName: String = "台北市",
    val latitude: Double = 25.0330,
    val longitude: Double = 121.5654,
    val notifiedAlertIds: Set<String> = emptySet(),
    val nightVisionEnabled: Boolean = false,
    val lastUpdateCheckEpochMillis: Long = 0L,
    val skippedUpdateVersionCode: Int = 0,
    val finderZenithCorrectionCsv: String = "",
    val finderAzimuthOffsetDeg: Double = 0.0,
    val finderAltitudeOffsetDeg: Double = 0.0,
    val finderArBackdropDimAlpha: Float = 0.22f
)
