package com.example.learning.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.learning.BuildConfig
import com.example.learning.R
import com.example.learning.update.OtaUpdater
import com.example.learning.update.ReleaseInfo
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun OtaUpdateDialog(
    release: ReleaseInfo,
    updater: OtaUpdater,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }
    var needsPermission by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun triggerInstall(file: File) {
        if (updater.canInstallPackages()) {
            needsPermission = false
            updater.installApk(file)
        } else {
            needsPermission = true
        }
    }

    AlertDialog(
        onDismissRequest = { if (!downloading) onDismiss() },
        title = {
            Text(stringResource(R.string.ota_update_title, release.versionName))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                val sizeMb = if (release.apkSizeBytes > 0L) {
                    String.format(" · %.1f MB", release.apkSizeBytes / 1_048_576.0)
                } else {
                    ""
                }
                Text(
                    text = "v${BuildConfig.VERSION_NAME} → v${release.versionName}$sizeMb",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (release.notes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = release.notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (downloading) {
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.ota_downloading, (progress * 100).toInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (needsPermission) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.ota_permission_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (errorMsg != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.ota_download_error, errorMsg.orEmpty()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            when {
                downloading -> Unit
                needsPermission && downloadedFile != null -> {
                    TextButton(
                        onClick = {
                            if (updater.canInstallPackages()) {
                                downloadedFile?.let { triggerInstall(it) }
                            } else {
                                updater.openInstallPermissionSettings()
                            }
                        },
                    ) {
                        Text(stringResource(R.string.ota_open_permission))
                    }
                }
                downloadedFile != null -> {
                    TextButton(onClick = { downloadedFile?.let { triggerInstall(it) } }) {
                        Text(stringResource(R.string.ota_install_now))
                    }
                }
                else -> {
                    TextButton(
                        onClick = {
                            downloading = true
                            errorMsg = null
                            progress = 0f
                            scope.launch {
                                val res = updater.downloadApk(release) { p -> progress = p }
                                downloading = false
                                res.fold(
                                    onSuccess = { file ->
                                        downloadedFile = file
                                        triggerInstall(file)
                                    },
                                    onFailure = { e ->
                                        errorMsg = e.message ?: "Error"
                                    },
                                )
                            }
                        },
                    ) {
                        Text(stringResource(R.string.ota_download_install))
                    }
                }
            }
        },
        dismissButton = {
            if (!downloading) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.notif_permission_later))
                }
            }
        },
    )
}
