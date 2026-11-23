package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.ApodItem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jsoup.Jsoup

class ApodDataSource(
    private val fetcher: suspend (String) -> String = { HttpClientProvider.getString(it) }
) {
    @Serializable
    private data class NasaApodDto(
        val date: String = "",
        val title: String = "",
        val explanation: String = "",
        val url: String = "",
        @SerialName("media_type") val mediaType: String = "image"
    )

    suspend fun fetchTodayApod(): ApodItem {
        val nckuResult = runCatching { fetchFromNcku() }
        nckuResult.getOrNull()?.let { return it }
        return fetchFromNasaFallback()
    }

    private suspend fun fetchFromNcku(): ApodItem {
        val baseUrl = "http://sprite.phys.ncku.edu.tw/astrolab/mirrors/apod/"
        val html = fetcher("${baseUrl}apod.html")
        return parseNckuHtml(html, baseUrl)
    }

    internal fun parseNckuHtml(html: String, baseUrl: String): ApodItem {
        val doc = Jsoup.parse(html, baseUrl)
        val rawTitle = doc.select("center b").firstOrNull()?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: doc.title().trim().ifBlank { "每日一天文圖 (APOD)" }

        val imgEl = doc.select("img").firstOrNull()
        val imgSrc = imgEl?.absUrl("src")?.takeIf { it.isNotBlank() }
            ?: imgEl?.attr("src")?.let { rel ->
                if (rel.startsWith("http")) rel else "$baseUrl$rel"
            }
            ?: ""

        val paragraphs = doc.select("p")
            .map { it.text().trim() }
            .filter { it.length > 30 }

        val explanation = paragraphs.firstOrNull { text ->
            text.contains("說明") || text.any { it.code in 0x4E00..0x9FFF }
        }?.removePrefix("說明:")?.removePrefix("說明：")?.trim()
            ?: paragraphs.maxByOrNull { it.length }
            ?: "請點擊下方連結前往成大物理 APOD 繁體中文鏡像站閱讀完整圖說。"

        val dateMatch = Regex("""\d{4}\s*年\s*\d{1,2}\s*月\s*\d{1,2}\s*日""").find(doc.text())?.value
            ?: java.time.LocalDate.now().toString()

        if (imgSrc.isBlank() && rawTitle == "每日一天文圖 (APOD)") {
            throw IllegalStateException("Unable to parse NCKU APOD content")
        }

        return ApodItem(
            date = dateMatch,
            title = rawTitle,
            explanation = explanation,
            imageUrl = imgSrc,
            mediaType = if (imgSrc.isNotBlank()) "image" else "other",
            sourceUrl = "${baseUrl}apod.html",
            isTraditionalChinese = true
        )
    }

    private suspend fun fetchFromNasaFallback(): ApodItem {
        val jsonText = fetcher("https://api.nasa.gov/planetary/apod?api_key=DEMO_KEY")
        return parseNasaJson(jsonText)
    }

    internal fun parseNasaJson(jsonText: String): ApodItem {
        val dto = HttpClientProvider.json.decodeFromString<NasaApodDto>(jsonText)
        return ApodItem(
            date = dto.date,
            title = dto.title,
            explanation = dto.explanation,
            imageUrl = dto.url,
            mediaType = dto.mediaType,
            sourceUrl = "https://apod.nasa.gov/apod/astropix.html",
            isTraditionalChinese = false
        )
    }
}
