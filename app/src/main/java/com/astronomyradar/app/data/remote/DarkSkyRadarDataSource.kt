package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.DarkSkyRadarSnapshot
import com.astronomyradar.app.data.model.DarkSkySpot
import com.astronomyradar.app.data.model.DarkSkySpotForecast
import com.astronomyradar.app.data.model.DetailedHourlySkySlot
import com.astronomyradar.app.data.model.DewRiskLevel
import com.astronomyradar.app.data.model.NightSummary
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonPosition
import org.shredzone.commons.suncalc.SunPosition
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

class DarkSkyRadarDataSource(
    private val fetcher: suspend (String) -> String = { HttpClientProvider.getString(it) }
) {
    @Serializable
    private data class OpenMeteoBatchItem(
        val hourly: DetailedHourlyDto? = null
    )

    @Serializable
    private data class DetailedHourlyDto(
        val time: List<String> = emptyList(),
        val cloud_cover: List<Int?> = emptyList(),
        val cloud_cover_low: List<Int?> = emptyList(),
        val cloud_cover_mid: List<Int?> = emptyList(),
        val cloud_cover_high: List<Int?> = emptyList(),
        val temperature_2m: List<Double?> = emptyList(),
        val dew_point_2m: List<Double?> = emptyList(),
        val relative_humidity_2m: List<Int?> = emptyList(),
        val wind_speed_10m: List<Double?> = emptyList(),
        val visibility: List<Double?> = emptyList()
    )

    private val hourFmt = DateTimeFormatter.ofPattern("HH:mm")
    private val dateLabelFmt = DateTimeFormatter.ofPattern("MM/dd")

    suspend fun fetchAllForecasts(
        currentSpot: DarkSkySpot,
        pkSpots: List<DarkSkySpot>,
        zoneId: ZoneId = ZoneId.of("Asia/Taipei")
    ): DarkSkyRadarSnapshot {
        val allSpots = listOf(currentSpot) + pkSpots
        val url = buildBatchUrl(allSpots)
        val raw = fetcher(url)
        val now = System.currentTimeMillis()
        val forecasts = parseAndBuildForecasts(
            jsonText = raw,
            spots = allSpots,
            baseDate = LocalDate.now(zoneId),
            zoneId = zoneId,
            nowMillis = now
        )
        return DarkSkyRadarSnapshot(
            updatedAtEpochMillis = now,
            currentLocationForecast = forecasts.firstOrNull(),
            spotForecasts = forecasts.drop(1)
        )
    }

    internal fun buildBatchUrl(spots: List<DarkSkySpot>): String {
        val lats = spots.joinToString(",") { "%.4f".format(Locale.US, it.latitude) }
        val lons = spots.joinToString(",") { "%.4f".format(Locale.US, it.longitude) }
        return "https://api.open-meteo.com/v1/forecast" +
            "?latitude=$lats" +
            "&longitude=$lons" +
            "&hourly=cloud_cover,cloud_cover_low,cloud_cover_mid,cloud_cover_high,temperature_2m,dew_point_2m,relative_humidity_2m,wind_speed_10m,visibility" +
            "&timezone=Asia%2FTaipei" +
            "&forecast_days=7"
    }

    fun parseAndBuildForecasts(
        jsonText: String,
        spots: List<DarkSkySpot>,
        baseDate: LocalDate,
        zoneId: ZoneId = ZoneId.of("Asia/Taipei"),
        nowMillis: Long = System.currentTimeMillis()
    ): List<DarkSkySpotForecast> {
        val element = HttpClientProvider.json.parseToJsonElement(jsonText)
        val items: List<OpenMeteoBatchItem> = when (element) {
            is JsonArray -> element.map {
                HttpClientProvider.json.decodeFromJsonElement(OpenMeteoBatchItem.serializer(), it)
            }
            is JsonObject -> listOf(
                HttpClientProvider.json.decodeFromJsonElement(OpenMeteoBatchItem.serializer(), element)
            )
            else -> emptyList()
        }

        return spots.mapIndexed { idx, spot ->
            val dto = items.getOrNull(idx)?.hourly
            val nights = buildSevenNights(dto, spot, baseDate, zoneId)
            DarkSkySpotForecast(
                spot = spot,
                nights = nights,
                updatedAtEpochMillis = nowMillis
            )
        }
    }

    private fun buildSevenNights(
        hourly: DetailedHourlyDto?,
        spot: DarkSkySpot,
        baseDate: LocalDate,
        zoneId: ZoneId
    ): List<NightSummary> {
        if (hourly == null || hourly.time.isEmpty()) return emptyList()

        // Pre-parse timestamps once
        val parsed = hourly.time.mapIndexedNotNull { idx, rawTime ->
            val ldt = runCatching { LocalDateTime.parse(rawTime) }.getOrNull() ?: return@mapIndexedNotNull null
            idx to ldt
        }

        val summaries = mutableListOf<NightSummary>()
        for (nightOffset in 0 until 7) {
            val nightDate = baseDate.plusDays(nightOffset.toLong())
            val nextDate = nightDate.plusDays(1)
            val slots = mutableListOf<DetailedHourlySkySlot>()

            for ((idx, ldt) in parsed) {
                val d = ldt.toLocalDate()
                val h = ldt.hour
                val inWindow = (d == nightDate && h >= 18) || (d == nextDate && h <= 5)
                if (!inWindow) continue

                val totalCloud = hourly.cloud_cover.getOrNull(idx) ?: continue
                val lowCloud = hourly.cloud_cover_low.getOrNull(idx) ?: totalCloud
                val midCloud = hourly.cloud_cover_mid.getOrNull(idx) ?: 0
                val highCloud = hourly.cloud_cover_high.getOrNull(idx) ?: 0
                val temp = hourly.temperature_2m.getOrNull(idx)
                val dew = hourly.dew_point_2m.getOrNull(idx)
                val dewSpread = if (temp != null && dew != null) temp - dew else null
                val dewRisk = classifyDewRisk(dewSpread)
                val humidity = hourly.relative_humidity_2m.getOrNull(idx)
                val wind = hourly.wind_speed_10m.getOrNull(idx)
                val visKm = hourly.visibility.getOrNull(idx)?.let { it / 1000.0 }

                val instant = ldt.atZone(zoneId).toInstant()
                val sunAlt = SunPosition.compute().on(instant).at(spot.latitude, spot.longitude).execute().altitude
                val moonPos = MoonPosition.compute().on(instant).at(spot.latitude, spot.longitude).execute()
                val moonIllum = (MoonIllumination.compute().on(instant).execute().fraction * 100.0)
                    .roundToInt().coerceIn(0, 100)

                val baseScore = StargazingScoreCalculator.computeHourlyScore(
                    cloudCoverPercent = totalCloud,
                    humidityPercent = humidity,
                    visibilityKm = visKm,
                    sunAltitudeDeg = sunAlt,
                    moonAltitudeDeg = moonPos.altitude,
                    moonIlluminationPercent = moonIllum
                )
                val layeredAdj = computeLayeredCloudAdjustment(totalCloud, lowCloud)
                val finalScore = (baseScore + layeredAdj).coerceIn(0, 100)

                slots.add(
                    DetailedHourlySkySlot(
                        hourText = ldt.format(hourFmt),
                        epochMillis = instant.toEpochMilli(),
                        totalCloudPercent = totalCloud,
                        lowCloudPercent = lowCloud,
                        midCloudPercent = midCloud,
                        highCloudPercent = highCloud,
                        temperatureC = temp,
                        dewPointC = dew,
                        dewSpreadC = dewSpread,
                        dewRisk = dewRisk,
                        windSpeedKmh = wind,
                        humidityPercent = humidity,
                        visibilityKm = visKm,
                        moonAltitudeDeg = moonPos.altitude,
                        moonIlluminationPercent = moonIllum,
                        isAstronomicalNight = sunAlt <= -18.0,
                        score = finalScore,
                        label = StargazingScoreCalculator.scoreLabel(finalScore)
                    )
                )
            }

            if (slots.isEmpty()) continue

            val avgWeather = slots.map { it.score }.average().roundToInt()
            val peakScore = slots.maxOf { it.score }
            val bortleScore = ((10 - spot.bortleClass.coerceIn(1, 9)) / 9.0) * 100.0
            val pkScore = (avgWeather * 0.80 + bortleScore * 0.20).roundToInt().coerceIn(0, 100)
            val bestWindow = findBestNightWindow(slots)

            val dateLabel = when (nightOffset) {
                0 -> "今晚"
                1 -> "明晚"
                else -> nightDate.format(dateLabelFmt)
            }
            val weekdayLabel = weekdayZh(nightDate.dayOfWeek)
            val maxDewRisk = when {
                slots.any { it.dewRisk == DewRiskLevel.HIGH } -> DewRiskLevel.HIGH
                slots.any { it.dewRisk == DewRiskLevel.MODERATE } -> DewRiskLevel.MODERATE
                else -> DewRiskLevel.LOW
            }

            summaries.add(
                NightSummary(
                    dateIso = nightDate.toString(),
                    dateLabel = dateLabel,
                    weekdayLabel = weekdayLabel,
                    avgWeatherScore = avgWeather,
                    pkCompositeScore = pkScore,
                    peakScore = peakScore,
                    bestWindowText = bestWindow,
                    avgTotalCloud = slots.map { it.totalCloudPercent }.average().roundToInt(),
                    avgLowCloud = slots.map { it.lowCloudPercent }.average().roundToInt(),
                    avgMidCloud = slots.map { it.midCloudPercent }.average().roundToInt(),
                    avgHighCloud = slots.map { it.highCloudPercent }.average().roundToInt(),
                    minTempC = slots.mapNotNull { it.temperatureC }.minOrNull(),
                    minDewSpreadC = slots.mapNotNull { it.dewSpreadC }.minOrNull(),
                    maxDewRisk = maxDewRisk,
                    maxWindKmh = slots.mapNotNull { it.windSpeedKmh }.maxOrNull(),
                    moonIlluminationPercent = slots.maxOf { it.moonIlluminationPercent },
                    hourlySlots = slots
                )
            )
        }
        return summaries
    }

    internal fun classifyDewRisk(dewSpreadC: Double?): DewRiskLevel {
        if (dewSpreadC == null) return DewRiskLevel.LOW
        return when {
            dewSpreadC <= 1.5 -> DewRiskLevel.HIGH
            dewSpreadC <= 3.0 -> DewRiskLevel.MODERATE
            else -> DewRiskLevel.LOW
        }
    }

    private fun computeLayeredCloudAdjustment(totalCloud: Int, lowCloud: Int): Int {
        var delta = 0
        if (lowCloud > 40) delta -= ((lowCloud - 40) / 8).coerceAtMost(8)
        if (totalCloud <= 25 && lowCloud <= 10) delta += 4
        return delta
    }

    private fun findBestNightWindow(slots: List<DetailedHourlySkySlot>): String {
        val candidates = slots.filter { it.isAstronomicalNight || it.score >= 50 }.ifEmpty { slots }
        var bestIdx = 0
        var bestScore = -1
        for (i in candidates.indices) {
            if (candidates[i].score > bestScore) {
                bestScore = candidates[i].score
                bestIdx = i
            }
        }
        if (bestScore < 35) return "雲霧偏厚（最高 ${bestScore} 分）"

        val threshold = (bestScore - 10).coerceAtLeast(50)
        var startIdx = bestIdx
        var endIdx = bestIdx
        while (startIdx > 0 && candidates[startIdx - 1].score >= threshold) startIdx--
        while (endIdx < candidates.lastIndex && candidates[endIdx + 1].score >= threshold) endIdx++

        val startHour = candidates[startIdx].hourText
        val endHourNum = ((candidates[endIdx].hourText.substringBefore(":").toIntOrNull() ?: 0) + 1) % 24
        val endHour = "%02d:00".format(endHourNum)
        val avg = candidates.subList(startIdx, endIdx + 1).map { it.score }.average().roundToInt()
        return "$startHour–$endHour（均分 $avg）"
    }

    private fun weekdayZh(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "週一"
        DayOfWeek.TUESDAY -> "週二"
        DayOfWeek.WEDNESDAY -> "週三"
        DayOfWeek.THURSDAY -> "週四"
        DayOfWeek.FRIDAY -> "週五"
        DayOfWeek.SATURDAY -> "週六"
        DayOfWeek.SUNDAY -> "週日"
    }
}
