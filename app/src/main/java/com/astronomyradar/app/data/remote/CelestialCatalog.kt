package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.local.ObservationLogEntity
import com.astronomyradar.app.data.model.CelestialCategory
import com.astronomyradar.app.data.model.EquipmentTier
import com.astronomyradar.app.data.model.PassportBadge
import com.astronomyradar.app.data.model.SkyCatalogTarget
import com.astronomyradar.app.data.model.TonightTargetRecommendation
import org.shredzone.commons.suncalc.SunPosition
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

object CelestialCatalog {

    private const val DEG2RAD = PI / 180.0
    private const val RAD2DEG = 180.0 / PI
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    data class HorizontalPosition(
        val altitudeDeg: Double,
        val azimuthDeg: Double,
        val directionText: String
    )

    val ALL_TARGETS: List<SkyCatalogTarget> = listOf(
        // 30 Classic Messier DSOs (well-placed from Taiwan 22-25°N across all 4 seasons)
        SkyCatalogTarget("dso_m1", "M1", "蟹狀星雲", "Crab Nebula", "金牛座", CelestialCategory.NEBULA, 5.575, 22.015, 8.4, EquipmentTier.TELESCOPE, "6'×4'", "超新星遺骸，暗夜下以雙筒可見微弱霧斑，8 吋以上望遠鏡可辨絲狀結構。"),
        SkyCatalogTarget("dso_m6", "M6", "蝴蝶星團", "Butterfly Cluster", "天蝎座", CelestialCategory.OPEN_CLUSTER, 17.672, -32.253, 4.2, EquipmentTier.NAKED_EYE, "25'", "夏季天蝎座尾端，雙筒鏡下星點排成展翅蝴蝶形狀，極易辨識。"),
        SkyCatalogTarget("dso_m7", "M7", "托勒密星團", "Ptolemy Cluster", "天蝎座", CelestialCategory.OPEN_CLUSTER, 17.898, -34.793, 3.3, EquipmentTier.NAKED_EYE, "80'", "極明亮的大型疏散星團，無光害時肉眼可見銀白星雲狀光斑。"),
        SkyCatalogTarget("dso_m8", "M8", "礁湖星雲", "Lagoon Nebula", "人馬座", CelestialCategory.NEBULA, 18.063, -24.387, 6.0, EquipmentTier.BINOCULARS, "90'×40'", "銀河核心旁最壯麗的發射星雲之一，雙筒即可見星團與霧氣共存。"),
        SkyCatalogTarget("dso_m11", "M11", "野鴨星團", "Wild Duck Cluster", "盾牌座", CelestialCategory.OPEN_CLUSTER, 18.851, -6.270, 5.8, EquipmentTier.BINOCULARS, "14'", "極為緊緻的疏散星團，高倍率下宛如 V 字形飛翔的野鴨群。"),
        SkyCatalogTarget("dso_m13", "M13", "武仙座球狀星團", "Hercules Cluster", "武仙座", CelestialCategory.GLOBULAR_CLUSTER, 16.695, 36.460, 5.8, EquipmentTier.BINOCULARS, "20'", "北天最壯觀的球狀星團，約 30 萬顆恆星聚集，望遠鏡下外圍可解析出星點。"),
        SkyCatalogTarget("dso_m16", "M16", "老鷹星雲", "Eagle Nebula", "巨蛇座", CelestialCategory.NEBULA, 18.313, -13.790, 6.0, EquipmentTier.BINOCULARS, "35'×28'", "著名的「創生之柱」所在地，雙筒可見星團，搭配 UHC 濾鏡更能襯托星雲。"),
        SkyCatalogTarget("dso_m17", "M17", "奧米加／天鵝星雲", "Omega Nebula", "人馬座", CelestialCategory.NEBULA, 18.346, -16.172, 6.0, EquipmentTier.BINOCULARS, "11'", "形似天鵝或數字 2 的明亮發射星雲，都市邊緣雙筒亦有機會看見。"),
        SkyCatalogTarget("dso_m20", "M20", "三葉星雲", "Trifid Nebula", "人馬座", CelestialCategory.NEBULA, 18.043, -23.030, 6.3, EquipmentTier.TELESCOPE, "28'", "與礁湖星雲相鄰，兼具發射、反射與暗星雲的三重構造。"),
        SkyCatalogTarget("dso_m22", "M22", "人馬座球狀星團", "Sagittarius Cluster", "人馬座", CelestialCategory.GLOBULAR_CLUSTER, 18.607, -23.905, 5.1, EquipmentTier.BINOCULARS, "32'", "亮度甚至勝過 M13 的巨大球狀星團，位於人馬座茶壺蓋頂上方。"),
        SkyCatalogTarget("dso_m24", "M24", "人馬座恆星雲", "Sagittarius Star Cloud", "人馬座", CelestialCategory.OPEN_CLUSTER, 18.283, -18.483, 4.6, EquipmentTier.NAKED_EYE, "90'", "銀河臂上的天然透視窗，雙筒望遠鏡掃描時滿視野都是密集星海。"),
        SkyCatalogTarget("dso_m27", "M27", "啞鈴星雲", "Dumbbell Nebula", "狐狸座", CelestialCategory.NEBULA, 19.993, 22.721, 7.5, EquipmentTier.BINOCULARS, "8'×6'", "夜空最亮的行星狀星雲之一，雙筒可見蘋果核般的霧狀矩形。"),
        SkyCatalogTarget("dso_m31", "M31", "仙女座大星系", "Andromeda Galaxy", "仙女座", CelestialCategory.GALAXY, 0.712, 41.269, 3.4, EquipmentTier.NAKED_EYE, "190'×60'", "距離地球 254 萬光年的最近大型螺旋星系，無月暗夜肉眼即可見橢圓核心。"),
        SkyCatalogTarget("dso_m33", "M33", "三角座星系", "Triangulum Galaxy", "三角座", CelestialCategory.GALAXY, 1.564, 30.660, 5.7, EquipmentTier.BINOCULARS, "73'×45'", "表面亮度偏低的正面螺旋星系，極度依賴低光害與低倍率大光圈雙筒。"),
        SkyCatalogTarget("dso_m35", "M35", "雙子座疏散星團", "Shoe-Buckle Cluster", "雙子座", CelestialCategory.OPEN_CLUSTER, 6.148, 24.333, 5.1, EquipmentTier.NAKED_EYE, "28'", "冬季雙子座腳邊的華麗星團，旁側還有更遙遠緊密的 NGC 2158。"),
        SkyCatalogTarget("dso_m36", "M36", "御夫座風車星團", "Pinwheel Cluster", "御夫座", CelestialCategory.OPEN_CLUSTER, 5.603, 34.133, 6.0, EquipmentTier.BINOCULARS, "12'", "與 M37、M38 並列御夫座三大冬夜星團，雙筒一網打盡。"),
        SkyCatalogTarget("dso_m37", "M37", "御夫座鹽椒星團", "Salt & Pepper Cluster", "御夫座", CelestialCategory.OPEN_CLUSTER, 5.873, 32.553, 5.6, EquipmentTier.BINOCULARS, "24'", "御夫座最豐富均勻的星團，中央一顆橘紅巨星特別醒目。"),
        SkyCatalogTarget("dso_m38", "M38", "御夫座海星星團", "Starfish Cluster", "御夫座", CelestialCategory.OPEN_CLUSTER, 5.478, 35.853, 6.4, EquipmentTier.BINOCULARS, "21'", "星點呈現十字或海星排列，適合低倍率廣角目鏡欣賞。"),
        SkyCatalogTarget("dso_m41", "M41", "小蜂巢星團", "Little Beehive", "大犬座", CelestialCategory.OPEN_CLUSTER, 6.767, -20.733, 4.5, EquipmentTier.NAKED_EYE, "38'", "就在天狼星正南方約 4° 處，雙筒可輕鬆將兩者同框。"),
        SkyCatalogTarget("dso_m42", "M42", "獵戶座大星雲", "Orion Nebula", "獵戶座", CelestialCategory.NEBULA, 5.588, -5.391, 4.0, EquipmentTier.NAKED_EYE, "85'×60'", "冬季夜空王者！肉眼即見獵戶佩劍中的模糊光斑，望遠鏡可解析中央四合星。"),
        SkyCatalogTarget("dso_m44", "M44", "鬼宿星團／蜂巢星團", "Beehive Cluster", "巨蟹座", CelestialCategory.OPEN_CLUSTER, 8.670, 19.983, 3.1, EquipmentTier.NAKED_EYE, "95'", "春季最經典的裸眼疏散星團，雙筒下數十顆亮星如蜂群飛舞。"),
        SkyCatalogTarget("dso_m45", "M45", "昴宿星團／七姊妹", "Pleiades", "金牛座", CelestialCategory.OPEN_CLUSTER, 3.790, 24.117, 1.6, EquipmentTier.NAKED_EYE, "110'", "夜空最著名的疏散星團，肉眼可見 6-7 顆藍白亮星，雙筒與長焦攝影皆美。"),
        SkyCatalogTarget("dso_m46", "M46", "船尾座疏散星團", "M46 Cluster", "船尾座", CelestialCategory.OPEN_CLUSTER, 7.697, -14.817, 6.1, EquipmentTier.BINOCULARS, "27'", "星點細密如沙，望遠鏡中可見星團前景竟鑲嵌著微型行星狀星雲 NGC 2438。"),
        SkyCatalogTarget("dso_m47", "M47", "船尾座亮星團", "M47 Cluster", "船尾座", CelestialCategory.OPEN_CLUSTER, 7.610, -14.483, 4.4, EquipmentTier.NAKED_EYE, "30'", "位於 M46 西側 1.3°，星點稀疏而明亮，兩者非常適合雙筒同框比較。"),
        SkyCatalogTarget("dso_m51", "M51", "渦狀星系", "Whirlpool Galaxy", "獵犬座", CelestialCategory.GALAXY, 13.498, 47.195, 8.4, EquipmentTier.TELESCOPE, "11'×7'", "經典的雙星系碰撞範例，高海拔暗夜用 8 吋望遠鏡可見明顯旋臂輪廓。"),
        SkyCatalogTarget("dso_m57", "M57", "天琴座環狀星雲", "Ring Nebula", "天琴座", CelestialCategory.NEBULA, 18.893, 33.029, 8.8, EquipmentTier.TELESCOPE, "1.4'×1'", "著名的宇宙甜甜圈！位於織女星附近，建議使用 80 倍以上目鏡觀測。"),
        SkyCatalogTarget("dso_m64", "M64", "黑眼星系", "Black Eye Galaxy", "后髮座", CelestialCategory.GALAXY, 12.945, 21.683, 8.5, EquipmentTier.TELESCOPE, "10'×5'", "核心旁有醒目的暗塵埃帶，6 吋以上望遠鏡可隱約辨識黑色眼眶。"),
        SkyCatalogTarget("dso_m81", "M81", "波德星系", "Bode's Galaxy", "大熊座", CelestialCategory.GALAXY, 9.926, 69.065, 6.9, EquipmentTier.BINOCULARS, "27'×14'", "北天極區明亮螺旋星系，與鄰近的雪茄星系 M82 是天文攝影最愛雙雄。"),
        SkyCatalogTarget("dso_m82", "M82", "雪茄星系", "Cigar Galaxy", "大熊座", CelestialCategory.GALAXY, 9.931, 69.680, 8.4, EquipmentTier.TELESCOPE, "11'×4'", "側向星暴星系，外型細長如雪茄，與 M81 在低倍廣角視野下可同框。"),
        SkyCatalogTarget("dso_m104", "M104", "闊邊帽星系", "Sombrero Galaxy", "室女座", CelestialCategory.GALAXY, 12.667, -11.623, 8.0, EquipmentTier.TELESCOPE, "9'×4'", "擁有極明亮核心與筆直塵埃帶的側向星系，春夜南天代表目標。"),

        // 10 Iconic Bright Stars, Milky Way Core & Non-Messier Showpiece Clusters
        SkyCatalogTarget("dso_sgr_a", "Sgr A*", "銀河系中心", "Galactic Core", "人馬座", CelestialCategory.MILKY_WAY, 17.761, -29.008, 1.0, EquipmentTier.NAKED_EYE, "600'", "銀河最濃密壯觀的銀心方向！無月晴夜肉眼即可見明亮銀帶與暗塵埃裂縫。"),
        SkyCatalogTarget("dso_ngc5139", "ω Cen", "半人馬座 ω 球狀星團", "Omega Centauri", "半人馬座", CelestialCategory.GLOBULAR_CLUSTER, 13.447, -47.480, 3.9, EquipmentTier.NAKED_EYE, "36'", "全天最大最亮的球狀星團！台灣春末夏初南天低空可見，雙筒極為震撼。"),
        SkyCatalogTarget("dso_ngc869", "NGC 869", "英仙座雙星團", "Double Cluster", "英仙座", CelestialCategory.OPEN_CLUSTER, 2.317, 57.133, 3.7, EquipmentTier.NAKED_EYE, "60'", "一對緊鄰的華麗疏散星團，雙筒或廣角望遠鏡下宛如灑滿鑽石的雙眼。"),
        SkyCatalogTarget("star_sirius", "α CMa", "天狼星", "Sirius", "大犬座", CelestialCategory.BRIGHT_STAR, 6.752, -16.716, -1.46, EquipmentTier.NAKED_EYE, "點光源", "全夜空最亮的恆星（-1.46 等），冬季閃耀藍白光芒，低空時會劇烈閃爍變色。"),
        SkyCatalogTarget("star_betelgeuse", "α Ori", "參宿四", "Betelgeuse", "獵戶座", CelestialCategory.BRIGHT_STAR, 5.919, 7.407, 0.42, EquipmentTier.NAKED_EYE, "點光源", "獵戶座右肩的紅超巨星，呈明顯橘紅色，與藍白的參宿七形成鮮明色溫對比。"),
        SkyCatalogTarget("star_vega", "α Lyr", "織女星", "Vega", "天琴座", CelestialCategory.BRIGHT_STAR, 18.616, 38.784, 0.03, EquipmentTier.NAKED_EYE, "點光源", "夏季大三角頂點之首，純白高溫 A 型主序星，也是天文學星等零點基準星。"),
        SkyCatalogTarget("star_antares", "α Sco", "心宿二", "Antares", "天蝎座", CelestialCategory.BRIGHT_STAR, 16.490, -26.432, 0.96, EquipmentTier.NAKED_EYE, "點光源", "古稱「大火」的紅超巨星，位於天蝎座心臟，因色紅常被誤認為火星（Anti-Ares）。"),
        SkyCatalogTarget("star_polaris", "α UMi", "北極星", "Polaris", "小熊座", CelestialCategory.BRIGHT_STAR, 2.530, 89.264, 1.98, EquipmentTier.NAKED_EYE, "點光源", "正北方向的指標，其仰角幾乎等於你所在地的地理緯度（台灣約 22°–25°）。"),
        SkyCatalogTarget("star_canopus", "α Car", "老人星", "Canopus", "船底座", CelestialCategory.BRIGHT_STAR, 6.399, -52.696, -0.74, EquipmentTier.NAKED_EYE, "點光源", "全天第二亮星！台灣冬夜向正南低空望去（視野無遮蔽）有機會一睹其風采。"),
        SkyCatalogTarget("star_rigil_kent", "α Cen", "南門二", "Alpha Centauri", "半人馬座", CelestialCategory.BRIGHT_STAR, 14.660, -60.834, -0.27, EquipmentTier.NAKED_EYE, "點光源", "距離太陽系最近的恆星系統（4.37 光年），台灣南部墾丁或蘭嶼春夜低空可見。")
    )

