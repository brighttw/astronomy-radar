package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.SpaceNewsArticle
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class SpaceNewsDataSource(
    private val fetcher: suspend (String) -> String = { HttpClientProvider.getString(it) }
) {
    @Serializable
    private data class ResponseDto(
        val results: List<ArticleDto> = emptyList()
    )

    @Serializable
    private data class ArticleDto(
        val id: Long = 0,
        val title: String = "",
        val url: String = "",
        @SerialName("image_url") val imageUrl: String? = null,
        @SerialName("news_site") val newsSite: String = "",
        val summary: String = "",
        @SerialName("published_at") val publishedAt: String = ""
    )

    private val formatter = DateTimeFormatter.ofPattern("MM/dd HH:mm")
        .withZone(ZoneId.of("Asia/Taipei"))

    suspend fun fetchLatestNews(): List<SpaceNewsArticle> {
        val jsonText = fetcher("https://api.spaceflightnewsapi.net/v4/articles/?limit=12")
        return parseNewsJson(jsonText)
    }

    internal fun parseNewsJson(jsonText: String): List<SpaceNewsArticle> {
        val dto = HttpClientProvider.json.decodeFromString<ResponseDto>(jsonText)
        return dto.results.map { item ->
            val timeText = runCatching {
                formatter.format(Instant.parse(item.publishedAt))
            }.getOrDefault(item.publishedAt.take(10))
            SpaceNewsArticle(
                id = item.id,
                title = item.title,
                newsSite = item.newsSite.ifBlank { "Space News" },
                publishedAtText = timeText,
                summary = item.summary.trim(),
                url = item.url,
                imageUrl = item.imageUrl
            )
        }
    }
}
