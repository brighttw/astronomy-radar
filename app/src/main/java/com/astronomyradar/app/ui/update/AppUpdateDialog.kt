package com.astronomyradar.app.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.astronomyradar.app.BuildConfig
import com.astronomyradar.app.ui.openInCustomTab
import com.astronomyradar.app.ui.theme.RadarSpacing
import com.astronomyradar.app.ui.theme.RadarTheme
import com.astronomyradar.app.update.AppUpdateManager
import com.astronomyradar.app.update.AppUpdateUiState

@Composable
fun AppUpdateDialog(
    state: AppUpdateUiState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onInstallAgain: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = RadarTheme.extendedColors

    when (state) {
        is AppUpdateUiState.Available -> {
            val manifest = state.manifest
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "發現新版本 v${manifest.versionName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                        Text(
                            text = buildString {
                                append("目前版本：v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
                                if (manifest.apkSizeBytes > 0L) {
                                    append("\n檔案大小：${AppUpdateManager.formatBytes(manifest.apkSizeBytes)}")
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(RadarSpacing.XXS))
                        Text(
                            text = "更新內容",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = manifest.releaseNotes.ifBlank { "例行功能改進與穩定性提升。" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(RadarSpacing.XXS))
                        TextButton(onClick = onSkipVersion) {
                            Text(
                                text = "略過此版本",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = onStartDownload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("立即更新")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("稍後提醒")
                    }
                }
            )
        }

        is AppUpdateUiState.Downloading -> {
            val total = state.totalBytes
            val downloaded = state.downloadedBytes
            val hasTotal = total > 0L
            val fraction = if (hasTotal) {
                (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            AlertDialog(
                onDismissRequest = { /* Require explicit cancel during active download */ },
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "正在下載 v${state.manifest.versionName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                        if (hasTotal) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = ext.border
                            )
                            Text(
                                text = "${(fraction * 100).toInt()}%（${AppUpdateManager.formatBytes(downloaded)} / ${AppUpdateManager.formatBytes(total)}）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = ext.border
                            )
                            Text(
                                text = "已下載 ${AppUpdateManager.formatBytes(downloaded)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = onCancelDownload) {
                        Text("取消下載")
                    }
                }
            )
        }

        is AppUpdateUiState.Verifying -> {
            AlertDialog(
                onDismissRequest = { /* Do not dismiss while verifying integrity */ },
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "正在驗證更新檔",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = ext.border
                        )
                        Text(
                            text = "正在驗證檔案完整性 (SHA-256)…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {}
            )
        }

        is AppUpdateUiState.NeedInstallPermission -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "需要允許安裝應用程式",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Text(
                        text = "更新檔已完成下載並通過 SHA-256 驗證。首次透過 App 內更新時，請在系統設定中允許「天文雷達」安裝未知應用程式，返回後將自動繼續升級。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onRequestInstallPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("前往授權")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("稍後")
                    }
                }
            )
        }

        is AppUpdateUiState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "準備安裝 v${state.manifest.versionName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                text = {
                    Text(
                        text = "更新檔已下載並通過完整性驗證。若系統安裝視窗未出現或已被關閉，請點擊下方按鈕重新開啟安裝器。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onInstallAgain,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("重新開啟安裝器")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("關閉")
                    }
                }
            )
        }

        is AppUpdateUiState.Error -> {
            val fallbackUrl = state.manifest?.releasePageUrl.orEmpty()
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "更新未完成",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(RadarSpacing.XS)) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (fallbackUrl.isNotBlank()) {
                            TextButton(onClick = { openInCustomTab(context, fallbackUrl) }) {
                                Text("改用瀏覽器下載")
                            }
                        }
                    }
                },
                confirmButton = {
                    if (state.manifest != null) {
                        Button(
                            onClick = onStartDownload,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("重試")
                        }
                    } else {
                        Button(onClick = onDismiss) {
                            Text("知道了")
                        }
                    }
                },
                dismissButton = {
                    if (state.manifest != null) {
                        TextButton(onClick = onDismiss) {
                            Text("關閉")
                        }
                    }
                }
            )
        }

        AppUpdateUiState.Idle,
        AppUpdateUiState.Checking,
        is AppUpdateUiState.UpToDate,
        AppUpdateUiState.NoReleasePublished -> Unit
    }
}
