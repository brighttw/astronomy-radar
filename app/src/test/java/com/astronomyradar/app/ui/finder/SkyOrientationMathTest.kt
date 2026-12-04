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

    @Test
    fun `remapRotationMatrixForDisplay maps 0 90 180 270 consistently`() {
        val northStanding = SkyOrientationMath.buildManualRotationMatrix(azimuthDeg = 0.0, altitudeDeg = 0.0)

        val r0 = SkyOrientationMath.remapRotationMatrixForDisplay(northStanding, 0)
        val back0 = SkyOrientationMath.rotationMatrixToBackRayEnu(r0)
        assertEquals(0.0, SkyOrientationMath.enuVectorToAngles(back0).azimuthDeg, 0.1)

        // ROTATION_90: x' = -y, y' = +x -> screen right is -up (down), screen up is +right (East)
        val r90 = SkyOrientationMath.remapRotationMatrixForDisplay(northStanding, 1)
        assertEquals(0f, r90[0], 1e-4f)
        assertEquals(-1f, r90[6], 1e-4f)
        assertEquals(1f, r90[1], 1e-4f)

        // ROTATION_180: x' = -x, y' = -y
        val r180 = SkyOrientationMath.remapRotationMatrixForDisplay(northStanding, 2)
        assertEquals(-1f, r180[0], 1e-4f)
        assertEquals(-1f, r180[7], 1e-4f)

        // ROTATION_270: x' = +y, y' = -x
        val r270 = SkyOrientationMath.remapRotationMatrixForDisplay(northStanding, 3)
        assertEquals(1f, r270[6], 1e-4f)
        assertEquals(-1f, r270[1], 1e-4f)
    }

    @Test
    fun `quaternion round-trip and slerp shortest path work across north wraparound`() {
        val m358 = SkyOrientationMath.buildManualRotationMatrix(azimuthDeg = 358.0, altitudeDeg = 20.0)
        val q358 = SkyOrientationMath.rotationMatrixToQuaternion(m358)
        val roundTrip = SkyOrientationMath.quaternionToRotationMatrix(q358)
        val backRt = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(roundTrip))
        assertEquals(358.0, backRt.azimuthDeg, 0.1)
        assertEquals(20.0, backRt.altitudeDeg, 0.1)

        val m2 = SkyOrientationMath.buildManualRotationMatrix(azimuthDeg = 2.0, altitudeDeg = 20.0)
        // Negate q2 to verify antipodal shortest-arc handling (dot < 0)
        val q2Neg = SkyOrientationMath.rotationMatrixToQuaternion(m2).let {
            SkyOrientationMath.Quaternion(-it.w, -it.x, -it.y, -it.z)
        }
        val mid = SkyOrientationMath.slerpQuaternion(q358, q2Neg, alpha = 0.5f)
        val midMat = SkyOrientationMath.quaternionToRotationMatrix(mid)
        val midAngles = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(midMat))
        assertTrue(
            "Expected SLERP midpoint near 0/360, got ${midAngles.azimuthDeg}",
            midAngles.azimuthDeg < 2.5 || midAngles.azimuthDeg > 357.5
        )
        assertEquals(20.0, midAngles.altitudeDeg, 0.2)
    }

    @Test
    fun `computeEffectiveCameraFov handles FILL_CENTER cropping and fallback`() {
        val fallback = SkyOrientationMath.computeEffectiveCameraFov(0f, 0f, 0f, 1080, 2400)
        assertEquals(60.0, fallback.verticalDeg, 0.01)
        assertTrue(fallback.horizontalDeg < fallback.verticalDeg)

        // Typical 4:3 sensor (6.4mm x 4.8mm) with 4.7mm focal length on 9:16 portrait screen
        val portrait = SkyOrientationMath.computeEffectiveCameraFov(6.4f, 4.8f, 4.7f, 1080, 1920)
        assertTrue(portrait.verticalDeg > portrait.horizontalDeg)
        assertTrue(portrait.verticalDeg in 40.0..90.0)

        // Same sensor on 16:9 landscape screen
        val landscape = SkyOrientationMath.computeEffectiveCameraFov(6.4f, 4.8f, 4.7f, 1920, 1080)
        assertEquals(portrait.verticalDeg, landscape.horizontalDeg, 0.05)
        assertEquals(portrait.horizontalDeg, landscape.verticalDeg, 0.05)
    }

    @Test
    fun `projectEnuToArScreen projects center right up roll and behind targets accurately`() {
        val fov = SkyOrientationMath.CameraFov(horizontalDeg = 45.0, verticalDeg = 60.0)
        val rSouth = SkyOrientationMath.buildManualRotationMatrix(azimuthDeg = 180.0, altitudeDeg = 30.0)

        // 1. Dead-center target
        val centerProj = SkyOrientationMath.projectEnuToArScreen(
            rScreenToTrueEnu = rSouth,
            targetEnu = SkyOrientationMath.anglesToEnuVector(180.0, 30.0),
            fov = fov,
            viewportWidth = 1000f,
            viewportHeight = 2000f
        )
        assertTrue(centerProj.isInView)
        assertTrue(centerProj.isInFront)
        assertEquals(500f, centerProj.screenX, 1f)
        assertEquals(1000f, centerProj.screenY, 1f)
        assertEquals(0.0, centerProj.angularErrorDeg, 0.1)

        // 2. Target to the right (190 deg) and higher (40 deg)
        val rightUpProj = SkyOrientationMath.projectEnuToArScreen(
            rScreenToTrueEnu = rSouth,
            targetEnu = SkyOrientationMath.anglesToEnuVector(190.0, 40.0),
            fov = fov,
            viewportWidth = 1000f,
            viewportHeight = 2000f
        )
        assertTrue(rightUpProj.isInView)
        assertTrue(rightUpProj.screenX > 500f)
        assertTrue(rightUpProj.screenY < 1000f)

        // 3. Phone rolled 90 deg CCW -> higher target (180, 40) shifts left on screen (since +X_screen = -Y_dev)
        val rRolled90 = SkyOrientationMath.remapRotationMatrixForDisplay(rSouth, 1)
        val rolledProj = SkyOrientationMath.projectEnuToArScreen(
            rScreenToTrueEnu = rRolled90,
            targetEnu = SkyOrientationMath.anglesToEnuVector(180.0, 40.0),
            fov = fov,
            viewportWidth = 1000f,
            viewportHeight = 2000f
        )
        assertTrue(rolledProj.screenX < 500f)

        // 4. Target 180 deg behind camera
        val behindProj = SkyOrientationMath.projectEnuToArScreen(
            rScreenToTrueEnu = rSouth,
            targetEnu = SkyOrientationMath.anglesToEnuVector(0.0, -30.0),
            fov = fov,
            viewportWidth = 1000f,
            viewportHeight = 2000f
        )
        assertFalse(behindProj.isInFront)
        assertFalse(behindProj.isInView)
        assertEquals(180.0, behindProj.angularErrorDeg, 0.2)
    }

    @Test
    fun `zenith calibration and manual alignment offsets apply and reset cleanly`() {
        // 10 deg tilt from zenith should succeed and map tilted ray to (0, 0, 1)
        val tiltedRay = SkyOrientationMath.anglesToEnuVector(azimuthDeg = 45.0, altitudeDeg = 80.0)
        val zenithMat = SkyOrientationMath.computeZenithCorrectionMatrix(tiltedRay)
        assertTrue(zenithMat != null)
        val corrected = SkyOrientationMath.multiplyMatVec(zenithMat!!.toFloatArray(), tiltedRay)
        assertEquals(0f, corrected.x, 1e-3f)
        assertEquals(0f, corrected.y, 1e-3f)
        assertEquals(1f, corrected.z, 1e-3f)

        // 40 deg tilt from zenith (> 25 deg limit) should be rejected
        val tooTilted = SkyOrientationMath.anglesToEnuVector(azimuthDeg = 45.0, altitudeDeg = 50.0)
        assertTrue(SkyOrientationMath.computeZenithCorrectionMatrix(tooTilted) == null)

        // Manual azimuth/altitude offset calibration
        val base = SkyOrientationMath.buildManualRotationMatrix(azimuthDeg = 180.0, altitudeDeg = 30.0)
        val cal = SkyOrientationMath.ArCalibrationState(
            azimuthOffsetDeg = 15.0,
            altitudeOffsetDeg = 5.0
        )
        val calibrated = SkyOrientationMath.applyCalibration(base, cal)
        val angles = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(calibrated))
        assertEquals(195.0, angles.azimuthDeg, 0.2)
        assertEquals(35.0, angles.altitudeDeg, 0.2)

        // Reset back to identity
        val reset = SkyOrientationMath.applyCalibration(base, SkyOrientationMath.ArCalibrationState())
        val resetAngles = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(reset))
        assertEquals(180.0, resetAngles.azimuthDeg, 0.1)
        assertEquals(30.0, resetAngles.altitudeDeg, 0.1)
    }
}
