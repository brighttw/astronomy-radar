package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.PlanetVisibility
import org.shredzone.commons.suncalc.SunPosition
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure on-device Keplerian ephemeris calculator (JPL J2000 elements)
 * for the five naked-eye planets: Mercury, Venus, Mars, Jupiter, and Saturn.
 */
object PlanetVisibilityCalculator {

    private const val DEG2RAD = PI / 180.0
    private const val RAD2DEG = 180.0 / PI
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    val PLANET_NAMES_ZH: List<String> = listOf("水星", "金星", "火星", "木星", "土星")

    private data class OrbitalElements(
        val nameZh: String,
        val symbol: String,
        val a0: Double, val aDot: Double,
        val e0: Double, val eDot: Double,
        val i0: Double, val iDot: Double,
        val l0: Double, val lDot: Double,
        val wBar0: Double, val wBarDot: Double,
        val omega0: Double, val omegaDot: Double,
        val h0: Double // Base absolute visual magnitude H(1,0)
    )

    // JPL Standish J2000 Keplerian elements & rates per Julian century (T)
    private val EARTH = OrbitalElements(
        nameZh = "地球", symbol = "⊕",
        a0 = 1.00000261, aDot = 0.00000562,
        e0 = 0.01671123, eDot = -0.00004392,
        i0 = -0.00001531, iDot = -0.01294668,
        l0 = 100.46457166, lDot = 35999.37244981,
        wBar0 = 102.93768193, wBarDot = 0.32327364,
        omega0 = 0.0, omegaDot = 0.0,
        h0 = 0.0
    )

    private val PLANETS = listOf(
        OrbitalElements(
            nameZh = "水星", symbol = "☿",
            a0 = 0.38709927, aDot = 0.00000037,
            e0 = 0.20563593, eDot = 0.00001906,
            i0 = 7.00497902, iDot = -0.00594749,
            l0 = 252.25032350, lDot = 149472.67411175,
            wBar0 = 77.45779628, wBarDot = 0.16047689,
            omega0 = 48.33076593, omegaDot = -0.12534081,
            h0 = -0.42
        ),
        OrbitalElements(
            nameZh = "金星", symbol = "♀",
            a0 = 0.72333566, aDot = 0.00000390,
            e0 = 0.00677672, eDot = -0.00004107,
            i0 = 3.39467605, iDot = -0.00078890,
            l0 = 181.97909950, lDot = 58517.81538729,
            wBar0 = 131.60246718, wBarDot = 0.00268329,
            omega0 = 76.67984255, omegaDot = -0.27769418,
            h0 = -4.40
        ),
        OrbitalElements(
            nameZh = "火星", symbol = "♂",
            a0 = 1.52371034, aDot = 0.00001847,
            e0 = 0.09339410, eDot = 0.00007882,
            i0 = 1.84969142, iDot = -0.00813131,
            l0 = -4.55343205, lDot = 19140.30268499,
            wBar0 = -23.94362959, wBarDot = 0.44441088,
            omega0 = 49.55953891, omegaDot = -0.29257343,
            h0 = -1.52
        ),
        OrbitalElements(
            nameZh = "木星", symbol = "♃",
            a0 = 5.20288700, aDot = -0.00011607,
            e0 = 0.04838624, eDot = -0.00013253,
            i0 = 1.30439695, iDot = -0.00183714,
            l0 = 34.39644051, lDot = 3034.74612775,
            wBar0 = 14.72847983, wBarDot = 0.21252668,
            omega0 = 100.47390909, omegaDot = 0.20469106,
            h0 = -9.40
        ),
        OrbitalElements(
            nameZh = "土星", symbol = "♄",
            a0 = 9.53667594, aDot = -0.00125060,
            e0 = 0.05386179, eDot = -0.00050991,
            i0 = 2.48599187, iDot = 0.00193609,
            l0 = 49.95424423, lDot = 1222.49362201,
            wBar0 = 92.59887831, wBarDot = -0.41897216,
            omega0 = 113.66242448, omegaDot = -0.28867794,
            h0 = -8.88
        )
    )

    data class HorizontalCoords(
        val altitudeDeg: Double,
        val azimuthDeg: Double,
        val approxMagnitude: Double
    )

    fun computeTonightPlanets(
        tonightDate: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId = ZoneId.of("Asia/Taipei")
    ): List<PlanetVisibility> {
        val windowStart = ZonedDateTime.of(tonightDate, LocalTime.of(18, 0), zoneId)
        val totalSteps = 44 // 18:00 to 05:00 next day in 15-minute steps

        return PLANETS.map { planet ->
            var firstVisible: ZonedDateTime? = null
            var lastVisible: ZonedDateTime? = null
            var maxAlt = -90.0
            var peakAz = 0.0
            var peakMag = 0.0

            for (step in 0..totalSteps) {
                val t = windowStart.plusMinutes(step * 15L)
                val instant = t.toInstant()
                val sunAlt = SunPosition.compute().on(instant).at(latitude, longitude).execute().altitude
                val coords = computeHorizontal(planet, instant, latitude, longitude)

                // Visible if sun is down (civil twilight or darker) and planet is >= 10 deg above horizon
                if (sunAlt <= -6.0 && coords.altitudeDeg >= 10.0) {
                    if (firstVisible == null) firstVisible = t
                    lastVisible = t
                    if (coords.altitudeDeg > maxAlt) {
                        maxAlt = coords.altitudeDeg
                        peakAz = coords.azimuthDeg
                        peakMag = coords.approxMagnitude
                    }
                }
            }

            val isVisible = firstVisible != null
            PlanetVisibility(
                nameZh = planet.nameZh,
                symbol = planet.symbol,
                isVisibleTonight = isVisible,
                riseTimeText = firstVisible?.format(timeFmt) ?: "--:--",
                setTimeText = lastVisible?.format(timeFmt) ?: "--:--",
                maxAltitudeDeg = if (isVisible) maxAlt.roundToInt() else 0,
                bestWindowText = if (isVisible) "${firstVisible!!.format(timeFmt)}–${lastVisible!!.format(timeFmt)}" else "今晚不可見",
                directionText = if (isVisible) azimuthToDirection(peakAz) else "-",
                magnitudeText = if (isVisible) "%+.1f 等".format(peakMag) else "-"
            )
        }
    }

