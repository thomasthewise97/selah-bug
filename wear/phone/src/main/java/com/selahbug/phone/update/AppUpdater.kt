package com.selahbug.phone.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.selahbug.phone.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateCheckResult(
    val status: Status,
    val remoteVersion: String = "",
    val apkUrl: String = "",
    val message: String
) {
    enum class Status { UP_TO_DATE, AVAILABLE, NONE, ERROR }
}

class AppUpdater(private val context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun shouldAutoCheck(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = prefs.getLong(KEY_LAST_CHECK, 0L)
        return nowMs - last >= AUTO_CHECK_INTERVAL_MS
    }

    fun markChecked(nowMs: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_CHECK, nowMs).apply()
    }

    fun checkLatest(): UpdateCheckResult {
        return try {
            val body = get(LATEST_URL)
            val json = JSONObject(body)
            val tag = json.optString("tag_name")
            val assets = json.optJSONArray("assets")
            val names = mutableListOf<String>()
            val urls = mutableMapOf<String, String>()
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url")
                    if (name.isNotBlank()) {
                        names += name
                        urls[name] = url
                    }
                }
            }
            val apkName = ReleaseVersions.findPhoneApk(names)
            val remote = ReleaseVersions.normalize(tag)
            if (apkName == null || remote.isBlank()) {
                UpdateCheckResult(UpdateCheckResult.Status.NONE, message = "No phone update published yet")
            } else if (ReleaseVersions.isNewer(tag, BuildConfig.VERSION_NAME)) {
                UpdateCheckResult(
                    status = UpdateCheckResult.Status.AVAILABLE,
                    remoteVersion = remote,
                    apkUrl = urls[apkName].orEmpty(),
                    message = "Update available"
                )
            } else {
                UpdateCheckResult(
                    status = UpdateCheckResult.Status.UP_TO_DATE,
                    remoteVersion = remote,
                    message = "Up to date"
                )
            }
        } catch (e: HttpStatusException) {
            if (e.code == 404) {
                UpdateCheckResult(UpdateCheckResult.Status.NONE, message = "No release published yet")
            } else {
                UpdateCheckResult(UpdateCheckResult.Status.ERROR, message = "Update check failed")
            }
        } catch (_: Exception) {
            UpdateCheckResult(UpdateCheckResult.Status.ERROR, message = "Couldn't check for updates")
        }
    }

    fun downloadApk(apkUrl: String, onProgress: (Float) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val outFile = File(dir, "selah-bug-phone-update.apk")
        val conn = open(apkUrl)
        try {
            val code = conn.responseCode
            if (code !in 200..299) throw HttpStatusException(code)
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: -1L
            conn.inputStream.use { input ->
                outFile.outputStream().use { output ->
                    val buf = ByteArray(16 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        output.write(buf, 0, n)
                        readTotal += n
                        if (total > 0) onProgress((readTotal.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                    }
                }
            }
            onProgress(1f)
            return outFile
        } finally {
            conn.disconnect()
        }
    }

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= 26) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun unknownSourcesIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun installIntent(apk: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun get(url: String): String {
        val conn = open(url)
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.readText().orEmpty()
            if (code !in 200..299) throw HttpStatusException(code)
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.setRequestProperty("User-Agent", "SelahBug-Android")
        conn.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream, */*")
        return conn
    }

    private class HttpStatusException(val code: Int) : Exception("HTTP $code")

    companion object {
        const val LATEST_URL = "https://api.github.com/repos/thomasthewise97/selah-bug/releases/latest"
        private const val PREFS = "selah_bug_updates"
        private const val KEY_LAST_CHECK = "lastCheckMs"
        private const val AUTO_CHECK_INTERVAL_MS = 4L * 60L * 60L * 1000L
    }
}
