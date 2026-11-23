package com.astronomyradar.app.ui.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.astronomyradar.app.data.model.SpaceNewsArticle
import com.astronomyradar.app.ui.theme.AstronomyRadarTheme
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.ui.theme.nightVisionImageColorFilter
import kotlinx.coroutines.delay
import java.util.Locale

enum class BadgeTone {
    LiveAlert,
    InfoEvent,
    Optimal,
    Critical,
    Neutral
}

@Composable
fun StatusBadge(
    text: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier,
    isPill: Boolean = false,
    showDot: Boolean = false
) {
    val ext = RadarTheme.extendedColors
    val (bgColor, contentColor, borderColor) = when (tone) {
        BadgeTone.LiveAlert -> Triple(
            ext.liveContainer,
            ext.onLiveContainer,
            ext.liveAccent.copy(alpha = if (ext.isDark) 0.35f else 0.25f)
        )
        BadgeTone.InfoEvent -> Triple(
            ext.infoContainer,
            ext.onInfoContainer,
            ext.infoAccent.copy(alpha = if (ext.isDark) 0.35f else 0.25f)
        )
        BadgeTone.Optimal -> Triple(
            ext.optimalContainer,
            ext.onOptimalContainer,
            ext.optimalStatus.copy(alpha = if (ext.isDark) 0.35f else 0.25f)
        )
        BadgeTone.Critical -> Triple(
            ext.errorContainer,
            ext.onErrorContainer,
            MaterialTheme.colorScheme.error.copy(alpha = if (ext.isDark) 0.35f else 0.25f)
        )
        BadgeTone.Neutral -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            ext.border
        )
    }

    Surface(
        modifier = modifier.defaultMinSize(minHeight = 24.dp),
        shape = if (isPill) CircleShape else MaterialTheme.shapes.small,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(contentColor)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Immutable
data class HeroCountdownModel(
    val badgeText: String,
    val isLiveOrImminent: Boolean,
    val eventTimeText: String,
    val title: String,
    val fallbackCountdownText: String,
    val countdownUnitLabel: String,
    val targetEpochMillis: Long?,
    val summaryText: String,
    val actionLabel: String,
    val isSubscribed: Boolean = false
)

@Composable
fun HeroCountdownCard(
    model: HeroCountdownModel,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RadarTheme.extendedColors
    val accentColor by animateColorAsState(
        targetValue = if (model.isLiveOrImminent) ext.liveAccent else MaterialTheme.colorScheme.primary,
        animationSpec = tween(durationMillis = 250),
        label = "hero_accent"
    )
    val borderColor = accentColor.copy(
        alpha = when {
            ext.isDark && model.isLiveOrImminent -> 0.45f
            ext.isDark -> 0.30f
            else -> 0.28f
        }
    )
    val containerColor = if (ext.isDark) ext.surfaceElevated else MaterialTheme.colorScheme.surface
    val glowBrush = if (ext.isDark && !ext.isNightVision) {
        Brush.verticalGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.08f),
                Color.Transparent
            )
        )
    } else null

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("hero_countdown_card")
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ext.isDark) 2.dp else 3.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .let { mod -> if (glowBrush != null) mod.background(glowBrush) else mod }
                .padding(RadarSpacing.LG)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadge(
                    text = model.badgeText,
                    tone = if (model.isLiveOrImminent) BadgeTone.LiveAlert else BadgeTone.InfoEvent,
                    isPill = true,
                    showDot = model.isLiveOrImminent
                )
                Text(
                    text = model.eventTimeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(RadarSpacing.SM))

            Text(
                text = model.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(RadarSpacing.XS))

            LiveCountdownText(
                targetEpochMillis = model.targetEpochMillis,
                fallbackText = model.fallbackCountdownText,
                color = accentColor
            )

            Text(
                text = model.countdownUnitLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(RadarSpacing.MD))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = model.summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = RadarSpacing.SM)
                )

                Button(
                    onClick = onActionClick,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (model.isSubscribed) ext.liveContainer else MaterialTheme.colorScheme.primary,
                        contentColor = if (model.isSubscribed) ext.onLiveContainer else MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = if (model.isSubscribed) Icons.Rounded.NotificationsActive else Icons.Rounded.Notifications,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = model.actionLabel,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveCountdownText(
    targetEpochMillis: Long?,
    fallbackText: String,
    color: Color
) {
    var nowMillis by remember(targetEpochMillis) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(targetEpochMillis) {
        if (targetEpochMillis == null) return@LaunchedEffect
        while (true) {
            nowMillis = System.currentTimeMillis()
            val remaining = targetEpochMillis - nowMillis
            if (remaining <= 0L) break
            delay(1_000L)
        }
    }

    val displayText = remember(targetEpochMillis, nowMillis, fallbackText) {
        if (targetEpochMillis == null) {
            fallbackText
        } else {
            val diffSec = ((targetEpochMillis - nowMillis) / 1000L).coerceAtLeast(0L)
            if (diffSec == 0L) {
                "T-00:00:00"
            } else {
                val days = diffSec / 86_400L
                val hours = (diffSec % 86_400L) / 3_600L
                val minutes = (diffSec % 3_600L) / 60L
                val seconds = diffSec % 60L
                if (days > 0L) {
                    String.format(Locale.US, "%02dD %02dH %02dM", days, hours, minutes)
                } else {
                    String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
                }
            }
        }
    }

    Text(
        text = displayText,
        style = MaterialTheme.typography.displayMedium,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun BentoMetricCard(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String = "",
    statusText: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    statusColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = RadarTheme.extendedColors
    Card(
        modifier = modifier
            .defaultMinSize(minHeight = 116.dp)
            .semantics(mergeDescendants = true) {}
            .let { mod ->
                if (onClick != null) mod.clickable(onClick = onClick) else mod
            },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ext.isDark) 0.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RadarSpacing.MD),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (unit.isNotBlank()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp),
                        maxLines = 1
                    )
                }
            }

            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun NewsFeedCard(
    article: SpaceNewsArticle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = RadarTheme.extendedColors
    Card(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .semantics(mergeDescendants = true) {}
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border),
        elevation = CardDefaults.cardElevation(defaultElevation = if (ext.isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RadarSpacing.MD),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                ) {
                    StatusBadge(
                        text = article.newsSite,
                        tone = BadgeTone.InfoEvent,
                        isPill = false
                    )
                    Text(
                        text = article.publishedAtText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = article.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (article.summary.isNotBlank()) {
                    Text(
                        text = article.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!article.imageUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(RadarSpacing.SM))
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    colorFilter = if (ext.isNightVision) nightVisionImageColorFilter() else null,
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }
    }
}

@Preview(name = "Dashboard Components - Dark", showBackground = true, backgroundColor = 0xFF090D16)
@Preview(name = "Dashboard Components - Light", showBackground = true, backgroundColor = 0xFFF1F5F9)
@Preview(name = "Dashboard Components - Large Font", showBackground = true, backgroundColor = 0xFF090D16, fontScale = 1.3f)
@Composable
private fun DashboardComponentsPreview() {
    AstronomyRadarTheme(darkTheme = true) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeroCountdownCard(
                model = HeroCountdownModel(
                    badgeText = "LIVE · T-MINUS",
                    isLiveOrImminent = true,
                    eventTimeText = "2026-11-23 22:30",
                    title = "Falcon 9 Block 5 · Starlink Group 12-4",
                    fallbackCountdownText = "02:14:38",
                    countdownUnitLabel = "DD : HH : MM / HH : MM : SS (UTC+8)",
                    targetEpochMillis = null,
                    summaryText = "Kennedy Space Center LC-39A · Go",
                    actionLabel = "提醒我",
                    isSubscribed = false
                ),
                onActionClick = {}
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BentoMetricCard(
                    icon = Icons.Rounded.NightsStay,
                    label = "今晚觀星條件",
                    value = "88",
                    unit = "/100",
                    statusText = "雲量 12% · 視寧度佳",
                    accentColor = MaterialTheme.colorScheme.primary,
                    statusColor = RadarTheme.extendedColors.optimalStatus,
                    modifier = Modifier.weight(1f)
                )
                BentoMetricCard(
                    icon = Icons.Rounded.WbSunny,
                    label = "地磁 Kp 指數",
                    value = "4.7",
                    unit = "Kp",
                    statusText = "G1 輕微地磁擾動",
                    accentColor = RadarTheme.extendedColors.liveAccent,
                    statusColor = RadarTheme.extendedColors.liveAccent,
                    modifier = Modifier.weight(1f)
                )
            }

            NewsFeedCard(
                article = SpaceNewsArticle(
                    id = 1L,
                    title = "JWST Captures High-Resolution Atmospheric Spectrum of Exoplanet",
                    newsSite = "NASA",
                    publishedAtText = "14m ago",
                    summary = "New infrared observations reveal water vapor and methane signatures in unprecedented detail.",
                    url = "https://nasa.gov",
                    imageUrl = null
                ),
                onClick = {}
            )
        }
    }
}
