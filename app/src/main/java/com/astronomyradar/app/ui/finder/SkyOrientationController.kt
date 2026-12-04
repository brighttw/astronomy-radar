package com.astronomyradar.app.ui.finder

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Immutable
data class SkyOrientationUiState(
    val azimuthDeg: Double,
    val altitudeDeg: Double,
    val rollDeg: Double,
    val rotationMatrixTrueEnu: List<Float>,
    val rawBackRayTrueEnu: SkyOrientationMath.Vec3,
    val hasHardwareSensor: Boolean,
    val needsCalibration: Boolean,
    val isManualMode: Boolean
)

@Suppress("DEPRECATION")
private fun currentDisplayRotation(context: Context): Int {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.rotation ?: Surface.ROTATION_0
        } else {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
    }.getOrDefault(Surface.ROTATION_0)
}

@Composable
fun rememberSkyOrientationState(
    latitude: Double,
    longitude: Double,
    manualModeRequested: Boolean,
    manualAzimuthDeg: Double,
    manualAltitudeDeg: Double,
    calibration: SkyOrientationMath.ArCalibrationState = SkyOrientationMath.ArCalibrationState()
): SkyOrientationUiState {
    val context = LocalContext.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    }
    val rotationSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    }
    val accelSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    val magSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    }

    val hasHardwareSensor = rotationSensor != null || (accelSensor != null && magSensor != null)
    val effectiveManual = manualModeRequested || !hasHardwareSensor

    var rawSensorMatrixTrue by remember {
        mutableStateOf(SkyOrientationMath.buildManualRotationMatrix(180.0, 40.0).toList())
    }
    var needsCalibration by remember { mutableStateOf(false) }

    val declinationDeg = remember(latitude, longitude) {
        runCatching {
            GeomagneticField(
                latitude.toFloat(),
                longitude.toFloat(),
                0f,
                System.currentTimeMillis()
            ).declination.toDouble()
        }.getOrDefault(0.0)
    }

    DisposableEffect(sensorManager, hasHardwareSensor, effectiveManual, declinationDeg) {
        if (sensorManager == null || !hasHardwareSensor || effectiveManual) {
            onDispose { }
        } else {
            var smoothedQuat: SkyOrientationMath.Quaternion? = null
            val rotationMatrix = FloatArray(9)
            val accelReading = FloatArray(3)
            val magReading = FloatArray(3)
            var hasAccel = false
            var hasMag = false

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val hasMatrix = when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            true
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            System.arraycopy(event.values, 0, accelReading, 0, 3)
                            hasAccel = true
                            hasMag && SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            System.arraycopy(event.values, 0, magReading, 0, 3)
                            hasMag = true
                            hasAccel && SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)
                        }
                        else -> false
                    }
                    if (!hasMatrix) return

                    val remapped = SkyOrientationMath.remapRotationMatrixForDisplay(
                        rotationMatrix,
                        currentDisplayRotation(context)
                    )
                    val rTrueRaw = SkyOrientationMath.rotationMatrixMagToTrueEnu(remapped, declinationDeg)
                    val qNext = SkyOrientationMath.slerpQuaternion(
                        previous = smoothedQuat,
                        current = SkyOrientationMath.rotationMatrixToQuaternion(rTrueRaw)
                    )
                    smoothedQuat = qNext
                    rawSensorMatrixTrue = SkyOrientationMath.quaternionToRotationMatrix(qNext).toList()
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                    if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD || sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                        needsCalibration = accuracy == SensorManager.SENSOR_STATUS_UNRELIABLE ||
                            accuracy == SensorManager.SENSOR_STATUS_ACCURACY_LOW
                    }
                }
            }

            if (rotationSensor != null) {
                sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            } else {
                if (accelSensor != null) {
                    sensorManager.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
                }
                if (magSensor != null) {
                    sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
                }
            }

            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    return remember(
        effectiveManual,
        hasHardwareSensor,
        manualAzimuthDeg,
        manualAltitudeDeg,
        rawSensorMatrixTrue,
        needsCalibration,
        calibration
    ) {
        val baseArray = if (effectiveManual) {
            SkyOrientationMath.buildManualRotationMatrix(
                azimuthDeg = ((manualAzimuthDeg % 360.0) + 360.0) % 360.0,
                altitudeDeg = manualAltitudeDeg.coerceIn(-90.0, 90.0)
            )
        } else {
            rawSensorMatrixTrue.toFloatArray()
        }
        val rawBackRay = SkyOrientationMath.rotationMatrixToBackRayEnu(baseArray)
        val calibratedArray = SkyOrientationMath.applyCalibration(baseArray, calibration)
        val calibratedBackRay = SkyOrientationMath.rotationMatrixToBackRayEnu(calibratedArray)
        val angles = SkyOrientationMath.enuVectorToAngles(calibratedBackRay)
        val roll = SkyOrientationMath.computeRollDeg(calibratedArray)

        SkyOrientationUiState(
            azimuthDeg = angles.azimuthDeg,
            altitudeDeg = angles.altitudeDeg,
            rollDeg = roll,
            rotationMatrixTrueEnu = calibratedArray.toList(),
            rawBackRayTrueEnu = rawBackRay,
            hasHardwareSensor = hasHardwareSensor,
            needsCalibration = if (effectiveManual) false else needsCalibration,
            isManualMode = effectiveManual
        )
    }
}
