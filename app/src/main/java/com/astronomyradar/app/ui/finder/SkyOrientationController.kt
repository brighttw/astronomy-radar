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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.sqrt

@Immutable
data class SkyOrientationUiState(
    val azimuthDeg: Double,
    val altitudeDeg: Double,
    val rollDeg: Double,
    val rotationMatrixTrueEnu: List<Float>,
    val leveledScreenMatrixTrueEnu: List<Float>,
    val rawDeviceGravityUp: SkyOrientationMath.Vec3,
    val calibratedScreenUp: SkyOrientationMath.Vec3,
    val angularSpeedDegPerSec: Double,
    val magneticFieldUt: Float?,
    val estimatedHeadingErrorDeg: Double?,
    val magneticDeclinationDeg: Double,
    val hasMagneticInterference: Boolean,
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
    val geoRotationSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
    }
    val gravitySensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
    }
    val accelSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    val magSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
    }
    val gyroSensor = remember(sensorManager) {
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    }

    val activeRotationSensor = rotationSensor ?: geoRotationSensor
    val hasFallbackPair = (gravitySensor != null || accelSensor != null) && magSensor != null
    val hasHardwareSensor = activeRotationSensor != null || hasFallbackPair
    val effectiveManual = manualModeRequested || !hasHardwareSensor

    var rawDeviceMatrixTrue by remember {
        mutableStateOf(SkyOrientationMath.buildManualRotationMatrix(180.0, 40.0).toList())
    }
    var displayRotation by remember { mutableIntStateOf(currentDisplayRotation(context)) }
    var needsCalibration by remember { mutableStateOf(false) }
    var angularSpeedDegPerSec by remember { mutableDoubleStateOf(0.0) }
    var magneticFieldUt by remember { mutableStateOf<Float?>(null) }
    var estimatedHeadingErrorDeg by remember { mutableStateOf<Double?>(null) }
    var hasMagneticInterference by remember { mutableStateOf(false) }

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
            angularSpeedDegPerSec = 0.0
            onDispose { }
        } else {
            val usingRotationVector = activeRotationSensor != null
            val hasMagSensor = magSensor != null
            val hasGyroSensor = gyroSensor != null
            var smoothedQuat: SkyOrientationMath.Quaternion? = null
            var prevSpeedQuat: SkyOrientationMath.Quaternion? = null
            var prevSpeedTimestampNs: Long = 0L
            var smoothedSpeed = 0.0
            var hasGyroSample = false
            var magAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
            var rotAccuracy = SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
            var curHeadingErrDeg: Double? = null
            var curInterference = false

            val rotationMatrix = FloatArray(9)
            val truncatedVector = FloatArray(4)
            val gravOrAccelReading = FloatArray(3)
            val magReading = FloatArray(3)
            var hasGravOrAccel = false
            var hasMagForMatrix = false

            fun refreshCalibrationFlag() {
                val lowAccuracy = (hasMagSensor && magAccuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW) ||
                    (usingRotationVector && rotAccuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW)
                val highHeadingError = (curHeadingErrDeg ?: 0.0) > 20.0
                needsCalibration = lowAccuracy || highHeadingError || curInterference
            }

            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    when (event.sensor.type) {
                        Sensor.TYPE_GYROSCOPE -> {
                            val gx = event.values[0].toDouble()
                            val gy = event.values[1].toDouble()
                            val gz = event.values[2].toDouble()
                            val rawDegPerSec = sqrt(gx * gx + gy * gy + gz * gz) * (180.0 / PI)
                            smoothedSpeed = if (hasGyroSample) {
                                smoothedSpeed + 0.25 * (rawDegPerSec - smoothedSpeed)
                            } else {
                                hasGyroSample = true
                                rawDegPerSec
                            }
                            angularSpeedDegPerSec = smoothedSpeed
                            return
                        }
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            val bx = event.values[0]
                            val by = event.values[1]
                            val bz = event.values[2]
                            val fieldUt = sqrt(bx * bx + by * by + bz * bz)
                            magneticFieldUt = fieldUt
                            curInterference = fieldUt !in 20f..75f
                            hasMagneticInterference = curInterference
                            magAccuracy = event.accuracy
                            refreshCalibrationFlag()

                            if (usingRotationVector) return
                            if (!hasMagForMatrix) {
                                System.arraycopy(event.values, 0, magReading, 0, 3)
                                hasMagForMatrix = true
                            } else {
                                for (i in 0..2) {
                                    magReading[i] += 0.2f * (event.values[i] - magReading[i])
                                }
                            }
                            if (!hasGravOrAccel || !SensorManager.getRotationMatrix(rotationMatrix, null, gravOrAccelReading, magReading)) {
                                return
                            }
                        }
                        Sensor.TYPE_ROTATION_VECTOR,
                        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
                            val vec = if (event.values.size > 4) {
                                System.arraycopy(event.values, 0, truncatedVector, 0, 4)
                                truncatedVector
                            } else {
                                event.values
                            }
                            SensorManager.getRotationMatrixFromVector(rotationMatrix, vec)
                            rotAccuracy = event.accuracy
                            if (event.values.size >= 5) {
                                val errRad = event.values[4]
                                if (errRad >= 0f && errRad.isFinite()) {
                                    val errDeg = errRad.toDouble() * (180.0 / PI)
                                    curHeadingErrDeg = errDeg
                                    estimatedHeadingErrorDeg = errDeg
                                }
                            }
                            refreshCalibrationFlag()
                        }
                        Sensor.TYPE_GRAVITY -> {
                            if (usingRotationVector) return
                            System.arraycopy(event.values, 0, gravOrAccelReading, 0, 3)
                            hasGravOrAccel = true
                            if (!hasMagForMatrix || !SensorManager.getRotationMatrix(rotationMatrix, null, gravOrAccelReading, magReading)) {
                                return
                            }
                        }
                        Sensor.TYPE_ACCELEROMETER -> {
                            if (usingRotationVector || gravitySensor != null) return
                            if (!hasGravOrAccel) {
                                System.arraycopy(event.values, 0, gravOrAccelReading, 0, 3)
                                hasGravOrAccel = true
                            } else {
                                for (i in 0..2) {
                                    gravOrAccelReading[i] += 0.2f * (event.values[i] - gravOrAccelReading[i])
                                }
                            }
                            if (!hasMagForMatrix || !SensorManager.getRotationMatrix(rotationMatrix, null, gravOrAccelReading, magReading)) {
                                return
                            }
                        }
                        else -> return
                    }

                    // Smooth in device frame BEFORE display remapping to prevent rotation-change spins.
                    val rDevToTrue = SkyOrientationMath.rotationMatrixMagToTrueEnu(rotationMatrix, declinationDeg)
                    val qCur = SkyOrientationMath.rotationMatrixToQuaternion(rDevToTrue)
                    val qNext = SkyOrientationMath.adaptiveSlerpQuaternion(
                        previous = smoothedQuat,
                        current = qCur
                    )
                    smoothedQuat = qNext
                    rawDeviceMatrixTrue = SkyOrientationMath.quaternionToRotationMatrix(qNext).toList()

                    val curRot = currentDisplayRotation(context)
                    if (curRot != displayRotation) {
                        displayRotation = curRot
                    }

                    if (!hasGyroSensor) {
                        val prevQ = prevSpeedQuat
                        val prevTs = prevSpeedTimestampNs
                        if (prevQ != null && prevTs > 0L) {
                            val dtSec = (event.timestamp - prevTs) / 1e9
                            if (dtSec in 0.001..1.0) {
                                val rawDegPerSec = SkyOrientationMath.quaternionAngleDeg(prevQ, qCur) / dtSec
                                smoothedSpeed = smoothedSpeed + 0.25 * (rawDegPerSec - smoothedSpeed)
                                angularSpeedDegPerSec = smoothedSpeed
                            }
                        }
                        prevSpeedQuat = qCur
                        prevSpeedTimestampNs = event.timestamp
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                    when (sensor.type) {
                        Sensor.TYPE_MAGNETIC_FIELD -> {
                            magAccuracy = accuracy
                            refreshCalibrationFlag()
                        }
                        Sensor.TYPE_ROTATION_VECTOR,
                        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> {
                            rotAccuracy = accuracy
                            refreshCalibrationFlag()
                        }
                    }
                }
            }

            if (activeRotationSensor != null) {
                sensorManager.registerListener(listener, activeRotationSensor, SensorManager.SENSOR_DELAY_GAME)
                if (magSensor != null) {
                    sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
                }
            } else {
                val upSensor = gravitySensor ?: accelSensor
                if (upSensor != null) {
                    sensorManager.registerListener(listener, upSensor, SensorManager.SENSOR_DELAY_GAME)
                }
                if (magSensor != null) {
                    sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_GAME)
                }
            }
            if (gyroSensor != null) {
                sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_UI)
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
        rawDeviceMatrixTrue,
        displayRotation,
        angularSpeedDegPerSec,
        magneticFieldUt,
        estimatedHeadingErrorDeg,
        declinationDeg,
        hasMagneticInterference,
        needsCalibration,
        calibration
    ) {
        if (effectiveManual) {
            val manualMat = SkyOrientationMath.buildManualRotationMatrix(
                azimuthDeg = SkyOrientationMath.normalizeCompassAzimuthDeg(manualAzimuthDeg),
                altitudeDeg = manualAltitudeDeg.coerceIn(-90.0, 90.0)
            )
            val upVec = SkyOrientationMath.extractGravityUpFromMatrix(manualMat)
            val angles = SkyOrientationMath.enuVectorToAngles(SkyOrientationMath.rotationMatrixToBackRayEnu(manualMat))
            val roll = SkyOrientationMath.computeRollDeg(manualMat)
            val matList = manualMat.toList()
            SkyOrientationUiState(
                azimuthDeg = angles.azimuthDeg,
                altitudeDeg = angles.altitudeDeg,
                rollDeg = roll,
                rotationMatrixTrueEnu = matList,
                leveledScreenMatrixTrueEnu = matList,
                rawDeviceGravityUp = upVec,
                calibratedScreenUp = upVec,
                angularSpeedDegPerSec = 0.0,
                magneticFieldUt = magneticFieldUt,
                estimatedHeadingErrorDeg = null,
                magneticDeclinationDeg = declinationDeg,
                hasMagneticInterference = false,
                hasHardwareSensor = hasHardwareSensor,
                needsCalibration = false,
                isManualMode = true
            )
        } else {
            val rawDevArr = rawDeviceMatrixTrue.toFloatArray()
            val rawDeviceGravityUp = SkyOrientationMath.extractGravityUpFromMatrix(rawDevArr)
            val leveledDevArr = SkyOrientationMath.applyDeviceZenithCalibration(rawDevArr, calibration)
            val leveledScreenArr = SkyOrientationMath.remapRotationMatrixForDisplay(leveledDevArr, displayRotation)
            val calibratedScreenUp = SkyOrientationMath.extractGravityUpFromMatrix(leveledScreenArr)
            val calibratedArr = SkyOrientationMath.applyUserOffsets(leveledScreenArr, calibration)
            val calibratedBackRay = SkyOrientationMath.rotationMatrixToBackRayEnu(calibratedArr)
            val angles = SkyOrientationMath.enuVectorToAngles(calibratedBackRay)
            val roll = SkyOrientationMath.computeRollDeg(calibratedArr)

            SkyOrientationUiState(
                azimuthDeg = angles.azimuthDeg,
                altitudeDeg = angles.altitudeDeg,
                rollDeg = roll,
                rotationMatrixTrueEnu = calibratedArr.toList(),
                leveledScreenMatrixTrueEnu = leveledScreenArr.toList(),
                rawDeviceGravityUp = rawDeviceGravityUp,
                calibratedScreenUp = calibratedScreenUp,
                angularSpeedDegPerSec = angularSpeedDegPerSec,
                magneticFieldUt = magneticFieldUt,
                estimatedHeadingErrorDeg = estimatedHeadingErrorDeg,
                magneticDeclinationDeg = declinationDeg,
                hasMagneticInterference = hasMagneticInterference,
                hasHardwareSensor = hasHardwareSensor,
                needsCalibration = needsCalibration,
                isManualMode = false
            )
        }
    }
}
