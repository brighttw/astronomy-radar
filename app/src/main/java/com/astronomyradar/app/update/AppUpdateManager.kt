package com.astronomyradar.app.update

import android.content.Context
import com.astronomyradar.app.BuildConfig
import com.astronomyradar.app.data.remote.HttpClientProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class AppUpdateManager {

    private val downloadClient by lazy {
        HttpClientProvider.client.newBuilder()
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    suspend fun checkForUpdate(
        manifestUrl: String = BuildConfig.OTA_MANIFEST_URL,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        deviceSdkInt: Int = android.os.Build.VERSION.SDK_INT
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(manifestUrl)
            .header("User-Agent", "AstronomyRadar/${BuildConfig.VERSION_NAME} (Android)")
            .header("Cache-Control", "no-cache")
            .build()

        runCatching {
            HttpClientProvider.client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> UpdateCheckResult.NoReleasePublished
                    !response.isSuccessful -> UpdateCheckResult.Error("檢查更新失敗（HTTP ${response.code}）")
                    else -> {
                        val body = response.body?.string()
                            ?: return@use UpdateCheckResult.Error("更新清單內容為空")
                        parseAndEvaluateManifest(
                            jsonText = body,
                            currentVersionCode = currentVersionCode,
                            deviceSdkInt = deviceSdkInt
                        )
                    }
                }
            }
        }.getOrElse { error ->
            UpdateCheckResult.Error("無法連線至 GitHub 檢查更新：${error.message ?: "網路錯誤"}")
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        manifest: AppUpdateManifest,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onVerifying: () -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isSafeApkFileName(manifest.apkFileName)) {
            return@withContext Result.failure(IllegalArgumentException("更新檔案名稱格式不安全"))
        }
        if (!isTrustedDownloadUrl(manifest.apkUrl, BuildConfig.OTA_REPO_OWNER, BuildConfig.OTA_REPO_NAME)) {
            return@withContext Result.failure(SecurityException("下載網址不在受信任的 GitHub Release 網域"))
        }

        val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
        val targetFile = File(updatesDir, manifest.apkFileName)
        val expectedSha = manifest.sha256.trim().lowercase(Locale.US)

        if (targetFile.exists() && targetFile.length() > 0L) {
            if (expectedSha.isBlank()) {
                return@withContext Result.success(targetFile)
            }
            onVerifying()
            val cachedSha = runCatching { computeSha256(targetFile) }.getOrNull()
            if (cachedSha != null && cachedSha.equals(expectedSha, ignoreCase = true)) {
                return@withContext Result.success(targetFile)
            }
            targetFile.delete()
        }

        val partFile = File(updatesDir, "${manifest.apkFileName}.part")
        if (partFile.exists()) {
            partFile.delete()
        }

        val request = Request.Builder()
            .url(manifest.apkUrl)
            .header("User-Agent", "AstronomyRadar/${BuildConfig.VERSION_NAME} (Android)")
            .build()

        val call = downloadClient.newCall(request)
        try {
            val response = call.awaitCancellable()
            response.use { res ->
                if (!res.isSuccessful) {
                    return@withContext Result.failure(IOException("下載失敗（HTTP ${res.code}）"))
                }
                val body = res.body ?: return@withContext Result.failure(IOException("下載回應內容為空"))
                val totalBytes = if (body.contentLength() > 0L) body.contentLength() else manifest.apkSizeBytes

                var downloadedBytes = 0L
                var lastReportTimeMs = 0L
                val buffer = ByteArray(BUFFER_SIZE)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportTimeMs >= PROGRESS_THROTTLE_MS ||
                                (totalBytes > 0L && downloadedBytes >= totalBytes)
                            ) {
                                lastReportTimeMs = now
                                onProgress(downloadedBytes, totalBytes)
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(downloadedBytes, totalBytes)
            }

            currentCoroutineContext().ensureActive()

            if (expectedSha.isNotBlank()) {
                onVerifying()
                val actualSha = computeSha256(partFile)
                if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                    partFile.delete()
                    return@withContext Result.failure(
                        SecurityException("APK 校驗碼 (SHA-256) 不符，已自動刪除檔案")
                    )
                }
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            Result.success(targetFile)
        } catch (t: Throwable) {
            partFile.delete()
            if (t is kotlinx.coroutines.CancellationException) throw t
            Result.failure(t)
        }
    }

    private suspend fun Call.awaitCancellable(): Response =
        suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation {
                runCatching { cancel() }
            }
            enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) {
                        cont.resumeWithException(e)
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (cont.isActive) {
                        cont.resume(response)
                    } else {
                        response.close()
                    }
                }
            })
        }

    companion object {
        const val UPDATES_DIR_NAME = "updates"
        const val AUTO_CHECK_INTERVAL_MILLIS: Long = 24L * 60L * 60L * 1000L
        private const val BUFFER_SIZE = 8 * 1024
        private const val PROGRESS_THROTTLE_MS = 100L

        fun isTrustedDownloadUrl(
            url: String,
            repoOwner: String,
            repoName: String
        ): Boolean {
            if (url.isBlank() || url.any { it.isWhitespace() }) return false
            val expectedPrefix = "https://github.com/$repoOwner/$repoName/releases/download/"
            return url.startsWith(expectedPrefix) && url.length > expectedPrefix.length
        }

        fun isSafeApkFileName(fileName: String): Boolean {
            if (fileName.isBlank()) return false
            if (!fileName.lowercase(Locale.US).endsWith(".apk")) return false
            if (fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) return false
            return true
        }

        fun parseAndEvaluateManifest(
            jsonText: String,
            currentVersionCode: Int,
            deviceSdkInt: Int,
            repoOwner: String = BuildConfig.OTA_REPO_OWNER,
            repoName: String = BuildConfig.OTA_REPO_NAME
        ): UpdateCheckResult {
            val manifest = runCatching {
                HttpClientProvider.json.decodeFromString<AppUpdateManifest>(jsonText)
            }.getOrElse { error ->
                return UpdateCheckResult.Error("更新清單解析失敗：${error.message ?: "格式錯誤"}")
            }

            if (manifest.versionCode <= currentVersionCode) {
                return UpdateCheckResult.UpToDate
            }
            if (deviceSdkInt < manifest.minSdk) {
                return UpdateCheckResult.UpToDate
            }
            if (!isSafeApkFileName(manifest.apkFileName)) {
                return UpdateCheckResult.Error("更新清單中的 APK 檔名不安全")
            }
            if (!isTrustedDownloadUrl(manifest.apkUrl, repoOwner, repoName)) {
                return UpdateCheckResult.Error("更新清單中的下載網址不受信任")
            }
            return UpdateCheckResult.UpdateAvailable(manifest)
        }

        fun shouldAutoCheck(
            nowEpochMillis: Long,
            lastCheckEpochMillis: Long,
            intervalMillis: Long = AUTO_CHECK_INTERVAL_MILLIS
        ): Boolean {
            if (lastCheckEpochMillis <= 0L) return true
            if (nowEpochMillis < lastCheckEpochMillis) return true
            return nowEpochMillis - lastCheckEpochMillis >= intervalMillis
        }

        fun shouldPromptForUpdate(
            manifest: AppUpdateManifest,
            skippedVersionCode: Int
        ): Boolean = manifest.versionCode > skippedVersionCode

        fun computeSha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(BUFFER_SIZE)
            FileInputStream(file).use { input ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    digest.update(buffer, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 KB"
            val kb = bytes / 1024.0
            return if (kb < 1024.0) {
                String.format(Locale.US, "%.0f KB", kb)
            } else {
                val mb = kb / 1024.0
                String.format(Locale.US, "%.1f MB", mb)
            }
        }

        fun cleanupUpdateCache(context: Context, keepFileName: String? = null) {
            runCatching {
                val updatesDir = File(context.cacheDir, UPDATES_DIR_NAME)
                if (!updatesDir.exists() || !updatesDir.isDirectory) return
                updatesDir.listFiles()?.forEach { file ->
                    val shouldKeep = keepFileName != null && file.name == keepFileName
                    if (!shouldKeep && (file.name.endsWith(".part") || file.name.endsWith(".apk"))) {
                        file.delete()
                    }
                }
            }
        }
    }
}
