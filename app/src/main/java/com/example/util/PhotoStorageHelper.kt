package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object PhotoStorageHelper {

    private const val PHOTOS_DIR = "site_photos"
    private const val MAX_DIM = 1280

    suspend fun copyPickerImageToInternal(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
                val dest = File(dir, "site_${UUID.randomUUID()}.jpg")

                val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext null

                // Decode bounds first for memory-safe downsampling
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
                var sampleSize = 1
                while (bounds.outWidth / sampleSize > MAX_DIM || bounds.outHeight / sampleSize > MAX_DIM) {
                    sampleSize *= 2
                }

                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                    ?: return@withContext null

                FileOutputStream(dest).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                    out.flush()
                }
                bitmap.recycle()
                dest.absolutePath
            }.getOrNull()
        }

    fun createCameraTempUri(context: Context): android.util.Pair<File, Uri>? {
        return runCatching {
            val cacheDir = File(context.cacheDir, "camera").apply { mkdirs() }
            val tempFile = File(cacheDir, "cam_${UUID.randomUUID()}.jpg")
            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                tempFile
            )
            android.util.Pair(tempFile, uri)
        }.getOrNull()
    }

    fun deletePhotoFile(path: String) {
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }
}
