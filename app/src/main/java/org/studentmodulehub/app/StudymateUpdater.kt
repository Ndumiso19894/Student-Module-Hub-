package org.studentmodulehub.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal data class StudymateUpdate(
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val releaseUrl: String,
    val apkSize: Long
)

class StudymateUpdateWorker(
    appContext: Context,
    workerParams: androidx.work.WorkerParameters
) : androidx.work.CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result = try {
        val update = StudymateUpdater.checkLatest()
        if (update != null) StudymateUpdater.notifyIfNeeded(applicationContext, update)
        Result.success()
    } catch (error: Exception) {
        Result.retry()
    }
}

internal object StudymateUpdater {
    private const val RELEASE_API = "https://api.github.com/repos/Ndumiso19894/Student-Module-Hub-/releases/latest"
    private const val CHANNEL_ID = "studymate_updates"

    suspend fun checkLatest(): StudymateUpdate? = withContext(Dispatchers.IO) {
        val connection = URL(RELEASE_API).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 20000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            connection.setRequestProperty("User-Agent", "Scholentra-Android")
            if (connection.responseCode !in 200..299) return@withContext null
            val release = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) return@withContext null
            val tag = release.optString("tag_name").removePrefix("v").trim()
            if (tag.isBlank() || !isNewerVersion(tag, BuildConfig.VERSION_NAME)) return@withContext null
            val assets = release.optJSONArray("assets") ?: return@withContext null
            var apkUrl = ""
            var apkSize = 0L
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                val url = asset.optString("browser_download_url")
                if (name.endsWith(".apk", true) && url.startsWith("https://github.com/")) {
                    apkUrl = url
                    apkSize = asset.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isBlank()) return@withContext null
            StudymateUpdate(tag, release.optString("body").take(1200), apkUrl, release.optString("html_url"), apkSize)
        } finally {
            connection.disconnect()
        }
    }

    private fun isNewerVersion(remote: String, local: String): Boolean {
        fun parts(value: String) = value.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val a = parts(remote)
        val b = parts(local)
        for (index in 0 until maxOf(a.size, b.size)) {
            val left = a.getOrElse(index) { 0 }
            val right = b.getOrElse(index) { 0 }
            if (left != right) return left > right
        }
        return false
    }

    private fun apkFile(context: Context, update: StudymateUpdate): File {
        val safeVersion = update.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(File(context.cacheDir, "updates").apply { mkdirs() }, "studymate-update-$safeVersion.apk")
    }

    fun validCachedApk(context: Context, update: StudymateUpdate): File? {
        val file = apkFile(context, update)
        return file.takeIf { isValidDownloadedApk(context, it, update) }
    }

    fun isValidDownloadedApk(context: Context, apk: File, update: StudymateUpdate): Boolean {
        if (!apk.isFile || apk.length() < 1024L) return false
        if (update.apkSize > 0L && apk.length() != update.apkSize) return false
        return try {
            val info = packageInfoFromArchive(context, apk) ?: return false
            val installedVersionCode = if (Build.VERSION.SDK_INT >= 28) {
                context.packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0)).longVersionCode
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0).versionCode.toLong()
            }
            info.packageName == BuildConfig.APPLICATION_ID &&
                info.versionName?.removePrefix("v") == update.versionName &&
                packageVersionCode(info) > installedVersionCode
        } catch (_: Exception) {
            false
        }
    }

    private fun packageInfoFromArchive(context: Context, apk: File): PackageInfo? =
        if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageArchiveInfo(apk.absolutePath, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(apk.absolutePath, 0)
        }

    private fun packageVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }

    suspend fun download(context: Context, update: StudymateUpdate): File = withContext(Dispatchers.IO) {
        val apk = apkFile(context, update)
        val partial = File(apk.parentFile, apk.name + ".part")
        partial.delete()
        val connection = URL(update.apkUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 20000
            connection.readTimeout = 180000
            connection.setRequestProperty("User-Agent", "Scholentra-Android")
            connection.setRequestProperty("Accept", "application/octet-stream")
            val status = connection.responseCode
            if (status !in 200..299) throw java.io.IOException("Could not download the update (HTTP $status).")
            val length = connection.contentLengthLong
            if (length > 180L * 1024L * 1024L || update.apkSize > 180L * 1024L * 1024L) {
                throw java.io.IOException("The update file is unexpectedly large.")
            }
            connection.inputStream.use { input ->
                partial.outputStream().buffered().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                }
            }
            val expectedSize = update.apkSize.takeIf { it > 0L } ?: length
            if (partial.length() < 1024L || (expectedSize > 0L && partial.length() != expectedSize)) {
                throw java.io.IOException("The update download is incomplete. Please download it again.")
            }
            val signature = ByteArray(4)
            partial.inputStream().use { it.read(signature) }
            if (signature[0] != 0x50.toByte() || signature[1] != 0x4b.toByte() ||
                signature[2] != 0x03.toByte() || signature[3] != 0x04.toByte()
            ) throw java.io.IOException("The downloaded file is not a valid Android package.")
            apk.delete()
            if (!partial.renameTo(apk)) {
                partial.copyTo(apk, overwrite = true)
                partial.delete()
            }
            if (!isValidDownloadedApk(context, apk, update)) {
                apk.delete()
                throw java.io.IOException("The downloaded package does not match this Scholentra update. Please try again.")
            }
            apk
        } catch (error: Exception) {
            partial.delete()
            apk.delete()
            throw error
        } finally {
            connection.disconnect()
        }
    }

    fun notifyIfNeeded(context: Context, update: StudymateUpdate) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val prefs = context.getSharedPreferences("studymate_update_state", Context.MODE_PRIVATE)
        if (prefs.getString("last_notified_version", "") == update.versionName) return
        showNotification(context, update)
        prefs.edit().putString("last_notified_version", update.versionName).apply()
    }

    fun showNotification(context: Context, update: StudymateUpdate) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Notifications when a new Scholentra version is available"
                }
            )
        }
        val launch = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(
            context, 7201, launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Scholentra " + update.versionName + " is available")
            .setContentText("Open Scholentra to download and install the update.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("A new version of Scholentra is ready. Open Scholentra to download and install it."))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(7201, notification)
    }

    fun install(context: Context, apk: File, update: StudymateUpdate) {
        check(isValidDownloadedApk(context, apk, update)) {
            "The update has not been downloaded and verified yet. Download it before installing."
        }
        val uri = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun installPermissionIntent(context: Context): Intent =
        Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:" + context.packageName))
}
