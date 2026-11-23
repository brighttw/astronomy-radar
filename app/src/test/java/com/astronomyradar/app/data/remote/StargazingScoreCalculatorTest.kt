package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.HourlySkySlot
import org.junit.Assert.assertTrue
import org.junit.Test

class StargazingScoreCalculatorTest {

    @Test
    fun `clear moonless astronomical night yields high score`() {
        val score = StargazingScoreCalculator.computeHourlyScore(
            cloudCoverPercent = 5,
            humidityPercent = 50,
            visibilityKm = 24.0,
            sunAltitudeDeg = -25.0,
            moonAltitudeDeg = -10.0,
            moonIlluminationPercent = 100
        )
        assertTrue("Expected score >= 85, was $score", score >= 85)
    }

    @Test
    fun `full moon overhead reduces score compared to moonless night`() {
        val moonless = StargazingScoreCalculator.computeHourlyScore(
            cloudCoverPercent = 10,
            humidityPercent = 60,
            visibilityKm = 20.0,
            sunAltitudeDeg = -25.0,
            moonAltitudeDeg = -10.0,
            moonIlluminationPercent = 100
        )
        val fullMoon = StargazingScoreCalculator.computeHourlyScore(
            cloudCoverPercent = 10,
            humidityPercent = 60,
            visibilityKm = 20.0,
            sunAltitudeDeg = -25.0,
            moonAltitudeDeg = 45.0,
            moonIlluminationPercent = 100
        )
        assertTrue("Expected full moon score ($fullMoon) < moonless ($moonless)", fullMoon < moonless)
    }

    @Test
    fun `heavy cloud cover yields low score`() {
        val score = StargazingScoreCalculator.computeHourlyScore(
            cloudCoverPercent = 95,
            humidityPercent = 90,
            visibilityKm = 5.0,
            sunAltitudeDeg = -25.0,
            moonAltitudeDeg = -10.0,
            moonIlluminationPercent = 0
        )
        assertTrue("Expected score <= 35, was $score", score <= 35)
    }

    @Test
    fun `findBestWindow selects contiguous high scoring block`() {
        val slots = listOf(
            slot("18:00", 40, false),
            slot("19:00", 55, false),
            slot("20:00", 86, true),
            slot("21:00", 90, true),
            slot("22:00", 88, true),
            slot("23:00", 30, true)
        )
        val window = StargazingScoreCalculator.findBestWindow(slots)
        assertTrue("Expected window to start at 20:00 and end at 23:00, got: $window", window.startsWith("20:00–23:00"))
    }

    private fun slot(hour: String, score: Int, astroNight: Boolean) = HourlySkySlot(
        hourText = hour,
        epochMillis = 0L,
        cloudCoverPercent = 10,
        humidityPercent = 60,
        visibilityKm = 20.0,
        moonAltitudeDeg = -10.0,
        moonIlluminationPercent = 10,
        isAstronomicalNight = astroNight,
        score = score,
        label = StargazingScoreCalculator.scoreLabel(score)
    )
}
