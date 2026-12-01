package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.local.ObservationLogEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

class CelestialCatalogTest {

    @Test
    fun `catalog contains 40 unique valid targets`() {
        assertEquals(40, CelestialCatalog.ALL_TARGETS.size)
        val ids = CelestialCatalog.ALL_TARGETS.map { it.id }.toSet()
        assertEquals(40, ids.size)
        CelestialCatalog.ALL_TARGETS.forEach { target ->
            assertTrue("Invalid RA for ${target.id}", target.raHours in 0.0..24.0)
            assertTrue("Invalid Dec for ${target.id}", target.decDeg in -90.0..90.0)
        }
    }

    @Test
    fun `polaris altitude at taipei matches latitude within 1_5 degrees`() {
        val polaris = CelestialCatalog.findById("star_polaris")!!
        val pos = CelestialCatalog.equatorialToHorizontal(
            raHours = polaris.raHours,
            decDeg = polaris.decDeg,
            instant = Instant.parse("2026-12-01T14:00:00Z"),
            obsLatDeg = 25.0330,
            obsLonDeg = 121.5654
        )
        assertTrue(
            "Expected Polaris alt near 25.03°, got ${pos.altitudeDeg}",
            abs(pos.altitudeDeg - 25.0330) < 1.5
        )
        assertTrue(
            "Expected Polaris az near North (0/360), got ${pos.azimuthDeg}",
            pos.azimuthDeg < 5.0 || pos.azimuthDeg > 355.0
        )
    }

    @Test
    fun `tonight recommendations sort descending and mark logged targets`() {
        val recs = CelestialCatalog.computeTonightRecommendations(
            tonightDate = LocalDate.of(2026, 12, 1),
            now = Instant.parse("2026-12-01T13:00:00Z"),
            latitude = 25.0330,
            longitude = 121.5654,
            moonIlluminationPercent = 15,
            cloudCoverPercent = 10,
            loggedTargetIds = setOf("dso_m42"),
            zoneId = ZoneId.of("Asia/Taipei")
        )
        assertEquals(40, recs.size)
        assertTrue(recs.first().suitabilityScore >= recs.last().suitabilityScore)
        val m42 = recs.first { it.target.id == "dso_m42" }
        assertTrue(m42.isLoggedBefore)
        assertTrue(m42.maxTonightAltDeg > 50)
    }

    @Test
    fun `passport badges unlock accurately from observation logs`() {
        val logs = listOf(
            ObservationLogEntity("1", "planet_木星", "木星", "行星", 1L, "合歡山", 24.1, 121.2, "雙筒", "", 10, 5, 60, "/tmp/a.jpg"),
            ObservationLogEntity("2", "planet_土星", "土星", "行星", 2L, "合歡山", 24.1, 121.2, "雙筒", "", 10, 5, 50, null),
            ObservationLogEntity("3", "planet_金星", "金星", "行星", 3L, "台北市", 25.0, 121.5, "肉眼", "", 20, 10, 30, "/tmp/b.jpg"),
            ObservationLogEntity("4", "dso_m42", "M42", "星雲", 4L, "墾丁龍磐", 21.9, 120.8, "雙筒", "", 15, 0, 55, "/tmp/c.jpg"),
            ObservationLogEntity("5", "dso_m31", "M31", "星系", 5L, "墾丁龍磐", 21.9, 120.8, "雙筒", "", 15, 0, 45, null),
            ObservationLogEntity("6", "dso_m45", "M45", "疏散星團", 6L, "合歡山", 24.1, 121.2, "肉眼", "", 10, 5, 70, null),
            ObservationLogEntity("7", "dso_m13", "M13", "球狀星團", 7L, "合歡山", 24.1, 121.2, "雙筒", "", 10, 5, 40, null),
            ObservationLogEntity("8", "dso_m8", "M8", "星雲", 8L, "合歡山", 24.1, 121.2, "雙筒", "", 10, 5, 35, null)
        )
        val badges = CelestialCatalog.computePassportBadges(logs)
        val map = badges.associateBy { it.id }
        assertTrue(map["first_light"]!!.unlocked)
        assertTrue(map["planet_hunter"]!!.unlocked)
        assertTrue(map["messier_pioneer"]!!.unlocked)
        assertTrue(map["astro_photographer"]!!.unlocked)
        assertTrue(map["dark_sky_explorer"]!!.unlocked)
        assertFalse(map["deep_sky_collector"]!!.unlocked)
        assertEquals(8, map["deep_sky_collector"]!!.progressCurrent)
    }
}
