package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.local.RadarDao
import com.astronomyradar.app.data.local.TleCacheEntity
import com.astronomyradar.app.data.model.HourlySkySlot
import com.astronomyradar.app.data.model.LocalSkyObservation
import kotlinx.serialization.Serializable
import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonPosition
import org.shredzone.commons.suncalc.SunPosition
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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
        val cloud_cover: List<Int> = emptyList(),
        val relative_humidity_2m: List<Int> = emptyList(),
        val visibility: List<Double> = emptyList()
    )

    private val hourFmt = DateTimeFormatter.ofPattern("HH:mm")

    suspend fun fetchLocalSky(
        cityName: String,
        latitude: Double,
        longitude: Double
    ): LocalSkyObservation {
        val zoneId = ZoneId.of("Asia/Taipei")
        val today = LocalDate.now(zoneId)
        val sunMoon = LocalAstronomyCalculator.computeSunMoon(today, latitude, longitude, zoneId)

        val hourlyDto = runCatching { fetchHourlyForecast(latitude, longitude) }.getOrNull()
        val hourlySlots = buildTonightHourlySlots(hourlyDto, today, latitude, longitude, zoneId)

        val cloudCover = hourlySlots
            .filter { slot ->
                val h = slot.hourText.substringBefore(":").toIntOrNull() ?: return@filter false
                h >= 19 || h <= 2
            }
            .takeIf { it.isNotEmpty() }
            ?.map { it.cloudCoverPercent }
            ?.average()
            ?.roundToInt()

        val rating = when {
            cloudCover == null -> "晴雨待查詢"
            cloudCover <= 20 -> "極佳（晴朗無雲）"
            cloudCover <= 45 -> "良好（局部微雲）"
            cloudCover <= 75 -> "普通（多雲間隙）"
            else -> "不佳（雲層偏厚）"
        }

        val bestWindowText = if (hourlySlots.isNotEmpty()) {
            StargazingScoreCalculator.findBestWindow(hourlySlots)
        } else {
            ""
        }

        val planets = PlanetVisibilityCalculator.computeTonightPlanets(
            tonightDate = today,
            latitude = latitude,
            longitude = longitude,
            zoneId = zoneId
        )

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
            issPasses = passes,
            bestWindowText = bestWindowText,
            hourlySlots = hourlySlots,
            planets = planets
        )
    }

    private suspend fun fetchHourlyForecast(latitude: Double, longitude: Double): HourlyDto? {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&hourly=cloud_cover,relative_humidity_2m,visibility&timezone=Asia%2FTaipei&forecast_days=2"
        val jsonText = fetcher(url)
        return HttpClientProvider.json.decodeFromString<OpenMeteoResponse>(jsonText).hourly
    }

    private fun buildTonightHourlySlots(
        hourly: HourlyDto?,
        today: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId
    ): List<HourlySkySlot> {
        if (hourly == null) return emptyList()
        val tomorrow = today.plusDays(1)
        val slots = mutableListOf<HourlySkySlot>()

        for (idx in hourly.time.indices) {
            val ldt = runCatching { LocalDateTime.parse(hourly.time[idx]) }.getOrNull() ?: continue
            val d = ldt.toLocalDate()
            val h = ldt.hour
            val isTonight = (d == today && h >= 18) || (d == tomorrow && h <= 5)
            if (!isTonight) continue

            val zdt = ldt.atZone(zoneId)
            val instant = zdt.toInstant()
            val cloud = hourly.cloud_cover.getOrNull(idx) ?: continue
            val humidity = hourly.relative_humidity_2m.getOrNull(idx)
            val visKm = hourly.visibility.getOrNull(idx)?.let { (it / 1000.0) }

            val sunAlt = SunPosition.compute().on(instant).at(latitude, longitude).execute().altitude
            val moonPos = MoonPosition.compute().on(instant).at(latitude, longitude).execute()
            val moonIllum = (MoonIllumination.compute().on(instant).execute().fraction * 100.0)
                .roundToInt().coerceIn(0, 100)

            val score = StargazingScoreCalculator.computeHourlyScore(
                cloudCoverPercent = cloud,
                humidityPercent = humidity,
                visibilityKm = visKm,
                sunAltitudeDeg = sunAlt,
                moonAltitudeDeg = moonPos.altitude,
                moonIlluminationPercent = moonIllum
            )

            slots.add(
                HourlySkySlot(
                    hourText = ldt.format(hourFmt),
                    epochMillis = instant.toEpochMilli(),
                    cloudCoverPercent = cloud,
                    humidityPercent = humidity,
                    visibilityKm = visKm,
                    moonAltitudeDeg = moonPos.altitude,
                    moonIlluminationPercent = moonIllum,
                    isAstronomicalNight = sunAlt <= -18.0,
                    score = score,
                    label = StargazingScoreCalculator.scoreLabel(score)
                )
            )
        }
        return slots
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
