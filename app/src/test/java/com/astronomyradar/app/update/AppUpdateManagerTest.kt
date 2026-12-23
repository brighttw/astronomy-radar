package com.astronomyradar.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AppUpdateManagerTest {

    private fun validManifestJson(
        versionCode: Int = 8,
        versionName: String = "2.3.1",
        minSdk: Int = 26,
        apkFileName: String = "astronomy-radar-v2.3.1.apk",
        apkUrl: String = "https://github.com/brighttw/astronomy-radar/releases/download/v2.3.1/astronomy-radar-v2.3.1.apk",
        apkSizeBytes: Long = 12345678L,
        sha256: String = "abc123"
    ): String = """
        {
          "versionCode": $versionCode,
          "versionName": "$versionName",
          "minSdk": $minSdk,
          "apkFileName": "$apkFileName",
          "apkUrl": "$apkUrl",
          "apkSizeBytes": $apkSizeBytes,
          "sha256": "$sha256",
          "releaseNotes": "- 測試更新說明",
          "publishedAt": "2026-12-23T03:00:00Z",
          "releasePageUrl": "https://github.com/brighttw/astronomy-radar/releases/tag/v$versionName",
          "unknownFutureField": "should-be-ignored"
        }
    """.trimIndent()

    @Test
    fun parseAndEvaluateManifest_newerCompatibleVersion_returnsUpdateAvailable() {
        val result = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = validManifestJson(versionCode = 8, minSdk = 26),
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        assertTrue(result is UpdateCheckResult.UpdateAvailable)
        val manifest = (result as UpdateCheckResult.UpdateAvailable).manifest
        assertEquals(8, manifest.versionCode)
        assertEquals("2.3.1", manifest.versionName)
        assertEquals(12345678L, manifest.apkSizeBytes)
        assertEquals("- 測試更新說明", manifest.releaseNotes)
    }

    @Test
    fun parseAndEvaluateManifest_sameOrOlderVersion_returnsUpToDate() {
        val same = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = validManifestJson(versionCode = 7),
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        val older = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = validManifestJson(versionCode = 6),
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        assertEquals(UpdateCheckResult.UpToDate, same)
        assertEquals(UpdateCheckResult.UpToDate, older)
    }

    @Test
    fun parseAndEvaluateManifest_minSdkHigherThanDevice_returnsUpToDate() {
        val result = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = validManifestJson(versionCode = 9, minSdk = 35),
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        assertEquals(UpdateCheckResult.UpToDate, result)
    }

    @Test
    fun parseAndEvaluateManifest_untrustedApkUrl_returnsError() {
        val httpUrl = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = validManifestJson(
                apkUrl = "http://github.com/brighttw/astronomy-radar/releases/download/v2.3.1/app.apk"
            ),
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        val otherRepo = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = validManifestJson(
                apkUrl = "https://github.com/evil/other-repo/releases/download/v2.3.1/app.apk"
            ),
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        assertTrue(httpUrl is UpdateCheckResult.Error)
        assertTrue(otherRepo is UpdateCheckResult.Error)
    }

    @Test
    fun parseAndEvaluateManifest_unsafeApkFileName_returnsError() {
        val traversal = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = validManifestJson(apkFileName = "../evil.apk"),
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        val nonApk = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = validManifestJson(apkFileName = "astronomy-radar.zip"),
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        assertTrue(traversal is UpdateCheckResult.Error)
        assertTrue(nonApk is UpdateCheckResult.Error)
    }

    @Test
    fun parseAndEvaluateManifest_malformedJson_returnsError() {
        val result = AppUpdateManager.parseAndEvaluateManifest(
            jsonText = "{not valid json",
            currentVersionCode = 7,
            deviceSdkInt = 34,
            repoOwner = "brighttw",
            repoName = "astronomy-radar"
        )
        assertTrue(result is UpdateCheckResult.Error)
    }

    @Test
    fun shouldAutoCheck_respectsIntervalAndUnsetTimestamp() {
        val day = AppUpdateManager.AUTO_CHECK_INTERVAL_MILLIS
        assertTrue(AppUpdateManager.shouldAutoCheck(nowEpochMillis = 10_000L, lastCheckEpochMillis = 0L))
        assertFalse(AppUpdateManager.shouldAutoCheck(nowEpochMillis = day, lastCheckEpochMillis = 1L))
        assertTrue(AppUpdateManager.shouldAutoCheck(nowEpochMillis = day + 1_000L, lastCheckEpochMillis = 1_000L))
        assertTrue(AppUpdateManager.shouldAutoCheck(nowEpochMillis = 100L, lastCheckEpochMillis = 500L))
    }

    @Test
    fun shouldPromptForUpdate_skipsMatchingOrOlderVersion() {
        val v8 = AppUpdateManifest(
            versionCode = 8,
            versionName = "2.3.1",
            apkFileName = "a.apk",
            apkUrl = "https://github.com/brighttw/astronomy-radar/releases/download/v2.3.1/a.apk"
        )
        assertTrue(AppUpdateManager.shouldPromptForUpdate(v8, skippedVersionCode = 0))
        assertTrue(AppUpdateManager.shouldPromptForUpdate(v8, skippedVersionCode = 7))
        assertFalse(AppUpdateManager.shouldPromptForUpdate(v8, skippedVersionCode = 8))
        assertFalse(AppUpdateManager.shouldPromptForUpdate(v8, skippedVersionCode = 9))
    }

    @Test
    fun computeSha256_matchesKnownTestVector() {
        val tempFile: File = Files.createTempFile("ota-sha-test", ".bin").toFile()
        try {
            tempFile.writeText("abc", Charsets.UTF_8)
            assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                AppUpdateManager.computeSha256(tempFile)
            )
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun formatBytes_formatsKbAndMb() {
        assertEquals("0 KB", AppUpdateManager.formatBytes(0L))
        assertEquals("512 KB", AppUpdateManager.formatBytes(512 * 1024L))
        assertEquals("14.5 MB", AppUpdateManager.formatBytes((14.5 * 1024 * 1024).toLong()))
    }
}
