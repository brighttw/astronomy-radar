package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.local.RadarDao
import com.astronomyradar.app.data.local.TleCacheEntity
import com.astronomyradar.app.data.model.LocalSkyObservation
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

class LocalSkyDataSource(
    private val radarDao: RadarDao,
    private val fetcher: suspend (String) -> String = { HttpClientProvider.getString(it) }
) {
    @Serializable
    private data class OpenMeteoResponse(
        val hourly: HourlyDto? = null
    )

    @Serializable
    private data class HourlyDto(
        val time: List<String> = emptyList(),
        val cloud_cover: List<Int> = emptyList()
    )

    suspend fun fetchLocalSky(
        cityName: String,
        latitude: Double,
        longitude: Double
    ): LocalSkyObservation {
        val zoneId = ZoneId.of("Asia/Taipei")
        val today = LocalDate.now(zoneId)
        val sunMoon = LocalAstronomyCalculator.computeSunMoon(today, latitude, longitude, zoneId)

        val cloudCover = runCatching { fetchTonightCloudCover(latitude, longitude) }.getOrNull()
        val rating = when {
            cloudCover == null -> "晴雨待查詢"
            cloudCover <= 20 -> "極佳（晴朗無雲）"
            cloudCover <= 45 -> "良好（局部微雲）"
            cloudCover <= 75 -> "普通（多雲間隙）"
            else -> "不佳（雲層偏厚）"
        }

        val tle = getOrRefreshTle()
        val passes = if (tle != null) {
            IssPassCalculator.predictVisiblePasses(
                line1 = tle.first,
                line2 = tle.second,
                latitude = latitude,
                longitude = longitude,
                zoneId = zoneId
            )
        } else {
            emptyList()
        }

        return LocalSkyObservation(
            cityName = cityName,
            latitude = latitude,
            longitude = longitude,
            sunriseText = sunMoon.sunriseText,
            sunsetText = sunMoon.sunsetText,
            astronomicalTwilightEndText = sunMoon.astronomicalTwilightEndText,
            moonPhaseName = sunMoon.moonPhaseName,
            moonIlluminationPercent = sunMoon.moonIlluminationPercent,
            moonriseText = sunMoon.moonriseText,
            moonsetText = sunMoon.moonsetText,
            cloudCoverPercent = cloudCover,
            stargazingRating = rating,
            issPasses = passes
        )
    }

    private suspend fun fetchTonightCloudCover(latitude: Double, longitude: Double): Int? {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&hourly=cloud_cover&timezone=Asia%2FTaipei&forecast_days=2"
        val jsonText = fetcher(url)
        val dto = HttpClientProvider.json.decodeFromString<OpenMeteoResponse>(jsonText)
        val hourly = dto.hourly ?: return null
        val tonightHours = hourly.time.indices.filter { idx ->
            val t = hourly.time[idx]
            val hour = t.substringAfter("T", "").take(2).toIntOrNull()
            hour != null && (hour >= 19 || hour <= 2)
        }.take(7)
        if (tonightHours.isEmpty()) return null
        val avg = tonightHours.mapNotNull { hourly.cloud_cover.getOrNull(it) }.average()
        return if (avg.isNaN()) null else avg.roundToInt()
    }

    private suspend fun getOrRefreshTle(): Pair<String, String>? {
        val cached = radarDao.getTle(25544)
        val now = System.currentTimeMillis()
        val twelveHoursMs = 12 * 60 * 60 * 1000L
        if (cached != null && now - cached.fetchedAtEpochMillis < twelveHoursMs) {
            return cached.line1 to cached.line2
        }

        val fresh = runCatching {
            val raw = fetcher("https://celestrak.org/NORAD/elements/gp.php?CATNR=25544&FORMAT=TLE")
            val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
            val l1 = lines.firstOrNull { it.startsWith("1 25544") }
            val l2 = lines.firstOrNull { it.startsWith("2 25544") }
            if (l1 != null && l2 != null) l1 to l2 else null
        }.getOrNull()

        if (fresh != null) {
            radarDao.upsertTle(
                TleCacheEntity(
                    noradId = 25544,
                    line1 = fresh.first,
                    line2 = fresh.second,
                    fetchedAtEpochMillis = now
                )
            )
            return fresh
        }

        return cached?.let { it.line1 to it.line2 }
    }
}
