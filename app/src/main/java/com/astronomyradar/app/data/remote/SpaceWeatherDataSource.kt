package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.SpaceWeatherSummary
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.LocalDate
import java.time.ZoneId

class SpaceWeatherDataSource(
    private val fetcher: suspend (String) -> String = { HttpClientProvider.getString(it) }
) {
    suspend fun fetchSpaceWeather(): SpaceWeatherSummary {
        val scalesJson = fetcher("https://services.swpc.noaa.gov/products/noaa-scales.json")
        val kpJson = runCatching {
            fetcher("https://services.swpc.noaa.gov/products/noaa-planetary-k-index.json")
        }.getOrNull()
        return parseSpaceWeather(scalesJson, kpJson)
    }

    internal fun parseSpaceWeather(scalesJson: String, kpJson: String?): SpaceWeatherSummary {
        val root = HttpClientProvider.json.parseToJsonElement(scalesJson).jsonObject
        val current = root["0"]?.jsonObject
        val tomorrow = root["1"]?.jsonObject

        val rScale = current?.extractScale("R") ?: 0
        val sScale = current?.extractScale("S") ?: 0
        val gScale = current?.extractScale("G") ?: 0
        val forecastMaxG = maxOf(
            gScale,
            tomorrow?.extractScale("G") ?: 0,
            root["2"]?.jsonObject?.extractScale("G") ?: 0
        )

        val kp = parseLatestKp(kpJson) ?: (gScale + 3.0).coerceAtMost(9.0)
        val isHighAlert = gScale >= 3 || forecastMaxG >= 3 || kp >= 7.0 || rScale >= 3 || sScale >= 3
        val statusText = when {
            gScale >= 3 || kp >= 7.0 -> "強地磁暴警報！高緯度極光活躍，可能影響衛星通訊。"
            gScale in 1..2 || forecastMaxG >= 1 -> "地磁輕微至中度擾動，太陽活動值得關注。"
            rScale >= 2 -> "太陽閃焰引發中度無線電中斷。"
            else -> "太空天氣平靜，太陽與地磁活動正常。"
        }

        val todayStr = LocalDate.now(ZoneId.of("Asia/Taipei")).toString()
        val updated = current?.get("DateStamp")?.jsonPrimitive?.content ?: todayStr

        return SpaceWeatherSummary(
            radioBlackoutScale = rScale,
            solarRadiationScale = sScale,
            geomagneticStormScale = gScale,
            kpIndex = kp,
            forecastMaxGScale = forecastMaxG,
            statusText = statusText,
            isHighAlert = isHighAlert,
            alertId = "swpc_${todayStr}_g${maxOf(gScale, forecastMaxG)}_r${rScale}",
            updatedAtText = updated
        )
    }

    private fun JsonObject.extractScale(key: String): Int {
        return this[key]?.jsonObject?.get("Scale")?.jsonPrimitive?.content?.toIntOrNull() ?: 0
    }

    private fun parseLatestKp(kpJson: String?): Double? {
        if (kpJson.isNullOrBlank()) return null
        return runCatching {
            val array = HttpClientProvider.json.parseToJsonElement(kpJson).jsonArray
            val lastRow = array.lastOrNull()?.jsonArray ?: return null
            lastRow.getOrNull(1)?.jsonPrimitive?.content?.toDoubleOrNull()
        }.getOrNull()
    }
}
