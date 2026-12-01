package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.DarkSkySpot

object DarkSkyPresets {
    val BUILT_IN_SPOTS: List<DarkSkySpot> = listOf(
        DarkSkySpot(
            id = "spot_hehuanshan",
            name = "合歡山暗空公園",
            region = "南投縣仁愛鄉",
            latitude = 24.1422,
            longitude = 121.2750,
            elevationMeters = 3070,
            bortleClass = 2,
            isBuiltIn = true
        ),
        DarkSkySpot(
            id = "spot_tataka",
            name = "塔塔加鞍部",
            region = "南投／嘉義交界",
            latitude = 23.4875,
            longitude = 120.8886,
            elevationMeters = 2610,
            bortleClass = 2,
            isBuiltIn = true
        ),
        DarkSkySpot(
            id = "spot_daxueshan",
            name = "大雪山小雪山天池",
            region = "台中市和平區",
            latitude = 24.2839,
            longitude = 121.0067,
            elevationMeters = 2580,
            bortleClass = 3,
            isBuiltIn = true
        ),
        DarkSkySpot(
            id = "spot_yangmingshan",
            name = "陽明山擎天崗",
            region = "台北市士林區",
            latitude = 25.1665,
            longitude = 121.5742,
            elevationMeters = 770,
            bortleClass = 5,
            isBuiltIn = true
        ),
        DarkSkySpot(
            id = "spot_longpan",
            name = "墾丁龍磐公園",
            region = "屏東縣恆春鎮",
            latitude = 21.9288,
            longitude = 120.8511,
            elevationMeters = 110,
            bortleClass = 3,
            isBuiltIn = true
        ),
        DarkSkySpot(
            id = "spot_qixingtan",
            name = "花蓮七星潭",
            region = "花蓮縣新城鄉",
            latitude = 24.0277,
            longitude = 121.6290,
            elevationMeters = 15,
            bortleClass = 4,
            isBuiltIn = true
        ),
        DarkSkySpot(
            id = "spot_lanyu",
            name = "蘭嶼青青草原",
            region = "台東縣蘭嶼鄉",
            latitude = 22.0112,
            longitude = 121.5554,
            elevationMeters = 80,
            bortleClass = 2,
            isBuiltIn = true
        )
    )
}
