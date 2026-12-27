package com.techno.whiteboard.update

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.techno.whiteboard.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class RemoteVersionInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val isBeta: Boolean = false
)

sealed class UpdateCheckResult {
    data class Available(val info: RemoteVersionInfo) : UpdateCheckResult()
    data class UpToDate(val info: RemoteVersionInfo) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Handles GitHub-based OTA update checks (`version.json`), "Later" / "Skip" reminder cadence,
 * streaming APK download with progress, Unknown App Sources permission routing, and installation.
 */
object AppUpdateManager {

    const val DEFAULT_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/badrinath8/TechnoBoard-with-3d-models/main/version.json"
    const val DEFAULT_BETA_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/badrinath8/TechnoBoard-with-3d-models/main/version-beta.json"

    const val KEY_AUTO_CHECK_ENABLED = "update_auto_check_enabled"
    const val KEY_BETA_UPDATES_ENABLED = "update_beta_channel_enabled"
    const val KEY_SKIPPED_VERSION_CODE = "update_skipped_version_code"
    const val KEY_LATER_NEXT_ELIGIBLE_MS = "update_later_next_eligible_ms"
    const val KEY_LATER_WEEK_TIMESTAMPS = "update_later_week_timestamps"

    const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    const val ONE_WEEK_MS = 7L * 24L * 60L * 60L * 1000L
    const val MAX_LATER_PROMPTS_PER_WEEK = 2

    var testJsonFetcher: ((String) -> String)? = null

    private fun parseInfoObject(obj: JSONObject, isBeta: Boolean): RemoteVersionInfo? {
        val versionCode = obj.optInt("versionCode", -1)
        val versionName = obj.optString("versionName", "").trim()
        val apkUrl = obj.optString("apkUrl", "").trim()
        val notes = obj.optString("releaseNotes", "").trim()
        if (versionCode <= 0 || versionName.isEmpty() || apkUrl.isEmpty()) return null
        return RemoteVersionInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            releaseNotes = notes.ifBlank { if (isBeta) "New beta build ready to install." else "New update ready to install." },
            isBeta = isBeta
        )
    }

    private fun pickNewer(a: RemoteVersionInfo?, b: RemoteVersionInfo?): RemoteVersionInfo? {
        if (a == null) return b
        if (b == null) return a
        return when {
            b.versionCode > a.versionCode -> b
            b.versionCode == a.versionCode && compareSemVer(b.versionName, a.versionName) > 0 -> b
            else -> a
        }
    }

    fun parseVersionJson(rawJson: String, includeBeta: Boolean = false): RemoteVersionInfo? {
        return try {
            val obj = JSONObject(rawJson)
            val stable = parseInfoObject(obj, isBeta = false)
            if (!includeBeta) return stable
            val betaObj = obj.optJSONObject("beta")
            val beta = betaObj?.let { parseInfoObject(it, isBeta = true) }
            pickNewer(stable, beta)
        } catch (_: Exception) {
            null
        }
    }

    fun compareSemVer(remoteName: String, localName: String): Int {
        val rParts = remoteName.removePrefix("v").split(".", "-").mapNotNull { it.toIntOrNull() }
        val lParts = localName.removePrefix("v").split(".", "-").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, lParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val l = lParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    fun isUpdateAvailable(
        remote: RemoteVersionInfo,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): Boolean {
        if (remote.apkUrl.isBlank()) return false
        if (remote.versionCode > currentVersionCode) return true
        return remote.versionCode == currentVersionCode &&
            compareSemVer(remote.versionName, currentVersionName) > 0
    }

    /**
     * Startup prompt policy:
     * - Suppressed when user skipped this exact `versionCode`.
     * - Snoozed at least 24 hours after tapping "Later" (so it appears on another day).
     * - Shown at most [MAX_LATER_PROMPTS_PER_WEEK] (2) times inside a rolling 7-day window.
     */
    fun shouldShowStartupPrompt(
        remoteVersionCode: Int,
        prefs: SharedPreferences,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!prefs.getBoolean(KEY_AUTO_CHECK_ENABLED, true)) return false
        if (prefs.getInt(KEY_SKIPPED_VERSION_CODE, -1) == remoteVersionCode) return false

        val recent = readRecentLaterTimestamps(prefs, nowMs)
        if (recent.size >= MAX_LATER_PROMPTS_PER_WEEK) return false

        val nextEligibleMs = prefs.getLong(KEY_LATER_NEXT_ELIGIBLE_MS, 0L)
        return nowMs >= nextEligibleMs
    }

