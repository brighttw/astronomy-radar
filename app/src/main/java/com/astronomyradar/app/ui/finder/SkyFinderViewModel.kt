package com.astronomyradar.app.ui.finder

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astronomyradar.app.data.local.RadarDatabase
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.data.model.CelestialCategory
import com.astronomyradar.app.data.model.LiveSkyTargetPosition
import com.astronomyradar.app.data.model.UserPreferences
import com.astronomyradar.app.data.remote.CelestialCatalog
import com.astronomyradar.app.data.remote.IssPassCalculator
import com.astronomyradar.app.data.remote.PlanetVisibilityCalculator
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import org.shredzone.commons.suncalc.MoonIllumination
import org.shredzone.commons.suncalc.MoonPosition
import java.time.Instant
import kotlin.math.roundToInt

@Immutable
data class SkyFinderUiState(
    val prefs: UserPreferences = UserPreferences(),
    val selectedTarget: LiveSkyTargetPosition? = null,
    val allTargets: List<LiveSkyTargetPosition> = emptyList(),
    val hasIssTle: Boolean = false,
    val calibration: SkyOrientationMath.ArCalibrationState = SkyOrientationMath.ArCalibrationState(),
    val hasActiveCalibration: Boolean = false,
    val arBackdropDimAlpha: Float = 0.22f
)

class SkyFinderViewModel(application: Application) : AndroidViewModel(application) {
    private val prefsRepo = UserPreferencesRepository(application)
    private val dao = RadarDatabase.getInstance(application).radarDao()

    private val selectedTargetIdFlow = MutableStateFlow("planet_木星")
    private val calibrationFlow = MutableStateFlow(SkyOrientationMath.ArCalibrationState())
    private val backdropDimFlow = MutableStateFlow(0.22f)

    private val tickerFlow: Flow<Instant> = flow {
        while (currentCoroutineContext().isActive) {
            emit(Instant.now())
            delay(1_000L)
        }
    }

