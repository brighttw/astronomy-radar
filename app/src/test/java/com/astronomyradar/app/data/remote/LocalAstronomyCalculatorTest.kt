package com.astronomyradar.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class LocalAstronomyCalculatorTest {

    @Test
    fun computeSunMoon_taipei_returnsValidTimesAndMoonPhase() {
        val summary = LocalAstronomyCalculator.computeSunMoon(
            date = LocalDate.of(2026, 11, 23),
            latitude = 25.0330,
            longitude = 121.5654,
            zoneId = ZoneId.of("Asia/Taipei")
        )

        assertTrue(summary.sunriseText.matches(Regex("""\d{2}:\d{2}""")))
        assertTrue(summary.sunsetText.matches(Regex("""\d{2}:\d{2}""")))
        assertTrue(summary.astronomicalTwilightEndText.matches(Regex("""\d{2}:\d{2}""")))
        assertTrue(summary.moonIlluminationPercent in 0..100)
        assertTrue(summary.moonPhaseName.isNotBlank())
    }

    @Test
    fun moonPhaseLabel_mapsKeyAnglesCorrectly() {
        assertEquals("滿月（望）", LocalAstronomyCalculator.moonPhaseLabel(0.0))
        assertEquals("新月（朔）", LocalAstronomyCalculator.moonPhaseLabel(-180.0))
        assertEquals("上弦月", LocalAstronomyCalculator.moonPhaseLabel(-90.0))
        assertEquals("下弦月", LocalAstronomyCalculator.moonPhaseLabel(90.0))
    }
}
