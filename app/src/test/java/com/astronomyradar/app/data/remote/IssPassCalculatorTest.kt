package com.astronomyradar.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class IssPassCalculatorTest {

    private val sampleLine1 = "1 25544U 98067A   26327.25000000  .00016717  00000-0  30124-3 0  9995"
    private val sampleLine2 = "2 25544  51.6400 120.0000 0005000  90.0000 270.0000 15.50000000480000"

    @Test
    fun parseTle_parsesValidIssTle() {
        val tle = IssPassCalculator.parseTle(sampleLine1, sampleLine2)
        assertNotNull(tle)
        assertEquals(15.5, tle!!.meanMotionRevPerDay, 0.001)
    }

    @Test
    fun predictVisiblePasses_findsOverflightsWithin24Hours() {
        val passes = IssPassCalculator.predictVisiblePasses(
            line1 = sampleLine1,
            line2 = sampleLine2,
            latitude = 25.0330,
            longitude = 121.5654,
            startTime = Instant.parse("2026-11-23T06:00:00Z"),
            hoursAhead = 24,
            zoneId = ZoneId.of("Asia/Taipei"),
            requireDarkSky = false
        )
        assertTrue(passes.isNotEmpty())
        assertTrue(passes.all { it.maxElevationDeg >= 10 })
    }
}
