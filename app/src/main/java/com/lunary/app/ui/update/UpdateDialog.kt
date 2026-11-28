package com.lunary.app.ui.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lunary.app.R
import com.lunary.app.data.update.ReleaseUpdateInfo
import com.lunary.app.data.update.UpdateDownloadState
import java.io.File
import java.util.Locale

@Composable
fun UpdateDialogHost(viewModel: UpdateViewModel) {
    val activeUpdate by viewModel.activeDialogUpdate.collectAsStateWithLifecycle()
    val downloadState by viewModel.downloadState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }

    val installPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val file = pendingInstallFile
        if (file != null && viewModel.canRequestPackageInstalls()) {
            pendingInstallFile = null
            runCatching {
                context.startActivity(viewModel.buildInstallApkIntent(file))
            }
        }
    }

    fun triggerInstall(file: File) {
        if (viewModel.canRequestPackageInstalls()) {
            runCatching {
                context.startActivity(viewModel.buildInstallApkIntent(file))
            }
        } else {
            pendingInstallFile = file
            runCatching {
                installPermissionLauncher.launch(viewModel.buildInstallPermissionIntent())
            }
        }
    }

    val info = activeUpdate ?: return
    UpdateDialog(
        info = info,
        downloadState = downloadState,
        onStartDownload = {
            viewModel.startDownload(info) { apkFile ->
                triggerInstall(apkFile)
            }
        },
        onCancelDownload = viewModel::cancelDownload,
        onInstallApk = { file -> triggerInstall(file) },
        onOpenInBrowser = {
            runCatching {
                context.startActivity(viewModel.buildBrowserDownloadIntent(info))
            }
        },
        onSkipVersion = { viewModel.skipVersion(info.versionName) },
        onDismiss = viewModel::dismissDialog
    )
}

@Composable
fun UpdateDialog(
    info: ReleaseUpdateInfo,
    downloadState: UpdateDownloadState,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
    onOpenInBrowser: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit
) {
    val isBusy = downloadState is UpdateDownloadState.Downloading ||
        downloadState is UpdateDownloadState.Verifying

    AlertDialog(
        onDismissRequest = {
            if (!isBusy) onDismiss()
        },
        title = {
            Column {
                Text(
                    text = stringResource(R.string.update_dialog_title, info.versionName),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                if (info.title.isNotBlank() && info.title != info.tagName) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = info.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                val notes = info.releaseNotes.ifBlank {
                    stringResource(R.string.update_default_notes)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(12.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = cleanMarkdownNotes(notes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (info.sizeBytes > 0L) {
                    Text(
                        text = stringResource(
                            R.string.update_package_size,
                            formatBytesMb(info.sizeBytes)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                }

                Text(
                    text = stringResource(R.string.update_preserve_data_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when (downloadState) {
                    is UpdateDownloadState.Idle -> Unit

                    is UpdateDownloadState.Downloading -> {
                        Spacer(Modifier.height(12.dp))
                        val total = downloadState.totalBytes
                        val downloaded = downloadState.downloadedBytes
                        if (total > 0L) {
                            val progress = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            val percent = (progress * 100).toInt()
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.update_downloading_progress,
                                    percent,
                                    formatBytesMb(downloaded),
                                    formatBytesMb(total)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.update_downloading_indeterminate,
                                    formatBytesMb(downloaded)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    is UpdateDownloadState.Verifying -> {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.update_verifying),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    is UpdateDownloadState.ReadyToInstall -> {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.update_ready_to_install),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    is UpdateDownloadState.Failed -> {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(
                                R.string.update_download_failed_with_reason,
                                downloadState.reason
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is UpdateDownloadState.Idle -> {
                    Button(onClick = onStartDownload) {
                        Text(stringResource(R.string.update_now))
                    }
                }

                is UpdateDownloadState.Downloading,
                is UpdateDownloadState.Verifying -> {
                    TextButton(onClick = onCancelDownload) {
                        Text(stringResource(R.string.cancel))
                    }
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    Button(onClick = { onInstallApk(downloadState.apkFile) }) {
                        Text(stringResource(R.string.update_install_now))
                    }
                }

                is UpdateDownloadState.Failed -> {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onOpenInBrowser) {
                            Text(stringResource(R.string.update_open_browser))
                        }
                        Button(onClick = onStartDownload) {
                            Text(stringResource(R.string.update_retry))
                        }
                    }
                }
            }
        },
        dismissButton = {
            when (downloadState) {
                is UpdateDownloadState.Idle -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onSkipVersion) {
                            Text(stringResource(R.string.update_skip_version))
                        }
                        TextButton(onClick = onDismiss) {
                            Text(stringResource(R.string.update_later))
                        }
                    }
                }

                is UpdateDownloadState.ReadyToInstall,
                is UpdateDownloadState.Failed -> {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.close))
                    }
                }

                is UpdateDownloadState.Downloading,
                is UpdateDownloadState.Verifying -> null
            }
        }
    )
}

private fun cleanMarkdownNotes(raw: String): String =
    raw.lines()
        .map { line ->
            line.trimStart()
                .removePrefix("### ")
                .removePrefix("## ")
                .removePrefix("# ")
                .replace("**", "")
                .replace("`", "")
        }
        .joinToString("\n")
        .trim()

private fun formatBytesMb(bytes: Long): String =
    String.format(Locale.US, "%.1f MB", bytes.toDouble() / (1024.0 * 1024.0))
