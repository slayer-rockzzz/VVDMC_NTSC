package com.uom.vvdmc.ntsc.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.InputStream

object ImageCompressor {

    private val decodedBitmapCache = LruCache<String, Bitmap>(48)

    fun compressUriToBase64(context: Context, uri: Uri, maxDimension: Int = 250, quality: Int = 70): String? {
        return try {
            val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
            val originalBitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()

            if (originalBitmap == null) return null

            val width = originalBitmap.width
            val height = originalBitmap.height

            val scale = maxDimension.toFloat() / maxOf(width, height)
            val newWidth = if (scale < 1.0f) (width * scale).toInt() else width
            val newHeight = if (scale < 1.0f) (height * scale).toInt() else height

            val resizedBitmap = Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)

            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            val byteArray = outputStream.toByteArray()

            Base64.encodeToString(byteArray, Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun compressBitmapToBase64(originalBitmap: Bitmap, maxDimension: Int = 250, quality: Int = 70): String? {
        return try {
            val width = originalBitmap.width
            val height = originalBitmap.height

            val scale = maxDimension.toFloat() / maxOf(width, height)
            val newWidth = if (scale < 1.0f) (width * scale).toInt() else width
            val newHeight = if (scale < 1.0f) (height * scale).toInt() else height

            val resizedBitmap = Bitmap.createScaledBitmap(originalBitmap, newWidth, newHeight, true)

            val outputStream = ByteArrayOutputStream()
            resizedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
            val byteArray = outputStream.toByteArray()

            Base64.encodeToString(byteArray, Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun base64ToBitmap(base64Str: String): Bitmap? {
        if (base64Str.isBlank()) return null
        val cacheKey = "${base64Str.length}_${base64Str.hashCode()}"
        decodedBitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        return try {
            val byteArray = Base64.decode(base64Str, Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(byteArray, 0, byteArray.size)
            if (decoded != null) {
                decodedBitmapCache.put(cacheKey, decoded)
            }
            decoded
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
