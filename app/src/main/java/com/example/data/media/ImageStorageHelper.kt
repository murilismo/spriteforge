package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ImageStorageHelper(context: Context) {
    private val appContext = context.applicationContext
    private val assetsDir: File = File(appContext.filesDir, "assets").apply { mkdirs() }

    suspend fun savePng(bitmap: Bitmap, prefix: String = "asset"): String =
        withContext(Dispatchers.IO) {
            if (!assetsDir.exists()) assetsDir.mkdirs()
            val file = File(assetsDir, "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            file.absolutePath
        }

    suspend fun loadBitmap(filePath: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (filePath.isNullOrBlank()) return@withContext null
        val file = File(filePath)
        if (!file.exists()) return@withContext null
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    suspend fun loadBitmapFromUri(uri: Uri, maxDimension: Int = 1536): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = appContext.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                var sampleSize = 1
                var longest = maxOf(bounds.outWidth, bounds.outHeight)
                while (longest / sampleSize > maxDimension * 2) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@runCatching null

                BackgroundRemover.downscaleForPreview(decoded, maxDimension)
            }.getOrNull()
        }

    suspend fun encodeBitmapToJpegBytes(bitmap: Bitmap, maxDimension: Int = 768, quality: Int = 90): ByteArray =
        withContext(Dispatchers.Default) {
            val scaled = BackgroundRemover.downscaleForPreview(bitmap, maxDimension)
            ByteArrayOutputStream().use { bos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, bos)
                bos.toByteArray()
            }
        }

    suspend fun encodeBitmapToPngBytes(bitmap: Bitmap, maxDimension: Int = 1024): ByteArray =
        withContext(Dispatchers.Default) {
            val scaled = BackgroundRemover.downscaleForPreview(bitmap, maxDimension)
            ByteArrayOutputStream().use { bos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, bos)
                bos.toByteArray()
            }
        }

    fun deleteFileQuietly(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        runCatching {
            val file = File(filePath)
            if (file.exists()) file.delete()
        }
    }
}
