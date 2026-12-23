package com.astronomyradar.app.ui.finder

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.astronomyradar.app.data.model.LiveSkyTargetPosition
import com.astronomyradar.app.ui.passport.ObservationLogDraft
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.ui.today.BadgeTone
import com.astronomyradar.app.ui.today.StatusBadge
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkyFinderScreen(
    uiState: SkyFinderUiState,
    isArMode: Boolean,
    onArModeChange: (Boolean) -> Unit,
    onSelectTarget: (String) -> Unit,
    onLogTarget: (ObservationLogDraft) -> Unit,
    onToggleNightVision: () -> Unit,
    onOpenSettings: () -> Unit,
    onCalibrateZenith: (SkyOrientationMath.Vec3) -> Boolean,
    onAlignTargetToCenter: (FloatArray, Double, Double) -> Boolean,
    onAdjustManualAlignment: (Double, Double) -> Unit,
    onCommitManualAlignment: () -> Unit,
    onResetCalibration: () -> Unit,
    onBackdropDimChange: (Float) -> Unit
) {
    val context = LocalContext.current
    val ext = RadarTheme.extendedColors
    val haptic = LocalHapticFeedback.current
    val target = uiState.selectedTarget

    var manualModeRequested by remember { mutableStateOf(false) }
    var manualAzimuthDeg by remember { mutableDoubleStateOf(180.0) }
    var manualAltitudeDeg by remember { mutableDoubleStateOf(35.0) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var isLocked by remember { mutableStateOf(false) }
    var showCameraDeniedDialog by remember { mutableStateOf(false) }
    var noBackCameraNotice by remember { mutableStateOf(false) }
    var calibrationTab by remember { mutableStateOf<SkyCalibrationTab?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onArModeChange(true)
        } else {
            showCameraDeniedDialog = true
        }
    }

    fun requestEnterArMode() {
        if (!hasBackCamera(context)) {
            noBackCameraNotice = true
            return
        }
        noBackCameraNotice = false
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            onArModeChange(true)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    BackHandler(enabled = isArMode) {
        onArModeChange(false)
    }

    val orientation = rememberSkyOrientationState(
        latitude = uiState.prefs.latitude,
        longitude = uiState.prefs.longitude,
        manualModeRequested = manualModeRequested,
        manualAzimuthDeg = manualAzimuthDeg,
        manualAltitudeDeg = manualAltitudeDeg,
        calibration = uiState.calibration
    )

    val rScreenToTrue = remember(orientation.rotationMatrixTrueEnu) {
        if (orientation.rotationMatrixTrueEnu.size >= 9) {
            orientation.rotationMatrixTrueEnu.toFloatArray()
        } else {
            SkyOrientationMath.identity3x3()
        }
    }

    val projection = remember(rScreenToTrue, target) {
        if (target == null) null
        else SkyOrientationMath.projectTargetOnRadar3d(
            rScreenToTrueEnu = rScreenToTrue,
            targetAzDeg = target.azimuthDeg,
            targetAltDeg = target.altitudeDeg
        )
    }

    LaunchedEffect(projection?.angularErrorDeg) {
        val err = projection?.angularErrorDeg ?: 999.0
        val nextLocked = SkyOrientationMath.updateLockState(isLocked, err)
        if (nextLocked && !isLocked) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        isLocked = nextLocked
    }

    if (isArMode) {
        ArSkyHudScreen(
            uiState = uiState,
            orientation = orientation,
            isLocked = isLocked,
            onExitAr = { onArModeChange(false) },
            onOpenTargetPicker = { showTargetPicker = true },
            onSelectTarget = onSelectTarget,
            onToggleNightVision = onToggleNightVision,
            onLogTarget = onLogTarget,
            onCalibrateZenith = onCalibrateZenith,
            onAlignTargetToCenter = onAlignTargetToCenter,
            onAdjustManualAlignment = onAdjustManualAlignment,
            onCommitManualAlignment = onCommitManualAlignment,
            onResetCalibration = onResetCalibration,
            onBackdropDimChange = onBackdropDimChange,
            onManualDrag = { dx, dy ->
                manualAzimuthDeg = ((manualAzimuthDeg - dx * 0.28) % 360.0 + 360.0) % 360.0
                manualAltitudeDeg = (manualAltitudeDeg + dy * 0.25).coerceIn(-20.0, 90.0)
            }
        )
    } else {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = {
                        Surface(
                            onClick = { showTargetPicker = true },
                            shape = MaterialTheme.shapes.small,
                            color = ext.infoContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.defaultMinSize(minHeight = 40.dp)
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
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "切換目標",
                                    tint = ext.onInfoContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { requestEnterArMode() },
                            modifier = Modifier.testTag("ar_mode_toggle_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ViewInAr,
                                contentDescription = "切換 AR 實景",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = {
                                calibrationTab = if (calibrationTab == null) {
                                    SkyCalibrationTab.ZENITH_LEVEL
                                } else {
                                    null
                                }
                            },
                            modifier = Modifier.testTag("radar_calibrate_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "雷達校正與水平歸零",
                                tint = if (calibrationTab != null || uiState.hasActiveCalibration || orientation.needsCalibration) {
                                    ext.liveAccent
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                        if (orientation.hasHardwareSensor) {
                            IconButton(onClick = { manualModeRequested = !manualModeRequested }) {
                                Icon(
                                    imageVector = if (orientation.isManualMode) Icons.Rounded.TouchApp else Icons.Rounded.Sensors,
                                    contentDescription = if (orientation.isManualMode) "切回感測器追蹤" else "切換手動模擬",
                                    tint = if (orientation.isManualMode) ext.liveAccent else MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = onToggleNightVision) {
                            Icon(
                                imageVector = if (uiState.prefs.nightVisionEnabled) Icons.Rounded.BrightnessHigh else Icons.Rounded.Brightness2,
                                contentDescription = "切換紅光護眼",
                                tint = if (uiState.prefs.nightVisionEnabled) ext.liveAccent else MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "設定",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = RadarSpacing.MD, vertical = RadarSpacing.SM),
                verticalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
            ) {
                if (noBackCameraNotice) {
                    StatusBadge(
                        text = "此裝置未偵測到後置鏡頭，將維持純深空雷達模式",
                        tone = BadgeTone.InfoEvent
                    )
                }
                // Calibration or mode banner
                if (orientation.hasMagneticInterference) {
                    StatusBadge(
                        text = "磁場異常：請遠離金屬或磁吸保護殼以確保方位準確",
                        tone = BadgeTone.Critical
                    )
                } else if (orientation.needsCalibration) {
                    StatusBadge(
                        text = "羅盤精度偏低：請以 8 字形晃動手機或點擊右上角校正",
                        tone = BadgeTone.LiveAlert
                    )
                } else if (orientation.isManualMode) {
                    StatusBadge(
                        text = if (orientation.hasHardwareSensor) "手動模擬模式：拖曳雷達盤調整方位與仰角" else "裝置無旋轉感測器：已啟用手動拖曳模擬",
                        tone = BadgeTone.InfoEvent
                    )
                } else if (orientation.altitudeDeg < -20.0 && calibrationTab == null) {
                    StatusBadge(
                        text = "請舉起手機並將背面朝向天空以追蹤目標",
                        tone = BadgeTone.InfoEvent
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

                AnimatedVisibility(visible = calibrationTab != null) {
                    val curTab = calibrationTab ?: SkyCalibrationTab.ZENITH_LEVEL
                    SkyCalibrationPanel(
                        activeTab = curTab,
                        onTabChange = { calibrationTab = it },
                        isArMode = false,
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

                if (target != null && !target.isAboveHorizon) {
                    StatusBadge(
                        text = "此目標目前位於地平線下（仰角 ${"%.1f".format(target.altitudeDeg)}°）",
                        tone = BadgeTone.Critical
                    )
                }

                // Main Radar Reticle Canvas
                val lockColor by animateColorAsState(
                    targetValue = if (isLocked) ext.optimalStatus else MaterialTheme.colorScheme.primary,
                    animationSpec = tween(220),
                    label = "radar_lock_color"
                )
                val borderColor = ext.borderStrong
                val targetBeaconColor = if (isLocked) ext.optimalStatus else ext.liveAccent

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .padding(RadarSpacing.XS)
                        .then(
                            if (orientation.isManualMode) {
                                Modifier.pointerInput(Unit) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        manualAzimuthDeg = ((manualAzimuthDeg - dragAmount.x * 0.28) % 360.0 + 360.0) % 360.0
                                        manualAltitudeDeg = (manualAltitudeDeg + dragAmount.y * 0.25).coerceIn(-20.0, 90.0)
                                    }
                                }
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxRadius = size.minDimension / 2f * 0.90f

                        // Outer 45° ring, Mid 20° ring, Inner 5° lock ring
                        drawCircle(
                            color = borderColor,
                            radius = maxRadius,
                            center = center,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                        drawCircle(
                            color = borderColor.copy(alpha = 0.65f),
                            radius = maxRadius * (20f / 45f),
                            center = center,
                            style = Stroke(width = 1.dp.toPx())
                        )
                        drawCircle(
                            color = lockColor.copy(alpha = if (isLocked) 0.9f else 0.45f),
                            radius = maxRadius * (5f / 45f),
                            center = center,
                            style = Stroke(width = if (isLocked) 2.5.dp.toPx() else 1.5.dp.toPx())
                        )

                        // Crosshairs
                        drawLine(
                            color = borderColor.copy(alpha = 0.45f),
                            start = Offset(center.x - maxRadius, center.y),
                            end = Offset(center.x + maxRadius, center.y),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            color = borderColor.copy(alpha = 0.45f),
                            start = Offset(center.x, center.y - maxRadius),
                            end = Offset(center.x, center.y + maxRadius),
                            strokeWidth = 1.dp.toPx()
                        )

                        // Center reticle dot
                        drawCircle(
                            color = lockColor,
                            radius = 4.dp.toPx(),
                            center = center
                        )

                        // Target beacon or edge pointer
                        if (projection != null) {
                            val px = center.x + projection.offsetX * maxRadius
                            val py = center.y - projection.offsetY * maxRadius
                            val targetOffset = Offset(px, py)

                            // Guiding vector line from center to target
                            drawLine(
                                color = targetBeaconColor.copy(alpha = 0.35f),
                                start = center,
                                end = targetOffset,
                                strokeWidth = 1.5.dp.toPx()
                            )

                            if (projection.isOutOfRange) {
                                // Draw directional chevron on the outer circle
                                val angleRad = atan2((py - center.y).toDouble(), (px - center.x).toDouble())
                                val tipRadius = maxRadius + 8.dp.toPx()
                                val tip = Offset(
                                    (center.x + tipRadius * cos(angleRad)).toFloat(),
                                    (center.y + tipRadius * sin(angleRad)).toFloat()
                                )
                                val baseLeft = Offset(
                                    (center.x + (maxRadius - 6.dp.toPx()) * cos(angleRad - 0.14)).toFloat(),
                                    (center.y + (maxRadius - 6.dp.toPx()) * sin(angleRad - 0.14)).toFloat()
                                )
                                val baseRight = Offset(
                                    (center.x + (maxRadius - 6.dp.toPx()) * cos(angleRad + 0.14)).toFloat(),
                                    (center.y + (maxRadius - 6.dp.toPx()) * sin(angleRad + 0.14)).toFloat()
                                )
                                val path = Path().apply {
                                    moveTo(tip.x, tip.y)
                                    lineTo(baseLeft.x, baseLeft.y)
                                    lineTo(baseRight.x, baseRight.y)
                                    close()
                                }
                                drawPath(path = path, color = targetBeaconColor)
                            } else {
                                // Target glow + core
                                drawCircle(
                                    color = targetBeaconColor.copy(alpha = 0.22f),
                                    radius = 16.dp.toPx(),
                                    center = targetOffset
                                )
                                drawCircle(
                                    color = targetBeaconColor,
                                    radius = 7.dp.toPx(),
                                    center = targetOffset
                                )
                            }
                        }
                    }

                    if (isLocked) {
                        Surface(
                            color = ext.optimalContainer,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, ext.optimalStatus),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = RadarSpacing.XS)
                        ) {
                            Text(
                                text = "TARGET LOCKED · 已鎖定目標",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.onOptimalContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Telemetry Bento Row
                if (target != null && projection != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RadarSpacing.SM)
                    ) {
                        TelemetryReadoutCard(
                            label = "目標方位 / 仰角",
                            primaryValue = "${target.azimuthDeg.roundToInt()}° / ${target.altitudeDeg.roundToInt()}°",
                            subText = "${target.directionText}方 · ${target.magnitudeText}",
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryReadoutCard(
                            label = "手機指向 / 偏角 Δ",
                            primaryValue = "${orientation.azimuthDeg.roundToInt()}° / ${orientation.altitudeDeg.roundToInt()}°",
                            subText = "夾角誤差 ${"%.1f".format(projection.angularErrorDeg)}°",
                            highlightColor = if (isLocked) ext.optimalStatus else ext.liveAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Target info + Quick Log button
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, ext.border)
                    ) {
                        Column(
                            modifier = Modifier.padding(RadarSpacing.MD),
                            verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${target.titleZh}（${target.subtitle}）",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusBadge(
                                    text = target.category.labelZh,
                                    tone = BadgeTone.InfoEvent,
                                    isPill = true
                                )
                            }
                            Text(
                                text = target.tipZh,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(RadarSpacing.XS))
                                Text("記錄此次觀測至護照")
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(RadarSpacing.MD))
            }
        }
    }

    if (showCameraDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showCameraDeniedDialog = false },
            containerColor = if (ext.isDark) ext.surfaceElevated else MaterialTheme.colorScheme.surface,
            title = { Text("需要相機權限以開啟 AR 實景") },
            text = {
                Text("相機僅用於即時疊加星圖與地平線 HUD，不會進行錄影、儲存或上傳任何影像。您也可以選擇繼續使用純深空雷達。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCameraDeniedDialog = false
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text("前往系統設定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCameraDeniedDialog = false }) {
                    Text("維持純雷達")
                }
            }
        )
    }

    if (showTargetPicker) {
        TargetPickerSheet(
            targets = uiState.allTargets,
            selectedId = target?.targetId,
            onSelect = { id ->
                onSelectTarget(id)
                showTargetPicker = false
            },
            onDismiss = { showTargetPicker = false }
        )
    }
}

@Composable
private fun TelemetryReadoutCard(
    label: String,
    primaryValue: String,
    subText: String,
    modifier: Modifier = Modifier,
    highlightColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary
) {
    val ext = RadarTheme.extendedColors
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, ext.border)
    ) {
        Column(
            modifier = Modifier.padding(RadarSpacing.SM),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.XXS)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = highlightColor
            )
            Text(
                text = subText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TargetPickerSheet(
    targets: List<LiveSkyTargetPosition>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = RadarTheme.extendedColors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var onlyAboveHorizon by remember { mutableStateOf(false) }

    val filtered = remember(targets, query, onlyAboveHorizon) {
        targets.filter { t ->
            val matchesHor = !onlyAboveHorizon || t.isAboveHorizon
            val q = query.trim()
            val matchesQ = q.isEmpty() ||
                t.code.contains(q, ignoreCase = true) ||
                t.titleZh.contains(q, ignoreCase = true) ||
                t.subtitle.contains(q, ignoreCase = true)
            matchesHor && matchesQ
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = if (ext.isDark) ext.surfaceElevated else MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RadarSpacing.MD)
                .padding(bottom = RadarSpacing.MD),
            verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
        ) {
            Text(
                text = "選擇尋星目標（${filtered.size}）",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                placeholder = { Text("搜尋 M42、木星、織女星、ISS...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            FilterChip(
                selected = onlyAboveHorizon,
                onClick = { onlyAboveHorizon = !onlyAboveHorizon },
                label = { Text("僅顯示目前地平線上目標") }
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                contentPadding = PaddingValues(vertical = RadarSpacing.XXS),
                verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)
            ) {
                items(filtered, key = { it.targetId }) { item ->
                    val isSelected = item.targetId == selectedId
                    Surface(
                        color = if (isSelected) ext.infoContainer else MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else ext.border
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(item.targetId) }
                    ) {
                        Row(
                            modifier = Modifier.padding(RadarSpacing.SM),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.code} · ${item.titleZh}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${item.category.labelZh} · ${item.subtitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${item.directionText} ${item.altitudeDeg.roundToInt()}°",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (item.isAboveHorizon) ext.optimalStatus else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = item.magnitudeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
