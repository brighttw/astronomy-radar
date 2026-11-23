package com.astronomyradar.app.data

import com.astronomyradar.app.data.local.RadarDao
import com.astronomyradar.app.data.local.RadarSnapshotEntity
import com.astronomyradar.app.data.local.UserPreferencesRepository
import com.astronomyradar.app.data.model.DailyRadarSnapshot
import com.astronomyradar.app.data.model.DataOriginMode
import com.astronomyradar.app.data.model.SourceProvenance
import com.astronomyradar.app.data.model.UserPreferences
import com.astronomyradar.app.data.remote.ApodDataSource
import com.astronomyradar.app.data.remote.HttpClientProvider
import com.astronomyradar.app.data.remote.LocalSkyDataSource
import com.astronomyradar.app.data.remote.PhenomenaDataSource
import com.astronomyradar.app.data.remote.RocketLaunchDataSource
import com.astronomyradar.app.data.remote.SpaceNewsDataSource
import com.astronomyradar.app.data.remote.SpaceWeatherDataSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class RadarSyncRepository(
    private val radarDao: RadarDao,
    private val prefsRepo: UserPreferencesRepository,
    private val apodSource: ApodDataSource = ApodDataSource(),
    private val phenomenaSource: PhenomenaDataSource = PhenomenaDataSource(),
    private val newsSource: SpaceNewsDataSource = SpaceNewsDataSource(),
    private val launchSource: RocketLaunchDataSource = RocketLaunchDataSource(),
    private val weatherSource: SpaceWeatherDataSource = SpaceWeatherDataSource(),
    private val localSkySource: LocalSkyDataSource = LocalSkyDataSource(radarDao),
    private val onSnapshotSaved: (suspend () -> Unit)? = null
) {

    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm:ss")
        .withZone(ZoneId.of("Asia/Taipei"))

    fun observeLatestSnapshot(): Flow<DailyRadarSnapshot?> {
        return radarDao.observeLatestSnapshot().map { entity ->
            entity?.let {
                runCatching {
                    HttpClientProvider.json.decodeFromString<DailyRadarSnapshot>(it.payloadJson)
                }.getOrNull()
            }
        }
    }

    suspend fun getLatestSnapshot(): DailyRadarSnapshot? {
        val entity = radarDao.getLatestSnapshot() ?: return null
        return runCatching {
            HttpClientProvider.json.decodeFromString<DailyRadarSnapshot>(entity.payloadJson)
        }.getOrNull()
    }

    suspend fun syncAll(prefsOverride: UserPreferences? = null): DailyRadarSnapshot = coroutineScope {
        val prefs = prefsOverride ?: prefsRepo.current()
        val previous = getLatestSnapshot()
        val errors = mutableListOf<String>()
        val provenances = previous?.provenances?.toMutableMap() ?: mutableMapOf()

        val apodDeferred = if (prefs.showPhenomenaAndApod) {
            async { runCatching { apodSource.fetchTodayApod() } }
        } else null

        val phenomenaDeferred = if (prefs.showPhenomenaAndApod) {
            async { runCatching { phenomenaSource.fetchPhenomenaWithOrigin() } }
        } else null

        val newsDeferred = if (prefs.showSpaceNews) {
            async { runCatching { newsSource.fetchLatestNews() } }
        } else null

        val launchesDeferred = if (prefs.showRocketLaunches) {
            async { runCatching { launchSource.fetchUpcomingLaunches() } }
        } else null

        val weatherDeferred = if (prefs.showSpaceWeather) {
            async { runCatching { weatherSource.fetchSpaceWeather() } }
        } else null

        val localSkyDeferred = if (prefs.showLocalSky) {
            async {
                runCatching {
                    localSkySource.fetchLocalSky(
                        cityName = prefs.cityName,
                        latitude = prefs.latitude,
                        longitude = prefs.longitude
                    )
                }
            }
        } else null

        val apodResult = apodDeferred?.await()
        val phenomenaResult = phenomenaDeferred?.await()
        val newsResult = newsDeferred?.await()
        val launchesResult = launchesDeferred?.await()
        val weatherResult = weatherDeferred?.await()
        val localSkyResult = localSkyDeferred?.await()

        val now = System.currentTimeMillis()
        val nowText = timeFmt.format(Instant.ofEpochMilli(now))

        if (apodResult != null) {
            val item = apodResult.getOrNull()
            if (item != null) {
                provenances["apod"] = SourceProvenance(
                    sourceKey = "apod",
                    title = "NASA 每日一天文圖",
                    originLabel = if (item.isTraditionalChinese) "即時抓取 · 成大物理繁中鏡像" else "即時抓取 · NASA APOD API",
                    mode = DataOriginMode.LIVE_API,
                    endpointUrl = item.sourceUrl,
                    fetchedAtText = nowText,
                    detail = "已取得 ${item.date} 圖文"
                )
            } else {
                errors.add("APOD 暫時無法連線")
                provenances["apod"]?.let {
                    provenances["apod"] = it.copy(mode = DataOriginMode.CACHED_FALLBACK, originLabel = "離線快取 · 原連線失敗")
                }
            }
        }

        if (phenomenaResult != null) {
            val res = phenomenaResult.getOrNull()
            if (res != null) {
                provenances["phenomena"] = SourceProvenance(
                    sourceKey = "phenomena",
                    title = "天文現象預報",
                    originLabel = if (res.usedLiveTamSource) "即時抓取 · 台北天文館 + 內建年曆" else "內建離線天象年曆 (2026–2027)",
                    mode = if (res.usedLiveTamSource) DataOriginMode.LIVE_API else DataOriginMode.BUILT_IN_CALENDAR,
                    endpointUrl = PhenomenaDataSource.TAM_PAGE_URL,
                    fetchedAtText = nowText,
                    detail = "顯示近期 ${res.items.size} 項天象"
                )
            } else {
                errors.add("天象資料更新失敗")
            }
        }

        if (localSkyResult != null) {
            val sky = localSkyResult.getOrNull()
            if (sky != null) {
                val hasCloud = sky.cloudCoverPercent != null
                provenances["local_sky"] = SourceProvenance(
                    sourceKey = "local_sky",
                    title = "在地觀測與 ISS 過境",
                    originLabel = if (hasCloud) "本地天文計算 + Open-Meteo 雲量 + CelesTrak TLE" else "本地天文計算（雲量 API 未連線）",
                    mode = if (hasCloud) DataOriginMode.LIVE_API else DataOriginMode.LOCAL_COMPUTED,
                    endpointUrl = "https://open-meteo.com/",
                    fetchedAtText = nowText,
                    detail = "ISS 過境 ${sky.issPasses.size} 次・雲量 ${sky.cloudCoverPercent?.let { "$it%" } ?: "未知"}"
                )
            } else {
                errors.add("在地觀測計算失敗")
            }
        }

        if (weatherResult != null) {
            val weather = weatherResult.getOrNull()
            if (weather != null) {
                provenances["space_weather"] = SourceProvenance(
                    sourceKey = "space_weather",
                    title = "太空天氣監測",
                    originLabel = "即時抓取 · NOAA SWPC 官方 JSON",
                    mode = DataOriginMode.LIVE_API,
                    endpointUrl = "https://www.swpc.noaa.gov/",
                    fetchedAtText = nowText,
                    detail = "Kp ${"%.1f".format(weather.kpIndex)} · R${weather.radioBlackoutScale}/S${weather.solarRadiationScale}/G${weather.geomagneticStormScale}"
                )
            } else {
                errors.add("太空天氣連線失敗")
                provenances["space_weather"]?.let {
                    provenances["space_weather"] = it.copy(mode = DataOriginMode.CACHED_FALLBACK, originLabel = "離線快取 · NOAA 連線失敗")
                }
            }
        }

        if (launchesResult != null) {
            val launches = launchesResult.getOrNull()
            if (launches != null) {
                provenances["launches"] = SourceProvenance(
                    sourceKey = "launches",
                    title = "火箭發射排程",
                    originLabel = "即時抓取 · Launch Library 2 API",
                    mode = DataOriginMode.LIVE_API,
                    endpointUrl = "https://thespacedevs.com/llapi",
                    fetchedAtText = nowText,
                    detail = "取得近期 ${launches.size} 場發射"
                )
            } else {
                errors.add("火箭發射排程連線失敗")
                provenances["launches"]?.let {
                    provenances["launches"] = it.copy(mode = DataOriginMode.CACHED_FALLBACK, originLabel = "離線快取 · LL2 連線失敗")
                }
            }
        }

        if (newsResult != null) {
            val news = newsResult.getOrNull()
            if (news != null) {
                provenances["news"] = SourceProvenance(
                    sourceKey = "news",
                    title = "太空探索新聞",
                    originLabel = "即時抓取 · Spaceflight News API v4",
                    mode = DataOriginMode.LIVE_API,
                    endpointUrl = "https://spaceflightnewsapi.net/",
                    fetchedAtText = nowText,
                    detail = "取得最新 ${news.size} 則新聞"
                )
            } else {
                errors.add("太空新聞連線失敗")
                provenances["news"]?.let {
                    provenances["news"] = it.copy(mode = DataOriginMode.CACHED_FALLBACK, originLabel = "離線快取 · SNAPI 連線失敗")
                }
            }
        }

        val snapshot = DailyRadarSnapshot(
            updatedAtEpochMillis = now,
            apod = apodResult?.getOrNull() ?: previous?.apod,
            phenomena = phenomenaResult?.getOrNull()?.items ?: previous?.phenomena.orEmpty(),
            launches = launchesResult?.getOrNull() ?: previous?.launches.orEmpty(),
            spaceWeather = weatherResult?.getOrNull() ?: previous?.spaceWeather,
            localSky = localSkyResult?.getOrNull() ?: previous?.localSky,
            news = newsResult?.getOrNull() ?: previous?.news.orEmpty(),
            sourceErrors = errors,
            provenances = provenances
        )

        val encoded = HttpClientProvider.json.encodeToString(DailyRadarSnapshot.serializer(), snapshot)
        radarDao.upsertSnapshot(
            RadarSnapshotEntity(
                id = 1,
                payloadJson = encoded,
                updatedAtEpochMillis = now
            )
        )
        runCatching { onSnapshotSaved?.invoke() }
        snapshot
    }
}
