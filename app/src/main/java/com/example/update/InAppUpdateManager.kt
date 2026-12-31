package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ui.components.StaticProgressBar
import com.example.ui.theme.LocalShiftPulseColors
import com.example.ui.theme.TabularSmallStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Immutable
data class ReleaseUpdateInfo(
    val versionName: String,
    val tagName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String
)

@Immutable
sealed interface UpdateDialogState {
    data object Hidden : UpdateDialogState
    data class Available(val release: ReleaseUpdateInfo) : UpdateDialogState
    data class Downloading(
        val release: ReleaseUpdateInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val isSlowConnection: Boolean = false
    ) : UpdateDialogState
    data class NeedsInstallPermission(
        val release: ReleaseUpdateInfo,
        val apkFile: File
    ) : UpdateDialogState
    data class ReadyToInstall(
        val release: ReleaseUpdateInfo,
        val apkFile: File
    ) : UpdateDialogState
    data class Error(
        val release: ReleaseUpdateInfo?,
        val message: String
    ) : UpdateDialogState
}

class InAppUpdateManager(
    private val appContext: Context,
    private val currentVersionName: String = BuildConfig.VERSION_NAME
) {
    private val _state = MutableStateFlow<UpdateDialogState>(UpdateDialogState.Hidden)
    val state: StateFlow<UpdateDialogState> = _state.asStateFlow()

    @Volatile
    private var hasCheckedOnLaunch = false

    suspend fun checkForUpdatesOnLaunch() {
        if (hasCheckedOnLaunch) return
        hasCheckedOnLaunch = true
        val release = fetchLatestReleaseOrNull() ?: return
        if (isNewerVersion(release.versionName, currentVersionName)) {
            _state.value = UpdateDialogState.Available(release)
        }
    }

    suspend fun downloadUpdate(release: ReleaseUpdateInfo): Result<File> = withContext(Dispatchers.IO) {
        val targetFile = File(appContext.cacheDir, UPDATE_APK_FILE_NAME)
        val tempFile = File(appContext.cacheDir, "$UPDATE_APK_FILE_NAME.tmp")
        var connection: HttpURLConnection? = null
        try {
            _state.value = UpdateDialogState.Downloading(
                release = release,
                progressPercent = 0,
                downloadedBytes = 0L,
                totalBytes = -1L
            )

            connection = openFollowingRedirects(release.apkDownloadUrl)
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                error("Download failed (HTTP $statusCode)")
            }

            val totalBytes = connection.contentLengthLong
            var downloaded = 0L
            var lastReportedPercent = 0
            var lastReportedSlow = false
            val downloadStartNs = System.nanoTime()

            connection.inputStream.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val readStartNs = System.nanoTime()
                        val read = input.read(buffer)
                        if (read == -1) break
                        val readElapsedMs = (System.nanoTime() - readStartNs) / 1_000_000L
                        output.write(buffer, 0, read)
                        downloaded += read

                        val totalElapsedMs = (System.nanoTime() - downloadStartNs) / 1_000_000L
                        val avgBps = if (totalElapsedMs > 1500L) (downloaded * 1000L) / totalElapsedMs else Long.MAX_VALUE
                        val isSlow = readElapsedMs >= 2_500L || avgBps < 35_000L

                        val percent = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            // Smooth bounded indeterminate feedback until server sends total or EOF
                            ((downloaded / 102_400L).toInt() * 5).coerceIn(5, 95)
                        }
                        if (percent != lastReportedPercent || isSlow != lastReportedSlow) {
                            lastReportedPercent = percent
                            lastReportedSlow = isSlow
                            _state.value = UpdateDialogState.Downloading(
                                release = release,
                                progressPercent = percent,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes,
                                isSlowConnection = isSlow
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }

            _state.value = UpdateDialogState.Downloading(
                release = release,
                progressPercent = 100,
                downloadedBytes = targetFile.length(),
                totalBytes = targetFile.length()
            )
            Result.success(targetFile)
        } catch (ce: CancellationException) {
            tempFile.delete()
            throw ce
        } catch (t: Throwable) {
            tempFile.delete()
            _state.value = UpdateDialogState.Error(
                release = release,
                message = t.localizedMessage ?: "Failed to download update APK"
            )
            Result.failure(t)
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun markNeedsInstallPermission(release: ReleaseUpdateInfo, apkFile: File) {
        _state.value = UpdateDialogState.NeedsInstallPermission(release = release, apkFile = apkFile)
    }

    fun launchApkInstaller(release: ReleaseUpdateInfo, apkFile: File) {
        runCatching {
            val apkUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            appContext.startActivity(installIntent)
            _state.value = UpdateDialogState.ReadyToInstall(release = release, apkFile = apkFile)
        }.onFailure { err ->
            _state.value = UpdateDialogState.Error(
                release = release,
                message = err.localizedMessage ?: "Unable to launch package installer"
            )
        }
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun dismiss() {
        _state.value = UpdateDialogState.Hidden
    }

    private suspend fun fetchLatestReleaseOrNull(): ReleaseUpdateInfo? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "ShiftPulse-Android/$currentVersionName")
            }
            if (connection.responseCode !in 200..299) {
                return@withContext null
            }
            val jsonBody = connection.inputStream.bufferedReader().use { it.readText() }
            parseReleaseJson(jsonBody)
        } catch (_: Throwable) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun openFollowingRedirects(startUrl: String, maxRedirects: Int = 5): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects + 1) {
            require(currentUrl.startsWith("https://", ignoreCase = true)) {
                "Unsupported non-HTTPS download URL"
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 30_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "ShiftPulse-Android/$currentVersionName")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val nextLocation = conn.getHeaderField("Location")
                conn.disconnect()
                if (nextLocation.isNullOrBlank()) {
                    error("Redirect missing Location header")
                }
                currentUrl = URL(URL(currentUrl), nextLocation).toString()
            } else {
                return conn
            }
        }
        error("Too many HTTP redirects while downloading APK")
    }

    companion object {
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/razonfxhy/Shift-Pulse-TheApp/releases/latest"
        const val UPDATE_APK_FILE_NAME = "update.apk"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"

        fun stripLeadingV(rawTag: String): String {
            return rawTag.trim().removePrefix("v").removePrefix("V").trim()
        }

        fun parseNumericSegments(version: String): List<Int> {
            val cleaned = stripLeadingV(version)
                .substringBefore('-')
                .substringBefore('+')
                .trim()
            if (cleaned.isEmpty()) return listOf(0)
            return cleaned.split('.').map { segment ->
                segment.trim().takeWhile { it.isDigit() }.toIntOrNull() ?: 0
            }
        }

        fun isNewerVersion(remoteTagOrVersion: String, currentVersion: String): Boolean {
            val remoteParts = parseNumericSegments(remoteTagOrVersion)
            val currentParts = parseNumericSegments(currentVersion)
            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        }

        fun parseReleaseJson(rawJson: String): ReleaseUpdateInfo? {
            return runCatching {
                val root = JSONObject(rawJson)
                if (root.optBoolean("draft", false)) return null
                val tagName = root.optString("tag_name", "").trim()
                val versionName = stripLeadingV(tagName)
                if (versionName.isBlank()) return null

                val assets = root.optJSONArray("assets") ?: return null
                var apkUrl = ""
                var apkFileName = UPDATE_APK_FILE_NAME
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "").trim()
                    val url = asset.optString("browser_download_url", "").trim()
                    if (
                        url.startsWith("https://", ignoreCase = true) &&
                        (name.endsWith(".apk", ignoreCase = true) ||
                            url.substringBefore('?').endsWith(".apk", ignoreCase = true))
                    ) {
                        apkUrl = url
                        apkFileName = name.ifBlank { UPDATE_APK_FILE_NAME }
                        break
                    }
                }
                if (apkUrl.isBlank()) return null

                val body = root.optString("body", "").trim()
                    .ifEmpty { "Latest Foodi rider improvements and bug fixes." }

                ReleaseUpdateInfo(
                    versionName = versionName,
                    tagName = tagName,
                    releaseNotes = body,
                    apkDownloadUrl = apkUrl,
                    apkFileName = apkFileName
                )
            }.getOrNull()
        }
    }
}

