package com.uom.vvdmc.ntsc.data.model

enum class AppUpdateTarget(
    val label: String,
    val firestoreDocId: String,
    val preferredApkName: String,
    val shaBodyLabel: String
) {
    EMPLOYEE(
        label = "Employee App",
        firestoreDocId = "app_update_config",
        preferredApkName = "ntsc-employee-release.apk",
        shaBodyLabel = "Employee APK SHA-256"
    ),
    ADMIN(
        label = "Admin App",
        firestoreDocId = "app_update_config_admin",
        preferredApkName = "ntsc-admin-release.apk",
        shaBodyLabel = "Admin APK SHA-256"
    )
}

data class AppUpdateConfig(
    val versionCode: Long = 0L,
    val versionName: String = "",
    val downloadUrl: String = "",
    val releaseNotes: String = "",
    val sha256: String = "",
    val isMandatory: Boolean = false,
    val publishedAtMillis: Long = 0L,
    val publishedBy: String = "Admin"
) {
    fun isNewerThan(installedVersionCode: Long): Boolean {
        return versionCode > installedVersionCode && downloadUrl.isNotBlank()
    }

    companion object {
        fun normalizeSha256(raw: String): String {
            return raw.trim().lowercase().replace(" ", "")
        }

        fun isValidSha256OrBlank(raw: String): Boolean {
            val clean = normalizeSha256(raw)
            return clean.isEmpty() || (clean.length == 64 && clean.all { it in '0'..'9' || it in 'a'..'f' })
        }

        fun validateApkUrl(rawUrl: String): String? {
            val url = rawUrl.trim()
            if (url.isEmpty()) return "Please enter the direct APK download URL."
            if (!url.startsWith("https://", ignoreCase = true)) {
                return "Download URL must start with https:// for secure updates."
            }
            if (url.contains("drive.google.com/file/", ignoreCase = true) ||
                url.contains("drive.google.com/open", ignoreCase = true)
            ) {
                return "Google Drive viewer links return an HTML page instead of raw APK bytes. Use a direct .apk host such as GitHub Releases."
            }
            if (url.contains("github.com/", ignoreCase = true) &&
                url.contains("/releases/tag/", ignoreCase = true)
            ) {
                return "That looks like a GitHub release page, not the .apk file link. Copy the link of the .apk asset under Assets."
            }
            return null
        }
    }
}
