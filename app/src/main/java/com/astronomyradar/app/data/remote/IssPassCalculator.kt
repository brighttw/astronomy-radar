package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.IssPass
import org.shredzone.commons.suncalc.SunPosition
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Lightweight on-device TLE orbital propagator (Kepler + J2 secular precession)
 * to predict visible ISS passes over the observer's coordinates within the next 24 hours.
 */
object IssPassCalculator {

    private const val MU_EARTH = 398600.4418 // km^3 / s^2
    private const val R_EARTH = 6378.137     // km
    private const val J2 = 1.08262668e-3
    private const val DEG2RAD = PI / 180.0
    private const val RAD2DEG = 180.0 / PI

    private val timeFmt = DateTimeFormatter.ofPattern("MM/dd HH:mm")

    data class TleElements(
        val epochInstant: Instant,
        val inclinationRad: Double,
        val raanRad: Double,
        val eccentricity: Double,
        val argPerigeeRad: Double,
        val meanAnomalyRad: Double,
        val meanMotionRevPerDay: Double
    )

    fun parseTle(line1: String, line2: String): TleElements? {
        if (line1.length < 68 || line2.length < 68) return null
        return runCatching {
            val epochYearTwoDigit = line1.substring(18, 20).trim().toInt()
            val epochYear = if (epochYearTwoDigit >= 57) 1900 + epochYearTwoDigit else 2000 + epochYearTwoDigit
            val epochDay = line1.substring(20, 32).trim().toDouble()

            val jan1 = ZonedDateTime.of(epochYear, 1, 1, 0, 0, 0, 0, ZoneId.of("UTC")).toInstant()
            val epochInstant = jan1.plusMillis(((epochDay - 1.0) * 86400.0 * 1000.0).toLong())

            val inclinationDeg = line2.substring(8, 16).trim().toDouble()
            val raanDeg = line2.substring(17, 25).trim().toDouble()
            val ecc = ("0." + line2.substring(26, 33).trim()).toDouble()
            val argPerigeeDeg = line2.substring(34, 42).trim().toDouble()
            val meanAnomalyDeg = line2.substring(43, 51).trim().toDouble()
            val meanMotion = line2.substring(52, 63).trim().toDouble()

            TleElements(
                epochInstant = epochInstant,
                inclinationRad = inclinationDeg * DEG2RAD,
                raanRad = raanDeg * DEG2RAD,
                eccentricity = ecc,
                argPerigeeRad = argPerigeeDeg * DEG2RAD,
                meanAnomalyRad = meanAnomalyDeg * DEG2RAD,
                meanMotionRevPerDay = meanMotion
            )
        }.getOrNull()
    }

    data class SatelliteLookAngle(
        val altitudeDeg: Double,
        val azimuthDeg: Double,
        val directionText: String,
        val isSunlit: Boolean
    )

    fun computeCurrentPosition(
        line1: String,
        line2: String,
        time: Instant = Instant.now(),
        latitude: Double,
        longitude: Double
    ): SatelliteLookAngle? {
        val tle = parseTle(line1, line2) ?: return null
        val (elDeg, azDeg, satPosKm) = computeLookAngles(tle, time, latitude, longitude)
        return SatelliteLookAngle(
            altitudeDeg = elDeg,
            azimuthDeg = azDeg,
            directionText = azimuthToDirection(azDeg),
            isSunlit = isSatelliteSunlit(satPosKm, time)
        )
    }

    fun predictVisiblePasses(
        line1: String,
        line2: String,
        latitude: Double,
        longitude: Double,
        startTime: Instant = Instant.now(),
        hoursAhead: Long = 24,
        zoneId: ZoneId = ZoneId.of("Asia/Taipei"),
        requireDarkSky: Boolean = true
    ): List<IssPass> {
        val tle = parseTle(line1, line2) ?: return emptyList()
        val stepSeconds = 30L
        val totalSteps = (hoursAhead * 3600L) / stepSeconds

        val passes = mutableListOf<IssPass>()
        var inPass = false
        var passStart: Instant? = null
        var maxEl = 0.0
        var startAz = 0.0
        var lastAz = 0.0
        var passHasDarkSky = false

        for (i in 0..totalSteps) {
            val t = startTime.plusSeconds(i * stepSeconds)
            val (elDeg, azDeg, satPosKm) = computeLookAngles(tle, t, latitude, longitude)
            if (elDeg >= 10.0) {
                val sunAlt = SunPosition.compute().on(t).at(latitude, longitude).execute().altitude
                val isTwilightOrNight = sunAlt < -4.0
                val isLit = isSatelliteSunlit(satPosKm, t)
                if (!inPass) {
                    inPass = true
                    passStart = t
                    maxEl = elDeg
                    startAz = azDeg
                    lastAz = azDeg
                    passHasDarkSky = isTwilightOrNight && isLit
                } else {
                    if (elDeg > maxEl) maxEl = elDeg
                    lastAz = azDeg
                    if (isTwilightOrNight && isLit) passHasDarkSky = true
                }
            } else if (inPass) {
                inPass = false
                val start = passStart!!
                val durationMin = ((t.epochSecond - start.epochSecond) / 60.0).roundToInt().coerceAtLeast(1)
                if (!requireDarkSky || passHasDarkSky) {
                    passes.add(
                        IssPass(
                            startTimeText = timeFmt.format(start.atZone(zoneId)),
                            durationMinutes = durationMin,
                            maxElevationDeg = maxEl.roundToInt(),
                            startDirection = azimuthToDirection(startAz),
                            endDirection = azimuthToDirection(lastAz),
                            startEpochMillis = start.toEpochMilli()
                        )
                    )
                }
            }
        }
        return passes.take(4)
    }

