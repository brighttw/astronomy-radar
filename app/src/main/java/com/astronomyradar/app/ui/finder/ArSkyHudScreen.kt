package com.astronomyradar.app.ui.finder

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.data.model.CelestialCategory
import com.astronomyradar.app.data.model.LiveSkyTargetPosition
import com.astronomyradar.app.ui.passport.ObservationLogDraft
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.ui.today.BadgeTone
import com.astronomyradar.app.ui.today.StatusBadge
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private data class ProjectedTargetItem(
    val target: LiveSkyTargetPosition,
    val projection: SkyOrientationMath.ArScreenProjection,
    val priority: Int
)

private val CARDINAL_TICKS = listOf(
    0.0 to "N",
    45.0 to "NE",
    90.0 to "E",
    135.0 to "SE",
    180.0 to "S",
    225.0 to "SW",
    270.0 to "W",
    315.0 to "NW"
)

@Composable
fun ArSkyHudScreen(
    uiState: SkyFinderUiState,
    orientation: SkyOrientationUiState,
    isLocked: Boolean,
    onExitAr: () -> Unit,
    onOpenTargetPicker: () -> Unit,
    onSelectTarget: (String) -> Unit,
    onToggleNightVision: () -> Unit,
    onLogTarget: (ObservationLogDraft) -> Unit,
    onCalibrateZenith: (SkyOrientationMath.Vec3) -> Boolean,
    onAlignTargetToCenter: (FloatArray, Double, Double) -> Boolean,
    onAdjustManualAlignment: (Double, Double) -> Unit,
    onCommitManualAlignment: () -> Unit,
    onResetCalibration: () -> Unit,
    onBackdropDimChange: (Float) -> Unit,
    onManualDrag: (Float, Float) -> Unit
) {
    val ext = RadarTheme.extendedColors
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()

    val target = uiState.selectedTarget
    var cameraError by remember { mutableStateOf<String?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var cameraFov by remember { mutableStateOf(SkyOrientationMath.CameraFov(45.0, 60.0)) }
    var calibrationTab by remember { mutableStateOf<SkyCalibrationTab?>(null) }
    val latestOrientation by rememberUpdatedState(orientation)

    val rScreenToTrue = remember(orientation.rotationMatrixTrueEnu) {
        if (orientation.rotationMatrixTrueEnu.size >= 9) {
            orientation.rotationMatrixTrueEnu.toFloatArray()
        } else {
            SkyOrientationMath.identity3x3()
        }
    }

    val aboveHorizonTargets = remember(uiState.allTargets) {
        uiState.allTargets.filter { it.isAboveHorizon }
    }

    val projectedVisibleTargets = remember(
        aboveHorizonTargets,
        target?.targetId,
        rScreenToTrue,
        cameraFov,
        viewportSize
    ) {
        if (viewportSize.width <= 0 || viewportSize.height <= 0) {
            emptyList()
        } else {
            val w = viewportSize.width.toFloat()
            val h = viewportSize.height.toFloat()
            aboveHorizonTargets.mapNotNull { item ->
                val enu = SkyOrientationMath.anglesToEnuVector(item.azimuthDeg, item.altitudeDeg)
                val proj = SkyOrientationMath.projectEnuToArScreen(
                    rScreenToTrueEnu = rScreenToTrue,
                    targetEnu = enu,
                    fov = cameraFov,
                    viewportWidth = w,
                    viewportHeight = h
                )
                if (!proj.isInView) return@mapNotNull null
                val priority = when {
                    item.targetId == target?.targetId -> 0
                    item.category == CelestialCategory.MOON ||
                        item.category == CelestialCategory.PLANET ||
                        item.category == CelestialCategory.SATELLITE -> 1
                    item.category == CelestialCategory.BRIGHT_STAR ||
                        item.category == CelestialCategory.MILKY_WAY -> 2
                    else -> 3
                }
                ProjectedTargetItem(target = item, projection = proj, priority = priority)
            }.sortedBy { it.priority }
        }
    }

    val selectedProjection = remember(target, rScreenToTrue, cameraFov, viewportSize) {
        if (target == null || viewportSize.width <= 0 || viewportSize.height <= 0) {
            null
        } else {
            val enu = SkyOrientationMath.anglesToEnuVector(target.azimuthDeg, target.altitudeDeg)
            SkyOrientationMath.projectEnuToArScreen(
                rScreenToTrueEnu = rScreenToTrue,
                targetEnu = enu,
                fov = cameraFov,
                viewportWidth = viewportSize.width.toFloat(),
                viewportHeight = viewportSize.height.toFloat()
            )
        }
    }

    val lockColor by animateColorAsState(
        targetValue = if (isLocked) ext.optimalStatus else MaterialTheme.colorScheme.primary,
        animationSpec = tween(220),
        label = "ar_lock_color"
    )
    val beaconColor = if (isLocked) ext.optimalStatus else ext.liveAccent
    val horizonColor = ext.arHorizonLine
    val secondaryStarColor = ext.arSecondaryStar
    val hudLabelStyle = MaterialTheme.typography.labelSmall
    val hudTextColor = MaterialTheme.colorScheme.onBackground

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onSizeChanged { viewportSize = it }
    ) {
        // Layer 0: CameraX Preview
        if (cameraError == null) {
            ArCameraPreview(
                modifier = Modifier.fillMaxSize(),
                onFovMeasured = { fov -> cameraFov = fov },
                onCameraError = { err -> cameraError = err }
            )
        }

        // Layer 1: Backdrop Dimming & Night Vision Red-Channel Scrim
        val scrimAlpha = if (ext.isNightVision) {
            (0.58f + uiState.arBackdropDimAlpha * 0.30f).coerceAtMost(0.88f)
        } else {
            uiState.arBackdropDimAlpha
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ext.arBackdropScrim.copy(alpha = scrimAlpha))
        )

        // Layer 2: AR Star-Map HUD Canvas + Tap / Drag Gestures
        val tapTolerancePx = with(density) { 48.dp.toPx() }
        val edgeMarginPx = with(density) { 28.dp.toPx() }
        val topSafeMarginPx = with(density) { 104.dp.toPx() }
        val bottomSafeMarginPx = with(density) { 196.dp.toPx() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(calibrationTab, orientation.isManualMode, viewportSize, cameraFov) {
                    if (calibrationTab == SkyCalibrationTab.ALIGN && !orientation.isManualMode) {
                        detectDragGestures(
                            onDragEnd = { onCommitManualAlignment() },
                            onDragCancel = { onCommitManualAlignment() }
                        ) { change, dragAmount ->
                            change.consume()
                            val (deltaAz, deltaAlt) = SkyOrientationMath.computeDragAlignmentDelta(
                                dragDxPx = dragAmount.x,
                                dragDyPx = dragAmount.y,
                                viewportWidthPx = viewportSize.width,
                                viewportHeightPx = viewportSize.height,
                                fov = cameraFov,
                                currentAltitudeDeg = latestOrientation.altitudeDeg
                            )
                            onAdjustManualAlignment(deltaAz, deltaAlt)
                        }
                    } else if (orientation.isManualMode) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onManualDrag(dragAmount.x, dragAmount.y)
                        }
                    }
                }
                .pointerInput(calibrationTab, projectedVisibleTargets) {
                    if (calibrationTab == null) {
                        detectTapGestures { tapOffset ->
                            val hit = projectedVisibleTargets
                                .map { item ->
                                    val dist = hypot(
                                        tapOffset.x - item.projection.screenX,
                                        tapOffset.y - item.projection.screenY
                                    )
                                    item to dist
                                }
                                .filter { (_, dist) -> dist <= tapTolerancePx }
                                .minByOrNull { (_, dist) -> dist }
                            if (hit != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTarget(hit.first.target.targetId)
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                // 1. Horizon polyline (alt = 0°) and altitude reference arcs (+30°, +60°)
                drawAltitudeRing(
                    rScreenToTrue = rScreenToTrue,
                    fov = cameraFov,
                    altitudeDeg = 0.0,
                    color = horizonColor.copy(alpha = 0.55f),
                    strokeWidth = 1.6.dp.toPx(),
                    dashed = false
                )
                drawAltitudeRing(
                    rScreenToTrue = rScreenToTrue,
                    fov = cameraFov,
                    altitudeDeg = 30.0,
                    color = horizonColor.copy(alpha = 0.22f),
                    strokeWidth = 1.dp.toPx(),
                    dashed = true
                )
                drawAltitudeRing(
                    rScreenToTrue = rScreenToTrue,
                    fov = cameraFov,
                    altitudeDeg = 60.0,
                    color = horizonColor.copy(alpha = 0.22f),
                    strokeWidth = 1.dp.toPx(),
                    dashed = true
                )

                // 2. Cardinal N/E/S/W ticks on horizon
                CARDINAL_TICKS.forEach { (azDeg, label) ->
                    val proj = SkyOrientationMath.projectEnuToArScreen(
                        rScreenToTrueEnu = rScreenToTrue,
                        targetEnu = SkyOrientationMath.anglesToEnuVector(azDeg, 0.0),
                        fov = cameraFov,
                        viewportWidth = w,
                        viewportHeight = h
                    )
                    if (proj.isInFront &&
                        proj.screenX in -40f..(w + 40f) &&
                        proj.screenY in -40f..(h + 40f)
                    ) {
                        val tickH = 8.dp.toPx()
                        drawLine(
                            color = horizonColor.copy(alpha = 0.75f),
                            start = Offset(proj.screenX, proj.screenY - tickH),
                            end = Offset(proj.screenX, proj.screenY + tickH),
                            strokeWidth = 1.5.dp.toPx()
                        )
                        val measured = textMeasurer.measure(
                            text = label,
                            style = hudLabelStyle.copy(color = horizonColor, fontWeight = FontWeight.Bold)
                        )
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(
                                x = proj.screenX - measured.size.width / 2f,
                                y = proj.screenY + tickH + 2.dp.toPx()
                            )
                        )
                    }
                }

                // 3. Zenith marker (+90°)
                val zenithProj = SkyOrientationMath.projectEnuToArScreen(
                    rScreenToTrueEnu = rScreenToTrue,
                    targetEnu = SkyOrientationMath.Vec3(0f, 0f, 1f),
                    fov = cameraFov,
                    viewportWidth = w,
                    viewportHeight = h
                )
                if (zenithProj.isInView) {
                    val rZ = 7.dp.toPx()
                    drawLine(
                        color = horizonColor.copy(alpha = 0.55f),
                        start = Offset(zenithProj.screenX - rZ, zenithProj.screenY),
                        end = Offset(zenithProj.screenX + rZ, zenithProj.screenY),
                        strokeWidth = 1.dp.toPx()
                    )
                    drawLine(
                        color = horizonColor.copy(alpha = 0.55f),
                        start = Offset(zenithProj.screenX, zenithProj.screenY - rZ),
                        end = Offset(zenithProj.screenX, zenithProj.screenY + rZ),
                        strokeWidth = 1.dp.toPx()
                    )
                    val zText = textMeasurer.measure("天頂", style = hudLabelStyle.copy(color = horizonColor.copy(alpha = 0.75f)))
                    drawText(
                        textLayoutResult = zText,
                        topLeft = Offset(zenithProj.screenX + rZ + 4.dp.toPx(), zenithProj.screenY - zText.size.height / 2f)
                    )
                }

                // 4. All visible above-horizon targets with simple label collision avoidance
                val occupiedLabelBoxes = mutableListOf<Rect>()
                projectedVisibleTargets.forEach { item ->
                    val isSelected = item.target.targetId == target?.targetId
                    val pos = Offset(item.projection.screenX, item.projection.screenY)
                    val glyphColor = when {
                        isSelected -> beaconColor
                        item.target.category == CelestialCategory.PLANET ||
                            item.target.category == CelestialCategory.MOON ||
                            item.target.category == CelestialCategory.SATELLITE -> horizonColor
                        else -> secondaryStarColor.copy(alpha = 0.82f)
                    }

                    drawCelestialGlyph(
                        center = pos,
                        category = item.target.category,
                        color = glyphColor,
                        isSelected = isSelected
                    )

                    val labelText = if (isSelected) {
                        "${item.target.code} ${item.target.titleZh}"
                    } else {
                        item.target.titleZh
                    }
                    val labelLayout = textMeasurer.measure(
                        text = labelText,
                        style = hudLabelStyle.copy(
                            color = if (isSelected) beaconColor else hudTextColor.copy(alpha = 0.88f),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                    val labelOffset = Offset(
                        x = (pos.x + 12.dp.toPx()).coerceIn(8f, (w - labelLayout.size.width - 8f).coerceAtLeast(8f)),
                        y = (pos.y - labelLayout.size.height / 2f).coerceIn(8f, (h - labelLayout.size.height - 8f).coerceAtLeast(8f))
                    )
                    val labelBox = Rect(
                        left = labelOffset.x - 4f,
                        top = labelOffset.y - 2f,
                        right = labelOffset.x + labelLayout.size.width + 4f,
                        bottom = labelOffset.y + labelLayout.size.height + 2f
                    )
                    val overlaps = occupiedLabelBoxes.any { it.overlaps(labelBox) }
                    if (isSelected || !overlaps) {
                        occupiedLabelBoxes.add(labelBox)
                        drawText(textLayoutResult = labelLayout, topLeft = labelOffset)
                    }
                }

                // 5. Center viewfinder reticle & FOV-accurate 5° lock circle
                val center = Offset(w / 2f, h / 2f)
                val lockRadiusPx = (
                    (tan(5.0 * PI / 180.0) / tan(cameraFov.verticalDeg * 0.5 * PI / 180.0).coerceAtLeast(0.05)) *
                        (h * 0.5)
                    ).toFloat().coerceIn(20.dp.toPx(), w * 0.35f)
                drawCircle(
                    color = lockColor.copy(alpha = if (isLocked) 0.90f else 0.50f),
                    radius = lockRadiusPx,
                    center = center,
                    style = Stroke(width = if (isLocked) 2.5.dp.toPx() else 1.5.dp.toPx())
                )
                val crossGap = 8.dp.toPx()
                val crossArm = 18.dp.toPx()
                drawLine(lockColor, Offset(center.x - crossArm, center.y), Offset(center.x - crossGap, center.y), 1.5.dp.toPx())
                drawLine(lockColor, Offset(center.x + crossGap, center.y), Offset(center.x + crossArm, center.y), 1.5.dp.toPx())
                drawLine(lockColor, Offset(center.x, center.y - crossArm), Offset(center.x, center.y - crossGap), 1.5.dp.toPx())
                drawLine(lockColor, Offset(center.x, center.y + crossGap), Offset(center.x, center.y + crossArm), 1.5.dp.toPx())

                // 6. Selected target lock ring or off-screen edge chevron
                if (selectedProjection != null) {
                    if (selectedProjection.isInView) {
                        val tPos = Offset(selectedProjection.screenX, selectedProjection.screenY)
                        drawCircle(
                            color = beaconColor.copy(alpha = 0.22f),
                            radius = 22.dp.toPx(),
                            center = tPos
                        )
                        drawCircle(
                            color = beaconColor,
                            radius = 12.dp.toPx(),
                            center = tPos,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    } else {
                        val rx = (w * 0.5f - edgeMarginPx).coerceAtLeast(40f)
                        val ry = ((h - topSafeMarginPx - bottomSafeMarginPx) * 0.5f).coerceAtLeast(40f)
                        val cy = topSafeMarginPx + ry
                        val cx = w * 0.5f
                        val dirX = selectedProjection.edgeDirX
                        val dirY = selectedProjection.edgeDirY
                        val anchor = Offset(cx + dirX * rx, cy + dirY * ry)
                        val angleRad = atan2(dirY.toDouble(), dirX.toDouble())
                        val arrowLen = 14.dp.toPx()
                        val tip = Offset(
                            (anchor.x + arrowLen * cos(angleRad)).toFloat(),
                            (anchor.y + arrowLen * sin(angleRad)).toFloat()
                        )
                        val baseL = Offset(
                            (anchor.x - arrowLen * 0.5f * cos(angleRad - 0.55)).toFloat(),
                            (anchor.y - arrowLen * 0.5f * sin(angleRad - 0.55)).toFloat()
                        )
                        val baseR = Offset(
                            (anchor.x - arrowLen * 0.5f * cos(angleRad + 0.55)).toFloat(),
                            (anchor.y - arrowLen * 0.5f * sin(angleRad + 0.55)).toFloat()
                        )
                        val path = Path().apply {
                            moveTo(tip.x, tip.y)
                            lineTo(baseL.x, baseL.y)
                            lineTo(baseR.x, baseR.y)
                            close()
                        }
                        drawPath(path = path, color = beaconColor)

                        val errText = textMeasurer.measure(
                            text = "Δ ${"%.1f".format(selectedProjection.angularErrorDeg)}°",
                            style = hudLabelStyle.copy(color = beaconColor, fontWeight = FontWeight.Bold)
                        )
                        val textX = (anchor.x - errText.size.width / 2f - dirX * 22.dp.toPx())
                            .coerceIn(8f, (w - errText.size.width - 8f).coerceAtLeast(8f))
                        val textY = (anchor.y - errText.size.height / 2f - dirY * 22.dp.toPx())
                            .coerceIn(topSafeMarginPx, (h - bottomSafeMarginPx - errText.size.height).coerceAtLeast(topSafeMarginPx))
                        drawText(textLayoutResult = errText, topLeft = Offset(textX, textY))
                    }
                }
            }
        }

        // Layer 3: Floating Top Bar, Status Banners, Calibration Panel, Bottom HUD Dock
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = RadarSpacing.SM, vertical = RadarSpacing.XS),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = ext.arHudOverlayBg.copy(alpha = 0.80f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, ext.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RadarSpacing.XXS, vertical = RadarSpacing.XXS),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
                ) {
                    IconButton(
                        onClick = onExitAr,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ar_exit_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "退出 AR 實景",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Surface(
                        onClick = onOpenTargetPicker,
                        shape = MaterialTheme.shapes.small,
                        color = ext.infoContainer.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 40.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = RadarSpacing.SM, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = null,
                                tint = ext.onInfoContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = target?.let { "${it.code} ${it.titleZh}" } ?: "選擇尋星目標",
                                style = MaterialTheme.typography.titleSmall,
                                color = ext.onInfoContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "切換目標",
                                tint = ext.onInfoContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            calibrationTab = if (calibrationTab == null) {
                                SkyCalibrationTab.ZENITH_LEVEL
                            } else {
                                null
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ar_calibrate_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "AR 羅盤與水平校正",
                            tint = if (calibrationTab != null || uiState.hasActiveCalibration || orientation.needsCalibration) {
                                ext.liveAccent
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }

                    IconButton(
                        onClick = onToggleNightVision,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.prefs.nightVisionEnabled) Icons.Rounded.BrightnessHigh else Icons.Rounded.Brightness2,
                            contentDescription = "切換紅光護眼",
                            tint = if (uiState.prefs.nightVisionEnabled) ext.liveAccent else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (cameraError != null) {
                StatusBadge(text = "相機啟動受限：$cameraError（僅顯示星圖 HUD）", tone = BadgeTone.Critical)
            }
            if (isLocked) {
                StatusBadge(text = "TARGET LOCKED · 已鎖定目標", tone = BadgeTone.Optimal)
            } else if (orientation.hasMagneticInterference) {
                StatusBadge(text = "磁場異常：請遠離金屬或磁吸保護殼", tone = BadgeTone.Critical)
            } else if (orientation.needsCalibration) {
                StatusBadge(text = "羅盤精度偏低：請以 8 字形晃動手機或使用校正工具", tone = BadgeTone.LiveAlert)
            }
            if (target != null && !target.isAboveHorizon) {
                StatusBadge(
                    text = "目標目前位於地平線下（仰角 ${"%.1f".format(target.altitudeDeg)}°）",
                    tone = BadgeTone.Critical
                )
            }
            if (uiState.hasActiveCalibration && calibrationTab == null && !orientation.isManualMode) {
                val calParts = buildList {
                    if (uiState.calibration.hasZenithCorrection) add("天頂已歸零")
                    add("ΔAz ${"%+.1f".format(uiState.calibration.azimuthOffsetDeg)}°")
                    add("ΔAlt ${"%+.1f".format(uiState.calibration.altitudeOffsetDeg)}°")
                }.joinToString(" · ")
                StatusBadge(
                    text = "已套用校正 · $calParts",
                    tone = BadgeTone.InfoEvent
                )
            }

            // Shared two-stage calibration panel
            AnimatedVisibility(visible = calibrationTab != null) {
                val curTab = calibrationTab ?: SkyCalibrationTab.ZENITH_LEVEL
                SkyCalibrationPanel(
                    activeTab = curTab,
                    onTabChange = { calibrationTab = it },
                    isArMode = true,
                    orientation = orientation,
                    selectedTarget = target,
                    calibration = uiState.calibration,
                    hasActiveCalibration = uiState.hasActiveCalibration,
                    onCalibrateZenith = onCalibrateZenith,
                    onAlignTargetToCenter = onAlignTargetToCenter,
                    onAdjustManualAlignment = onAdjustManualAlignment,
                    onCommitManualAlignment = onCommitManualAlignment,
                    onReset = onResetCalibration,
                    onClose = { calibrationTab = null }
                )
            }
        }

        // Bottom Compact HUD Dock
        Surface(
            color = ext.arHudOverlayBg.copy(alpha = 0.82f),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, ext.border),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = RadarSpacing.SM, vertical = RadarSpacing.XS)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = RadarSpacing.MD, vertical = RadarSpacing.SM),
                verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
            ) {
                if (target != null && selectedProjection != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "目標 ${target.azimuthDeg.roundToInt()}° / ${target.altitudeDeg.roundToInt()}°（${target.directionText}）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "指向 ${orientation.azimuthDeg.roundToInt()}° / ${orientation.altitudeDeg.roundToInt()}° · ${target.magnitudeText}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "Δ ${"%.1f".format(selectedProjection.angularErrorDeg)}°",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isLocked) ext.optimalStatus else ext.liveAccent
                        )
                    }
                }

                // Backdrop Dimness Slider
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Contrast,
                        contentDescription = "實景暗度",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "暗度",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = uiState.arBackdropDimAlpha,
                        onValueChange = onBackdropDimChange,
                        valueRange = 0f..0.75f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ar_dim_slider")
                    )
                    Text(
                        text = "${((uiState.arBackdropDimAlpha / 0.75f) * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (target != null) {
                    Button(
                        onClick = {
                            onLogTarget(
                                ObservationLogDraft(
                                    targetId = target.targetId,
                                    targetName = "${target.code} ${target.titleZh}",
                                    targetCategory = target.category.labelZh,
                                    targetAltitudeDeg = target.altitudeDeg.roundToInt()
                                )
                            )
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("ar_log_btn")
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(RadarSpacing.XS))
                        Text("記錄此次觀測至護照")
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawAltitudeRing(
    rScreenToTrue: FloatArray,
    fov: SkyOrientationMath.CameraFov,
    altitudeDeg: Double,
    color: Color,
    strokeWidth: Float,
    dashed: Boolean
) {
    val w = size.width
    val h = size.height
    val pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(12f, 10f)) else null
    var prev: Offset? = null
    for (az in 0..360 step 5) {
        val enu = SkyOrientationMath.anglesToEnuVector(az.toDouble(), altitudeDeg)
        val proj = SkyOrientationMath.projectEnuToArScreen(
            rScreenToTrueEnu = rScreenToTrue,
            targetEnu = enu,
            fov = fov,
            viewportWidth = w,
            viewportHeight = h
        )
        val cur = if (proj.isInFront &&
            proj.screenX in (-w * 0.5f)..(w * 1.5f) &&
            proj.screenY in (-h * 0.5f)..(h * 1.5f)
        ) {
            Offset(proj.screenX, proj.screenY)
        } else {
            null
        }
        if (prev != null && cur != null) {
            drawLine(
                color = color,
                start = prev,
                end = cur,
                strokeWidth = strokeWidth,
                pathEffect = pathEffect
            )
        }
        prev = cur
    }
}

private fun DrawScope.drawCelestialGlyph(
    center: Offset,
    category: CelestialCategory,
    color: Color,
    isSelected: Boolean
) {
    val radius = if (isSelected) 7.dp.toPx() else 4.5.dp.toPx()
    when (category) {
        CelestialCategory.PLANET -> {
            drawCircle(color = color, radius = radius * 0.7f, center = center)
            drawCircle(
                color = color,
                radius = radius * 1.45f,
                center = center,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
        CelestialCategory.MOON -> {
            drawCircle(color = color, radius = radius * 1.15f, center = center)
        }
        CelestialCategory.SATELLITE -> {
            val d = radius * 1.3f
            val path = Path().apply {
                moveTo(center.x, center.y - d)
                lineTo(center.x + d, center.y)
                lineTo(center.x, center.y + d)
                lineTo(center.x - d, center.y)
                close()
            }
            drawPath(path = path, color = color, style = Stroke(width = 1.5.dp.toPx()))
        }
        CelestialCategory.BRIGHT_STAR, CelestialCategory.MILKY_WAY -> {
            val arm = radius * 1.4f
            drawCircle(color = color, radius = radius * 0.55f, center = center)
            drawLine(color, Offset(center.x - arm, center.y), Offset(center.x + arm, center.y), 1.2.dp.toPx())
            drawLine(color, Offset(center.x, center.y - arm), Offset(center.x, center.y + arm), 1.2.dp.toPx())
        }
        else -> {
            drawCircle(
                color = color,
                radius = radius,
                center = center,
                style = Stroke(
                    width = 1.3.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
                )
            )
        }
    }
}