    val uiState: StateFlow<SkyFinderUiState> = combine(
        prefsRepo.preferencesFlow,
        selectedTargetIdFlow,
        tickerFlow,
        calibrationFlow,
        backdropDimFlow
    ) { prefs, selectedId, now, calibration, dimAlpha ->
        val tle = dao.getTle(25544)
        val targets = computeAllLiveTargets(
            now = now,
            latitude = prefs.latitude,
            longitude = prefs.longitude,
            tlePair = tle?.let { it.line1 to it.line2 }
        )
        val selected = targets.firstOrNull { it.targetId == selectedId }
            ?: targets.firstOrNull { it.isAboveHorizon }
            ?: targets.firstOrNull()
        SkyFinderUiState(
            prefs = prefs,
            selectedTarget = selected,
            allTargets = targets,
            hasIssTle = tle != null,
            calibration = calibration,
            hasActiveCalibration = !calibration.isDefault,
            arBackdropDimAlpha = dimAlpha
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(3_000),
        initialValue = SkyFinderUiState()
    )

    fun selectTarget(targetId: String) {
        selectedTargetIdFlow.value = targetId
    }

    fun calibrateZenith(rawBackRayTrueEnu: SkyOrientationMath.Vec3): Boolean {
        val correction = SkyOrientationMath.computeZenithCorrectionMatrix(rawBackRayTrueEnu) ?: return false
        calibrationFlow.value = calibrationFlow.value.copy(zenithCorrection = correction)
        return true
    }

    fun adjustManualAlignment(deltaAzDeg: Double, deltaAltDeg: Double) {
        val cur = calibrationFlow.value
        val nextAz = ((cur.azimuthOffsetDeg + deltaAzDeg + 540.0) % 360.0) - 180.0
        val nextAlt = (cur.altitudeOffsetDeg + deltaAltDeg).coerceIn(-30.0, 30.0)
        calibrationFlow.value = cur.copy(
            azimuthOffsetDeg = nextAz,
            altitudeOffsetDeg = nextAlt
        )
    }

    fun resetCalibration() {
        calibrationFlow.value = SkyOrientationMath.ArCalibrationState()
    }

    fun setArBackdropDimAlpha(alpha: Float) {
        backdropDimFlow.value = alpha.coerceIn(0f, 0.75f)
    }

    private fun computeAllLiveTargets(
        now: Instant,
        latitude: Double,
        longitude: Double,
        tlePair: Pair<String, String>?
    ): List<LiveSkyTargetPosition> {
        val list = mutableListOf<LiveSkyTargetPosition>()

        // 1. Moon (commons-suncalc azimuth is 0°=South; convert to compass 0°=North)
        val moonPos = MoonPosition.compute().on(now).at(latitude, longitude).execute()
        val moonCompassAz = ((moonPos.azimuth + 180.0) % 360.0 + 360.0) % 360.0
        val moonIllum = (MoonIllumination.compute().on(now).execute().fraction * 100.0).roundToInt()
        list.add(
            LiveSkyTargetPosition(
                targetId = "moon",
                code = "MOON",
                titleZh = "月球",
                subtitle = "目前照明度 $moonIllum%",
                category = CelestialCategory.MOON,
                altitudeDeg = moonPos.altitude,
                azimuthDeg = moonCompassAz,
                directionText = PlanetVisibilityCalculator.azimuthToDirection(moonCompassAz),
                isAboveHorizon = moonPos.altitude > 0.0,
                magnitudeText = "-12.0 等",
                tipZh = "照明度較高時建議觀測月海邊緣明暗交界處（Terminator）的環形山陰影。",
                isLiveMoving = false
            )
        )

        // 2. Five naked-eye planets
        PlanetVisibilityCalculator.PLANET_NAMES_ZH.forEach { planetName ->
            val coords = PlanetVisibilityCalculator.computeHorizontal(planetName, now, latitude, longitude)
            if (coords != null) {
                list.add(
                    LiveSkyTargetPosition(
                        targetId = "planet_$planetName",
                        code = planetName,
                        titleZh = planetName,
                        subtitle = "肉眼行星 · 即時軌道計算",
                        category = CelestialCategory.PLANET,
                        altitudeDeg = coords.altitudeDeg,
                        azimuthDeg = coords.azimuthDeg,
                        directionText = PlanetVisibilityCalculator.azimuthToDirection(coords.azimuthDeg),
                        isAboveHorizon = coords.altitudeDeg > 0.0,
                        magnitudeText = "%+.1f 等".format(coords.approxMagnitude),
                        tipZh = "行星不閃爍且通常較恆星明亮，木星四顆伽利略衛星以雙筒即可分辨。",
                        isLiveMoving = false
                    )
                )
            }
        }

        // 3. ISS (if TLE cached)
        if (tlePair != null) {
            val iss = IssPassCalculator.computeCurrentPosition(
                line1 = tlePair.first,
                line2 = tlePair.second,
                time = now,
                latitude = latitude,
                longitude = longitude
            )
            if (iss != null) {
                list.add(
                    LiveSkyTargetPosition(
                        targetId = "sat_iss",
                        code = "ISS",
                        titleZh = "國際太空站",
                        subtitle = if (iss.isSunlit) "日照反射中（若夜空晴朗可見）" else "位於地球陰影中",
                        category = CelestialCategory.SATELLITE,
                        altitudeDeg = iss.altitudeDeg,
                        azimuthDeg = iss.azimuthDeg,
                        directionText = iss.directionText,
                        isAboveHorizon = iss.altitudeDeg > 0.0,
                        magnitudeText = "-3.0 等",
                        tipZh = "ISS 以每秒 7.66 公里高速移動，追蹤時請跟著雷達準星持續平移。",
                        isLiveMoving = true
                    )
                )
            }
        }

        // 4. 40 Catalog targets
        CelestialCatalog.ALL_TARGETS.forEach { target ->
            val pos = CelestialCatalog.equatorialToHorizontal(
                raHours = target.raHours,
                decDeg = target.decDeg,
                instant = now,
                obsLatDeg = latitude,
                obsLonDeg = longitude
            )
            list.add(
                LiveSkyTargetPosition(
                    targetId = target.id,
                    code = target.catalogCode,
                    titleZh = target.nameZh,
                    subtitle = "${target.constellationZh} · ${target.minEquipment.labelZh}",
                    category = target.category,
                    altitudeDeg = pos.altitudeDeg,
                    azimuthDeg = pos.azimuthDeg,
                    directionText = pos.directionText,
                    isAboveHorizon = pos.altitudeDeg > 0.0,
                    magnitudeText = "%.1f 等".format(target.magnitude),
                    tipZh = target.tipZh,
                    isLiveMoving = false
                )
            )
        }

        return list
    }
}