    fun findById(id: String): SkyCatalogTarget? = ALL_TARGETS.firstOrNull { it.id == id }

    fun equatorialToHorizontal(
        raHours: Double,
        decDeg: Double,
        instant: Instant,
        obsLatDeg: Double,
        obsLonDeg: Double
    ): HorizontalPosition {
        val jd = instant.epochSecond / 86400.0 + 2440587.5
        val d = jd - 2451545.0
        val gmstDeg = ((280.46061837 + 360.98564736629 * d) % 360.0 + 360.0) % 360.0
        val lstDeg = ((gmstDeg + obsLonDeg) % 360.0 + 360.0) % 360.0
        val raDeg = raHours * 15.0
        val haRad = (lstDeg - raDeg) * DEG2RAD

        val decRad = decDeg * DEG2RAD
        val latRad = obsLatDeg * DEG2RAD

        val sinAlt = sin(decRad) * sin(latRad) + cos(decRad) * cos(latRad) * cos(haRad)
        val altRad = asin(sinAlt.coerceIn(-1.0, 1.0))

        val azRad = (atan2(
            -sin(haRad) * cos(decRad),
            cos(latRad) * sin(decRad) - sin(latRad) * cos(decRad) * cos(haRad)
        ) + 2.0 * PI) % (2.0 * PI)

        val azDeg = azRad * RAD2DEG
        val altDeg = altRad * RAD2DEG
        return HorizontalPosition(
            altitudeDeg = altDeg,
            azimuthDeg = azDeg,
            directionText = PlanetVisibilityCalculator.azimuthToDirection(azDeg)
        )
    }

