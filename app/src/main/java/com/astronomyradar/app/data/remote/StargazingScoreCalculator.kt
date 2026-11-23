package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.HourlySkySlot
import kotlin.math.roundToInt

/**
 * Computes hourly stargazing quality scores (0-100) from cloud cover, humidity,
 * atmospheric visibility, solar altitude (astronomical darkness), and moonlight interference.
 */
object StargazingScoreCalculator {

    fun computeHourlyScore(
        cloudCoverPercent: Int,
        humidityPercent: Int?,
        visibilityKm: Double?,
        sunAltitudeDeg: Double,
        moonAltitudeDeg: Double,
        moonIlluminationPercent: Int
    ): Int {
        // 1. Cloud cover (0..60 points): primary determinant
        val cloudClamped = cloudCoverPercent.coerceIn(0, 100)
        val cloudScore = ((100 - cloudClamped) / 100.0) * 60.0

        // 2. Darkness / twilight (0..15 points)
        val darkScore = when {
            sunAltitudeDeg <= -18.0 -> 15.0 // Astronomical night
            sunAltitudeDeg <= -12.0 -> 11.0 // Nautical twilight
            sunAltitudeDeg <= -6.0 -> 6.0   // Civil twilight
            else -> 0.0                     // Daylight
        }

        // 3. Moonlight interference (0..15 points)
        val moonPenalty = if (moonAltitudeDeg > 0.0) {
            val altFactor = (moonAltitudeDeg / 45.0).coerceIn(0.2, 1.0)
            (moonIlluminationPercent.coerceIn(0, 100) / 100.0) * altFactor * 15.0
        } else {
            0.0
        }
        val moonScore = 15.0 - moonPenalty

        // 4. Transparency: humidity & visibility (0..10 points)
        val humidityScore = if (humidityPercent != null) {
            val h = humidityPercent.coerceIn(30, 100)
            ((100 - h) / 70.0) * 5.0
        } else {
            3.0
        }
        val visibilityScore = if (visibilityKm != null) {
            (visibilityKm.coerceIn(0.0, 24.0) / 24.0) * 5.0
        } else {
            3.0
        }

        return (cloudScore + darkScore + moonScore + humidityScore + visibilityScore)
            .roundToInt()
            .coerceIn(0, 100)
    }

    fun scoreLabel(score: Int): String = when {
        score >= 80 -> "極佳"
        score >= 60 -> "良好"
        score >= 40 -> "普通"
        else -> "不佳"
    }

    /**
     * Finds the best contiguous observation window during astronomical/nautical darkness.
     */
    fun findBestWindow(slots: List<HourlySkySlot>): String {
        val darkSlots = slots.filter { it.isAstronomicalNight || it.score >= 50 }
        val candidates = darkSlots.ifEmpty { slots }
        if (candidates.isEmpty()) return "無資料"

        // Find best contiguous 2-4 hour block using average score, or peak hour if short
        var bestIdx = 0
        var bestScore = -1
        for (i in candidates.indices) {
            if (candidates[i].score > bestScore) {
                bestScore = candidates[i].score
                bestIdx = i
            }
        }

        if (bestScore < 35) {
            return "今晚雲層或天候較差（最高 ${bestScore} 分）"
        }

        val threshold = (bestScore - 10).coerceAtLeast(50)
        var startIdx = bestIdx
        var endIdx = bestIdx
        while (startIdx > 0 && candidates[startIdx - 1].score >= threshold) {
            startIdx--
        }
        while (endIdx < candidates.lastIndex && candidates[endIdx + 1].score >= threshold) {
            endIdx++
        }

        val startHour = candidates[startIdx].hourText
        val endHour = nextHourText(candidates[endIdx].hourText)
        val avg = candidates.subList(startIdx, endIdx + 1).map { it.score }.average().roundToInt()
        return "$startHour–$endHour（評分 $avg）"
    }

    private fun nextHourText(hourText: String): String {
        val h = hourText.substringBefore(":").toIntOrNull() ?: return hourText
        val next = (h + 1) % 24
        return "%02d:00".format(next)
    }
}
