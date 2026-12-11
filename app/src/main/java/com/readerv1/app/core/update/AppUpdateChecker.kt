package com.readerv1.app.core.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.readerv1.app.BuildConfig
import com.readerv1.app.core.network.SecureHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException

data class AppReleaseInfo(
    val versionTag: String,
    val releaseNotes: String,
    val apkDownloadUrl: String?,
    val htmlUrl: String,
)

sealed class UpdateCheckResult {
    data class Available(val release: AppReleaseInfo) : UpdateCheckResult()
    data object UpToDate : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdateChecker {
    private const val REPO_OWNER = "Alone-Mods"
    private const val REPO_NAME = "Reader"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"

    suspend fun checkForUpdate(): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val raw = SecureHttpClient.getString(
                url = LATEST_RELEASE_API,
                allowedHost = "api.github.com",
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "User-Agent" to "READERv1/${BuildConfig.VERSION_NAME}",
                ),
            )
            val json = JSONObject(raw)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isBlank()) return@withContext UpdateCheckResult.UpToDate

            if (!isRemoteNewer(remoteTag = tagName, currentVersion = BuildConfig.VERSION_NAME)) {
                return@withContext UpdateCheckResult.UpToDate
            }

            val body = json.optString("body", "").trim()
            val htmlUrl = json.optString("html_url", "https://github.com/$REPO_OWNER/$REPO_NAME/releases")
            var apkUrl: String? = null
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val dlUrl = asset.optString("browser_download_url")
                    if (name.endsWith(".apk", ignoreCase = true) && dlUrl.startsWith("https://")) {
                        apkUrl = dlUrl
                        break
                    }
                }
            }

            UpdateCheckResult.Available(
                AppReleaseInfo(
                    versionTag = tagName,
                    releaseNotes = body,
                    apkDownloadUrl = apkUrl,
                    htmlUrl = htmlUrl,
                )
            )
        } catch (e: IOException) {
            // 404 simply means the GitHub repo has no published releases yet
            if (e.message?.contains("404") == true) {
                UpdateCheckResult.UpToDate
            } else {
                UpdateCheckResult.Error(e.message ?: "Unable to check for updates.")
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Unable to check for updates.")
        }
    }

    suspend fun downloadAndInstallUpdate(context: Context, release: AppReleaseInfo): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = release.apkDownloadUrl
                    ?: error("No APK asset attached to release ${release.versionTag}.")
                val bytes = SecureHttpClient.getBytes(url)
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                val safeTag = release.versionTag.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val apkFile = File(dir, "READERv1-$safeTag.apk")
                apkFile.writeBytes(bytes)

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile,
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }

    internal fun isRemoteNewer(remoteTag: String, currentVersion: String): Boolean {
        val remoteParts = extractNumericParts(remoteTag)
        val currentParts = extractNumericParts(currentVersion)
        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        // If numeric versions tie (e.g. 0.1.0 vs 0.1.0-alpha), stable release tag > pre-release
        return currentVersion.contains("-") && !remoteTag.contains("-")
    }

    private fun extractNumericParts(version: String): List<Int> {
        return Regex("""\d+""").findAll(version).mapNotNull { it.value.toIntOrNull() }.toList()
    }
}
