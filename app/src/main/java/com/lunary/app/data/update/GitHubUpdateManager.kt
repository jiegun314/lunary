package com.lunary.app.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lunary.app.BuildConfig
import com.lunary.app.R
import com.lunary.app.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Singleton
class GitHubUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    private val _availableUpdate = MutableStateFlow<ReleaseUpdateInfo?>(null)
    val availableUpdate: StateFlow<ReleaseUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _activeDialogUpdate = MutableStateFlow<ReleaseUpdateInfo?>(null)
    val activeDialogUpdate: StateFlow<ReleaseUpdateInfo?> = _activeDialogUpdate.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private val _downloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val downloadState: StateFlow<UpdateDownloadState> = _downloadState.asStateFlow()

    private fun updatesDir(): File = File(context.cacheDir, "updates").apply { mkdirs() }

    fun cleanupStaleApks() {
        scope.launch {
            runCatching {
                val currentVersion = BuildConfig.VERSION_NAME
                updatesDir().listFiles()?.forEach { file ->
                    if (file.name.endsWith(".part")) {
                        file.delete()
                    } else if (file.name.startsWith("Lunary-") && file.name.endsWith(".apk")) {
                        val ver = file.name.removePrefix("Lunary-").removeSuffix(".apk")
                        if (!SemanticVersion.isNewer(ver, currentVersion)) {
                            file.delete()
                        }
                    }
                }
            }
        }
    }

    suspend fun checkForUpdates(manual: Boolean): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (_isChecking.value) {
            val existing = _availableUpdate.value
            return@withContext if (existing != null) {
                UpdateCheckResult.UpdateAvailable(existing)
            } else {
                UpdateCheckResult.UpToDate
            }
        }

        val currentSettings = settingsRepository.settings.first()
        val now = System.currentTimeMillis()
        if (!manual) {
            if (!currentSettings.autoCheckUpdates) {
                return@withContext UpdateCheckResult.UpToDate
            }
            if (now - currentSettings.lastUpdateCheckMillis < AUTO_CHECK_INTERVAL_MS) {
                return@withContext UpdateCheckResult.UpToDate
            }
        }

        _isChecking.value = true
        try {
            val info = fetchLatestReleaseInfo()
                ?: return@withContext UpdateCheckResult.UpToDate
            settingsRepository.setLastUpdateCheckMillis(now)

            if (SemanticVersion.isNewer(info.versionName, BuildConfig.VERSION_NAME)) {
                _availableUpdate.value = info
                if (manual || info.versionName != currentSettings.skippedUpdateVersion) {
                    _activeDialogUpdate.value = info
                }
                UpdateCheckResult.UpdateAvailable(info)
            } else {
                _availableUpdate.value = null
                UpdateCheckResult.UpToDate
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                e.localizedMessage ?: context.getString(R.string.update_check_failed)
            )
        } finally {
            _isChecking.value = false
        }
    }

    fun showUpdateDialog(info: ReleaseUpdateInfo? = _availableUpdate.value) {
        if (info != null) {
            _activeDialogUpdate.value = info
        }
    }

    fun dismissDialog() {
        if (_downloadState.value !is UpdateDownloadState.Downloading &&
            _downloadState.value !is UpdateDownloadState.Verifying
        ) {
            _activeDialogUpdate.value = null
            if (_downloadState.value is UpdateDownloadState.Failed) {
                _downloadState.value = UpdateDownloadState.Idle
            }
        }
    }

    fun skipVersion(versionName: String) {
        scope.launch {
            settingsRepository.setSkippedUpdateVersion(versionName)
            _activeDialogUpdate.value = null
            _downloadState.value = UpdateDownloadState.Idle
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = UpdateDownloadState.Idle
    }

    fun startDownload(info: ReleaseUpdateInfo, onReadyToInstall: (File) -> Unit = {}) {
        if (downloadJob?.isActive == true) return
        downloadJob = scope.launch {
            val targetFile = File(updatesDir(), "Lunary-${info.versionName}.apk")
            if (targetFile.exists() && verifyDownloadedApk(targetFile, info) == null) {
                _downloadState.value = UpdateDownloadState.ReadyToInstall(targetFile, info)
                withContext(Dispatchers.Main) { onReadyToInstall(targetFile) }
                return@launch
            }

            val partFile = File(updatesDir(), "Lunary-${info.versionName}.apk.part")
            partFile.delete()

            try {
                _downloadState.value = UpdateDownloadState.Downloading(0L, info.sizeBytes)
                downloadToFile(info.downloadUrl, partFile, info.sizeBytes)
                ensureActive()

                _downloadState.value = UpdateDownloadState.Verifying
                val verificationError = verifyDownloadedApk(partFile, info)
                if (verificationError != null) {
                    partFile.delete()
                    _downloadState.value = UpdateDownloadState.Failed(verificationError)
                    return@launch
                }

                targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                _downloadState.value = UpdateDownloadState.ReadyToInstall(targetFile, info)
                withContext(Dispatchers.Main) { onReadyToInstall(targetFile) }
            } catch (e: CancellationException) {
                partFile.delete()
                _downloadState.value = UpdateDownloadState.Idle
                throw e
            } catch (e: Exception) {
                partFile.delete()
                _downloadState.value = UpdateDownloadState.Failed(
                    e.localizedMessage ?: context.getString(R.string.update_download_failed)
                )
            }
        }
    }

    fun canRequestPackageInstalls(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    fun buildInstallPermissionIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun buildInstallApkIntent(apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun fetchLatestReleaseInfo(): ReleaseUpdateInfo? {
        // 1. Try GitHub REST API first (includes asset size & SHA-256 digest).
        val apiInfo = runCatching {
            parseReleaseInfo(fetchLatestReleaseJson())
        }.getOrNull()
        if (apiInfo != null) return apiInfo

        // 2. Fallback to github.com web endpoints (releases.atom + releases/latest 302 redirect)
        // which are not subject to api.github.com's 60 req/hr unauthenticated IP rate limit (HTTP 403).
        val atomInfo = runCatching {
            fetchReleaseFromAtomFeed()
        }.getOrNull()
        if (atomInfo != null) return atomInfo

        return fetchReleaseFromLatestRedirect()
    }

    private fun fetchLatestReleaseJson(): JSONObject {
        val url = URL(GITHUB_LATEST_RELEASE_URL)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Lunary-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("GitHub API HTTP $code")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchReleaseFromAtomFeed(): ReleaseUpdateInfo? {
        val connection = (URL(GITHUB_RELEASES_ATOM_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/atom+xml,application/xml,text/xml")
            setRequestProperty("User-Agent", "Lunary-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("GitHub Atom HTTP $code")
            }
            val xml = connection.inputStream.bufferedReader().use { it.readText() }
            return parseAtomFeedRelease(xml)
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchReleaseFromLatestRedirect(): ReleaseUpdateInfo? {
        val connection = (URL(GITHUB_RELEASES_PAGE_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "Lunary-Android/${BuildConfig.VERSION_NAME}")
        }
        try {
            val code = connection.responseCode
            val location = if (code in 301..308) {
                connection.getHeaderField("Location")
            } else {
                null
            } ?: throw IllegalStateException("GitHub HTTP $code")

            val tagName = location.substringAfterLast("/tag/", "")
                .substringBefore("?")
                .substringBefore("#")
                .trim()
                .takeIf { it.isNotBlank() }
                ?: return null
            val versionName = SemanticVersion.normalize(tagName).takeIf { it.isNotBlank() }
                ?: return null
            val assetName = "Lunary-$versionName.apk"
            val downloadUrl = "$GITHUB_RELEASES_DOWNLOAD_BASE/$tagName/$assetName"
            val htmlUrl = if (location.startsWith("http")) location else "https://github.com$location"
            return ReleaseUpdateInfo(
                versionName = versionName,
                tagName = tagName,
                title = "Lunary $versionName",
                releaseNotes = "",
                downloadUrl = downloadUrl,
                htmlUrl = htmlUrl,
                assetName = assetName,
                sizeBytes = 0L,
                sha256Hex = null
            )
        } finally {
            connection.disconnect()
        }
    }

    private fun parseReleaseInfo(json: JSONObject): ReleaseUpdateInfo? {
        if (json.optBoolean("draft", false) || json.optBoolean("prerelease", false)) {
            return null
        }
        val tagName = json.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
        val versionName = SemanticVersion.normalize(tagName).takeIf { it.isNotBlank() } ?: return null
        val title = json.optString("name").ifBlank { "Lunary $versionName" }
        val body = json.optString("body").trim()
        val htmlUrl = json.optString("html_url").ifBlank { GITHUB_RELEASES_PAGE_URL }

        val assets = json.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name")
            if (name.endsWith(".apk", ignoreCase = true) &&
                !name.contains("debug", ignoreCase = true)
            ) {
                val downloadUrl = asset.optString("browser_download_url")
                if (downloadUrl.isBlank()) continue
                val sizeBytes = asset.optLong("size", 0L)
                val rawDigest = asset.optString("digest", "")
                val sha256Hex = rawDigest
                    .takeIf { it.startsWith("sha256:", ignoreCase = true) }
                    ?.substringAfter(":")
                    ?.trim()
                    ?.lowercase()
                    ?.takeIf { it.length == 64 }
                return ReleaseUpdateInfo(
                    versionName = versionName,
                    tagName = tagName,
                    title = title,
                    releaseNotes = body,
                    downloadUrl = downloadUrl,
                    htmlUrl = htmlUrl,
                    assetName = name,
                    sizeBytes = sizeBytes,
                    sha256Hex = sha256Hex
                )
            }
        }
        return null
    }

    private suspend fun downloadToFile(
        urlStr: String,
        destFile: File,
        expectedSize: Long
    ) = withContext(Dispatchers.IO) {
        var currentUrl = urlStr
        var redirects = 0
        while (redirects < 6) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Lunary-Android/${BuildConfig.VERSION_NAME}")
            }
            try {
                val code = connection.responseCode
                if (code in 301..308) {
                    val location = connection.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect missing Location")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val contentLength = connection.contentLengthLong.takeIf { it > 0 } ?: expectedSize
                connection.inputStream.use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buffer = ByteArray(32 * 1024)
                        var downloaded = 0L
                        var lastEmitTime = 0L
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 80L || downloaded == contentLength) {
                                lastEmitTime = now
                                _downloadState.value = UpdateDownloadState.Downloading(
                                    downloadedBytes = downloaded,
                                    totalBytes = contentLength
                                )
                            }
                        }
                        output.flush()
                        if (contentLength > 0L && downloaded != contentLength) {
                            throw IllegalStateException("Incomplete download ($downloaded / $contentLength bytes)")
                        }
                    }
                }
                return@withContext
            } finally {
                connection.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    /**
     * Verifies SHA-256 digest and Android package compatibility (same packageName,
     * non-downgrade versionCode, and matching signing certificate) so that in-place
     * installation preserves all Room database data, attachments, and DataStore settings.
     *
     * @return null if valid, or a user-facing error message if verification failed.
     */
    private fun verifyDownloadedApk(file: File, info: ReleaseUpdateInfo): String? {
        if (!file.exists() || file.length() <= 0L) {
            return context.getString(R.string.update_verify_failed)
        }
        if (info.sizeBytes > 0L && file.length() != info.sizeBytes) {
            return context.getString(R.string.update_verify_failed)
        }
        if (info.sha256Hex != null) {
            val actualSha256 = sha256Hex(file)
            if (!actualSha256.equals(info.sha256Hex, ignoreCase = true)) {
                return context.getString(R.string.update_verify_failed)
            }
        }

        val pm = context.packageManager
        val flags = PackageManager.GET_SIGNING_CERTIFICATES
        val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                file.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(file.absolutePath, flags)
        } ?: return context.getString(R.string.update_verify_failed)

        if (archiveInfo.packageName != context.packageName) {
            return context.getString(R.string.update_signature_mismatch)
        }
        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        if (archiveVersionCode < BuildConfig.VERSION_CODE.toLong()) {
            return context.getString(R.string.update_signature_mismatch)
        }

        val installedInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, flags)
            }
        }.getOrNull()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && installedInfo != null) {
            val archiveSigners = archiveInfo.signingInfo?.apkContentsSigners
                ?.map { it.toCharsString() }
                ?.toSet()
                .orEmpty()
            val installedSigners = installedInfo.signingInfo?.apkContentsSigners
                ?.map { it.toCharsString() }
                ?.toSet()
                .orEmpty()
            if (archiveSigners.isNotEmpty() &&
                installedSigners.isNotEmpty() &&
                archiveSigners != installedSigners
            ) {
                return context.getString(R.string.update_signature_mismatch)
            }
        }

        return null
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val GITHUB_LATEST_RELEASE_URL =
            "https://api.github.com/repos/jiegun314/lunary/releases/latest"
        const val GITHUB_RELEASES_PAGE_URL =
            "https://github.com/jiegun314/lunary/releases/latest"
        private const val GITHUB_RELEASES_ATOM_URL =
            "https://github.com/jiegun314/lunary/releases.atom"
        private const val GITHUB_RELEASES_DOWNLOAD_BASE =
            "https://github.com/jiegun314/lunary/releases/download"
        private const val AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

        internal fun parseAtomFeedRelease(xml: String): ReleaseUpdateInfo? {
            val entryBlock = xml.substringAfter("<entry>", "")
                .substringBefore("</entry>", "")
                .takeIf { it.isNotBlank() }
                ?: return null

            val hrefRegex = Regex("""<link[^>]*href="([^"]*/releases/tag/([^"?#]+))"[^>]*/>""")
            val linkMatch = hrefRegex.find(entryBlock) ?: return null
            val htmlUrl = linkMatch.groupValues[1]
            val tagName = linkMatch.groupValues[2].trim().takeIf { it.isNotBlank() } ?: return null
            val versionName = SemanticVersion.normalize(tagName).takeIf { it.isNotBlank() } ?: return null

            val rawTitle = entryBlock.substringAfter("<title>", "")
                .substringBefore("</title>", "")
                .trim()
            val title = decodeXmlEntities(rawTitle).ifBlank { "Lunary $versionName" }

            val rawContent = entryBlock.substringAfter("<content", "")
                .substringAfter(">", "")
                .substringBefore("</content>", "")
                .trim()
            val decodedHtml = decodeXmlEntities(rawContent)
            val notes = htmlToPlainText(decodedHtml)

            val assetName = "Lunary-$versionName.apk"
            val downloadUrl = "$GITHUB_RELEASES_DOWNLOAD_BASE/$tagName/$assetName"

            return ReleaseUpdateInfo(
                versionName = versionName,
                tagName = tagName,
                title = title,
                releaseNotes = notes,
                downloadUrl = downloadUrl,
                htmlUrl = htmlUrl,
                assetName = assetName,
                sizeBytes = 0L,
                sha256Hex = null
            )
        }

        private fun decodeXmlEntities(text: String): String =
            text.replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&amp;", "&")

        private fun htmlToPlainText(html: String): String =
            html.replace(Regex("""<li[^>]*>""", RegexOption.IGNORE_CASE), "- ")
                .replace(Regex("""</li>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""</(p|h[1-6]|ul|ol|div)>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
                .replace(Regex("""<[^>]+>"""), "")
                .let { decodeXmlEntities(it) }
                .lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
    }
}
