package com.astronomyradar.app.data.remote

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DataSourceParserTest {

    @Test
    fun apodDataSource_fallsBackToNasaWhenNckuFails() = runTest {
        val source = ApodDataSource { url ->
            if (url.contains("ncku.edu.tw")) {
                throw RuntimeException("Connection timeout")
            } else {
                """
                {
                  "date": "2026-11-23",
                  "title": "Orion Nebula",
                  "explanation": "A bright diffuse nebula.",
                  "url": "https://apod.nasa.gov/apod/image/orion.jpg",
                  "media_type": "image"
                }
                """.trimIndent()
            }
        }
        val item = source.fetchTodayApod()
        assertEquals("Orion Nebula", item.title)
        assertFalse(item.isTraditionalChinese)
    }

    @Test
    fun spaceWeatherDataSource_detectsHighAlertAtG3() = runTest {
        val scalesJson = """
            {
              "0": {
                "DateStamp": "2026-11-23",
                "R": {"Scale": "1"},
                "S": {"Scale": "0"},
                "G": {"Scale": "3"}
              },
              "1": {
                "G": {"Scale": "2"}
              }
            }
        """.trimIndent()
        val kpJson = """
            [
              ["time_tag", "Kp"],
              ["2026-11-23 00:00:00", "7.33"]
            ]
        """.trimIndent()

        val source = SpaceWeatherDataSource { url ->
            if (url.contains("scales")) scalesJson else kpJson
        }
        val summary = source.fetchSpaceWeather()
        assertTrue(summary.isHighAlert)
        assertEquals(3, summary.geomagneticStormScale)
        assertEquals(7.33, summary.kpIndex, 0.01)
    }

    @Test
    fun rocketLaunchDataSource_parsesLaunchAndCountdown() = runTest {
        val json = """
            {
              "results": [
                {
                  "id": "launch-1",
                  "name": "Falcon 9 | Starlink",
                  "net": "2026-11-23T12:00:00Z",
                  "status": {"name": "Go for Launch", "abbrev": "Go"},
                  "lsp_name": "SpaceX",
                  "pad": "SLC-40",
                  "location": "Cape Canaveral",
                  "url": "https://ll.thespacedevs.com/2.2.0/launch/launch-1/"
                }
              ]
            }
        """.trimIndent()

        val source = RocketLaunchDataSource(
            fetcher = { json },
            nowProvider = { Instant.parse("2026-11-23T09:00:00Z") }
        )
        val launches = source.fetchUpcomingLaunches()
        assertEquals(1, launches.size)
        assertEquals("Go", launches.first().statusAbbrev)
        assertEquals("SpaceX", launches.first().provider)
        assertEquals("SLC-40 · Cape Canaveral", launches.first().padName)
        assertEquals("倒數 3 小時 0 分", launches.first().countdownText)
    }

    @Test
    fun spaceNewsDataSource_parsesArticles() = runTest {
        val json = """
            {
              "results": [
                {
                  "id": 101,
                  "title": "Artemis Update",
                  "url": "https://example.com/artemis",
                  "image_url": "https://example.com/img.jpg",
                  "news_site": "NASA",
                  "summary": "Mission progress.",
                  "published_at": "2026-11-23T01:00:00Z"
                }
              ]
            }
        """.trimIndent()

        val source = SpaceNewsDataSource { json }
        val articles = source.fetchLatestNews()
        assertEquals(1, articles.size)
        assertEquals("Artemis Update", articles.first().title)
        assertEquals("NASA", articles.first().newsSite)
    }
}
