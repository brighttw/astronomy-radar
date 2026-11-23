package com.astronomyradar.app.data.remote

import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonTimes
import org.shredzone.commons.suncalc.SunTimes
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

data class SunMoonSummary(
    val sunriseText: String,
    val sunsetText: String,
    val astronomicalTwilightEndText: String,
    val moonPhaseName: String,
    val moonIlluminationPercent: Int,
    val moonriseText: String,
    val moonsetText: String
)

object LocalAstronomyCalculator {
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun computeSunMoon(
        date: LocalDate,
        latitude: Double,
        longitude: Double,
        zoneId: ZoneId = ZoneId.of("Asia/Taipei")
    ): SunMoonSummary {
        val sunTimes = SunTimes.compute()
            .on(date)
            .at(latitude, longitude)
            .timezone(zoneId)
            .execute()

        val astroTwilight = SunTimes.compute()
            .on(date)
            .at(latitude, longitude)
            .timezone(zoneId)
            .twilight(SunTimes.Twilight.ASTRONOMICAL)
            .execute()

        val moonTimes = MoonTimes.compute()
            .on(date)
            .at(latitude, longitude)
            .timezone(zoneId)
            .execute()

        val noon = ZonedDateTime.of(date, java.time.LocalTime.NOON, zoneId)
        val moonIllum = MoonIllumination.compute()
            .on(noon)
            .execute()

        val phasePercent = (moonIllum.fraction * 100.0).roundToInt().coerceIn(0, 100)
        val phaseName = moonPhaseLabel(moonIllum.phase)

        return SunMoonSummary(
            sunriseText = sunTimes.rise?.format(timeFmt) ?: "--:--",
            sunsetText = sunTimes.set?.format(timeFmt) ?: "--:--",
            astronomicalTwilightEndText = astroTwilight.set?.format(timeFmt) ?: "--:--",
            moonPhaseName = phaseName,
            moonIlluminationPercent = phasePercent,
            moonriseText = moonTimes.rise?.format(timeFmt) ?: "今日無月出",
            moonsetText = moonTimes.set?.format(timeFmt) ?: "今日無月落"
        )
    }

    /**
     * commons-suncalc phase angle: -180..180 where 0 = Full Moon, -180/180 = New Moon, -90 = First Quarter, 90 = Last Quarter.
     */
    internal fun moonPhaseLabel(phaseAngleDeg: Double): String {
        val normalized = ((phaseAngleDeg + 180.0) % 360.0 + 360.0) % 360.0
        // 0 = New Moon, 90 = First Quarter, 180 = Full Moon, 270 = Last Quarter
        return when {
            normalized < 15.0 || normalized >= 345.0 -> "新月（朔）"
            normalized < 75.0 -> "眉月（蛾眉月）"
            normalized < 105.0 -> "上弦月"
            normalized < 165.0 -> "盈凸月"
            normalized < 195.0 -> "滿月（望）"
            normalized < 255.0 -> "虧凸月"
            normalized < 285.0 -> "下弦月"
            else -> "殘月"
        }
    }
}
