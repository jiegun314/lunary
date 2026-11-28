package com.lunary.app.data.update

import java.io.File

data class ReleaseUpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val htmlUrl: String,
    val assetName: String,
    val sizeBytes: Long,
    val sha256Hex: String?
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: ReleaseUpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : UpdateDownloadState
    data object Verifying : UpdateDownloadState
    data class ReadyToInstall(val apkFile: File, val info: ReleaseUpdateInfo) : UpdateDownloadState
    data class Failed(val reason: String) : UpdateDownloadState
}

object SemanticVersion {

    fun normalize(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V").substringBefore("-").trim()

    fun isNewer(remoteRaw: String, currentRaw: String): Boolean =
        compare(remoteRaw, currentRaw) > 0

    fun compare(leftRaw: String, rightRaw: String): Int {
        val leftParts = normalize(leftRaw).split(".").map { it.toIntOrNull() ?: 0 }
        val rightParts = normalize(rightRaw).split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(leftParts.size, rightParts.size)
        for (i in 0 until maxLen) {
            val l = leftParts.getOrElse(i) { 0 }
            val r = rightParts.getOrElse(i) { 0 }
            if (l != r) return l.compareTo(r)
        }
        return 0
    }
}