    fun computeTonightRecommendations(
        tonightDate: LocalDate,
        now: Instant,
        latitude: Double,
        longitude: Double,
        moonIlluminationPercent: Int,
        cloudCoverPercent: Int?,
        loggedTargetIds: Set<String>,
        zoneId: ZoneId = ZoneId.of("Asia/Taipei")
    ): List<TonightTargetRecommendation> {
        val windowStart = ZonedDateTime.of(tonightDate, LocalTime.of(18, 0), zoneId)
        val totalSteps = 44 // 18:00 to 05:00 in 15-min steps

        return ALL_TARGETS.map { target ->
            val currentPos = equatorialToHorizontal(target.raHours, target.decDeg, now, latitude, longitude)
            val minVisibleAlt = if (target.decDeg < -45.0) 6.0 else 14.0
            val sunThreshold = if (target.category == CelestialCategory.BRIGHT_STAR) -6.0 else -12.0

            var firstGood: ZonedDateTime? = null
            var lastGood: ZonedDateTime? = null
            var maxAlt = -90.0
            var peakAz = currentPos.azimuthDeg

            for (step in 0..totalSteps) {
                val t = windowStart.plusMinutes(step * 15L)
                val inst = t.toInstant()
                val sunAlt = SunPosition.compute().on(inst).at(latitude, longitude).execute().altitude
                if (sunAlt <= sunThreshold) {
                    val pos = equatorialToHorizontal(target.raHours, target.decDeg, inst, latitude, longitude)
                    if (pos.altitudeDeg >= minVisibleAlt) {
                        if (firstGood == null) firstGood = t
                        lastGood = t
                        if (pos.altitudeDeg > maxAlt) {
                            maxAlt = pos.altitudeDeg
                            peakAz = pos.azimuthDeg
                        }
                    }
                }
            }

            val isVisibleTonight = firstGood != null
            val altScore = if (!isVisibleTonight) {
                0.0
            } else {
                (maxAlt.coerceIn(0.0, 75.0) / 75.0) * 55.0
            }

            val moonSensitivity = when (target.category) {
                CelestialCategory.GALAXY, CelestialCategory.MILKY_WAY -> 1.0
                CelestialCategory.NEBULA -> 0.85
                CelestialCategory.GLOBULAR_CLUSTER -> 0.65
                CelestialCategory.OPEN_CLUSTER -> 0.35
                CelestialCategory.BRIGHT_STAR, CelestialCategory.PLANET, CelestialCategory.MOON, CelestialCategory.SATELLITE -> 0.1
            }
            val moonPenalty = (moonIlluminationPercent.coerceIn(0, 100) / 100.0) * 25.0 * moonSensitivity
            val moonScore = 25.0 - moonPenalty

            val cloudScore = if (cloudCoverPercent != null) {
                ((100 - cloudCoverPercent.coerceIn(0, 100)) / 100.0) * 20.0
            } else {
                14.0
            }

            val totalScore = if (!isVisibleTonight) {
                0
            } else {
                (altScore + moonScore + cloudScore).roundToInt().coerceIn(5, 100)
            }

            val label = when {
                !isVisibleTonight -> "今晚低於地平線"
                totalScore >= 80 -> "極力推薦"
                totalScore >= 60 -> "適宜觀測"
                totalScore >= 40 -> "可嘗試挑戰"
                else -> "條件較嚴苛"
            }

            TonightTargetRecommendation(
                target = target,
                currentAltDeg = currentPos.altitudeDeg,
                currentAzDeg = currentPos.azimuthDeg,
                maxTonightAltDeg = if (isVisibleTonight) maxAlt.roundToInt() else currentPos.altitudeDeg.roundToInt(),
                bestWindowText = if (isVisibleTonight) "${firstGood!!.format(timeFmt)}–${lastGood!!.format(timeFmt)}" else "今晚未升起",
                directionText = if (isVisibleTonight) PlanetVisibilityCalculator.azimuthToDirection(peakAz) else currentPos.directionText,
                isCurrentlyAboveHorizon = currentPos.altitudeDeg >= 5.0,
                suitabilityScore = totalScore,
                suitabilityLabel = label,
                isLoggedBefore = loggedTargetIds.contains(target.id)
            )
        }.sortedWith(
            compareByDescending<TonightTargetRecommendation> { it.suitabilityScore }
                .thenByDescending { it.maxTonightAltDeg }
        )
    }

