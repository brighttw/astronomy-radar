package com.astronomyradar.app.ui.finder

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

@Immutable
data class SkyOrientationUiState(
    val azimuthDeg: Double,
    val altitudeDeg: Double,
    val hasHardwareSensor: Boolean,
    val needsCalibration: Boolean,
    val isManualMode: Boolean
)

@Composable
fun rememberSkyOrientationState(
    latitude: Double,
    longitude: Double,
    manualModeRequested: Boolean,
    manualAzimuthDeg: Double,
    manualAltitudeDeg: Double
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

    var sensorAzimuth by remember { mutableDoubleStateOf(180.0) }
    var sensorAltitude by remember { mutableDoubleStateOf(40.0) }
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
            var smoothedVec: SkyOrientationMath.Vec3? = null
            val rotationMatrix = FloatArray(9)
            val accelReading = FloatArray(3)
            val magReading = FloatArray(3)
            var hasAccel = false
            var hasMag = false

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val rawVec = when (event.sensor.type) {
                        Sensor.TYPE_ROTATION_VECTOR -> {
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                            SkyOrientationMath.rotationMatrixToBackRayEnu(rotationMatrix)
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            System.arraycopy(event.values, 0, accelReading, 0, 3)
                            hasAccel = true
                            if (!hasMag) return
                            if (!SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)) return
                            SkyOrientationMath.rotationMatrixToBackRayEnu(rotationMatrix)
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            System.arraycopy(event.values, 0, magReading, 0, 3)
                            hasMag = true
                            if (!hasAccel) return
                            if (!SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magReading)) return
                            SkyOrientationMath.rotationMatrixToBackRayEnu(rotationMatrix)
                        }
                        else -> return
                    }

                    val nextVec = SkyOrientationMath.smoothUnitVector(smoothedVec, rawVec)
                    smoothedVec = nextVec
                    val angles = SkyOrientationMath.enuVectorToAngles(nextVec, declinationDeg)
                    sensorAzimuth = angles.azimuthDeg
                    sensorAltitude = angles.altitudeDeg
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

    return if (effectiveManual) {
        SkyOrientationUiState(
            azimuthDeg = ((manualAzimuthDeg % 360.0) + 360.0) % 360.0,
            altitudeDeg = manualAltitudeDeg.coerceIn(-90.0, 90.0),
            hasHardwareSensor = hasHardwareSensor,
            needsCalibration = false,
            isManualMode = true
        )
    } else {
        SkyOrientationUiState(
            azimuthDeg = sensorAzimuth,
            altitudeDeg = sensorAltitude,
            hasHardwareSensor = true,
            needsCalibration = needsCalibration,
            isManualMode = false
        )
    }
}
