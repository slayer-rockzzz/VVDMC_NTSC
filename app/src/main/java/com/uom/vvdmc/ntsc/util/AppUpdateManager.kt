package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.uom.vvdmc.ntsc.BuildConfig
import com.uom.vvdmc.ntsc.data.model.AppUpdateConfig
import com.uom.vvdmc.ntsc.data.model.AppUpdateTarget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class GitHubReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val versionName: String,
    val versionCode: Long,
    val downloadUrl: String,
    val sha256: String,
    val releaseNotes: String,
    val assetName: String,
    val assetSizeBytes: Long
)

data class GitHubDualReleaseInfo(
    val tagName: String,
    val releaseName: String,
    val versionName: String,
    val versionCode: Long,
    val releaseNotes: String,
    val employeeRelease: GitHubReleaseInfo?,
    val adminRelease: GitHubReleaseInfo?
) {
    fun releaseFor(target: AppUpdateTarget): GitHubReleaseInfo? = when (target) {
        AppUpdateTarget.EMPLOYEE -> employeeRelease
        AppUpdateTarget.ADMIN -> adminRelease
    }
}

object AppUpdateManager {

    const val GITHUB_OWNER = "slayer-rockzzz"
    const val GITHUB_REPO = "VVDMC_NTSC"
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
            10401L
        }
    }

    fun getCurrentVersionName(context: Context): String {
        return try {
            @Suppress("DEPRECATION")
            val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pkgInfo.versionName ?: "1.4.1"
        } catch (_: Exception) {
            "1.4.1"
        }
    }

    fun buildGitHubReleaseInfo(
        tagName: String,
        releaseName: String,
        body: String,
        assetName: String,
        assetSizeBytes: Long,
        downloadUrl: String,
        assetDigest: String = "",
        target: AppUpdateTarget? = null
    ): GitHubReleaseInfo {
        val cleanTag = tagName.trim()
        val cleanName = releaseName.trim()
        val cleanBody = body.replace("\r\n", "\n")

        val bodyVersionName = Regex("""(?im)Version\s+Name\s*:\s*\*{0,2}\s*`?([0-9A-Za-z._-]+)`?""")
            .find(cleanBody)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val tagVersionName = cleanTag.removePrefix("v").removePrefix("V").trim()
        val nameVersionName = Regex("""v?(\d+\.\d+(?:\.\d+)?)""")
            .find(cleanName)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val resolvedVersionName = bodyVersionName
            .ifBlank { tagVersionName }
            .ifBlank { nameVersionName }

        val bodyVersionCode = Regex("""(?im)Version\s+Code\s*:\s*\*{0,2}\s*`?(\d+)`?""")
            .find(cleanBody)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val nameVersionCode = Regex("""(?i)\bbuild\s+(\d+)""")
            .find(cleanName)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val semVerFallbackCode = Regex("""^(\d+)\.(\d+)\.(\d+)""")
            .find(resolvedVersionName)?.let { match ->
                val maj = match.groupValues[1].toLongOrNull() ?: 0L
                val min = match.groupValues[2].toLongOrNull() ?: 0L
                val pat = match.groupValues[3].toLongOrNull() ?: 0L
                maj * 10000L + min * 100L + pat
            }
        val resolvedVersionCode = bodyVersionCode
            ?: nameVersionCode
            ?: semVerFallbackCode
            ?: 0L

        val digestSha = assetDigest.trim()
            .removePrefix("sha256:")
            .removePrefix("SHA256:")
            .trim()
            .takeIf { it.isNotBlank() && AppUpdateConfig.isValidSha256OrBlank(it) }
            ?.let { AppUpdateConfig.normalizeSha256(it) }
            .orEmpty()
        val specificSha = when (target) {
            AppUpdateTarget.EMPLOYEE -> Regex("""(?im)Employee\s+APK\s+SHA-?256\s*:\s*\*{0,2}\s*`?([0-9a-fA-F]{64})`?""")
                .find(cleanBody)?.groupValues?.getOrNull(1)
            AppUpdateTarget.ADMIN -> Regex("""(?im)Admin\s+APK\s+SHA-?256\s*:\s*\*{0,2}\s*`?([0-9a-fA-F]{64})`?""")
                .find(cleanBody)?.groupValues?.getOrNull(1)
            null -> null
        }?.let { AppUpdateConfig.normalizeSha256(it) }.orEmpty()
        val hasLabeledDualSha = Regex("""(?im)(?:Employee|Admin)\s+APK\s+SHA-?256""").containsMatchIn(cleanBody)
        val genericSha = if (target != null && hasLabeledDualSha) {
            ""
        } else {
            Regex("""(?im)SHA-?256\s*:\s*\*{0,2}\s*`?([0-9a-fA-F]{64})`?""")
                .find(cleanBody)?.groupValues?.getOrNull(1)
                ?.let { AppUpdateConfig.normalizeSha256(it) }
                .orEmpty()
        }
        val bodySha = specificSha.ifBlank { genericSha }
        val resolvedSha256 = digestSha.ifBlank { bodySha }

        val filteredNotes = cleanBody
            .lineSequence()
            .filterNot { line ->
                val t = line.trim()
                t.equals("Automated signed release build from GitHub Actions.", ignoreCase = true) ||
                    t.equals("Automated signed release builds from GitHub Actions.", ignoreCase = true) ||
                    t.matches(Regex("""^-?\s*\*{0,2}Version\s+Name:\*{0,2}.*""", RegexOption.IGNORE_CASE)) ||
                    t.matches(Regex("""^-?\s*\*{0,2}Version\s+Code:\*{0,2}.*""", RegexOption.IGNORE_CASE)) ||
                    t.matches(Regex("""^-?\s*\*{0,2}(?:(?:Employee|Admin)\s+)?APK\s+SHA-?256:\*{0,2}.*""", RegexOption.IGNORE_CASE))
            }
            .joinToString("\n")
            .trim()
        val resolvedNotes = filteredNotes.ifBlank {
            if (resolvedVersionName.isNotBlank() && resolvedVersionCode > 0L) {
                "Update v$resolvedVersionName (build $resolvedVersionCode) is ready to install."
            } else if (resolvedVersionName.isNotBlank()) {
                "Update v$resolvedVersionName is ready to install."
            } else {
                ""
            }
        }

        return GitHubReleaseInfo(
            tagName = cleanTag,
            releaseName = cleanName,
            versionName = resolvedVersionName,
            versionCode = resolvedVersionCode,
            downloadUrl = downloadUrl.trim(),
            sha256 = resolvedSha256,
            releaseNotes = resolvedNotes,
            assetName = assetName.trim(),
            assetSizeBytes = assetSizeBytes.coerceAtLeast(0L)
        )
    }

    data class ReleaseApkAsset(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long = 0L,
        val digest: String = ""
    )

    fun buildGitHubDualReleaseInfo(
        tagName: String,
        releaseName: String,
        body: String,
        apkAssets: List<ReleaseApkAsset>
    ): Result<GitHubDualReleaseInfo> {
        val validAssets = apkAssets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank()
        }
        if (validAssets.isEmpty()) {
            return Result.failure(
                IllegalStateException("Latest GitHub release ($tagName) does not contain any .apk assets.")
            )
        }

        val empAsset = validAssets.firstOrNull { it.name.equals(AppUpdateTarget.EMPLOYEE.preferredApkName, ignoreCase = true) }
            ?: validAssets.firstOrNull {
                it.name.contains("employee", ignoreCase = true) || it.name.contains("staff", ignoreCase = true)
            }
            ?: validAssets.firstOrNull { it.name.equals("app-release.apk", ignoreCase = true) }
            ?: validAssets.firstOrNull { !it.name.contains("admin", ignoreCase = true) }

        val adminAsset = validAssets.firstOrNull { it.name.equals(AppUpdateTarget.ADMIN.preferredApkName, ignoreCase = true) }
            ?: validAssets.firstOrNull { it.name.contains("admin", ignoreCase = true) }

        val empInfo = empAsset?.let {
            buildGitHubReleaseInfo(
                tagName = tagName,
                releaseName = releaseName,
                body = body,
                assetName = it.name,
                assetSizeBytes = it.sizeBytes,
                downloadUrl = it.downloadUrl,
                assetDigest = it.digest,
                target = AppUpdateTarget.EMPLOYEE
            )
        }
        val adminInfo = adminAsset?.let {
            buildGitHubReleaseInfo(
                tagName = tagName,
                releaseName = releaseName,
                body = body,
                assetName = it.name,
                assetSizeBytes = it.sizeBytes,
                downloadUrl = it.downloadUrl,
                assetDigest = it.digest,
                target = AppUpdateTarget.ADMIN
            )
        }

        val primaryInfo = empInfo ?: adminInfo
            ?: return Result.failure(
                IllegalStateException("Latest GitHub release ($tagName) does not contain a matching .apk asset.")
            )

        return Result.success(
            GitHubDualReleaseInfo(
                tagName = primaryInfo.tagName,
                releaseName = primaryInfo.releaseName,
                versionName = primaryInfo.versionName,
                versionCode = primaryInfo.versionCode,
                releaseNotes = primaryInfo.releaseNotes,
                employeeRelease = empInfo,
                adminRelease = adminInfo
            )
        )
    }

    fun parseGitHubDualReleaseJson(jsonText: String): Result<GitHubDualReleaseInfo> {
        return try {
            val root = JSONObject(jsonText)
            val tagName = root.optString("tag_name", "")
            val releaseName = root.optString("name", "")
            val body = root.optString("body", "")
            val assets = root.optJSONArray("assets")

            val apkAssets = mutableListOf<ReleaseApkAsset>()
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    val url = asset.optString("browser_download_url", "")
                    if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                        apkAssets.add(
                            ReleaseApkAsset(
                                name = name,
                                downloadUrl = url,
                                sizeBytes = asset.optLong("size", 0L),
                                digest = asset.optString("digest", "")
                            )
                        )
                    }
                }
            }

            buildGitHubDualReleaseInfo(
                tagName = tagName,
                releaseName = releaseName,
                body = body,
                apkAssets = apkAssets
            )
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Failed to parse GitHub release metadata: ${e.localizedMessage}"))
        }
    }

    fun parseGitHubReleaseJson(jsonText: String): Result<GitHubReleaseInfo> {
        return parseGitHubDualReleaseJson(jsonText).mapCatching { dual ->
            dual.employeeRelease ?: dual.adminRelease
                ?: throw IllegalStateException("Latest GitHub release (${dual.tagName}) does not contain an .apk asset.")
        }
    }

    suspend fun fetchLatestGitHubDualRelease(
        owner: String = GITHUB_OWNER,
        repo: String = GITHUB_REPO
    ): Result<GitHubDualReleaseInfo> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val apiUrl = "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/releases/latest"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "VVDC-NTSC-Updater/1.0")
            }
            connection = conn
            val statusCode = conn.responseCode
            val responseText = (if (statusCode in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()

            when (statusCode) {
                in 200..299 -> parseGitHubDualReleaseJson(responseText)
                404 -> Result.failure(
                    IllegalStateException("No published GitHub release found for $owner/$repo (or repository is private).")
                )
                403, 429 -> Result.failure(
                    IllegalStateException("GitHub API rate limit reached. Please wait a minute or use Advanced / More.")
                )
                else -> Result.failure(
                    IllegalStateException("GitHub API error (HTTP $statusCode). Use Advanced / More to enter details manually.")
                )
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Unable to reach GitHub. Check your internet connection.")
            )
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun fetchLatestGitHubRelease(
        owner: String = GITHUB_OWNER,
        repo: String = GITHUB_REPO
    ): Result<GitHubReleaseInfo> {
        return fetchLatestGitHubDualRelease(owner, repo).mapCatching { dual ->
            dual.employeeRelease ?: dual.adminRelease
                ?: throw IllegalStateException("Latest GitHub release (${dual.tagName}) does not contain an .apk asset.")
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
                val match = Regex("VVDC_NTSC_(?:(?:Admin|Staff)_)?v(\\d+)\\.apk").matchEntire(file.name)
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

            val variantPrefix = if (BuildConfig.IS_ADMIN_APP) "Admin" else "Staff"
            val finalFile = File(updatesDir, "VVDC_NTSC_${variantPrefix}_v${versionCode}.apk")
            val partFile = File(updatesDir, "VVDC_NTSC_${variantPrefix}_v${versionCode}.apk.part")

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
