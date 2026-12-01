package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.DarkSkySpot
import com.astronomyradar.app.data.model.DewRiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DarkSkyRadarDataSourceTest {

    private val dataSource = DarkSkyRadarDataSource()

    private fun buildHourlyJson(
        cloudTotal: Int,
        cloudLow: Int,
        tempC: Double,
        dewC: Double
    ): String {
        val times = listOf(
            "2026-12-01T18:00",
            "2026-12-01T21:00",
            "2026-12-02T00:00",
            "2026-12-02T03:00",
            "2026-12-02T18:00",
            "2026-12-02T21:00"
        ).joinToString(",") { "\"$it\"" }

        fun repeatInt(v: Int) = List(6) { v }.joinToString(",")
        fun repeatDouble(v: Double) = List(6) { v }.joinToString(",")

        return """
        {
          "hourly": {
            "time": [$times],
            "cloud_cover": [${repeatInt(cloudTotal)}],
            "cloud_cover_low": [${repeatInt(cloudLow)}],
            "cloud_cover_mid": [${repeatInt(5)}],
            "cloud_cover_high": [${repeatInt(10)}],
            "temperature_2m": [${repeatDouble(tempC)}],
            "dew_point_2m": [${repeatDouble(dewC)}],
            "relative_humidity_2m": [${repeatInt(65)}],
            "wind_speed_10m": [${repeatDouble(12.0)}],
            "visibility": [${repeatDouble(24000.0)}]
          }
        }
        """.trimIndent()
    }

    @Test
    fun `parses single object and multi-location array json accurately`() {
        val spot1 = DarkSkySpot("s1", "合歡山", "南投", 24.14, 121.27, 3070, 2, true)
        val spot2 = DarkSkySpot("s2", "台北市", "台北", 25.03, 121.56, 20, 7, false)

        val singleJson = buildHourlyJson(cloudTotal = 10, cloudLow = 5, tempC = 8.0, dewC = 7.0)
        val singleResult = dataSource.parseAndBuildForecasts(
            jsonText = singleJson,
            spots = listOf(spot1),
            baseDate = LocalDate.of(2026, 12, 1),
            zoneId = ZoneId.of("Asia/Taipei"),
            nowMillis = 1000L
        )
        assertEquals(1, singleResult.size)
        assertEquals(2, singleResult.first().nights.size)
        assertEquals(DewRiskLevel.HIGH, singleResult.first().nights.first().maxDewRisk)
        assertEquals(5, singleResult.first().nights.first().avgLowCloud)

        val clearItem = buildHourlyJson(cloudTotal = 10, cloudLow = 5, tempC = 12.0, dewC = 4.0)
        val cloudyItem = buildHourlyJson(cloudTotal = 85, cloudLow = 75, tempC = 18.0, dewC = 15.0)
        val arrayJson = "[$clearItem, $cloudyItem]"

        val arrayResult = dataSource.parseAndBuildForecasts(
            jsonText = arrayJson,
            spots = listOf(spot1, spot2),
            baseDate = LocalDate.of(2026, 12, 1),
            zoneId = ZoneId.of("Asia/Taipei"),
            nowMillis = 1000L
        )
        assertEquals(2, arrayResult.size)
        val night1Spot1 = arrayResult[0].nights.first()
        val night1Spot2 = arrayResult[1].nights.first()
        assertEquals(DewRiskLevel.LOW, night1Spot1.maxDewRisk)
        assertEquals(DewRiskLevel.MODERATE, night1Spot2.maxDewRisk)
        assertTrue(night1Spot1.pkCompositeScore > night1Spot2.pkCompositeScore)
    }

    @Test
    fun `classifyDewRisk respects spread thresholds`() {
        assertEquals(DewRiskLevel.HIGH, dataSource.classifyDewRisk(1.0))
        assertEquals(DewRiskLevel.HIGH, dataSource.classifyDewRisk(1.5))
        assertEquals(DewRiskLevel.MODERATE, dataSource.classifyDewRisk(2.5))
        assertEquals(DewRiskLevel.LOW, dataSource.classifyDewRisk(4.5))
        assertEquals(DewRiskLevel.LOW, dataSource.classifyDewRisk(null))
    }
}
