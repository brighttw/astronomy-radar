package com.astronomyradar.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

val DeepSpaceBg = Color(0xFF090E1A)
val NebulaSurface = Color(0xFF131B2E)
val NebulaSurfaceElevated = Color(0xFF1A253F)
val StarlightBorder = Color(0xFF22304D)
val StarGold = Color(0xFFF5C451)
val AuroraCyan = Color(0xFF4DD0E1)
val AlertCoral = Color(0xFFFF6B6B)
val EmeraldOk = Color(0xFF4ADE80)
val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

@Immutable
data class RadarPalette(
    val isNightVision: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val starGold: Color,
    val auroraCyan: Color,
    val alertCoral: Color,
    val emeraldOk: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

val DefaultRadarPalette = RadarPalette(
    isNightVision = false,
    background = DeepSpaceBg,
    surface = NebulaSurface,
    surfaceElevated = NebulaSurfaceElevated,
    border = StarlightBorder,
    starGold = StarGold,
    auroraCyan = AuroraCyan,
    alertCoral = AlertCoral,
    emeraldOk = EmeraldOk,
    textPrimary = TextPrimary,
    textSecondary = TextSecondary
)

val NightVisionRadarPalette = RadarPalette(
    isNightVision = true,
    background = Color(0xFF000000),
    surface = Color(0xFF0D0202),
    surfaceElevated = Color(0xFF180505),
    border = Color(0xFF3D0A0A),
    starGold = Color(0xFFFF3B30),
    auroraCyan = Color(0xFFCC2929),
    alertCoral = Color(0xFFFF5252),
    emeraldOk = Color(0xFFB82525),
    textPrimary = Color(0xFFE5484D),
    textSecondary = Color(0xFF992B2E)
)

val LocalRadarPalette = staticCompositionLocalOf { DefaultRadarPalette }

/**
 * Red-channel low-luminance color filter for preserving dark adaptation on APOD & news images.
 */
fun nightVisionImageColorFilter(): ColorFilter {
    val matrix = ColorMatrix(
        floatArrayOf(
            0.25f, 0.45f, 0.08f, 0f, 0f,
            0.00f, 0.02f, 0.00f, 0f, 0f,
            0.00f, 0.00f, 0.02f, 0f, 0f,
            0.00f, 0.00f, 0.00f, 1f, 0f
        )
    )
    return ColorFilter.colorMatrix(matrix)
}
