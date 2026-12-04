package com.astronomyradar.app.ui.finder

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner

fun hasBackCamera(context: Context): Boolean {
    return runCatching {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
        manager.cameraIdList.any { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        }
    }.getOrDefault(false)
}

fun queryBackCameraFov(
    context: Context,
    viewportWidthPx: Int,
    viewportHeightPx: Int
): SkyOrientationMath.CameraFov {
    return runCatching {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return SkyOrientationMath.computeEffectiveCameraFov(0f, 0f, 0f, viewportWidthPx, viewportHeightPx)
        val backId = manager.cameraIdList.firstOrNull { id ->
            manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_BACK
        }
        if (backId == null) {
            return SkyOrientationMath.computeEffectiveCameraFov(0f, 0f, 0f, viewportWidthPx, viewportHeightPx)
        }
        val chars = manager.getCameraCharacteristics(backId)
        val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        val focalMm = focalLengths?.firstOrNull() ?: 0f
        SkyOrientationMath.computeEffectiveCameraFov(
            sensorWidthMm = sensorSize?.width ?: 0f,
            sensorHeightMm = sensorSize?.height ?: 0f,
            focalLengthMm = focalMm,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx
        )
    }.getOrElse {
        SkyOrientationMath.computeEffectiveCameraFov(0f, 0f, 0f, viewportWidthPx, viewportHeightPx)
    }
}

@Composable
fun ArCameraPreview(
    modifier: Modifier = Modifier,
    onFovMeasured: (SkyOrientationMath.CameraFov) -> Unit,
    onCameraError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnFovMeasured by rememberUpdatedState(onFovMeasured)
    val latestOnCameraError by rememberUpdatedState(onCameraError)

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }

    DisposableEffect(lifecycleOwner, previewView) {
        var disposed = false
        val future = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)

        future.addListener({
            if (disposed) return@addListener
            runCatching {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview
                )
            }.onFailure { err ->
                latestOnCameraError(err.localizedMessage ?: "相機預覽啟動失敗")
            }
        }, executor)

        onDispose {
            disposed = true
            runCatching { cameraProvider?.unbindAll() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier.onSizeChanged { size ->
            if (size.width > 0 && size.height > 0) {
                latestOnFovMeasured(queryBackCameraFov(context, size.width, size.height))
            }
        }
    )
}
