package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.uom.vvdmc.ntsc.data.model.AppUpdateConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

object AppUpdateManager {

    private const val UPDATE_CACHE_DIR = "app_updates"
    private const val MAX_REDIRECTS = 6

    fun getCurrentVersionCode(context: Context): Long {
        return try {
            @Suppress("DEPRECATION")
            val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
        } catch (_: Exception) {
            10100L
        }
    }

    fun getCurrentVersionName(context: Context): String {
        return try {
            @Suppress("DEPRECATION")
            val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pkgInfo.versionName ?: "1.1.0"
        } catch (_: Exception) {
            "1.1.0"
        }
    }

    fun canInstallUnknownApps(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownAppSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri()
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists() || apkFile.length() <= 0L) return false
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun openInExternalBrowser(context: Context, url: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url.trim())).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun cleanupStaleApks(context: Context) {
        try {
            val currentCode = getCurrentVersionCode(context)
            val updatesDir = File(context.cacheDir, UPDATE_CACHE_DIR)
            if (!updatesDir.exists()) return
            updatesDir.listFiles()?.forEach { file ->
                if (!file.isFile) return@forEach
                val match = Regex("VVDC_NTSC_v(\\d+)\\.apk").matchEntire(file.name)
                val fileVer = match?.groupValues?.getOrNull(1)?.toLongOrNull()
                if (file.name.endsWith(".part") || (fileVer != null && fileVer <= currentCode)) {
                    file.delete()
                }
            }
        } catch (_: Exception) {}
    }

    fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L)
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", safe / (1024.0 * 1024.0))
        }
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        versionCode: Long,
        expectedSha256: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val urlError = AppUpdateConfig.validateApkUrl(downloadUrl)
            if (urlError != null) {
                return@withContext Result.failure(IllegalArgumentException(urlError))
            }

            val updatesDir = File(context.cacheDir, UPDATE_CACHE_DIR)
            if (!updatesDir.exists()) {
                updatesDir.mkdirs()
            } else {
                updatesDir.listFiles()?.forEach { old ->
                    if (old.isFile) old.delete()
                }
            }

            val finalFile = File(updatesDir, "VVDC_NTSC_v${versionCode}.apk")
            val partFile = File(updatesDir, "VVDC_NTSC_v${versionCode}.apk.part")

            var currentUrl = downloadUrl.trim()
            var redirectCount = 0
            while (true) {
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "VVDC-NTSC-Updater/1.0")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        return@withContext Result.failure(IllegalStateException("Server returned redirect ($code) with no Location header."))
                    }
                    redirectCount++
                    if (redirectCount > MAX_REDIRECTS) {
                        return@withContext Result.failure(IllegalStateException("Too many HTTP redirects while downloading APK."))
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                connection = conn
                break
            }

            val conn = connection
            val statusCode = conn.responseCode
            if (statusCode !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed (HTTP $statusCode). Check the APK link."))
            }

            val contentType = conn.contentType?.lowercase(Locale.US).orEmpty()
            if (contentType.contains("text/html")) {
                return@withContext Result.failure(
                    IllegalStateException("The link returned an HTML web page instead of an APK file. Make sure you copied the direct .apk asset URL.")
                )
            }

            val totalBytes = conn.contentLengthLong

            val digest = MessageDigest.getInstance("SHA-256")
            var downloadedBytes = 0L
            var lastReportedBytes = -1L

            conn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloadedBytes += read
                        if (downloadedBytes - lastReportedBytes >= 32 * 1024 || read < buffer.size) {
                            lastReportedBytes = downloadedBytes
                            withContext(Dispatchers.Main) {
                                onProgress(downloadedBytes, totalBytes)
                            }
                        }
                    }
                    output.flush()
                }
            }

            withContext(Dispatchers.Main) {
                onProgress(downloadedBytes, totalBytes.coerceAtLeast(downloadedBytes))
            }

            if (downloadedBytes <= 0L) {
                partFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded APK file is empty (0 bytes)."))
            }

            val normalizedExpected = AppUpdateConfig.normalizeSha256(expectedSha256)
            if (normalizedExpected.isNotEmpty()) {
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actualHash.equals(normalizedExpected, ignoreCase = true)) {
                    partFile.delete()
                    return@withContext Result.failure(
                        SecurityException("SHA-256 checksum mismatch! Expected ${normalizedExpected.take(12)}..., got ${actualHash.take(12)}....")
                    )
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            Result.success(finalFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }
}