    fun computePassportBadges(
        logs: List<ObservationLogEntity>,
        catalogSize: Int = ALL_TARGETS.size
    ): List<PassportBadge> {
        val uniqueTargets = logs.map { it.targetId }.toSet()
        val uniquePlanets = logs.filter { it.targetId.startsWith("planet_") }.map { it.targetId }.toSet()
        val uniqueMessier = logs.filter { it.targetId.startsWith("dso_m") }.map { it.targetId }.toSet()
        val photoLogs = logs.count { !it.photoPath.isNullOrBlank() }
        val uniqueLocations = logs.map { it.locationName.trim() }.filter { it.isNotEmpty() }.toSet()

        return listOf(
            PassportBadge(
                id = "first_light",
                titleZh = "初見星光",
                description = "完成第 1 筆觀測打卡",
                unlocked = logs.isNotEmpty(),
                progressCurrent = logs.size.coerceAtMost(1),
                progressTarget = 1
            ),
            PassportBadge(
                id = "planet_hunter",
                titleZh = "行星獵人",
                description = "打卡 3 顆不同肉眼行星",
                unlocked = uniquePlanets.size >= 3,
                progressCurrent = uniquePlanets.size.coerceAtMost(3),
                progressTarget = 3
            ),
            PassportBadge(
                id = "messier_pioneer",
                titleZh = "梅西耶先鋒",
                description = "打卡 5 個梅西耶深空天體",
                unlocked = uniqueMessier.size >= 5,
                progressCurrent = uniqueMessier.size.coerceAtMost(5),
                progressTarget = 5
            ),
            PassportBadge(
                id = "deep_sky_collector",
                titleZh = "深空收藏家",
                description = "累積 15 個不同天體目標",
                unlocked = uniqueTargets.size >= 15,
                progressCurrent = uniqueTargets.size.coerceAtMost(15),
                progressTarget = 15.coerceAtMost(catalogSize)
            ),
            PassportBadge(
                id = "astro_photographer",
                titleZh = "星野記錄者",
                description = "上傳 3 張附圖觀測日誌",
                unlocked = photoLogs >= 3,
                progressCurrent = photoLogs.coerceAtMost(3),
                progressTarget = 3
            ),
            PassportBadge(
                id = "dark_sky_explorer",
                titleZh = "暗空行者",
                description = "在 3 個不同地點留下觀測紀錄",
                unlocked = uniqueLocations.size >= 3,
                progressCurrent = uniqueLocations.size.coerceAtMost(3),
                progressTarget = 3
            )
        )
    }
}