    private fun computeLookAngles(
        tle: TleElements,
        time: Instant,
        obsLatDeg: Double,
        obsLonDeg: Double
    ): Triple<Double, Double, DoubleArray> {
        val dtSeconds = (time.epochSecond - tle.epochInstant.epochSecond) +
            (time.nano - tle.epochInstant.nano) / 1e9

        val n0 = tle.meanMotionRevPerDay * 2.0 * PI / 86400.0
        val a = (MU_EARTH / (n0 * n0)).pow(1.0 / 3.0)
        val p = a * (1.0 - tle.eccentricity * tle.eccentricity)

        val j2Factor = 1.5 * J2 * (R_EARTH / p).pow(2) * n0
        val raanDot = -j2Factor * cos(tle.inclinationRad)
        val argPDot = j2Factor * (2.0 - 2.5 * sin(tle.inclinationRad).pow(2))

        val raan = tle.raanRad + raanDot * dtSeconds
        val argP = tle.argPerigeeRad + argPDot * dtSeconds
        val meanAnomaly = (tle.meanAnomalyRad + n0 * dtSeconds) % (2.0 * PI)

        var E = meanAnomaly
        repeat(5) {
            E = E - (E - tle.eccentricity * sin(E) - meanAnomaly) / (1.0 - tle.eccentricity * cos(E))
        }

        val sinV = sqrt(1.0 - tle.eccentricity * tle.eccentricity) * sin(E) / (1.0 - tle.eccentricity * cos(E))
        val cosV = (cos(E) - tle.eccentricity) / (1.0 - tle.eccentricity * cos(E))
        val v = atan2(sinV, cosV)
        val r = a * (1.0 - tle.eccentricity * cos(E))
        val u = argP + v

        val xEci = r * (cos(raan) * cos(u) - sin(raan) * sin(u) * cos(tle.inclinationRad))
        val yEci = r * (sin(raan) * cos(u) + cos(raan) * sin(u) * cos(tle.inclinationRad))
        val zEci = r * (sin(u) * sin(tle.inclinationRad))

        val gmst = computeGmstRad(time)
        val cosG = cos(gmst)
        val sinG = sin(gmst)
        val xEcef = cosG * xEci + sinG * yEci
        val yEcef = -sinG * xEci + cosG * yEci
        val zEcef = zEci

        val lat = obsLatDeg * DEG2RAD
        val lon = obsLonDeg * DEG2RAD
        val obsX = R_EARTH * cos(lat) * cos(lon)
        val obsY = R_EARTH * cos(lat) * sin(lon)
        val obsZ = R_EARTH * sin(lat)

        val dx = xEcef - obsX
        val dy = yEcef - obsY
        val dz = zEcef - obsZ

        val sinLat = sin(lat)
        val cosLat = cos(lat)
        val sinLon = sin(lon)
        val cosLon = cos(lon)

        val south = sinLat * cosLon * dx + sinLat * sinLon * dy - cosLat * dz
        val east = -sinLon * dx + cosLon * dy
        val up = cosLat * cosLon * dx + cosLat * sinLon * dy + sinLat * dz

        val range = sqrt(south * south + east * east + up * up)
        val elRad = asin((up / range).coerceIn(-1.0, 1.0))
        val azRad = (atan2(east, -south) + 2.0 * PI) % (2.0 * PI)

        return Triple(elRad * RAD2DEG, azRad * RAD2DEG, doubleArrayOf(xEci, yEci, zEci))
    }

    private fun isSatelliteSunlit(satEci: DoubleArray, time: Instant): Boolean {
        val daysSinceJ2000 = (time.epochSecond - 946728000L) / 86400.0
        val g = (357.529 + 0.98560028 * daysSinceJ2000) * DEG2RAD
        val q = 280.459 + 0.98564736 * daysSinceJ2000
        val l = (q + 1.915 * sin(g) + 0.020 * sin(2 * g)) * DEG2RAD
        val e = 23.439 * DEG2RAD

        val sunUnitX = cos(l)
        val sunUnitY = cos(e) * sin(l)
        val sunUnitZ = sin(e) * sin(l)

        val dot = satEci[0] * sunUnitX + satEci[1] * sunUnitY + satEci[2] * sunUnitZ
        if (dot > 0) return true
        val satNormSq = satEci[0] * satEci[0] + satEci[1] * satEci[1] + satEci[2] * satEci[2]
        val perpSq = abs(satNormSq - dot * dot)
        return perpSq > R_EARTH * R_EARTH
    }

    private fun computeGmstRad(time: Instant): Double {
        val jd = time.epochSecond / 86400.0 + 2440587.5
        val d = jd - 2451545.0
        val gmstDeg = (280.46061837 + 360.98564736629 * d) % 360.0
        return ((gmstDeg + 360.0) % 360.0) * DEG2RAD
    }

    private fun azimuthToDirection(azDeg: Double): String {
        val dirs = listOf("北", "東北", "東", "東南", "南", "西南", "西", "西北")
        val idx = (((azDeg + 22.5) % 360.0) / 45.0).toInt()
        return dirs[idx % dirs.size]
    }
}
