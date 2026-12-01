package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.widget.Toast
import java.io.File

object CacheHelper {

    fun getCacheSize(context: Context): Long {
        var size: Long = 0
        context.cacheDir?.let { size += getFolderSize(it) }
        context.externalCacheDir?.let { size += getFolderSize(it) }
        return size
    }

    private fun getFolderSize(file: File): Long {
        var size: Long = 0
        if (file.isDirectory) {
            file.listFiles()?.forEach { child ->
                size += getFolderSize(child)
            }
        } else {
            size += file.length()
        }
        return size
    }

    fun clearCache(context: Context, showToast: Boolean = false) {
        var freedBytes: Long = 0
        try {
            context.cacheDir?.let { dir ->
                freedBytes += deleteDirectoryContent(dir)
            }
            context.externalCacheDir?.let { dir ->
                freedBytes += deleteDirectoryContent(dir)
            }
            if (showToast) {
                val formattedSize = formatBytes(freedBytes)
                Toast.makeText(context, "Cache cleared successfully! ($formattedSize freed)", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            if (showToast) {
                Toast.makeText(context, "Error clearing cache: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun deleteDirectoryContent(dir: File): Long {
        var bytesDeleted: Long = 0
        if (dir.exists() && dir.isDirectory) {
            dir.listFiles()?.forEach { child ->
                bytesDeleted += getFolderSize(child)
                child.deleteRecursively()
            }
        }
        return bytesDeleted
    }

    fun pruneStaleCache(context: Context, maxAgeMillis: Long = 24L * 60 * 60 * 1000L) {
        val cutoff = System.currentTimeMillis() - maxAgeMillis
        try {
            context.cacheDir?.let { pruneDirectory(it, cutoff) }
            context.externalCacheDir?.let { pruneDirectory(it, cutoff) }
        } catch (_: Exception) {}
    }

    private fun pruneDirectory(dir: File, cutoffMillis: Long) {
        if (!dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                pruneDirectory(child, cutoffMillis)
                if (child.listFiles()?.isEmpty() == true) {
                    child.delete()
                }
            } else if (child.lastModified() in 1L until cutoffMillis) {
                child.delete()
            }
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.2f MB", bytes.toDouble() / (1024 * 1024))
            bytes >= 1024 -> String.format(java.util.Locale.US, "%.2f KB", bytes.toDouble() / 1024)
            else -> "$bytes B"
        }
    }
}
