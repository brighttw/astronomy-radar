package com.astronomyradar.app.ui.finder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.shredzone.commons.suncalc.MoonPosition
import org.shredzone.commons.suncalc.MoonTimes
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class SkyOrientationMathTest {

    private fun rotX(deg: Double): FloatArray {
        val r = deg * PI / 180.0
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return floatArrayOf(1f, 0f, 0f, 0f, c, -s, 0f, s, c)
    }

    private fun rotY(deg: Double): FloatArray {
        val r = deg * PI / 180.0
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return floatArrayOf(c, 0f, s, 0f, 1f, 0f, -s, 0f, c)
    }

    private fun rotZCw(deg: Double): FloatArray {
        val r = deg * PI / 180.0
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return floatArrayOf(c, s, 0f, -s, c, 0f, 0f, 0f, 1f)
    }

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
    fun `adaptiveSlerpQuaternion and quaternionAngleDeg respond monotonically`() {
        val m0 = SkyOrientationMath.buildManualRotationMatrix(180.0, 30.0)
        val mSmall = SkyOrientationMath.buildManualRotationMatrix(180.5, 30.0)
        val mLarge = SkyOrientationMath.buildManualRotationMatrix(200.0, 30.0)

        val q0 = SkyOrientationMath.rotationMatrixToQuaternion(m0)
        val qSmall = SkyOrientationMath.rotationMatrixToQuaternion(mSmall)
        val qLarge = SkyOrientationMath.rotationMatrixToQuaternion(mLarge)

        assertEquals(0.5, SkyOrientationMath.quaternionAngleDeg(q0, qSmall), 0.05)
        assertEquals(20.0, SkyOrientationMath.quaternionAngleDeg(q0, qLarge), 0.1)

        val steppedSmall = SkyOrientationMath.adaptiveSlerpQuaternion(q0, qSmall, minAlpha = 0.16f, maxAlpha = 0.55f)
        val smallFrac = SkyOrientationMath.quaternionAngleDeg(q0, steppedSmall) /
            SkyOrientationMath.quaternionAngleDeg(q0, qSmall)
        assertEquals(0.16, smallFrac, 0.03)

        val steppedLarge = SkyOrientationMath.adaptiveSlerpQuaternion(q0, qLarge, minAlpha = 0.16f, maxAlpha = 0.55f)
        val largeFrac = SkyOrientationMath.quaternionAngleDeg(q0, steppedLarge) /
            SkyOrientationMath.quaternionAngleDeg(q0, qLarge)
        assertEquals(0.55, largeFrac, 0.03)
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
    fun `device-frame zenith calibration cancels IMU tilt bias from face-up and back-up across all headings and rotations`() {
        val bias = SkyOrientationMath.multiply3x3(rotX(7.5), rotY(-4.2))

        // Posture A: face-up flat on table at arbitrary yaw 137°
        val rRawFlat = SkyOrientationMath.multiply3x3(rotZCw(137.0), bias)
        val gFlat = SkyOrientationMath.extractGravityUpFromMatrix(rRawFlat)
        assertTrue(SkyOrientationMath.isFaceUpPosture(gFlat))
        val calFlat = SkyOrientationMath.computeDeviceLevelCorrectionMatrix(gFlat)
        assertNotNull(calFlat)

        // Posture B: back-up facing zenith at arbitrary yaw 283°
        val rRawZenith = SkyOrientationMath.multiply3x3(
            SkyOrientationMath.multiply3x3(rotZCw(283.0), rotX(180.0)),
            bias
        )
        val gZenith = SkyOrientationMath.extractGravityUpFromMatrix(rRawZenith)
        assertFalse(SkyOrientationMath.isFaceUpPosture(gZenith))
        val calZenith = SkyOrientationMath.computeDeviceLevelCorrectionMatrix(gZenith)
        assertNotNull(calZenith)

        val headings = listOf(0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0)
        for ((label, matrix) in listOf("face-up" to calFlat!!, "back-up" to calZenith!!)) {
            val state = SkyOrientationMath.ArCalibrationState(zenithCorrection = matrix)
            assertTrue(state.hasZenithCorrection)
            for (az in headings) {
                val rTrue = SkyOrientationMath.multiply3x3(rotZCw(az), rotX(90.0 + 25.0))
                val rRaw = SkyOrientationMath.multiply3x3(rTrue, bias)
                for (displayRot in 0..3) {
                    val rCal = SkyOrientationMath.applyCalibration(rRaw, state, displayRotation = displayRot)
                    val angles = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(rCal))
                    assertTrue(
                        "$label az=$az rot=$displayRot expected alt ~25.0 got ${angles.altitudeDeg}",
                        abs(angles.altitudeDeg - 25.0) < 0.05
                    )
                    if (displayRot == 0) {
                        val roll = SkyOrientationMath.computeRollDeg(rCal)
                        assertTrue(
                            "$label az=$az expected roll ~0 got $roll",
                            abs(roll) < 0.5
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `device-frame zenith calibration rejects tilt over 25 deg and manual offsets apply cleanly`() {
        val tiltedFaceUp = SkyOrientationMath.extractGravityUpFromMatrix(rotX(35.0))
        assertNull(SkyOrientationMath.computeDeviceLevelCorrectionMatrix(tiltedFaceUp))

        val tiltedBackUp = SkyOrientationMath.extractGravityUpFromMatrix(
            SkyOrientationMath.multiply3x3(rotX(180.0), rotY(35.0))
        )
        assertNull(SkyOrientationMath.computeDeviceLevelCorrectionMatrix(tiltedBackUp))

        val base = SkyOrientationMath.buildManualRotationMatrix(azimuthDeg = 180.0, altitudeDeg = 30.0)
        val cal = SkyOrientationMath.ArCalibrationState(
            azimuthOffsetDeg = 15.0,
            altitudeOffsetDeg = 5.0
        )
        val calibrated = SkyOrientationMath.applyCalibration(base, cal)
        val angles = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(calibrated))
        assertEquals(195.0, angles.azimuthDeg, 0.2)
        assertEquals(35.0, angles.altitudeDeg, 0.2)

        val reset = SkyOrientationMath.applyCalibration(base, SkyOrientationMath.ArCalibrationState())
        val resetAngles = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(reset))
        assertEquals(180.0, resetAngles.azimuthDeg, 0.1)
        assertEquals(30.0, resetAngles.altitudeDeg, 0.1)
    }

    @Test
    fun `zenith matrix serialization round-trips valid matrices and rejects invalid payloads`() {
        assertEquals("", SkyOrientationMath.serializeZenithMatrix(SkyOrientationMath.IDENTITY_3X3_LIST))
        assertEquals(SkyOrientationMath.IDENTITY_3X3_LIST, SkyOrientationMath.deserializeZenithMatrix(""))

        val gTilted = SkyOrientationMath.extractGravityUpFromMatrix(
            SkyOrientationMath.multiply3x3(rotX(8.0), rotY(-5.0))
        )
        val mat = SkyOrientationMath.computeDeviceLevelCorrectionMatrix(gTilted)!!
        val serialized = SkyOrientationMath.serializeZenithMatrix(mat)
        assertTrue(serialized.startsWith("v2:"))
        val deserialized = SkyOrientationMath.deserializeZenithMatrix(serialized)
        for (i in 0..8) {
            assertEquals(mat[i], deserialized[i], 1e-5f)
        }

        // Legacy without v2 prefix
        val legacyCsv = mat.joinToString(",")
        assertEquals(SkyOrientationMath.IDENTITY_3X3_LIST, SkyOrientationMath.deserializeZenithMatrix(legacyCsv))
        // Wrong count
        assertEquals(SkyOrientationMath.IDENTITY_3X3_LIST, SkyOrientationMath.deserializeZenithMatrix("v2:1,0,0"))
        // Non-finite
        assertEquals(
            SkyOrientationMath.IDENTITY_3X3_LIST,
            SkyOrientationMath.deserializeZenithMatrix("v2:NaN,0,0,0,1,0,0,0,1")
        )
        // Non-unit scale
        assertEquals(
            SkyOrientationMath.IDENTITY_3X3_LIST,
            SkyOrientationMath.deserializeZenithMatrix("v2:2,0,0,0,2,0,0,0,2")
        )
        // Non-orthogonal
        assertEquals(
            SkyOrientationMath.IDENTITY_3X3_LIST,
            SkyOrientationMath.deserializeZenithMatrix("v2:1,0.5,0,0,1,0,0,0,1")
        )
        // Reflection (det = -1)
        assertEquals(
            SkyOrientationMath.IDENTITY_3X3_LIST,
            SkyOrientationMath.deserializeZenithMatrix("v2:-1,0,0,0,1,0,0,0,1")
        )
    }

    @Test
    fun `computeAlignmentOffsetsForTarget snaps back ray accurately with roll and near zenith`() {
        val cases = listOf(
            Triple(
                SkyOrientationMath.buildManualRotationMatrix(140.0, 25.0),
                185.0,
                38.0
            ),
            Triple(
                SkyOrientationMath.multiply3x3(
                    SkyOrientationMath.multiply3x3(rotZCw(140.0), rotX(90.0 + 25.0)),
                    rotZCw(22.0)
                ),
                185.0,
                38.0
            ),
            Triple(
                SkyOrientationMath.buildManualRotationMatrix(10.0, 80.0),
                170.0,
                82.0
            )
        )
        for ((rLeveled, targetAz, targetAlt) in cases) {
            val (azOff, altOff) = SkyOrientationMath.computeAlignmentOffsetsForTarget(
                rScreenLeveled = rLeveled,
                targetAzDeg = targetAz,
                targetAltDeg = targetAlt
            )
            val rFinal = SkyOrientationMath.applyUserOffsets(
                rLeveled,
                SkyOrientationMath.ArCalibrationState(
                    azimuthOffsetDeg = azOff,
                    altitudeOffsetDeg = altOff
                )
            )
            val finalAngles = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(rFinal))
            val err = SkyOrientationMath.angularSeparationDeg(
                finalAngles.azimuthDeg,
                finalAngles.altitudeDeg,
                targetAz,
                targetAlt
            )
            assertTrue("Expected separation < 0.1°, got $err (final=$finalAngles)", err < 0.1)
        }
    }

    @Test
    fun `computeDragAlignmentDelta scales azimuth by inverse cos altitude`() {
        val fov = SkyOrientationMath.CameraFov(horizontalDeg = 50.0, verticalDeg = 60.0)
        val (dAz0, dAlt0) = SkyOrientationMath.computeDragAlignmentDelta(
            dragDxPx = 100f,
            dragDyPx = 100f,
            viewportWidthPx = 1000,
            viewportHeightPx = 2000,
            fov = fov,
            currentAltitudeDeg = 0.0
        )
        assertEquals(-5.0, dAz0, 1e-4)
        assertEquals(3.0, dAlt0, 1e-4)

        val (dAz60, dAlt60) = SkyOrientationMath.computeDragAlignmentDelta(
            dragDxPx = 100f,
            dragDyPx = 100f,
            viewportWidthPx = 1000,
            viewportHeightPx = 2000,
            fov = fov,
            currentAltitudeDeg = 60.0
        )
        assertEquals(-10.0, dAz60, 1e-3)
        assertEquals(3.0, dAlt60, 1e-4)
    }

    @Test
    fun `projectTargetOnRadar3d handles center right-up roll and zenith crossing`() {
        val rSouth = SkyOrientationMath.buildManualRotationMatrix(180.0, 30.0)
        val center = SkyOrientationMath.projectTargetOnRadar3d(rSouth, 180.0, 30.0)
        assertEquals(0f, center.offsetX, 1e-3f)
        assertEquals(0f, center.offsetY, 1e-3f)
        assertEquals(0.0, center.angularErrorDeg, 0.1)

        val rightUp = SkyOrientationMath.projectTargetOnRadar3d(rSouth, 190.0, 40.0)
        assertTrue(rightUp.offsetX > 0f)
        assertTrue(rightUp.offsetY > 0f)
        assertFalse(rightUp.isOutOfRange)

        val rRolled90 = SkyOrientationMath.remapRotationMatrixForDisplay(rSouth, 1)
        val rolled = SkyOrientationMath.projectTargetOnRadar3d(rRolled90, 180.0, 40.0)
        assertTrue("Expected target straight above to shift left under ROTATION_90, got ${rolled.offsetX}", rolled.offsetX < 0f)

        val rNearZenith = SkyOrientationMath.buildManualRotationMatrix(0.0, 85.0)
        val acrossZenith = SkyOrientationMath.projectTargetOnRadar3d(rNearZenith, 180.0, 85.0)
        assertTrue("Expected |offsetX| < 0.05 across zenith, got ${acrossZenith.offsetX}", abs(acrossZenith.offsetX) < 0.05f)
        assertTrue("Expected offsetY > 0 across zenith, got ${acrossZenith.offsetY}", acrossZenith.offsetY > 0f)
        assertEquals(10.0, acrossZenith.angularErrorDeg, 0.2)
    }

    @Test
    fun `computeMoonCompassAzimuth keeps moonrise east and moonset west without 180 flip`() {
        assertEquals(350.0, SkyOrientationMath.normalizeCompassAzimuthDeg(-10.0), 1e-6)
        assertEquals(10.0, SkyOrientationMath.normalizeCompassAzimuthDeg(370.0), 1e-6)

        val times = MoonTimes.compute()
            .on(LocalDate.of(2026, 12, 23))
            .at(25.0330, 121.5654)
            .timezone(ZoneId.of("Asia/Taipei"))
            .execute()
        val riseTime = times.rise
        val setTime = times.set
        assertNotNull("Expected moonrise time on 2026-12-23 in Taipei", riseTime)
        assertNotNull("Expected moonset time on 2026-12-23 in Taipei", setTime)

        val risePos = MoonPosition.compute().on(riseTime!!).at(25.0330, 121.5654).execute()
        val setPos = MoonPosition.compute().on(setTime!!).at(25.0330, 121.5654).execute()
        val riseAz = SkyFinderViewModel.computeMoonCompassAzimuth(risePos.azimuth)
        val setAz = SkyFinderViewModel.computeMoonCompassAzimuth(setPos.azimuth)

        assertTrue("Expected moonrise azimuth in East (30..150°), got $riseAz", riseAz in 30.0..150.0)
        assertTrue("Expected moonset azimuth in West (210..330°), got $setAz", setAz in 210.0..330.0)
    }
}
