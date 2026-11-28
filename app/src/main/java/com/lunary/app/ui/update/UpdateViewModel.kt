package com.lunary.app.ui.update

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lunary.app.data.update.GitHubUpdateManager
import com.lunary.app.data.update.ReleaseUpdateInfo
import com.lunary.app.data.update.UpdateCheckResult
import com.lunary.app.data.update.UpdateDownloadState
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updateManager: GitHubUpdateManager
) : ViewModel() {

    val availableUpdate: StateFlow<ReleaseUpdateInfo?> = updateManager.availableUpdate
    val activeDialogUpdate: StateFlow<ReleaseUpdateInfo?> = updateManager.activeDialogUpdate
    val isChecking: StateFlow<Boolean> = updateManager.isChecking
    val downloadState: StateFlow<UpdateDownloadState> = updateManager.downloadState

    fun onAppUnlocked() {
        updateManager.cleanupStaleApks()
        viewModelScope.launch {
            updateManager.checkForUpdates(manual = false)
        }
    }

    fun checkForUpdatesManual(onResult: (UpdateCheckResult) -> Unit = {}) {
        viewModelScope.launch {
            val result = updateManager.checkForUpdates(manual = true)
            onResult(result)
        }
    }

    fun showUpdateDialog(info: ReleaseUpdateInfo? = availableUpdate.value) {
        updateManager.showUpdateDialog(info)
    }

    fun dismissDialog() {
        updateManager.dismissDialog()
    }

    fun skipVersion(versionName: String) {
        updateManager.skipVersion(versionName)
    }

    fun startDownload(info: ReleaseUpdateInfo, onReadyToInstall: (File) -> Unit = {}) {
        updateManager.startDownload(info, onReadyToInstall)
    }

    fun cancelDownload() {
        updateManager.cancelDownload()
    }

    fun canRequestPackageInstalls(): Boolean = updateManager.canRequestPackageInstalls()

    fun buildInstallPermissionIntent(): Intent = updateManager.buildInstallPermissionIntent()

    fun buildInstallApkIntent(apkFile: File): Intent = updateManager.buildInstallApkIntent(apkFile)

    fun buildBrowserDownloadIntent(info: ReleaseUpdateInfo): Intent =
        Intent(Intent.ACTION_VIEW, Uri.parse(info.htmlUrl.ifBlank { info.downloadUrl }))
}
