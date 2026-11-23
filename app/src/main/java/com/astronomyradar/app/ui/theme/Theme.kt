package com.astronomyradar.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private val AstronomyDarkColorScheme = darkColorScheme(
    primary = StarGold,
    onPrimary = DeepSpaceBg,
    secondary = AuroraCyan,
    onSecondary = DeepSpaceBg,
    tertiary = EmeraldOk,
    error = AlertCoral,
    background = DeepSpaceBg,
    onBackground = TextPrimary,
    surface = NebulaSurface,
    onSurface = TextPrimary,
    surfaceVariant = NebulaSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = StarlightBorder
)

private val NightVisionColorScheme = darkColorScheme(
    primary = NightVisionRadarPalette.starGold,
    onPrimary = NightVisionRadarPalette.background,
    secondary = NightVisionRadarPalette.auroraCyan,
    onSecondary = NightVisionRadarPalette.background,
    tertiary = NightVisionRadarPalette.emeraldOk,
    error = NightVisionRadarPalette.alertCoral,
    background = NightVisionRadarPalette.background,
    onBackground = NightVisionRadarPalette.textPrimary,
    surface = NightVisionRadarPalette.surface,
    onSurface = NightVisionRadarPalette.textPrimary,
    surfaceVariant = NightVisionRadarPalette.surfaceElevated,
    onSurfaceVariant = NightVisionRadarPalette.textSecondary,
    outline = NightVisionRadarPalette.border
)

@Composable
fun AstronomyRadarTheme(
    nightVisionEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (nightVisionEnabled) NightVisionRadarPalette else DefaultRadarPalette
    val colorScheme = if (nightVisionEnabled) NightVisionColorScheme else AstronomyDarkColorScheme
    CompositionLocalProvider(LocalRadarPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
