package com.astronomyradar.app.ui.finder

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.data.model.LiveSkyTargetPosition
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.sin

enum class SkyCalibrationTab {
    ZENITH_LEVEL,
    ALIGN
}

private enum class ZenithCaptureState {
    IDLE,
    ARMED,
    SAMPLING,
    SHAKING,
    DONE
}

private const val REQUIRED_ZENITH_SAMPLES = 24
private const val MAX_ZENITH_TILT_DEG = 25.0
private const val MAX_STABLE_ANGULAR_SPEED_DPS = 6.0

@Composable
fun SkyCalibrationPanel(
    activeTab: SkyCalibrationTab,
    onTabChange: (SkyCalibrationTab) -> Unit,
    isArMode: Boolean,
    orientation: SkyOrientationUiState,
    selectedTarget: LiveSkyTargetPosition?,
    calibration: SkyOrientationMath.ArCalibrationState,
    hasActiveCalibration: Boolean,
    onCalibrateZenith: (SkyOrientationMath.Vec3) -> Boolean,
    onAlignTargetToCenter: (FloatArray, Double, Double) -> Boolean,
    onAdjustManualAlignment: (Double, Double) -> Unit,
    onCommitManualAlignment: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val haptic = LocalHapticFeedback.current
    val latestOrientation by rememberUpdatedState(orientation)
    val latestOnCalibrateZenith by rememberUpdatedState(onCalibrateZenith)

    var captureState by remember { mutableStateOf(ZenithCaptureState.IDLE) }
    var captureProgress by remember { mutableFloatStateOf(0f) }
    var captureMessage by remember { mutableStateOf<String?>(null) }
    var alignNotice by remember { mutableStateOf<String?>(null) }

    val isCapturing = captureState == ZenithCaptureState.ARMED ||
        captureState == ZenithCaptureState.SAMPLING ||
        captureState == ZenithCaptureState.SHAKING

    LaunchedEffect(isCapturing) {
        if (!isCapturing) return@LaunchedEffect
        val samples = mutableListOf<SkyOrientationMath.Vec3>()
        var sampleFaceUp: Boolean? = null
        while (true) {
            val cur = latestOrientation
            val rawUp = SkyOrientationMath.normalize(cur.rawDeviceGravityUp)
            val rawTilt = SkyOrientationMath.computeLevelTiltDeg(rawUp)
            val speed = cur.angularSpeedDegPerSec

            if (rawTilt > MAX_ZENITH_TILT_DEG) {
                samples.clear()
                sampleFaceUp = null
                captureProgress = 0f
                captureState = ZenithCaptureState.ARMED
                captureMessage = "請將手機螢幕朝上平放於水平桌面，或將背面朝向正上方天頂（25° 內自動開始）"
            } else if (speed > MAX_STABLE_ANGULAR_SPEED_DPS) {
                samples.clear()
                sampleFaceUp = null
                captureProgress = 0f
                captureState = ZenithCaptureState.SHAKING
                captureMessage = "偵測到晃動（${"%.1f".format(speed)}°/s），請保持手機靜止"
            } else {
                val curFaceUp = SkyOrientationMath.isFaceUpPosture(rawUp)
                if (sampleFaceUp != null && sampleFaceUp != curFaceUp) {
                    samples.clear()
                }
                sampleFaceUp = curFaceUp
                samples.add(rawUp)
                captureState = ZenithCaptureState.SAMPLING
                captureProgress = (samples.size.toFloat() / REQUIRED_ZENITH_SAMPLES.toFloat()).coerceIn(0f, 1f)
                captureMessage = "陀螺儀穩定取樣中（${samples.size}/$REQUIRED_ZENITH_SAMPLES）…"

                if (samples.size >= REQUIRED_ZENITH_SAMPLES) {
                    var sumX = 0f
                    var sumY = 0f
                    var sumZ = 0f
                    samples.forEach { s ->
                        sumX += s.x
                        sumY += s.y
                        sumZ += s.z
                    }
                    val avgGravity = SkyOrientationMath.normalize(SkyOrientationMath.Vec3(sumX, sumY, sumZ))
                    val ok = latestOnCalibrateZenith(avgGravity)
                    samples.clear()
                    sampleFaceUp = null
                    if (ok) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        captureProgress = 1f
                        captureState = ZenithCaptureState.DONE
                        captureMessage = "已完成天頂／水平自動歸零並儲存"
                    } else {
                        captureProgress = 0f
                        captureState = ZenithCaptureState.ARMED
                        captureMessage = "姿態超出 25° 範圍，請重新放平或朝向天頂"
                    }
                    break
                }
            }
            delay(50L)
        }
    }

    val panelBg = if (isArMode) {
        ext.arHudOverlayBg.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        color = panelBg,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, ext.borderStrong),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(RadarSpacing.SM),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
        ) {
            // Compass diagnostics header
            CompassDiagnosticsRow(orientation = orientation)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
            ) {
                FilterChip(
                    selected = activeTab == SkyCalibrationTab.ZENITH_LEVEL,
                    onClick = {
                        alignNotice = null
                        onTabChange(SkyCalibrationTab.ZENITH_LEVEL)
                    },
                    label = {
                        Text(
                            text = "天頂／水平自動歸零",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = activeTab == SkyCalibrationTab.ALIGN,
                    onClick = {
                        captureState = ZenithCaptureState.IDLE
                        captureProgress = 0f
                        onTabChange(SkyCalibrationTab.ALIGN)
                    },
                    label = {
                        Text(
                            text = "天體對齊與微調",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (activeTab == SkyCalibrationTab.ZENITH_LEVEL) {
                val screenUp = orientation.calibratedScreenUp
                val tiltDeg = SkyOrientationMath.computeLevelTiltDeg(screenUp)
                val isCentered = tiltDeg <= 5.0
                val isFaceUp = SkyOrientationMath.isFaceUpPosture(screenUp)
                val postureLabel = if (isFaceUp) "螢幕朝上水平面" else "背面朝天頂"
                val tiltLabel = if (isFaceUp) "距水平偏角" else "距天頂偏角"
                val levelColor = when {
                    captureState == ZenithCaptureState.SHAKING -> ext.liveAccent
                    isCentered -> ext.optimalStatus
                    else -> MaterialTheme.colorScheme.primary
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.MD)
                ) {
                    Canvas(modifier = Modifier.size(88.dp)) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxR = size.minDimension / 2f * 0.90f
                        drawCircle(
                            color = ext.borderStrong,
                            radius = maxR,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawCircle(
                            color = levelColor.copy(alpha = 0.65f),
                            radius = maxR * (5f / 25f),
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawLine(
                            color = ext.borderStrong.copy(alpha = 0.45f),
                            start = Offset(center.x - maxR, center.y),
                            end = Offset(center.x + maxR, center.y),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = ext.borderStrong.copy(alpha = 0.45f),
                            start = Offset(center.x, center.y - maxR),
                            end = Offset(center.x, center.y + maxR),
                            strokeWidth = 1.dp.toPx()
                        )
                        val maxSin = sin(MAX_ZENITH_TILT_DEG * PI / 180.0).toFloat()
                        val bx = (screenUp.x / maxSin).coerceIn(-1f, 1f)
                        val by = (screenUp.y / maxSin).coerceIn(-1f, 1f)
                        val bDist = hypot(bx, by)
                        val clampedX = if (bDist > 1f) bx / bDist else bx
                        val clampedY = if (bDist > 1f) by / bDist else by
                        drawCircle(
                            color = levelColor,
                            radius = 7.dp.toPx(),
                            center = Offset(center.x + clampedX * maxR, center.y - clampedY * maxR)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
                    ) {
                        Text(
                            text = "$tiltLabel ${"%.1f".format(tiltDeg)}°",
                            style = MaterialTheme.typography.titleSmall,
                            color = levelColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "偵測姿態：$postureLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = captureMessage
                                ?: "支援「平放桌面（螢幕朝上）」或「背面朝向天頂」。點擊開始後，系統將於陀螺儀靜止時自動取樣歸零。",
                            style = MaterialTheme.typography.bodySmall,
                            color = when (captureState) {
                                ZenithCaptureState.DONE -> ext.optimalStatus
                                ZenithCaptureState.SHAKING -> ext.liveAccent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                if (captureState == ZenithCaptureState.SAMPLING) {
                    LinearProgressIndicator(
                        progress = { captureProgress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (isCapturing) {
                    OutlinedButton(
                        onClick = {
                            captureState = ZenithCaptureState.IDLE
                            captureProgress = 0f
                            captureMessage = "已取消自動歸零"
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(RadarSpacing.XS))
                        Text("取消自動歸零")
                    }
                } else {
                    Button(
                        onClick = {
                            captureProgress = 0f
                            captureMessage = "請將手機螢幕朝上平放於水平桌面，或將背面朝向正上方天頂"
                            captureState = ZenithCaptureState.ARMED
                        },
                        enabled = !orientation.isManualMode,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(RadarSpacing.XS))
                        Text("開始自動天頂／水平歸零")
                    }
                }
            } else {
                if (selectedTarget != null && selectedTarget.isAboveHorizon && !orientation.isManualMode) {
                    Button(
                        onClick = {
                            val ok = onAlignTargetToCenter(
                                orientation.leveledScreenMatrixTrueEnu.toFloatArray(),
                                selectedTarget.azimuthDeg,
                                selectedTarget.altitudeDeg
                            )
                            if (ok) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                alignNotice = "已將「${selectedTarget.titleZh}」對齊中心並儲存"
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                    ) {
                        Icon(
                            Icons.Rounded.CenterFocusStrong,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(RadarSpacing.XS))
                        Text("將「${selectedTarget.titleZh}」對齊準星中心")
                    }
                }

                Text(
                    text = if (isArMode) {
                        "或直接在螢幕背景單指拖曳對齊真實夜空（放開後自動儲存）。"
                    } else {
                        "可使用下方按鈕微調方位與仰角偏移（自動儲存）。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text(
                    text = "目前偏移：ΔAz ${"%+.1f".format(calibration.azimuthOffsetDeg)}° · ΔAlt ${"%+.1f".format(calibration.altitudeOffsetDeg)}°",
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.liveAccent,
                    fontWeight = FontWeight.Medium
                )

                // Fine-tune nudge rows
                NudgeRow(
                    label = "方位 ΔAz",
                    steps = listOf(-5.0 to "-5°", -1.0 to "-1°", 1.0 to "+1°", 5.0 to "+5°"),
                    onNudge = { delta ->
                        alignNotice = null
                        onAdjustManualAlignment(delta, 0.0)
                        onCommitManualAlignment()
                    }
                )
                NudgeRow(
                    label = "仰角 ΔAlt",
                    steps = listOf(-2.0 to "-2°", -0.5 to "-0.5°", 0.5 to "+0.5°", 2.0 to "+2°"),
                    onNudge = { delta ->
                        alignNotice = null
                        onAdjustManualAlignment(0.0, delta)
                        onCommitManualAlignment()
                    }
                )

                if (alignNotice != null) {
                    Text(
                        text = alignNotice!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.optimalStatus
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        captureState = ZenithCaptureState.IDLE
                        captureProgress = 0f
                        captureMessage = null
                        alignNotice = null
                        onReset()
                    },
                    enabled = hasActiveCalibration,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(RadarSpacing.XXS))
                    Text("一鍵重設校正")
                }
                TextButton(
                    onClick = {
                        captureState = ZenithCaptureState.IDLE
                        onCommitManualAlignment()
                        onClose()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp)
                ) {
                    Text("完成並關閉")
                }
            }
        }
    }
}

@Composable
private fun CompassDiagnosticsRow(orientation: SkyOrientationUiState) {
    val ext = RadarTheme.extendedColors
    val fieldStr = orientation.magneticFieldUt?.let { "（${"%.0f".format(it)} μT）" } ?: ""
    val headingErrStr = orientation.estimatedHeadingErrorDeg?.let { " · 誤差 ±${"%.0f".format(it)}°" } ?: ""
    val (text, color, showWarnIcon) = when {
        orientation.isManualMode -> Triple(
            "手動模擬模式：不套用硬體校正偏移",
            MaterialTheme.colorScheme.onSurfaceVariant,
            false
        )
        orientation.hasMagneticInterference -> Triple(
            "磁場異常$fieldStr，請遠離金屬／磁吸殼",
            MaterialTheme.colorScheme.error,
            true
        )
        orientation.needsCalibration -> Triple(
            "羅盤精度偏低$fieldStr$headingErrStr，請 8 字形晃動",
            ext.liveAccent,
            true
        )
        else -> Triple(
            "磁場正常$fieldStr · 磁偏角 ${"%+.1f".format(orientation.magneticDeclinationDeg)}°$headingErrStr",
            ext.optimalStatus,
            false
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
    ) {
        if (showWarnIcon) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NudgeRow(
    label: String,
    steps: List<Pair<Double, String>>,
    onNudge: (Double) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(56.dp)
        )
        steps.forEach { (delta, text) ->
            OutlinedButton(
                onClick = { onNudge(delta) },
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 36.dp)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
        }
    }
}
