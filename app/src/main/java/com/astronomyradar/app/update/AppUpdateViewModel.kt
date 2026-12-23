package com.astronomyradar.app.update

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.astronomyradar.app.data.local.UserPreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppUpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = UserPreferencesRepository(application)
    private val updateManager = AppUpdateManager()

    private val _updateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private val _showDialog = MutableStateFlow(false)
    val showDialog: StateFlow<Boolean> = _showDialog.asStateFlow()

    private val _installTriggerPath = MutableStateFlow<String?>(null)
    val installTriggerPath: StateFlow<String?> = _installTriggerPath.asStateFlow()

    private var downloadJob: Job? = null
    private var activeManifest: AppUpdateManifest? = null

    init {
        viewModelScope.launch {
            AppUpdateManager.cleanupUpdateCache(getApplication())
            checkForUpdateOnStartup()
        }
    }

    private suspend fun checkForUpdateOnStartup() {
        val prefs = prefsRepo.current()
        val now = System.currentTimeMillis()
        if (!AppUpdateManager.shouldAutoCheck(now, prefs.lastUpdateCheckEpochMillis)) {
            return
        }

        when (val result = updateManager.checkForUpdate()) {
            is UpdateCheckResult.UpdateAvailable -> {
                prefsRepo.setLastUpdateCheckEpochMillis(now)
                activeManifest = result.manifest
                _updateState.value = AppUpdateUiState.Available(result.manifest)
                if (AppUpdateManager.shouldPromptForUpdate(result.manifest, prefs.skippedUpdateVersionCode)) {
                    _showDialog.value = true
                }
            }

            UpdateCheckResult.UpToDate -> {
                prefsRepo.setLastUpdateCheckEpochMillis(now)
                AppUpdateManager.cleanupUpdateCache(getApplication())
            }

            UpdateCheckResult.NoReleasePublished -> {
                prefsRepo.setLastUpdateCheckEpochMillis(now)
            }

            is UpdateCheckResult.Error -> {
                // Keep startup check silent when offline or unreachable.
            }
        }
    }

    fun checkForUpdateManually() {
        val current = _updateState.value
        if (current is AppUpdateUiState.Checking ||
            current is AppUpdateUiState.Downloading ||
            current is AppUpdateUiState.Verifying
        ) {
            return
        }

        viewModelScope.launch {
            _updateState.value = AppUpdateUiState.Checking
            val now = System.currentTimeMillis()
            when (val result = updateManager.checkForUpdate()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    prefsRepo.setLastUpdateCheckEpochMillis(now)
                    activeManifest = result.manifest
                    _updateState.value = AppUpdateUiState.Available(result.manifest)
                    _showDialog.value = true
                }

                UpdateCheckResult.UpToDate -> {
                    prefsRepo.setLastUpdateCheckEpochMillis(now)
                    activeManifest = null
                    AppUpdateManager.cleanupUpdateCache(getApplication())
                    _updateState.value = AppUpdateUiState.UpToDate(now)
                }

                UpdateCheckResult.NoReleasePublished -> {
                    prefsRepo.setLastUpdateCheckEpochMillis(now)
                    activeManifest = null
                    _updateState.value = AppUpdateUiState.NoReleasePublished
                }

                is UpdateCheckResult.Error -> {
                    _updateState.value = AppUpdateUiState.Error(result.message)
                }
            }
        }
    }

    fun openUpdateDialog() {
        when (_updateState.value) {
            is AppUpdateUiState.Available,
            is AppUpdateUiState.Downloading,
            is AppUpdateUiState.Verifying,
            is AppUpdateUiState.NeedInstallPermission,
            is AppUpdateUiState.ReadyToInstall,
            is AppUpdateUiState.Error -> {
                _showDialog.value = true
            }

            else -> Unit
        }
    }

    fun startDownload() {
        val manifest = when (val current = _updateState.value) {
            is AppUpdateUiState.Available -> current.manifest
            is AppUpdateUiState.Error -> current.manifest ?: activeManifest
            else -> activeManifest
        } ?: return

        activeManifest = manifest
        downloadJob?.cancel()
        _showDialog.value = true
        _updateState.value = AppUpdateUiState.Downloading(
            manifest = manifest,
            downloadedBytes = 0L,
            totalBytes = manifest.apkSizeBytes
        )

        downloadJob = viewModelScope.launch {
            try {
                val result = updateManager.downloadAndVerifyApk(
                    context = getApplication(),
                    manifest = manifest,
                    onProgress = { downloaded, total ->
                        _updateState.value = AppUpdateUiState.Downloading(
                            manifest = manifest,
                            downloadedBytes = downloaded,
                            totalBytes = total
                        )
                    },
                    onVerifying = {
                        _updateState.value = AppUpdateUiState.Verifying(manifest)
                    }
                )

                result.onSuccess { apkFile ->
                    val ctx = getApplication<Application>()
                    if (ApkInstaller.canRequestPackageInstalls(ctx)) {
                        _updateState.value = AppUpdateUiState.ReadyToInstall(manifest, apkFile.absolutePath)
                        _installTriggerPath.value = apkFile.absolutePath
                    } else {
                        _updateState.value = AppUpdateUiState.NeedInstallPermission(manifest, apkFile.absolutePath)
                    }
                }.onFailure { error ->
                    _updateState.value = AppUpdateUiState.Error(
                        message = error.message ?: "下載或驗證更新檔失敗",
                        manifest = manifest
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                downloadJob = null
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        val manifest = activeManifest
        _updateState.value = if (manifest != null) {
            AppUpdateUiState.Available(manifest)
        } else {
            AppUpdateUiState.Idle
        }
    }

    fun skipCurrentUpdate() {
        val manifest = when (val current = _updateState.value) {
            is AppUpdateUiState.Available -> current.manifest
            is AppUpdateUiState.Error -> current.manifest ?: activeManifest
            else -> activeManifest
        }
        _showDialog.value = false
        if (manifest != null) {
            viewModelScope.launch {
                prefsRepo.setSkippedUpdateVersionCode(manifest.versionCode)
            }
        }
    }

    fun dismissDialog() {
        val current = _updateState.value
        if (current is AppUpdateUiState.Downloading || current is AppUpdateUiState.Verifying) {
            return
        }
        _showDialog.value = false
    }

    fun onInstallPermissionReturned() {
        val current = _updateState.value
        if (current is AppUpdateUiState.NeedInstallPermission) {
            if (ApkInstaller.canRequestPackageInstalls(getApplication())) {
                _updateState.value = AppUpdateUiState.ReadyToInstall(current.manifest, current.apkFilePath)
                _installTriggerPath.value = current.apkFilePath
            }
        }
    }

    fun requestInstallAgain() {
        val current = _updateState.value
        if (current is AppUpdateUiState.ReadyToInstall) {
            if (ApkInstaller.canRequestPackageInstalls(getApplication())) {
                _installTriggerPath.value = current.apkFilePath
            } else {
                _updateState.value = AppUpdateUiState.NeedInstallPermission(current.manifest, current.apkFilePath)
            }
        }
    }

    fun consumeInstallTrigger() {
        _installTriggerPath.value = null
    }
}