    fun computeHorizontal(
        planetNameZh: String,
        instant: Instant,
        latitude: Double,
        longitude: Double
    ): HorizontalCoords? {
        val planet = PLANETS.firstOrNull { it.nameZh == planetNameZh } ?: return null
        return computeHorizontal(planet, instant, latitude, longitude)
    }

    private fun computeHorizontal(
        planet: OrbitalElements,
        instant: Instant,
        obsLatDeg: Double,
        obsLonDeg: Double
    ): HorizontalCoords {
        val jd = instant.epochSecond / 86400.0 + 2440587.5
        val tCenturies = (jd - 2451545.0) / 36525.0

        val earthPos = heliocentricEcliptic(EARTH, tCenturies)
        val planetPos = heliocentricEcliptic(planet, tCenturies)

        val dx = planetPos[0] - earthPos[0]
        val dy = planetPos[1] - earthPos[1]
        val dz = planetPos[2] - earthPos[2]

        val delta = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6)
        val rPlanet = sqrt(planetPos[0] * planetPos[0] + planetPos[1] * planetPos[1] + planetPos[2] * planetPos[2])
        val approxMag = planet.h0 + 5.0 * log10(rPlanet * delta) + 0.5

        // Obliquity of ecliptic J2000
        val eps = (23.43928 - 0.0130042 * tCenturies) * DEG2RAD
        val xEq = dx
        val yEq = dy * cos(eps) - dz * sin(eps)
        val zEq = dy * sin(eps) + dz * cos(eps)

        val raRad = (atan2(yEq, xEq) + 2.0 * PI) % (2.0 * PI)
        val decRad = asin((zEq / delta).coerceIn(-1.0, 1.0))

        // Local Sidereal Time
        val d = jd - 2451545.0
        val gmstDeg = ((280.46061837 + 360.98564736629 * d) % 360.0 + 360.0) % 360.0
        val lstRad = ((gmstDeg + obsLonDeg) % 360.0 + 360.0) % 360.0 * DEG2RAD

        val haRad = lstRad - raRad
        val latRad = obsLatDeg * DEG2RAD

        val sinAlt = sin(decRad) * sin(latRad) + cos(decRad) * cos(latRad) * cos(haRad)
        val altRad = asin(sinAlt.coerceIn(-1.0, 1.0))

        val yAz = -sin(haRad)
        val xAz = cos(latRad) * sin(decRad) / cos(decRad).coerceAtLeast(1e-6) - sin(latRad) * cos(haRad)
        // Standard azimuth from North through East
        val azRad = (atan2(
            -sin(haRad) * cos(decRad),
            cos(latRad) * sin(decRad) - sin(latRad) * cos(decRad) * cos(haRad)
        ) + 2.0 * PI) % (2.0 * PI)

        return HorizontalCoords(
            altitudeDeg = altRad * RAD2DEG,
            azimuthDeg = azRad * RAD2DEG,
            approxMagnitude = approxMag
        )
    }

    private fun heliocentricEcliptic(el: OrbitalElements, t: Double): DoubleArray {
        val a = el.a0 + el.aDot * t
        val e = el.e0 + el.eDot * t
        val i = (el.i0 + el.iDot * t) * DEG2RAD
        val l = (el.l0 + el.lDot * t)
        val wBar = (el.wBar0 + el.wBarDot * t)
        val omega = (el.omega0 + el.omegaDot * t) * DEG2RAD

        val w = (wBar - (el.omega0 + el.omegaDot * t)) * DEG2RAD
        val mDeg = ((l - wBar) % 360.0 + 360.0) % 360.0
        val m = mDeg * DEG2RAD

        // Solve Kepler's equation E - e*sin(E) = M
        var eccentricAnomaly = m + e * sin(m)
        repeat(6) {
            val deltaE = (eccentricAnomaly - e * sin(eccentricAnomaly) - m) / (1.0 - e * cos(eccentricAnomaly))
            eccentricAnomaly -= deltaE
        }

        val xv = a * (cos(eccentricAnomaly) - e)
        val yv = a * sqrt(1.0 - e * e) * sin(eccentricAnomaly)

        val xEcl = (cos(w) * cos(omega) - sin(w) * sin(omega) * cos(i)) * xv +
            (-sin(w) * cos(omega) - cos(w) * sin(omega) * cos(i)) * yv
        val yEcl = (cos(w) * sin(omega) + sin(w) * cos(omega) * cos(i)) * xv +
            (-sin(w) * sin(omega) + cos(w) * cos(omega) * cos(i)) * yv
        val zEcl = (sin(w) * sin(i)) * xv + (cos(w) * sin(i)) * yv

        return doubleArrayOf(xEcl, yEcl, zEcl)
    }

    fun azimuthToDirection(azDeg: Double): String {
        val dirs = listOf("北", "東北", "東", "東南", "南", "西南", "西", "西北")
        val idx = (((azDeg + 22.5) % 360.0) / 45.0).toInt()
        return dirs[idx % dirs.size]
    }
}
