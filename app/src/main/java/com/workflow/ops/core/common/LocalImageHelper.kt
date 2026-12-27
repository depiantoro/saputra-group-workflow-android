package com.workflow.ops.core.common

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import java.io.File

/**
 * Offline-first local media helper for task reference photos, employee ID cards, and pas foto.
 * Stores all files inside app-private storage (Rp 0, no cloud upload required).
 */
object LocalImageHelper {

    fun createCameraOutput(context: Context, prefix: String): Pair<File, Uri> {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return file to uri
    }

    fun copyUriToInternalMedia(context: Context, uri: Uri, folder: String, prefix: String): Result<Pair<String, String>> =
        runCatching {
            val targetDir = File(context.filesDir, "media/$folder").apply { mkdirs() }
            val fileName = "${prefix}_${IdGenerator.uuid().take(8)}.jpg"
            val destFile = File(targetDir, fileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            } ?: throw IllegalStateException("Gagal membaca gambar yang dipilih.")
            destFile.absolutePath to fileName
        }

    fun copyFileToInternalMedia(context: Context, source: File, folder: String, prefix: String): Result<Pair<String, String>> =
        runCatching {
            require(source.exists() && source.length() > 0L) { "File foto kamera tidak ditemukan." }
            val targetDir = File(context.filesDir, "media/$folder").apply { mkdirs() }
            val fileName = "${prefix}_${IdGenerator.uuid().take(8)}.jpg"
            val destFile = File(targetDir, fileName)
            source.copyTo(destFile, overwrite = true)
            destFile.absolutePath to fileName
        }

    fun loadImageBitmap(path: String?, maxDimensionPx: Int = 1024): ImageBitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimensionPx || bounds.outHeight / sampleSize > maxDimensionPx) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
        }.getOrNull()
    }
}
