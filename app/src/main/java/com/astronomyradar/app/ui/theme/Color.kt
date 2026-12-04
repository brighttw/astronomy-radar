package com.astronomyradar.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix

// Dark-First 深空觀測模式（預設主題）
val DeepSpaceBg = Color(0xFF090D16)
val NebulaSurface = Color(0xFF131B2E)
val NebulaSurfaceElevated = Color(0xFF1B2640)
val StarlightBorder = Color(0xFF24324D)
val StarlightBorderStrong = Color(0xFF33476B)

val NebulaCyan = Color(0xFF38BDF8)
val OnNebulaCyan = Color(0xFF041E2B)
val NebulaCyanContainer = Color(0xFF0C2D42)
val OnNebulaCyanContainer = Color(0xFFBAE6FD)

val AmberAlert = Color(0xFFF59E0B)
val OnAmberAlert = Color(0xFF1F1300)
val AmberAlertContainer = Color(0xFF332206)
val OnAmberAlertContainer = Color(0xFFFDE68A)

val EmeraldOptimal = Color(0xFF34D399)
val EmeraldOptimalContainer = Color(0xFF062E22)
val OnEmeraldOptimalContainer = Color(0xFFA7F3D0)

val AlertCoral = Color(0xFFF87171)
val AlertCoralContainer = Color(0xFF3B1219)
val OnAlertCoralContainer = Color(0xFFFECACA)

val TextPrimaryDark = Color(0xFFF1F5F9)
val TextSecondaryDark = Color(0xFF94A3B8)
val TextMutedDark = Color(0xFF64748B)

// 高對比淺色模式（High-Contrast Light Mode）
val DaylightBg = Color(0xFFF1F5F9)
val DaylightSurface = Color(0xFFFFFFFF)
val DaylightSurfaceElevated = Color(0xFFE2E8F0)
val DaylightBorder = Color(0xFFCBD5E1)
val DaylightBorderStrong = Color(0xFF94A3B8)

val NebulaCyanLight = Color(0xFF0369A1)
val OnNebulaCyanLight = Color(0xFFFFFFFF)
val NebulaCyanContainerLight = Color(0xFFE0F2FE)
val OnNebulaCyanContainerLight = Color(0xFF075985)

val AmberAlertLight = Color(0xFFB45309)
val OnAmberAlertLight = Color(0xFFFFFFFF)
val AmberAlertContainerLight = Color(0xFFFEF3C7)
val OnAmberAlertContainerLight = Color(0xFF92400E)

val EmeraldOptimalLight = Color(0xFF047857)
val EmeraldOptimalContainerLight = Color(0xFFD1FAE5)
val OnEmeraldOptimalContainerLight = Color(0xFF065F46)

val AlertCoralLight = Color(0xFFDC2626)
val AlertCoralContainerLight = Color(0xFFFEE2E2)
val OnAlertCoralContainerLight = Color(0xFF991B1B)

val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF334155)
val TextMutedLight = Color(0xFF475569)

// 紅光夜視模式（Night Vision）
val NightVisionBg = Color(0xFF000000)
val NightVisionSurface = Color(0xFF0D0202)
val NightVisionSurfaceElevated = Color(0xFF180505)
val NightVisionBorder = Color(0xFF3D0A0A)
val NightVisionBorderStrong = Color(0xFF661414)
val NightVisionPrimary = Color(0xFFCC2929)
val NightVisionAlert = Color(0xFFFF3B30)
val NightVisionTextPrimary = Color(0xFFE5484D)
val NightVisionTextSecondary = Color(0xFF992B2E)

@Immutable
data class RadarExtendedColors(
    val border: Color,
    val borderStrong: Color,
    val surfaceElevated: Color,
    val liveAccent: Color,
    val liveContainer: Color,
    val onLiveContainer: Color,
    val infoAccent: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val optimalStatus: Color,
    val optimalContainer: Color,
    val onOptimalContainer: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val textMuted: Color,
    val isDark: Boolean,
    val isNightVision: Boolean,
    val arBackdropScrim: Color,
    val arHudOverlayBg: Color,
    val arHorizonLine: Color,
    val arSecondaryStar: Color
)

val DarkRadarExtendedColors = RadarExtendedColors(
    border = StarlightBorder,
    borderStrong = StarlightBorderStrong,
    surfaceElevated = NebulaSurfaceElevated,
    liveAccent = AmberAlert,
    liveContainer = AmberAlertContainer,
    onLiveContainer = AmberAlert,
    infoAccent = NebulaCyan,
    infoContainer = NebulaCyanContainer,
    onInfoContainer = NebulaCyan,
    optimalStatus = EmeraldOptimal,
    optimalContainer = EmeraldOptimalContainer,
    onOptimalContainer = EmeraldOptimal,
    errorContainer = AlertCoralContainer,
    onErrorContainer = OnAlertCoralContainer,
    textMuted = TextMutedDark,
    isDark = true,
    isNightVision = false,
    arBackdropScrim = DeepSpaceBg,
    arHudOverlayBg = DeepSpaceBg,
    arHorizonLine = NebulaCyan,
    arSecondaryStar = TextPrimaryDark
)

val LightRadarExtendedColors = RadarExtendedColors(
    border = DaylightBorder,
    borderStrong = DaylightBorderStrong,
    surfaceElevated = DaylightSurfaceElevated,
    liveAccent = AmberAlertLight,
    liveContainer = AmberAlertContainerLight,
    onLiveContainer = OnAmberAlertContainerLight,
    infoAccent = NebulaCyanLight,
    infoContainer = NebulaCyanContainerLight,
    onInfoContainer = OnNebulaCyanContainerLight,
    optimalStatus = EmeraldOptimalLight,
    optimalContainer = EmeraldOptimalContainerLight,
    onOptimalContainer = OnEmeraldOptimalContainerLight,
    errorContainer = AlertCoralContainerLight,
    onErrorContainer = OnAlertCoralContainerLight,
    textMuted = TextMutedLight,
    isDark = false,
    isNightVision = false,
    arBackdropScrim = DeepSpaceBg,
    arHudOverlayBg = DeepSpaceBg,
    arHorizonLine = NebulaCyan,
    arSecondaryStar = TextPrimaryDark
)

val NightVisionExtendedColors = RadarExtendedColors(
    border = NightVisionBorder,
    borderStrong = NightVisionBorderStrong,
    surfaceElevated = NightVisionSurfaceElevated,
    liveAccent = NightVisionAlert,
    liveContainer = Color(0xFF260606),
    onLiveContainer = NightVisionAlert,
    infoAccent = NightVisionPrimary,
    infoContainer = Color(0xFF1F0505),
    onInfoContainer = NightVisionTextPrimary,
    optimalStatus = Color(0xFFB82525),
    optimalContainer = Color(0xFF1A0404),
    onOptimalContainer = NightVisionTextPrimary,
    errorContainer = Color(0xFF2E0808),
    onErrorContainer = Color(0xFFFF6B6B),
    textMuted = NightVisionTextSecondary,
    isDark = true,
    isNightVision = true,
    arBackdropScrim = Color(0xFF1A0000),
    arHudOverlayBg = NightVisionSurface,
    arHorizonLine = NightVisionPrimary,
    arSecondaryStar = NightVisionTextPrimary
)

val LocalRadarExtendedColors = staticCompositionLocalOf { DarkRadarExtendedColors }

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
