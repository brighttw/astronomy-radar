package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.AstroPhenomenon
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object CuratedPhenomenaProvider {

    private data class CalendarEntry(
        val date: LocalDate,
        val title: String,
        val category: String,
        val description: String,
        val isHighlight: Boolean
    )

    private val entries: List<CalendarEntry> = listOf(
        // 2026
        CalendarEntry(LocalDate.of(2026, 1, 3), "象限儀座流星雨極大期", "流星雨", "ZHR 約 120，極大期時間短且流星明亮。", true),
        CalendarEntry(LocalDate.of(2026, 2, 17), "日環食（南極與南大西洋）", "日月食", "台灣不可見，南極洲與周邊海域可見日環食。", false),
        CalendarEntry(LocalDate.of(2026, 3, 3), "月全食（台灣全程可見）", "日月食", "台灣傍晚可見帶食而出至復圓，精彩血月天象。", true),
        CalendarEntry(LocalDate.of(2026, 3, 20), "春分", "節氣", "太陽直射赤道，晝夜幾乎等長。", false),
        CalendarEntry(LocalDate.of(2026, 4, 22), "天琴座流星雨極大期", "流星雨", "ZHR 約 18，常出現明亮火流星。", true),
        CalendarEntry(LocalDate.of(2026, 5, 6), "寶瓶座η流星雨極大期", "流星雨", "哈雷彗星遺留塵埃帶，清晨東方低空觀測較佳。", true),
        CalendarEntry(LocalDate.of(2026, 6, 9), "金星合木星", "行星動態", "日落後西方低空雙亮星近距離相會，肉眼極易辨識。", true),
        CalendarEntry(LocalDate.of(2026, 6, 21), "夏至", "節氣", "北半球白晝最長的一天。", false),
        CalendarEntry(LocalDate.of(2026, 7, 30), "寶瓶座δ南流星雨極大期", "流星雨", "ZHR 約 25，夏季南天穩定流星雨。", false),
        CalendarEntry(LocalDate.of(2026, 8, 12), "日全食（北極、格陵蘭、冰島、西班牙）", "日月食", "2026 年最受矚目日全食帶跨越歐洲西南與北大西洋。", true),
        CalendarEntry(LocalDate.of(2026, 8, 13), "英仙座流星雨極大期", "流星雨", "年度三大流星雨之一，無月光干擾條件極佳，ZHR 約 100。", true),
        CalendarEntry(LocalDate.of(2026, 8, 28), "月偏食", "日月食", "美洲、歐洲與非洲可見之較深月偏食。", false),
        CalendarEntry(LocalDate.of(2026, 9, 23), "秋分", "節氣", "太陽再次直射赤道，秋季天文觀測季展開。", false),
        CalendarEntry(LocalDate.of(2026, 9, 25), "海王星衝日", "行星動態", "全年距離地球最近且最亮，需雙筒或望遠鏡觀測。", false),
        CalendarEntry(LocalDate.of(2026, 10, 4), "土星衝日", "行星動態", "土星整夜可見且亮度達年度最高，適合望遠鏡觀賞土星環。", true),
        CalendarEntry(LocalDate.of(2026, 10, 21), "獵戶座流星雨極大期", "流星雨", "ZHR 約 20，流星速度極快。", false),
        CalendarEntry(LocalDate.of(2026, 11, 17), "獅子座流星雨極大期", "流星雨", "ZHR 約 15，深夜至黎明東方天空可見。", false),
        CalendarEntry(LocalDate.of(2026, 11, 25), "天王星衝日", "行星動態", "整夜可於金牛座附近以雙筒望遠鏡尋找。", false),
        CalendarEntry(LocalDate.of(2026, 12, 14), "雙子座流星雨極大期", "流星雨", "年度最穩定且數量最多的流星雨，ZHR 可達 120–150。", true),
        CalendarEntry(LocalDate.of(2026, 12, 22), "冬至", "節氣", "北半球黑夜最長，冬季大橢圓亮星群主宰夜空。", false),
        CalendarEntry(LocalDate.of(2026, 12, 24), "平安夜超級滿月", "月相", "年度最大滿月之一，視直徑較平均滿月大。", true),
        // 2027
        CalendarEntry(LocalDate.of(2027, 1, 4), "象限儀座流星雨極大期", "流星雨", "ZHR 約 110，需把握極大期前後數小時。", true),
        CalendarEntry(LocalDate.of(2027, 2, 6), "日環食（南美與西非）", "日月食", "智利、阿根廷與大西洋可見日環食。", false),
        CalendarEntry(LocalDate.of(2027, 2, 11), "木星衝日", "行星動態", "木星整夜閃耀於獅子座，伽利略四大衛星清晰可見。", true),
        CalendarEntry(LocalDate.of(2027, 3, 21), "春分", "節氣", "晝夜等長。", false),
        CalendarEntry(LocalDate.of(2027, 4, 22), "天琴座流星雨極大期", "流星雨", "春季經典流星雨。", false),
        CalendarEntry(LocalDate.of(2027, 5, 6), "寶瓶座η流星雨極大期", "流星雨", "凌晨東方低空觀測。", false),
        CalendarEntry(LocalDate.of(2027, 8, 2), "世紀日全食（北非與紅海）", "日月食", "全食時間超過 6 分鐘的罕見長時日全食。", true),
        CalendarEntry(LocalDate.of(2027, 8, 13), "英仙座流星雨極大期", "流星雨", "夏季最受歡迎流星雨，ZHR 約 100。", true),
        CalendarEntry(LocalDate.of(2027, 10, 18), "土星衝日", "行星動態", "整夜適合觀測土星。", true),
        CalendarEntry(LocalDate.of(2027, 12, 14), "雙子座流星雨極大期", "流星雨", "全年壓軸大流星雨，ZHR 約 120–150。", true)
    )

    fun upcomingFrom(today: LocalDate, windowDays: Long = 14): List<AstroPhenomenon> {
        return entries
            .filter { entry ->
                val diff = ChronoUnit.DAYS.between(today, entry.date)
                diff in -1..windowDays
            }
            .sortedBy { it.date }
            .map { entry ->
                val diff = ChronoUnit.DAYS.between(today, entry.date)
                val prefix = when (diff) {
                    -1L -> "昨日"
                    0L -> "今日"
                    1L -> "明日"
                    else -> "${diff} 天後"
                }
                AstroPhenomenon(
                    id = "curated_${entry.date}_${entry.title}",
                    title = entry.title,
                    dateText = "${entry.date}（$prefix）",
                    category = entry.category,
                    description = entry.description,
                    sourceName = "內建天象年曆",
                    isHighlight = entry.isHighlight || diff == 0L
                )
            }
    }
}
