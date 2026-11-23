package com.astronomyradar.app.data.remote

import com.astronomyradar.app.data.model.RocketLaunch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class RocketLaunchDataSource(
    private val fetcher: suspend (String) -> String = { HttpClientProvider.getString(it) },
    private val nowProvider: () -> Instant = { Instant.now() }
) {
    @Serializable
    private data class LaunchResponseDto(
        val results: List<LaunchDto> = emptyList()
    )

    @Serializable
    private data class LaunchDto(
        val id: String = "",
        val name: String = "",
        val net: String = "",
        val status: StatusDto? = null,
        @SerialName("lsp_name") val lspName: String? = null,
        val pad: String? = null,
        val location: String? = null,
        val url: String? = null
    )

    @Serializable
    private data class StatusDto(
        val name: String = "",
        val abbrev: String = ""
    )

    private val localFormatter = DateTimeFormatter.ofPattern("MM/dd HH:mm")
        .withZone(ZoneId.of("Asia/Taipei"))

    suspend fun fetchUpcomingLaunches(): List<RocketLaunch> {
        val jsonText = fetcher("https://ll.thespacedevs.com/2.2.0/launch/upcoming/?limit=10&mode=list")
        return parseLaunchesJson(jsonText)
    }

    internal fun parseLaunchesJson(jsonText: String): List<RocketLaunch> {
        val dto = HttpClientProvider.json.decodeFromString<LaunchResponseDto>(jsonText)
        val now = nowProvider()
        return dto.results.map { item ->
            val netInstant = runCatching { Instant.parse(item.net) }.getOrNull()
            val localTime = netInstant?.let { "${localFormatter.format(it)} (TST)" } ?: item.net
            val duration = netInstant?.let { Duration.between(now, it) }
            val hoursUntil = duration?.toMinutes()?.let { it / 60.0 }
            val countdown = formatCountdown(duration)
            val padDesc = listOfNotNull(
                item.pad?.takeIf { it.isNotBlank() },
                item.location?.takeIf { it.isNotBlank() }
            ).joinToString(" · ").ifBlank { "發射場待定" }

            RocketLaunch(
                id = item.id,
                name = item.name,
                provider = item.lspName?.takeIf { it.isNotBlank() } ?: "未知機構",
                padName = padDesc,
                windowStartIso = item.net,
                localTimeText = localTime,
                countdownText = countdown,
                statusAbbrev = item.status?.abbrev ?: "TBD",
                statusName = item.status?.name ?: "待確認",
                infoUrl = item.url,
                hoursUntilLaunch = hoursUntil
            )
        }
    }

    private fun formatCountdown(duration: Duration?): String {
        if (duration == null) return "時間待定"
        val totalMinutes = duration.toMinutes()
        if (totalMinutes < -60) return "已發射"
        if (totalMinutes in -60..0) return "發射視窗進行中"
        val days = totalMinutes / (24 * 60)
        val hours = (totalMinutes % (24 * 60)) / 60
        val mins = totalMinutes % 60
        return when {
            days > 0 -> "倒數 ${days} 天 ${hours} 小時"
            hours > 0 -> "倒數 ${hours} 小時 ${mins} 分"
            else -> "倒數 ${mins} 分鐘"
        }
    }
}
