package com.astronomyradar.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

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

@Composable
fun AstronomyRadarTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AstronomyDarkColorScheme,
        content = content
    )
}
