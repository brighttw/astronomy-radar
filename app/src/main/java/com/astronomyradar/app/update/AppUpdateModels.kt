package com.astronomyradar.app.update

import kotlinx.serialization.Serializable

@Serializable
data class AppUpdateManifest(
    val versionCode: Int,
    val versionName: String,
    val minSdk: Int = 26,
    val apkFileName: String,
    val apkUrl: String,
    val apkSizeBytes: Long = 0L,
    val sha256: String = "",
    val releaseNotes: String = "",
    val publishedAt: String = "",
    val releasePageUrl: String = ""
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class UpdateAvailable(val manifest: AppUpdateManifest) : UpdateCheckResult
    data object NoReleasePublished : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState
    data object Checking : AppUpdateUiState
    data class UpToDate(val checkedAtEpochMillis: Long) : AppUpdateUiState
    data object NoReleasePublished : AppUpdateUiState
    data class Available(val manifest: AppUpdateManifest) : AppUpdateUiState
    data class Downloading(
        val manifest: AppUpdateManifest,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateUiState
    data class Verifying(val manifest: AppUpdateManifest) : AppUpdateUiState
    data class NeedInstallPermission(
        val manifest: AppUpdateManifest,
        val apkFilePath: String
    ) : AppUpdateUiState
    data class ReadyToInstall(
        val manifest: AppUpdateManifest,
        val apkFilePath: String
    ) : AppUpdateUiState
    data class Error(
        val message: String,
        val manifest: AppUpdateManifest? = null
    ) : AppUpdateUiState
}
