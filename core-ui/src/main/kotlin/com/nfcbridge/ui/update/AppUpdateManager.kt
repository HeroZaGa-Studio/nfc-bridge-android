package com.nfcbridge.ui.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class AppReleaseInfo(
    val version: String,
    val tagName: String,
    val assetName: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val releaseNotes: String,
    val publishedAt: String
)

sealed class AppUpdateStatus {
    data object Idle : AppUpdateStatus()
    data object Checking : AppUpdateStatus()
    data class UpToDate(val checkedVersion: String) : AppUpdateStatus()
    data class UpdateAvailable(val release: AppReleaseInfo) : AppUpdateStatus()
    data class Downloading(val release: AppReleaseInfo, val progress: Float) : AppUpdateStatus()
    data class ReadyToInstall(val release: AppReleaseInfo, val apkFile: File) : AppUpdateStatus()
    data class NoReleasesYet(val variantName: String) : AppUpdateStatus()
    data class Error(val message: String) : AppUpdateStatus()
}

data class AppUpdateUiState(
    val status: AppUpdateStatus = AppUpdateStatus.Idle,
    val needsInstallPermission: Boolean = false
) {
    val hasUpdateAvailable: Boolean
        get() = status is AppUpdateStatus.UpdateAvailable ||
            status is AppUpdateStatus.Downloading ||
            status is AppUpdateStatus.ReadyToInstall

    val availableRelease: AppReleaseInfo?
        get() = when (status) {
            is AppUpdateStatus.UpdateAvailable -> status.release
            is AppUpdateStatus.Downloading -> status.release
            is AppUpdateStatus.ReadyToInstall -> status.release
            else -> null
        }
}

object AppUpdateManager {
    private const val RELEASES_API_URL =
        "https://api.github.com/repos/HectorZaGa/nfc-bridge-android/releases?per_page=25"

    private val _state = MutableStateFlow(AppUpdateUiState())
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()

    @Volatile
    private var initialCheckStarted = false

    @Volatile
    private var configuredSlug: String? = null

    @Volatile
    private var configuredDisplayName: String? = null

    fun configureVariant(slug: String, displayName: String) {
        configuredSlug = slug
        configuredDisplayName = displayName
    }

    fun getVariantSlug(context: Context): String {
        return configuredSlug ?: if (context.packageName.startsWith("com.nfcbridge.tools")) "tools" else "lite"
    }

    fun getVariantDisplayName(context: Context): String {
        return configuredDisplayName ?: if (getVariantSlug(context) == "tools") "NFC Bridge Tools" else "NFC Bridge Lite"
    }