    fun recordLaterClicked(
        prefs: SharedPreferences,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val recent = readRecentLaterTimestamps(prefs, nowMs).toMutableList()
        recent.add(nowMs)
        val trimmed = recent.takeLast(MAX_LATER_PROMPTS_PER_WEEK)
        val nextEligible = if (trimmed.size >= MAX_LATER_PROMPTS_PER_WEEK) {
            trimmed.first() + ONE_WEEK_MS
        } else {
            nowMs + ONE_DAY_MS
        }
        prefs.edit()
            .putString(KEY_LATER_WEEK_TIMESTAMPS, trimmed.joinToString(","))
            .putLong(KEY_LATER_NEXT_ELIGIBLE_MS, nextEligible)
            .apply()
    }

    fun recordSkipVersion(prefs: SharedPreferences, versionCode: Int) {
        prefs.edit()
            .putInt(KEY_SKIPPED_VERSION_CODE, versionCode)
            .apply()
    }

    fun clearSkippedVersion(prefs: SharedPreferences) {
        prefs.edit()
            .remove(KEY_SKIPPED_VERSION_CODE)
            .remove(KEY_LATER_NEXT_ELIGIBLE_MS)
            .remove(KEY_LATER_WEEK_TIMESTAMPS)
            .apply()
    }

    private fun readRecentLaterTimestamps(prefs: SharedPreferences, nowMs: Long): List<Long> {
        val raw = prefs.getString(KEY_LATER_WEEK_TIMESTAMPS, "") ?: ""
        if (raw.isBlank()) return emptyList()
        val cutoff = nowMs - ONE_WEEK_MS
        return raw.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it >= cutoff && it <= nowMs }
            .sorted()
    }

    private fun fetchUrlBody(url: String): Pair<Int, String> {
        val fetcher = testJsonFetcher
        if (fetcher != null) return 200 to fetcher(url)
        val sep = if ("?" in url) "&" else "?"
        val conn = openConnectionFollowingRedirects("$url${sep}t=${System.currentTimeMillis()}")
        return try {
            val code = conn.responseCode
            val text = if (code in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
            code to text
        } finally {
            conn.disconnect()
        }
    }

    suspend fun checkForUpdate(
        jsonUrl: String = DEFAULT_VERSION_JSON_URL,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME,
        includeBeta: Boolean = false
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val (code, body) = fetchUrlBody(jsonUrl)
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("Server returned HTTP $code")
            }

            var parsed = parseVersionJson(body, includeBeta = includeBeta)
                ?: return@withContext UpdateCheckResult.Error("Invalid version.json format")

            // Optional fallback: if Beta is enabled and version.json has no embedded `beta` object, check version-beta.json
            if (includeBeta && !parsed.isBeta) {
                val hasEmbeddedBeta = try { JSONObject(body).optJSONObject("beta") != null } catch (_: Exception) { false }
                if (!hasEmbeddedBeta) {
                    try {
                        val (betaCode, betaBody) = fetchUrlBody(DEFAULT_BETA_VERSION_JSON_URL)
                        if (betaCode in 200..299 && betaBody.isNotBlank()) {
                            val betaInfo = parseVersionJson(betaBody, includeBeta = false)?.copy(isBeta = true)
                            parsed = pickNewer(parsed, betaInfo) ?: parsed
                        }
                    } catch (_: Exception) {
                        // Gracefully ignore missing version-beta.json
                    }
                }
            }

            if (isUpdateAvailable(parsed, currentVersionCode, currentVersionName)) {
                UpdateCheckResult.Available(parsed)
            } else {
                UpdateCheckResult.UpToDate(parsed)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Unable to reach GitHub")
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: RemoteVersionInfo,
        onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit,
        isCancelled: () -> Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val finalFile = File(updatesDir, "TechnoBoard-v${info.versionName}.apk")
        val tempFile = File(updatesDir, "TechnoBoard-v${info.versionName}.apk.tmp")

        var conn: HttpURLConnection? = null
        try {
            // Remove older cached APKs so cache stays compact
            updatesDir.listFiles()?.forEach { old ->
                if (old.name != finalFile.name) old.delete()
            }

            conn = openConnectionFollowingRedirects(info.apkUrl)
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)"))
            }

            val totalBytes = conn.contentLengthLong
            BufferedInputStream(conn.inputStream, 16 * 1024).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var lastEmitPercent = -1

                    while (true) {
                        if (isCancelled()) {
                            tempFile.delete()
                            return@withContext Result.failure(IllegalStateException("Download cancelled"))
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val percent = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        if (percent != lastEmitPercent || read < buffer.size) {
                            lastEmitPercent = percent
                            withContext(Dispatchers.Main) {
                                onProgress(percent, downloaded, totalBytes)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            Result.success(finalFile)
        } catch (e: Exception) {
            tempFile.delete()
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(startUrl: String, maxRedirects: Int = 6): HttpURLConnection {
        var currentUrl = startUrl
        repeat(maxRedirects) {
            val url = URL(currentUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 20_000
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json, application/vnd.android.package-archive, */*")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "TechnoBoard-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect without Location header")
                }
                currentUrl = URL(url, location).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    fun buildInstallPermissionIntent(context: Context): Intent {
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
