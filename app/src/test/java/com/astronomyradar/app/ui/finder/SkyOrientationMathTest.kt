package com.astronomyradar.app.ui.finder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SkyOrientationMathTest {

    @Test
    fun `identity rotation matrix points back ray straight down`() {
        val identity = floatArrayOf(
            1f, 0f, 0f,
            0f, 1f, 0f,
            0f, 0f, 1f
        )
        val ray = SkyOrientationMath.rotationMatrixToBackRayEnu(identity)
        val angles = SkyOrientationMath.enuVectorToAngles(ray)
        assertEquals(-90.0, angles.altitudeDeg, 0.01)
    }

    @Test
    fun `enu vector converts accurately for zenith north and east`() {
        val zenith = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.Vec3(0f, 0f, 1f))
        assertEquals(90.0, zenith.altitudeDeg, 0.01)

        val north = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.Vec3(0f, 1f, 0f))
        assertEquals(0.0, north.altitudeDeg, 0.01)
        assertEquals(0.0, north.azimuthDeg, 0.01)

        val east = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.Vec3(1f, 0f, 0f))
        assertEquals(0.0, east.altitudeDeg, 0.01)
        assertEquals(90.0, east.azimuthDeg, 0.01)
    }

    @Test
    fun `smoothUnitVector crosses north wraparound without 180 jump`() {
        val v1 = SkyOrientationMath.anglesToEnuVector(358.0, 20.0)
        val v2 = SkyOrientationMath.anglesToEnuVector(2.0, 20.0)
        val smoothed = SkyOrientationMath.smoothUnitVector(v1, v2, alpha = 0.5f)
        val angles = SkyOrientationMath.enuVectorToAngles(smoothed)
        assertTrue(
            "Expected smoothed azimuth near 0/360, got ${angles.azimuthDeg}",
            angles.azimuthDeg < 3.0 || angles.azimuthDeg > 357.0
        )
        assertTrue(abs(angles.altitudeDeg - 20.0) < 0.5)
    }

    @Test
    fun `angularSeparation and lock hysteresis behave correctly`() {
        val sep = SkyOrientationMath.angularSeparationDeg(180.0, 45.0, 180.0, 48.0)
        assertEquals(3.0, sep, 0.05)

        assertTrue(SkyOrientationMath.updateLockState(wasLocked = false, angularErrorDeg = 4.5))
        assertFalse(SkyOrientationMath.updateLockState(wasLocked = false, angularErrorDeg = 5.5))
        assertTrue(SkyOrientationMath.updateLockState(wasLocked = true, angularErrorDeg = 6.5))
        assertFalse(SkyOrientationMath.updateLockState(wasLocked = true, angularErrorDeg = 8.5))
    }
}
