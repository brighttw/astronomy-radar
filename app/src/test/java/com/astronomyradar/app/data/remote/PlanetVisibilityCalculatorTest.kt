package com.astronomyradar.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class PlanetVisibilityCalculatorTest {

    @Test
    fun `computeTonightPlanets returns all five naked-eye planets with valid fields`() {
        val planets = PlanetVisibilityCalculator.computeTonightPlanets(
            tonightDate = LocalDate.of(2026, 11, 23),
            latitude = 25.0330,
            longitude = 121.5654,
            zoneId = ZoneId.of("Asia/Taipei")
        )
        assertEquals(5, planets.size)
        assertEquals(listOf("水星", "金星", "火星", "木星", "土星"), planets.map { it.nameZh })
        planets.forEach { p ->
            assertTrue(p.maxAltitudeDeg in 0..90)
            assertTrue(p.bestWindowText.isNotBlank())
        }
    }

    @Test
    fun `computeHorizontal produces finite altitude and azimuth`() {
        val instant = Instant.parse("2026-11-23T13:00:00Z")
        val jupiter = PlanetVisibilityCalculator.computeHorizontal("木星", instant, 25.0330, 121.5654)
        assertNotNull(jupiter)
        assertFalse(jupiter!!.altitudeDeg.isNaN())
        assertFalse(jupiter.azimuthDeg.isNaN())
        assertTrue(jupiter.altitudeDeg in -90.0..90.0)
        assertTrue(jupiter.azimuthDeg in 0.0..360.0)
    }
}
