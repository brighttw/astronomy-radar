package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.AstroPhenomenon
import org.jsoup.Jsoup
import java.time.LocalDate
import java.time.ZoneId

data class PhenomenaFetchResult(
    val items: List<AstroPhenomenon>,
    val usedLiveTamSource: Boolean
)

class PhenomenaDataSource(
    private val fetcher: suspend (String) -> String = { HttpClientProvider.getString(it) }
) {
    companion object {
        const val TAM_PAGE_URL = "https://www.tam.gov.taipei/Content_List.aspx?n=33519E0ED58A6DD9"
    }

    suspend fun fetchPhenomena(today: LocalDate = LocalDate.now(ZoneId.of("Asia/Taipei"))): List<AstroPhenomenon> {
        return fetchPhenomenaWithOrigin(today).items
    }

    suspend fun fetchPhenomenaWithOrigin(today: LocalDate = LocalDate.now(ZoneId.of("Asia/Taipei"))): PhenomenaFetchResult {
        val curated = CuratedPhenomenaProvider.upcomingFrom(today, windowDays = 21)
        val tamItems = runCatching { fetchFromTaipeiAstroMuseum() }.getOrDefault(emptyList())
        val merged = (tamItems + curated).distinctBy { it.title }.take(12)
        return PhenomenaFetchResult(
            items = merged,
            usedLiveTamSource = tamItems.isNotEmpty()
        )
    }

    private suspend fun fetchFromTaipeiAstroMuseum(): List<AstroPhenomenon> {
        val html = fetcher(TAM_PAGE_URL)
        return parseTaipeiHtml(html)
    }

    internal fun parseTaipeiHtml(html: String): List<AstroPhenomenon> {
        val doc = Jsoup.parse(html, TAM_PAGE_URL)
        return doc.select("a[href*=News_Content.aspx], tbody tr a")
            .mapNotNull { linkEl ->
                val title = linkEl.text().trim()
                if (title.length < 4) return@mapNotNull null
                val href = linkEl.absUrl("href").ifBlank { TAM_PAGE_URL }
                AstroPhenomenon(
                    id = "tam_${title.hashCode()}",
                    title = title,
                    dateText = "台北天文館即時公告",
                    category = "台北天文館",
                    description = "點擊前往台北天文館官方頁面查看詳細天象預報。",
                    sourceName = "台北天文館官網",
                    sourceUrl = href,
                    isHighlight = true
                )
            }
            .distinctBy { it.title }
            .take(5)
    }
}