    fun clearInstallPermissionPrompt() {
        _state.value = _state.value.copy(needsInstallPermission = false)
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    suspend fun checkForUpdatesIfNeeded(context: Context, currentVersion: String) {
        if (initialCheckStarted) return
        initialCheckStarted = true
        checkForUpdates(context, currentVersion)
    }

    suspend fun checkForUpdates(context: Context, currentVersion: String) {
        val curStatus = _state.value.status
        if (curStatus is AppUpdateStatus.Downloading || curStatus is AppUpdateStatus.Checking) return

        val variant = getVariantSlug(context)
        val displayName = getVariantDisplayName(context)
        val localVer = normalizeBaseVersion(currentVersion)

        _state.value = _state.value.copy(status = AppUpdateStatus.Checking)

        val result = withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val url = URL(RELEASES_API_URL)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "NFC-Bridge-Android")
                }
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext AppUpdateStatus.NoReleasesYet(displayName)
                }
                if (code !in 200..299) {
                    return@withContext AppUpdateStatus.Error("HTTP $code")
                }
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }

                val releases = JSONArray(body)
                if (releases.length() == 0) {
                    return@withContext AppUpdateStatus.NoReleasesYet(displayName)
                }

                val matched = findLatestReleaseForVariant(releases, variant, Build.SUPPORTED_ABIS.toList())
                    ?: return@withContext AppUpdateStatus.NoReleasesYet(displayName)

                if (compareSemver(matched.version, localVer) > 0) {
                    AppUpdateStatus.UpdateAvailable(matched)
                } else {
                    AppUpdateStatus.UpToDate(localVer)
                }
            } catch (e: Exception) {
                AppUpdateStatus.Error(e.message ?: context.getString(com.nfcbridge.ui.R.string.update_error_github))
            } finally {
                conn?.disconnect()
            }
        }

        _state.value = _state.value.copy(status = result)
    }

    suspend fun downloadAndInstall(context: Context, release: AppReleaseInfo) {
        if (!canInstallPackages(context)) {
            _state.value = _state.value.copy(needsInstallPermission = true)
            return
        }
        _state.value = AppUpdateUiState(
            status = AppUpdateStatus.Downloading(release, 0f),
            needsInstallPermission = false
        )

        val downloaded = withContext(Dispatchers.IO) {
            var conn: HttpURLConnection? = null
            try {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { old ->
                    if (old.name != release.assetName) old.delete()
                }
                val outFile = File(updatesDir, release.assetName)

                conn = (URL(release.downloadUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 60_000
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("User-Agent", "NFC-Bridge-Android")
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code")
                }
                val total = conn.contentLengthLong.takeIf { it > 0L } ?: release.sizeBytes.takeIf { it > 0L } ?: -1L
                conn.inputStream.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var copied = 0L
                        var lastEmit = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            copied += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L && total > 0L) {
                                lastEmit = now
                                val p = (copied.toFloat() / total.toFloat()).coerceIn(0f, 0.99f)
                                _state.value = AppUpdateUiState(
                                    status = AppUpdateStatus.Downloading(release, p),
                                    needsInstallPermission = false
                                )
                            }
                        }
                        output.flush()
                    }
                }
                outFile
            } catch (e: Exception) {
                _state.value = AppUpdateUiState(
                    status = AppUpdateStatus.Error(e.message ?: context.getString(com.nfcbridge.ui.R.string.update_error_apk)),
                    needsInstallPermission = false
                )
                return@withContext null
            } finally {
                conn?.disconnect()
            }
        } ?: return

        _state.value = AppUpdateUiState(
            status = AppUpdateStatus.ReadyToInstall(release, downloaded),
            needsInstallPermission = false
        )
        launchApkInstaller(context, downloaded)
    }

    fun launchApkInstaller(context: Context, apkFile: File) {
        if (!canInstallPackages(context)) {
            _state.value = _state.value.copy(needsInstallPermission = true)
            return
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        context.startActivity(installIntent)
    }

    internal fun findLatestReleaseForVariant(
        releases: JSONArray,
        variant: String,
        supportedAbis: List<String>
    ): AppReleaseInfo? {
        val assetPrefix = "nfc-bridge-$variant-"
        var bestRelease: AppReleaseInfo? = null

        for (i in 0 until releases.length()) {
            val rel = releases.optJSONObject(i) ?: continue
            if (rel.optBoolean("draft", false)) continue
            val tag = rel.optString("tag_name", "")
            val assets = rel.optJSONArray("assets") ?: continue
            val matchingApks = mutableListOf<JSONObject>()

            for (j in 0 until assets.length()) {
                val asset = assets.optJSONObject(j) ?: continue
                val name = asset.optString("name", "").lowercase()
                if (name.startsWith(assetPrefix) && name.endsWith(".apk")) {
                    matchingApks.add(asset)
                }
            }
            if (matchingApks.isEmpty()) continue

            val selectedAsset = selectBestApkForAbi(matchingApks, supportedAbis) ?: continue
            val assetName = selectedAsset.optString("name", "")
            val parsedVersion = extractVersion(assetName, tag, variant) ?: continue

            val candidate = AppReleaseInfo(
                version = parsedVersion,
                tagName = tag,
                assetName = assetName,
                downloadUrl = selectedAsset.optString("browser_download_url", ""),
                sizeBytes = selectedAsset.optLong("size", 0L),
                releaseNotes = rel.optString("body", ""),
                publishedAt = rel.optString("published_at", "")
            )
            if (candidate.downloadUrl.isNotBlank() &&
                (bestRelease == null || compareSemver(candidate.version, bestRelease.version) > 0)
            ) {
                bestRelease = candidate
            }
        }
        return bestRelease
    }

    private fun selectBestApkForAbi(apks: List<JSONObject>, supportedAbis: List<String>): JSONObject? {
        for (abi in supportedAbis) {
            val hit = apks.firstOrNull {
                it.optString("name", "").lowercase().contains("-$abi")
            }
            if (hit != null) return hit
        }
        return apks.firstOrNull {
            val n = it.optString("name", "").lowercase()
            n.contains("-universal") || (!n.contains("-arm64-v8a") && !n.contains("-armeabi-v7a") && !n.contains("-x86_64"))
        } ?: apks.firstOrNull()
    }

    private fun extractVersion(assetName: String, tagName: String, variant: String): String? {
        val assetRegex = Regex("""nfc-bridge-$variant-(\d+\.\d+\.\d+)""", RegexOption.IGNORE_CASE)
        assetRegex.find(assetName)?.groupValues?.getOrNull(1)?.let { return it }
        val tagRegex = Regex("""(\d+\.\d+\.\d+)""")
        return tagRegex.find(tagName)?.groupValues?.getOrNull(1)
    }

    internal fun normalizeBaseVersion(raw: String): String {
        val match = Regex("""(\d+\.\d+\.\d+)""").find(raw)
        return match?.groupValues?.getOrNull(1) ?: raw.trim().removePrefix("v")
    }

    internal fun compareSemver(a: String, b: String): Int {
        val pa = normalizeBaseVersion(a).split('.').map { it.toIntOrNull() ?: 0 }
        val pb = normalizeBaseVersion(b).split('.').map { it.toIntOrNull() ?: 0 }
        for (idx in 0 until 3) {
            val va = pa.getOrElse(idx) { 0 }
            val vb = pb.getOrElse(idx) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