@Composable
fun InAppUpdateCoordinator() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val updateManager = remember(appContext) { InAppUpdateManager(appContext) }
    val state by updateManager.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val currentState = updateManager.state.value
        val (release, apkFile) = when (currentState) {
            is UpdateDialogState.NeedsInstallPermission -> currentState.release to currentState.apkFile
            is UpdateDialogState.ReadyToInstall -> currentState.release to currentState.apkFile
            else -> null to null
        }
        if (release != null && apkFile != null && apkFile.exists() && updateManager.canInstallPackages()) {
            updateManager.launchApkInstaller(release, apkFile)
        }
    }

    LaunchedEffect(updateManager) {
        updateManager.checkForUpdatesOnLaunch()
    }

    val startDownloadAndInstall: (ReleaseUpdateInfo) -> Unit = { release ->
        scope.launch {
            val result = updateManager.downloadUpdate(release)
            result.onSuccess { apkFile ->
                if (updateManager.canInstallPackages()) {
                    updateManager.launchApkInstaller(release, apkFile)
                } else {
                    updateManager.markNeedsInstallPermission(release, apkFile)
                    unknownSourcesLauncher.launch(updateManager.buildUnknownSourcesSettingsIntent())
                }
            }
        }
    }

    val semanticColors = LocalShiftPulseColors.current

    when (val current = state) {
        is UpdateDialogState.Hidden -> Unit

        is UpdateDialogState.Available -> {
            AlertDialog(
                onDismissRequest = { updateManager.dismiss() },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = semanticColors.peachSoft,
                            shape = CircleShape,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "App Update Available",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Current v${BuildConfig.VERSION_NAME} → New v${current.release.versionName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = semanticColors.emeraldSoft,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.NewReleases,
                                        contentDescription = null,
                                        tint = semanticColors.basePay,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Version ${current.release.versionName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = semanticColors.basePay
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Release Notes",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Surface(
                            color = semanticColors.cardElevated,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = current.release.releaseNotes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { startDownloadAndInstall(current.release) },
                        modifier = Modifier.testTag("update_now_button")
                    ) {
                        Text("Update Now", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { updateManager.dismiss() },
                        modifier = Modifier.testTag("update_later_button")
                    ) {
                        Text("Later")
                    }
                }
            )
        }

        is UpdateDialogState.Downloading -> {
            AlertDialog(
                onDismissRequest = {},
                title = {
                    Text(
                        text = "Downloading v${current.release.versionName}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StaticProgressBar(
                            progress = (current.progressPercent / 100f).coerceIn(0f, 1f),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            height = 6.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("update_download_progress")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDownloadedBytes(current.downloadedBytes, current.totalBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${current.progressPercent}%",
                                style = TabularSmallStyle,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (current.isSlowConnection) {
                            Text(
                                text = "Slow internet — still downloading...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                confirmButton = {}
            )
        }

        is UpdateDialogState.NeedsInstallPermission -> {
            AlertDialog(
                onDismissRequest = { updateManager.dismiss() },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = semanticColors.peachSoft,
                            shape = CircleShape,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Text(
                            text = "Allow App Installs",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                text = {
                    Text(
                        text = "Enable \"Allow from this source\" in Android Settings to install ShiftPulse v${current.release.versionName}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (updateManager.canInstallPackages()) {
                                updateManager.launchApkInstaller(current.release, current.apkFile)
                            } else {
                                unknownSourcesLauncher.launch(updateManager.buildUnknownSourcesSettingsIntent())
                            }
                        },
                        modifier = Modifier.testTag("grant_install_permission_button")
                    ) {
                        Text(
                            text = if (updateManager.canInstallPackages()) "Install Now" else "Open Settings",
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { updateManager.dismiss() }) {
                        Text("Close")
                    }
                }
            )
        }

        is UpdateDialogState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = { updateManager.dismiss() },
                title = {
                    Text(
                        text = "Installer Ready (v${current.release.versionName})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "The update package is downloaded. Follow Android's installer prompt to finish updating ShiftPulse.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { updateManager.launchApkInstaller(current.release, current.apkFile) }
                    ) {
                        Text("Install APK", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { updateManager.dismiss() }) {
                        Text("Close")
                    }
                }
            )
        }

        is UpdateDialogState.Error -> {
            AlertDialog(
                onDismissRequest = { updateManager.dismiss() },
                title = {
                    Text(
                        text = "Update Error",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                },
                text = {
                    Text(
                        text = current.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    val release = current.release
                    if (release != null) {
                        Button(onClick = { startDownloadAndInstall(release) }) {
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(onClick = { updateManager.dismiss() }) {
                            Text("OK")
                        }
                    }
                },
                dismissButton = {
                    if (current.release != null) {
                        OutlinedButton(onClick = { updateManager.dismiss() }) {
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("Later")
                        }
                    }
                }
            )
        }
    }
}

private fun formatDownloadedBytes(downloaded: Long, total: Long): String {
    val downMb = downloaded / (1024.0 * 1024.0)
    return if (total > 0L) {
        val totalMb = total / (1024.0 * 1024.0)
        String.format(java.util.Locale.US, "%.1f / %.1f MB", downMb, totalMb)
    } else {
        String.format(java.util.Locale.US, "%.1f MB downloaded", downMb)
    }
}
