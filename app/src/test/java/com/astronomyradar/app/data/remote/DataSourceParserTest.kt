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
    fun apodDataSource_parsesNckuExplanationSkippingHeaderTagline() = runTest {
        val baseUrl = "http://sprite.phys.ncku.edu.tw/astrolab/mirrors/apod/"
        val html = """
            <!DOCTYPE html>
            <html lang="zh-Hant">
            <body>
            <center>
            <h1>每日一天文圖 (成大物理分站)</h1>
            <p><a href="archivepix.html">探索宇宙！</a> 每天一幅不同的影像或照片, 並由專業天文學家簡明的解說，帶你遨遊迷人的宇宙。
            <p>2026 年 12 月 13 日<br/><a href="image/2612/sample.jpg"><img src="image/2612/sample.jpg"/></a></p></p>
            </center>
            <center><b>MAGIC 望遠鏡上空的雙子座流星</b></center>
            <p>說明： 是什麼衝進了地球的大氣層？去年十二月，來自宇宙各處的伽瑪射線，以及來自太陽系各處的塵埃，紛紛撞入了地球大氣層。</p>
            <p>Authors &amp; editors: Robert Nemiroff &amp; Jerry Bonnell. NASA Official: Amber Straughn.</p>
            <p>太空天文實驗室（成功大學物理系） 編輯：陳炳志</p>
            </body>
            </html>
        """.trimIndent()

        val item = ApodDataSource().parseNckuHtml(html, baseUrl)
        assertEquals("MAGIC 望遠鏡上空的雙子座流星", item.title)
        assertEquals("2026 年 12 月 13 日", item.date)
        assertEquals("${baseUrl}image/2612/sample.jpg", item.imageUrl)
        assertTrue(item.isTraditionalChinese)
        assertTrue(item.explanation.startsWith("是什麼衝進了地球的大氣層？"))
        assertFalse(item.explanation.contains("探索宇宙"))
    }

    @Test
    fun apodDataSource_parsesNckuBoldHalfWidthExplanationPrefix() = runTest {
        val baseUrl = "http://sprite.phys.ncku.edu.tw/astrolab/mirrors/apod/"
        val html = """
            <html><body>
            <center><p><a href="archivepix.html">探索宇宙！</a> 每天一幅不同的影像或照片, 並由專業天文學家簡明的解說，帶你遨遊迷人的宇宙。</p>
            <b>測試星雲</b><img src="image/2612/nebula.jpg"/></center>
            <p><b>說明:</b> 這是一段使用半形冒號與粗體標籤的每日天文圖解說文字，長度超過三十個字元。</p>
            </body></html>
        """.trimIndent()

        val item = ApodDataSource().parseNckuHtml(html, baseUrl)
        assertEquals("這是一段使用半形冒號與粗體標籤的每日天文圖解說文字，長度超過三十個字元。", item.explanation)
    }

    @Test
    fun apodDataSource_fallsBackToLongestChineseParagraphWhenNoLabel() = runTest {
        val baseUrl = "http://sprite.phys.ncku.edu.tw/astrolab/mirrors/apod/"
        val html = """
            <html><body>
            <center><p><a href="archivepix.html">探索宇宙！</a> 每天一幅不同的影像或照片, 並由專業天文學家簡明的解說，帶你遨遊迷人的宇宙。</p>
            <b>無標籤圖說測試</b><img src="image/2612/galaxy.jpg"/></center>
            <p>這段內文沒有加上說明前綴，但它是真正的天文圖解說段落，字數也明顯大於三十個字元，應該被正確選中作為說明內容。</p>
            <p>Authors &amp; editors: Robert Nemiroff &amp; Jerry Bonnell. NASA Official: Amber Straughn, Specific rights apply.</p>
            </body></html>
        """.trimIndent()

        val item = ApodDataSource().parseNckuHtml(html, baseUrl)
        assertTrue(item.explanation.startsWith("這段內文沒有加上說明前綴"))
        assertFalse(item.explanation.contains("探索宇宙"))
        assertFalse(item.explanation.contains("Authors & editors"))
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
