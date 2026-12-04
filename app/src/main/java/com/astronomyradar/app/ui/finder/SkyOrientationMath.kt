package com.astronomyradar.app.ui.finder

import androidx.compose.runtime.Immutable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object SkyOrientationMath {
    private const val DEG2RAD = PI / 180.0
    private const val RAD2DEG = 180.0 / PI

    val IDENTITY_3X3_LIST: List<Float> = listOf(
        1f, 0f, 0f,
        0f, 1f, 0f,
        0f, 0f, 1f
    )

    data class Vec3(val x: Float, val y: Float, val z: Float)

    data class Quaternion(val w: Float, val x: Float, val y: Float, val z: Float)

    data class CameraFov(
        val horizontalDeg: Double,
        val verticalDeg: Double
    )

    @Immutable
    data class ArCalibrationState(
        val zenithCorrection: List<Float> = IDENTITY_3X3_LIST,
        val azimuthOffsetDeg: Double = 0.0,
        val altitudeOffsetDeg: Double = 0.0
    ) {
        val isDefault: Boolean
            get() = zenithCorrection == IDENTITY_3X3_LIST &&
                abs(azimuthOffsetDeg) < 0.05 &&
                abs(altitudeOffsetDeg) < 0.05

        fun zenithMatrixArray(): FloatArray =
            if (zenithCorrection.size >= 9) zenithCorrection.toFloatArray() else identity3x3()
    }

    data class ArScreenProjection(
        val screenX: Float,
        val screenY: Float,
        val isInView: Boolean,
        val isInFront: Boolean,
        val edgeDirX: Float,
        val edgeDirY: Float,
        val angularErrorDeg: Double
    )

    data class PointingAngles(
        val azimuthDeg: Double,
        val altitudeDeg: Double
    )

    data class RadarProjection(
        val offsetX: Float,
        val offsetY: Float,
        val angularErrorDeg: Double,
        val isOutOfRange: Boolean,
        val azimuthDeltaDeg: Double,
        val altitudeDeltaDeg: Double
    )

    /**
     * Converts Android 3x3 row-major rotation matrix R (device -> world ENU)
     * into the unit vector along the back-facing camera/screen axis v_dev = (0, 0, -1).
     */
    fun rotationMatrixToBackRayEnu(r: FloatArray): Vec3 {
        require(r.size >= 9) { "Rotation matrix must have at least 9 elements" }
        return normalize(Vec3(x = -r[2], y = -r[5], z = -r[8]))
    }

    fun normalize(v: Vec3): Vec3 {
        val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
        if (len < 1e-6f) return Vec3(0f, 1f, 0f)
        return Vec3(v.x / len, v.y / len, v.z / len)
    }

    /**
     * Low-pass filters in 3D ENU space and re-normalizes, avoiding 0/360 degree wraparound jumps.
     */
    fun smoothUnitVector(previous: Vec3?, current: Vec3, alpha: Float = 0.16f): Vec3 {
        val curNorm = normalize(current)
        if (previous == null) return curNorm
        val a = alpha.coerceIn(0.01f, 1.0f)
        val blended = Vec3(
            x = previous.x + a * (curNorm.x - previous.x),
            y = previous.y + a * (curNorm.y - previous.y),
            z = previous.z + a * (curNorm.z - previous.z)
        )
        return normalize(blended)
    }

    /**
     * Converts world ENU unit vector (x=East, y=North, z=Up) to compass Azimuth [0, 360) and Altitude [-90, 90].
     */
    fun enuVectorToAngles(v: Vec3, magneticDeclinationDeg: Double = 0.0): PointingAngles {
        val norm = normalize(v)
        val altDeg = asin(norm.z.toDouble().coerceIn(-1.0, 1.0)) * RAD2DEG
        val azRawDeg = atan2(norm.x.toDouble(), norm.y.toDouble()) * RAD2DEG
        val azDeg = ((azRawDeg + magneticDeclinationDeg) % 360.0 + 360.0) % 360.0
        return PointingAngles(azimuthDeg = azDeg, altitudeDeg = altDeg)
    }

    fun anglesToEnuVector(azimuthDeg: Double, altitudeDeg: Double): Vec3 {
        val az = azimuthDeg * DEG2RAD
        val alt = altitudeDeg * DEG2RAD
        val cosAlt = cos(alt)
        return Vec3(
            x = (cosAlt * sin(az)).toFloat(),
            y = (cosAlt * cos(az)).toFloat(),
            z = sin(alt).toFloat()
        )
    }

    fun angularSeparationDeg(
        pointingAzDeg: Double,
        pointingAltDeg: Double,
        targetAzDeg: Double,
        targetAltDeg: Double
    ): Double {
        val p = anglesToEnuVector(pointingAzDeg, pointingAltDeg)
        val t = anglesToEnuVector(targetAzDeg, targetAltDeg)
        val dot = (p.x * t.x + p.y * t.y + p.z * t.z).toDouble().coerceIn(-1.0, 1.0)
        return acos(dot) * RAD2DEG
    }

    /**
     * Projects target onto normalized radar circle [-1, 1] x [-1, 1] relative to pointing direction.
     * +X = target is to the right (clockwise azimuth), +Y = target is higher in altitude (screen up is -Y in Canvas, caller flips Y).
     */
    fun projectTargetOnRadar(
        pointingAzDeg: Double,
        pointingAltDeg: Double,
        targetAzDeg: Double,
        targetAltDeg: Double,
        maxFovDeg: Double = 45.0
    ): RadarProjection {
        val errorDeg = angularSeparationDeg(pointingAzDeg, pointingAltDeg, targetAzDeg, targetAltDeg)
        val rawDAz = ((targetAzDeg - pointingAzDeg + 540.0) % 360.0) - 180.0
        val dAlt = targetAltDeg - pointingAltDeg

        val cosAlt = cos(pointingAltDeg.coerceIn(-80.0, 80.0) * DEG2RAD).coerceAtLeast(0.18)
        val scaledX = (rawDAz * cosAlt) / maxFovDeg
        val scaledY = dAlt / maxFovDeg

        val dist = hypot(scaledX, scaledY)
        val outOfRange = errorDeg > maxFovDeg || dist > 1.0
        val (clampedX, clampedY) = if (dist > 1.0) {
            (scaledX / dist).toFloat() to (scaledY / dist).toFloat()
        } else {
            scaledX.toFloat() to scaledY.toFloat()
        }

        return RadarProjection(
            offsetX = clampedX,
            offsetY = clampedY,
            angularErrorDeg = errorDeg,
            isOutOfRange = outOfRange,
            azimuthDeltaDeg = rawDAz,
            altitudeDeltaDeg = dAlt
        )
    }

    fun updateLockState(
        wasLocked: Boolean,
        angularErrorDeg: Double,
        lockThresholdDeg: Double = 5.0,
        unlockThresholdDeg: Double = 8.0
    ): Boolean {
        return if (wasLocked) {
            angularErrorDeg <= unlockThresholdDeg
        } else {
            angularErrorDeg <= lockThresholdDeg
        }
    }

    fun identity3x3(): FloatArray = floatArrayOf(
        1f, 0f, 0f,
        0f, 1f, 0f,
        0f, 0f, 1f
    )

    fun multiply3x3(a: FloatArray, b: FloatArray): FloatArray {
        require(a.size >= 9 && b.size >= 9) { "Matrices must have at least 9 elements" }
        val out = FloatArray(9)
        for (row in 0..2) {
            val r3 = row * 3
            for (col in 0..2) {
                out[r3 + col] = a[r3] * b[col] + a[r3 + 1] * b[3 + col] + a[r3 + 2] * b[6 + col]
            }
        }
        return out
    }

    fun multiplyMatVec(m: FloatArray, v: Vec3): Vec3 {
        require(m.size >= 9) { "Matrix must have at least 9 elements" }
        return Vec3(
            x = m[0] * v.x + m[1] * v.y + m[2] * v.z,
            y = m[3] * v.x + m[4] * v.y + m[5] * v.z,
            z = m[6] * v.x + m[7] * v.y + m[8] * v.z
        )
    }

    fun multiplyTransposeMatVec(m: FloatArray, v: Vec3): Vec3 {
        require(m.size >= 9) { "Matrix must have at least 9 elements" }
        return Vec3(
            x = m[0] * v.x + m[3] * v.y + m[6] * v.z,
            y = m[1] * v.x + m[4] * v.y + m[7] * v.z,
            z = m[2] * v.x + m[5] * v.y + m[8] * v.z
        )
    }

    /**
     * Remaps a 3x3 rotation matrix (device -> world) according to Display.rotation
     * (Surface.ROTATION_0=0, ROTATION_90=1, ROTATION_180=2, ROTATION_270=3)
     * so +X = screen right, +Y = screen up, -Z = rear camera optical axis.
     */
    fun remapRotationMatrixForDisplay(r: FloatArray, displayRotation: Int): FloatArray {
        require(r.size >= 9) { "Rotation matrix must have at least 9 elements" }
        return when (displayRotation) {
            1 -> floatArrayOf( // ROTATION_90: x' = -y, y' = +x
                -r[1], r[0], r[2],
                -r[4], r[3], r[5],
                -r[7], r[6], r[8]
            )
            2 -> floatArrayOf( // ROTATION_180: x' = -x, y' = -y
                -r[0], -r[1], r[2],
                -r[3], -r[4], r[5],
                -r[6], -r[7], r[8]
            )
            3 -> floatArrayOf( // ROTATION_270: x' = +y, y' = -x
                r[1], -r[0], r[2],
                r[4], -r[3], r[5],
                r[7], -r[6], r[8]
            )
            else -> r.copyOf(9)
        }
    }

    fun normalizeQuaternion(q: Quaternion): Quaternion {
        val len = sqrt(q.w * q.w + q.x * q.x + q.y * q.y + q.z * q.z)
        if (len < 1e-6f) return Quaternion(1f, 0f, 0f, 0f)
        return Quaternion(q.w / len, q.x / len, q.y / len, q.z / len)
    }

    fun rotationMatrixToQuaternion(r: FloatArray): Quaternion {
        require(r.size >= 9) { "Rotation matrix must have at least 9 elements" }
        val trace = r[0] + r[4] + r[8]
        val q = if (trace > 0f) {
            val s = sqrt(trace + 1f) * 2f
            Quaternion(
                w = 0.25f * s,
                x = (r[7] - r[5]) / s,
                y = (r[2] - r[6]) / s,
                z = (r[3] - r[1]) / s
            )
        } else if (r[0] > r[4] && r[0] > r[8]) {
            val s = sqrt(1f + r[0] - r[4] - r[8]) * 2f
            Quaternion(
                w = (r[7] - r[5]) / s,
                x = 0.25f * s,
                y = (r[1] + r[3]) / s,
                z = (r[2] + r[6]) / s
            )
        } else if (r[4] > r[8]) {
            val s = sqrt(1f + r[4] - r[0] - r[8]) * 2f
            Quaternion(
                w = (r[2] - r[6]) / s,
                x = (r[1] + r[3]) / s,
                y = 0.25f * s,
                z = (r[5] + r[7]) / s
            )
        } else {
            val s = sqrt(1f + r[8] - r[0] - r[4]) * 2f
            Quaternion(
                w = (r[3] - r[1]) / s,
                x = (r[2] + r[6]) / s,
                y = (r[5] + r[7]) / s,
                z = 0.25f * s
            )
        }
        return normalizeQuaternion(q)
    }

    fun quaternionToRotationMatrix(qIn: Quaternion): FloatArray {
        val q = normalizeQuaternion(qIn)
        val xx = q.x * q.x
        val yy = q.y * q.y
        val zz = q.z * q.z
        val xy = q.x * q.y
        val xz = q.x * q.z
        val yz = q.y * q.z
        val wx = q.w * q.x
        val wy = q.w * q.y
        val wz = q.w * q.z
        return floatArrayOf(
            1f - 2f * (yy + zz), 2f * (xy - wz), 2f * (xz + wy),
            2f * (xy + wz), 1f - 2f * (xx + zz), 2f * (yz - wx),
            2f * (xz - wy), 2f * (yz + wx), 1f - 2f * (xx + yy)
        )
    }

    /**
     * Spherical linear interpolation between two unit quaternions along the shortest arc.
     */
    fun slerpQuaternion(previous: Quaternion?, current: Quaternion, alpha: Float = 0.18f): Quaternion {
        val cur = normalizeQuaternion(current)
        if (previous == null) return cur
        val prev = normalizeQuaternion(previous)
        val a = alpha.coerceIn(0.01f, 1.0f)

        var dot = prev.w * cur.w + prev.x * cur.x + prev.y * cur.y + prev.z * cur.z
        val target = if (dot < 0f) {
            dot = -dot
            Quaternion(-cur.w, -cur.x, -cur.y, -cur.z)
        } else {
            cur
        }

        if (dot > 0.9995f) {
            return normalizeQuaternion(
                Quaternion(
                    w = prev.w + a * (target.w - prev.w),
                    x = prev.x + a * (target.x - prev.x),
                    y = prev.y + a * (target.y - prev.y),
                    z = prev.z + a * (target.z - prev.z)
                )
            )
        }

        val theta0 = acos(dot.coerceIn(-1f, 1f))
        val sinTheta0 = sin(theta0)
        val theta = theta0 * a
        val s0 = cos(theta) - dot * sin(theta) / sinTheta0
        val s1 = sin(theta) / sinTheta0
        return normalizeQuaternion(
            Quaternion(
                w = s0 * prev.w + s1 * target.w,
                x = s0 * prev.x + s1 * target.x,
                y = s0 * prev.y + s1 * target.y,
                z = s0 * prev.z + s1 * target.z
            )
        )
    }

    private fun rotZClockwise(deg: Double): FloatArray {
        val rad = deg * DEG2RAD
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return floatArrayOf(
            c, s, 0f,
            -s, c, 0f,
            0f, 0f, 1f
        )
    }

    private fun rotXCameraPitch(deg: Double): FloatArray {
        val rad = deg * DEG2RAD
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        return floatArrayOf(
            1f, 0f, 0f,
            0f, c, -s,
            0f, s, c
        )
    }

    fun rotationMatrixMagToTrueEnu(
        rScreenToMagEnu: FloatArray,
        magneticDeclinationDeg: Double
    ): FloatArray {
        return multiply3x3(rotZClockwise(magneticDeclinationDeg), rScreenToMagEnu)
    }

    /**
     * Computes a 3x3 correction matrix mapping rawBackRayTrueEnu to zenith (0, 0, +1)
     * using Rodrigues' rotation formula. Returns null if tilt exceeds maxTiltFromZenithDeg.
     */
    fun computeZenithCorrectionMatrix(
        rawBackRayTrueEnu: Vec3,
        maxTiltFromZenithDeg: Double = 25.0
    ): List<Float>? {
        val u = normalize(rawBackRayTrueEnu)
        val cosTheta = u.z.toDouble().coerceIn(-1.0, 1.0)
        val angleDeg = acos(cosTheta) * RAD2DEG
        if (angleDeg > maxTiltFromZenithDeg) return null
        if (angleDeg < 0.05) return IDENTITY_3X3_LIST

        // k = u x (0, 0, 1) = (u.y, -u.x, 0)
        val axisLen = hypot(u.x.toDouble(), u.y.toDouble())
        if (axisLen < 1e-6) return IDENTITY_3X3_LIST
        val kx = (u.y / axisLen).toFloat()
        val ky = (-u.x / axisLen).toFloat()
        val sinTheta = sqrt(max(0.0, 1.0 - cosTheta * cosTheta)).toFloat()
        val oneMinusCos = (1.0 - cosTheta).toFloat()

        // C = I + sin(theta)*K + (1 - cos(theta))*K^2 for kz = 0
        val c00 = 1f - oneMinusCos * ky * ky
        val c01 = oneMinusCos * kx * ky
        val c02 = sinTheta * ky

        val c10 = oneMinusCos * kx * ky
        val c11 = 1f - oneMinusCos * kx * kx
        val c12 = -sinTheta * kx

        val c20 = -sinTheta * ky
        val c21 = sinTheta * kx
        val c22 = 1f - oneMinusCos * (kx * kx + ky * ky)

        return listOf(c00, c01, c02, c10, c11, c12, c20, c21, c22)
    }

    fun applyCalibration(
        rScreenToTrueRaw: FloatArray,
        calibration: ArCalibrationState
    ): FloatArray {
        val r1 = multiply3x3(calibration.zenithMatrixArray(), rScreenToTrueRaw)
        val r2 = if (abs(calibration.azimuthOffsetDeg) > 1e-4) {
            multiply3x3(rotZClockwise(calibration.azimuthOffsetDeg), r1)
        } else {
            r1
        }
        return if (abs(calibration.altitudeOffsetDeg) > 1e-4) {
            multiply3x3(r2, rotXCameraPitch(calibration.altitudeOffsetDeg))
        } else {
            r2
        }
    }

    /**
     * Builds an upright zero-roll 3x3 rotation matrix (screen -> ENU) for manual simulation mode.
     */
    fun buildManualRotationMatrix(azimuthDeg: Double, altitudeDeg: Double): FloatArray {
        val forward = anglesToEnuVector(azimuthDeg, altitudeDeg)
        val backZ = Vec3(-forward.x, -forward.y, -forward.z)
        val right = if (abs(altitudeDeg) > 89.5) {
            val az = azimuthDeg * DEG2RAD
            Vec3(cos(az).toFloat(), (-sin(az)).toFloat(), 0f)
        } else {
            // forward x up = (f.y, -f.x, 0)
            normalize(Vec3(forward.y, -forward.x, 0f))
        }
        // up = backZ x right
        val up = normalize(
            Vec3(
                x = backZ.y * right.z - backZ.z * right.y,
                y = backZ.z * right.x - backZ.x * right.z,
                z = backZ.x * right.y - backZ.y * right.x
            )
        )
        return floatArrayOf(
            right.x, up.x, backZ.x,
            right.y, up.y, backZ.y,
            right.z, up.z, backZ.z
        )
    }

    fun computeRollDeg(rScreenToTrueEnu: FloatArray): Double {
        require(rScreenToTrueEnu.size >= 9) { "Rotation matrix must have at least 9 elements" }
        return atan2(rScreenToTrueEnu[6].toDouble(), rScreenToTrueEnu[7].toDouble()) * RAD2DEG
    }

    /**
     * Computes effective horizontal & vertical FOV matching PreviewView.ScaleType.FILL_CENTER.
     */
    fun computeEffectiveCameraFov(
        sensorWidthMm: Float,
        sensorHeightMm: Float,
        focalLengthMm: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ): CameraFov {
        val validViewport = viewportWidthPx > 0 && viewportHeightPx > 0
        val aspect = if (validViewport) viewportWidthPx.toDouble() / viewportHeightPx.toDouble() else 9.0 / 16.0
        if (sensorWidthMm <= 0f || sensorHeightMm <= 0f || focalLengthMm <= 0f || !validViewport) {
            val vFov = 60.0
            val hFov = (2.0 * atan(tan(vFov * 0.5 * DEG2RAD) * aspect) * RAD2DEG).coerceIn(20.0, 120.0)
            return CameraFov(horizontalDeg = hFov, verticalDeg = vFov)
        }

        val sensorLong = max(sensorWidthMm, sensorHeightMm).toDouble()
        val sensorShort = min(sensorWidthMm, sensorHeightMm).toDouble()
        val isPortrait = viewportHeightPx >= viewportWidthPx
        val vpRatioLongOverShort = if (isPortrait) {
            viewportHeightPx.toDouble() / viewportWidthPx.toDouble()
        } else {
            viewportWidthPx.toDouble() / viewportHeightPx.toDouble()
        }

        val sensorRatio = sensorLong / sensorShort
        val (effLongMm, effShortMm) = if (vpRatioLongOverShort >= sensorRatio) {
            sensorLong to (sensorLong / vpRatioLongOverShort)
        } else {
            (sensorShort * vpRatioLongOverShort) to sensorShort
        }

        val fovLong = (2.0 * atan(effLongMm / (2.0 * focalLengthMm)) * RAD2DEG).coerceIn(20.0, 120.0)
        val fovShort = (2.0 * atan(effShortMm / (2.0 * focalLengthMm)) * RAD2DEG).coerceIn(20.0, 120.0)
        return if (isPortrait) {
            CameraFov(horizontalDeg = fovShort, verticalDeg = fovLong)
        } else {
            CameraFov(horizontalDeg = fovLong, verticalDeg = fovShort)
        }
    }

    /**
     * 3D pinhole perspective projection from world True ENU to AR screen pixel coordinates.
     */
    fun projectEnuToArScreen(
        rScreenToTrueEnu: FloatArray,
        targetEnu: Vec3,
        fov: CameraFov,
        viewportWidth: Float,
        viewportHeight: Float
    ): ArScreenProjection {
        val targetNorm = normalize(targetEnu)
        val vCam = multiplyTransposeMatVec(rScreenToTrueEnu, targetNorm)
        val backRay = rotationMatrixToBackRayEnu(rScreenToTrueEnu)
        val dot = (backRay.x * targetNorm.x + backRay.y * targetNorm.y + backRay.z * targetNorm.z)
            .toDouble()
            .coerceIn(-1.0, 1.0)
        val angularErrorDeg = acos(dot) * RAD2DEG

        val edgeRawX = vCam.x
        val edgeRawY = -vCam.y
        val edgeLen = hypot(edgeRawX.toDouble(), edgeRawY.toDouble()).toFloat()
        val (edgeDirX, edgeDirY) = if (edgeLen > 1e-4f) {
            (edgeRawX / edgeLen) to (edgeRawY / edgeLen)
        } else {
            1f to 0f
        }

        val depth = -vCam.z
        if (depth <= 0.05f) {
            return ArScreenProjection(
                screenX = viewportWidth * 0.5f + edgeDirX * viewportWidth,
                screenY = viewportHeight * 0.5f + edgeDirY * viewportHeight,
                isInView = false,
                isInFront = false,
                edgeDirX = edgeDirX,
                edgeDirY = edgeDirY,
                angularErrorDeg = angularErrorDeg
            )
        }

        val tanHalfH = tan(fov.horizontalDeg * 0.5 * DEG2RAD).coerceAtLeast(0.05)
        val tanHalfV = tan(fov.verticalDeg * 0.5 * DEG2RAD).coerceAtLeast(0.05)
        val ndcX = (vCam.x / depth) / tanHalfH
        val ndcY = (vCam.y / depth) / tanHalfV
        val screenX = ((0.5 + 0.5 * ndcX) * viewportWidth).toFloat()
        val screenY = ((0.5 - 0.5 * ndcY) * viewportHeight).toFloat()
        val isInView = abs(ndcX) <= 1.0 && abs(ndcY) <= 1.0

        return ArScreenProjection(
            screenX = screenX,
            screenY = screenY,
            isInView = isInView,
            isInFront = true,
            edgeDirX = edgeDirX,
            edgeDirY = edgeDirY,
            angularErrorDeg = angularErrorDeg
        )
    }
}
