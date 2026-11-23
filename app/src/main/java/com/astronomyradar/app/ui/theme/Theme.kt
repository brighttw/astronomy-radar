package com.astronomyradar.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

private val AstronomyDarkColorScheme = darkColorScheme(
    primary = NebulaCyan,
    onPrimary = OnNebulaCyan,
    primaryContainer = NebulaCyanContainer,
    onPrimaryContainer = OnNebulaCyanContainer,
    secondary = AmberAlert,
    onSecondary = OnAmberAlert,
    secondaryContainer = AmberAlertContainer,
    onSecondaryContainer = OnAmberAlertContainer,
    tertiary = EmeraldOptimal,
    onTertiary = OnNebulaCyan,
    tertiaryContainer = EmeraldOptimalContainer,
    onTertiaryContainer = OnEmeraldOptimalContainer,
    error = AlertCoral,
    onError = DeepSpaceBg,
    errorContainer = AlertCoralContainer,
    onErrorContainer = OnAlertCoralContainer,
    background = DeepSpaceBg,
    onBackground = TextPrimaryDark,
    surface = NebulaSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NebulaSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = StarlightBorderStrong,
    outlineVariant = StarlightBorder
)

private val AstronomyLightColorScheme = lightColorScheme(
    primary = NebulaCyanLight,
    onPrimary = OnNebulaCyanLight,
    primaryContainer = NebulaCyanContainerLight,
    onPrimaryContainer = OnNebulaCyanContainerLight,
    secondary = AmberAlertLight,
    onSecondary = OnAmberAlertLight,
    secondaryContainer = AmberAlertContainerLight,
    onSecondaryContainer = OnAmberAlertContainerLight,
    tertiary = EmeraldOptimalLight,
    onTertiary = OnNebulaCyanLight,
    tertiaryContainer = EmeraldOptimalContainerLight,
    onTertiaryContainer = OnEmeraldOptimalContainerLight,
    error = AlertCoralLight,
    onError = DaylightSurface,
    errorContainer = AlertCoralContainerLight,
    onErrorContainer = OnAlertCoralContainerLight,
    background = DaylightBg,
    onBackground = TextPrimaryLight,
    surface = DaylightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = DaylightSurfaceElevated,
    onSurfaceVariant = TextSecondaryLight,
    outline = DaylightBorderStrong,
    outlineVariant = DaylightBorder
)

private val NightVisionColorScheme = darkColorScheme(
    primary = NightVisionPrimary,
    onPrimary = NightVisionBg,
    primaryContainer = NightVisionExtendedColors.infoContainer,
    onPrimaryContainer = NightVisionTextPrimary,
    secondary = NightVisionAlert,
    onSecondary = NightVisionBg,
    secondaryContainer = NightVisionExtendedColors.liveContainer,
    onSecondaryContainer = NightVisionAlert,
    tertiary = NightVisionExtendedColors.optimalStatus,
    error = NightVisionAlert,
    background = NightVisionBg,
    onBackground = NightVisionTextPrimary,
    surface = NightVisionSurface,
    onSurface = NightVisionTextPrimary,
    surfaceVariant = NightVisionSurfaceElevated,
    onSurfaceVariant = NightVisionTextSecondary,
    outline = NightVisionBorderStrong,
    outlineVariant = NightVisionBorder
)

object RadarTheme {
    val extendedColors: RadarExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRadarExtendedColors.current
}

@Composable
fun AstronomyRadarTheme(
    darkTheme: Boolean = true,
    nightVisionEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val extendedColors = when {
        nightVisionEnabled -> NightVisionExtendedColors
        darkTheme -> DarkRadarExtendedColors
        else -> LightRadarExtendedColors
    }
    val colorScheme = when {
        nightVisionEnabled -> NightVisionColorScheme
        darkTheme -> AstronomyDarkColorScheme
        else -> AstronomyLightColorScheme
    }

    CompositionLocalProvider(LocalRadarExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RadarTypography,
            shapes = RadarShapes,
            content = content
        )
    }
}
