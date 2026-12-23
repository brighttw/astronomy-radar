package com.astronomyradar.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.astronomyradar.app.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "radar_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val DAILY_BRIEFING_ENABLED = booleanPreferencesKey("daily_briefing_enabled")
        val BRIEFING_HOUR = intPreferencesKey("briefing_hour")
        val BRIEFING_MINUTE = intPreferencesKey("briefing_minute")
        val HIGH_PRIORITY_ALERTS_ENABLED = booleanPreferencesKey("high_priority_alerts_enabled")
        val SHOW_PHENOMENA_APOD = booleanPreferencesKey("show_phenomena_apod")
        val SHOW_SPACE_NEWS = booleanPreferencesKey("show_space_news")
        val SHOW_ROCKET_LAUNCHES = booleanPreferencesKey("show_rocket_launches")
        val SHOW_LOCAL_SKY = booleanPreferencesKey("show_local_sky")
        val SHOW_SPACE_WEATHER = booleanPreferencesKey("show_space_weather")
        val CITY_NAME = stringPreferencesKey("city_name")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val NOTIFIED_ALERT_IDS = stringSetPreferencesKey("notified_alert_ids")
        val NIGHT_VISION_ENABLED = booleanPreferencesKey("night_vision_enabled")
        val LAST_UPDATE_CHECK_EPOCH_MILLIS = longPreferencesKey("last_update_check_epoch_millis")
        val SKIPPED_UPDATE_VERSION_CODE = intPreferencesKey("skipped_update_version_code")
        val FINDER_ZENITH_CORRECTION_CSV = stringPreferencesKey("finder_zenith_correction_csv")
        val FINDER_AZIMUTH_OFFSET_DEG = doublePreferencesKey("finder_azimuth_offset_deg")
        val FINDER_ALTITUDE_OFFSET_DEG = doublePreferencesKey("finder_altitude_offset_deg")
        val FINDER_AR_BACKDROP_DIM_ALPHA = floatPreferencesKey("finder_ar_backdrop_dim_alpha")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            dailyBriefingEnabled = prefs[Keys.DAILY_BRIEFING_ENABLED] ?: true,
            briefingHour = prefs[Keys.BRIEFING_HOUR] ?: 8,
            briefingMinute = prefs[Keys.BRIEFING_MINUTE] ?: 0,
            highPriorityAlertsEnabled = prefs[Keys.HIGH_PRIORITY_ALERTS_ENABLED] ?: true,
            showPhenomenaAndApod = prefs[Keys.SHOW_PHENOMENA_APOD] ?: true,
            showSpaceNews = prefs[Keys.SHOW_SPACE_NEWS] ?: true,
            showRocketLaunches = prefs[Keys.SHOW_ROCKET_LAUNCHES] ?: true,
            showLocalSky = prefs[Keys.SHOW_LOCAL_SKY] ?: true,
            showSpaceWeather = prefs[Keys.SHOW_SPACE_WEATHER] ?: true,
            cityName = prefs[Keys.CITY_NAME] ?: "台北市",
            latitude = prefs[Keys.LATITUDE] ?: 25.0330,
            longitude = prefs[Keys.LONGITUDE] ?: 121.5654,
            notifiedAlertIds = prefs[Keys.NOTIFIED_ALERT_IDS] ?: emptySet(),
            nightVisionEnabled = prefs[Keys.NIGHT_VISION_ENABLED] ?: false,
            lastUpdateCheckEpochMillis = prefs[Keys.LAST_UPDATE_CHECK_EPOCH_MILLIS] ?: 0L,
            skippedUpdateVersionCode = prefs[Keys.SKIPPED_UPDATE_VERSION_CODE] ?: 0,
            finderZenithCorrectionCsv = prefs[Keys.FINDER_ZENITH_CORRECTION_CSV] ?: "",
            finderAzimuthOffsetDeg = prefs[Keys.FINDER_AZIMUTH_OFFSET_DEG] ?: 0.0,
            finderAltitudeOffsetDeg = prefs[Keys.FINDER_ALTITUDE_OFFSET_DEG] ?: 0.0,
            finderArBackdropDimAlpha = prefs[Keys.FINDER_AR_BACKDROP_DIM_ALPHA] ?: 0.22f
        )
    }

    suspend fun current(): UserPreferences = preferencesFlow.first()

    suspend fun setDailyBriefingEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DAILY_BRIEFING_ENABLED] = enabled }
    }

    suspend fun setBriefingTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.BRIEFING_HOUR] = hour
            it[Keys.BRIEFING_MINUTE] = minute
        }
    }

    suspend fun setHighPriorityAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HIGH_PRIORITY_ALERTS_ENABLED] = enabled }
    }

    suspend fun setCategoryEnabled(category: CategoryType, enabled: Boolean) {
        context.dataStore.edit { prefs ->
            when (category) {
                CategoryType.PHENOMENA_APOD -> prefs[Keys.SHOW_PHENOMENA_APOD] = enabled
                CategoryType.SPACE_NEWS -> prefs[Keys.SHOW_SPACE_NEWS] = enabled
                CategoryType.ROCKET_LAUNCHES -> prefs[Keys.SHOW_ROCKET_LAUNCHES] = enabled
                CategoryType.LOCAL_SKY -> prefs[Keys.SHOW_LOCAL_SKY] = enabled
                CategoryType.SPACE_WEATHER -> prefs[Keys.SHOW_SPACE_WEATHER] = enabled
            }
        }
    }

    suspend fun setLocation(cityName: String, latitude: Double, longitude: Double) {
        context.dataStore.edit {
            it[Keys.CITY_NAME] = cityName
            it[Keys.LATITUDE] = latitude
            it[Keys.LONGITUDE] = longitude
        }
    }

    suspend fun setNightVisionEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NIGHT_VISION_ENABLED] = enabled }
    }

    suspend fun setLastUpdateCheckEpochMillis(epochMillis: Long) {
        context.dataStore.edit { it[Keys.LAST_UPDATE_CHECK_EPOCH_MILLIS] = epochMillis }
    }

    suspend fun setSkippedUpdateVersionCode(versionCode: Int) {
        context.dataStore.edit { it[Keys.SKIPPED_UPDATE_VERSION_CODE] = versionCode }
    }

    suspend fun saveFinderCalibration(
        zenithCorrectionCsv: String,
        azimuthOffsetDeg: Double,
        altitudeOffsetDeg: Double
    ) {
        context.dataStore.edit {
            it[Keys.FINDER_ZENITH_CORRECTION_CSV] = zenithCorrectionCsv
            it[Keys.FINDER_AZIMUTH_OFFSET_DEG] = azimuthOffsetDeg
            it[Keys.FINDER_ALTITUDE_OFFSET_DEG] = altitudeOffsetDeg
        }
    }

    suspend fun clearFinderCalibration() {
        context.dataStore.edit {
            it[Keys.FINDER_ZENITH_CORRECTION_CSV] = ""
            it[Keys.FINDER_AZIMUTH_OFFSET_DEG] = 0.0
            it[Keys.FINDER_ALTITUDE_OFFSET_DEG] = 0.0
        }
    }

    suspend fun setFinderArBackdropDimAlpha(alpha: Float) {
        context.dataStore.edit { it[Keys.FINDER_AR_BACKDROP_DIM_ALPHA] = alpha.coerceIn(0f, 0.75f) }
    }

    suspend fun markAlertNotified(alertId: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.NOTIFIED_ALERT_IDS] ?: emptySet()
            val updated = (current.toList().takeLast(20) + alertId).toSet()
            prefs[Keys.NOTIFIED_ALERT_IDS] = updated
        }
    }

    enum class CategoryType {
        PHENOMENA_APOD,
        SPACE_NEWS,
        ROCKET_LAUNCHES,
        LOCAL_SKY,
        SPACE_WEATHER
    }
}
