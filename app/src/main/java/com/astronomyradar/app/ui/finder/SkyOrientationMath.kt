package com.astronomyradar.app.ui.finder

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

object SkyOrientationMath {
    private const val DEG2RAD = PI / 180.0
    private const val RAD2DEG = 180.0 / PI

    data class Vec3(val x: Float, val y: Float, val z: Float)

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
}
