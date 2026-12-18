package com.workflow.ops.core.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

data class OcrMappedDraft(
    val rawText: String,
    val activity: String,
    val quantity: String,
    val obstacle: String,
    val extraNote: String,
    val qualityWarning: String?
)

/**
 * Pure Kotlin parser mapping raw OCR lines to report fields.
 * Unit-testable without an Android runtime.
 * Never auto-approves reports — user must inspect and confirm every field.
 */
object OcrFieldMapper {
    fun mapTextToDraft(rawText: String): OcrMappedDraft {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) {
            return OcrMappedDraft(
                rawText = "",
                activity = "",
                quantity = "",
                obstacle = "",
                extraNote = "",
                qualityWarning = "Tidak ada teks terbaca. Pastikan pencahayaan cukup dan dokumen cetak jelas."
            )
        }

        val activity = findByKeyword(lines, listOf("aktivitas", "pekerjaan", "kegiatan", "uraian"))
            ?: lines.firstOrNull().orEmpty()
        val quantity = findByKeyword(lines, listOf("jumlah", "hasil", "output", "qty", "unit", "pcs")).orEmpty()
        val obstacle = findByKeyword(lines, listOf("kendala", "masalah", "catatan kendala", "hambatan")).orEmpty()
        val note = findByKeyword(lines, listOf("catatan", "keterangan", "note")).orEmpty()

        val warning = when {
            rawText.length < 15 -> "Teks sangat singkat — periksa ulang foto dokumen atau koreksi manual."
            quantity.isEmpty() -> "Kolom jumlah hasil belum terdeteksi otomatis. Harap periksa manual."
            else -> "Hasil OCR hanya draf (dokumen cetak). Wajib diperiksa sebelum dikirim."
        }

        return OcrMappedDraft(
            rawText = rawText,
            activity = activity,
            quantity = quantity,
            obstacle = obstacle,
            extraNote = note,
            qualityWarning = warning
        )
    }

    private fun findByKeyword(lines: List<String>, keywords: List<String>): String? {
        for (line in lines) {
            val lower = line.lowercase()
            val hit = keywords.firstOrNull { lower.contains(it) } ?: continue
            val value = if (line.contains(":")) {
                line.substringAfter(":").trim()
            } else {
                line.replace(Regex("(?i)$hit"), "").trim()
            }
            if (value.isNotEmpty()) return value
        }
        return null
    }
}

/**
 * On-device Google ML Kit Text Recognition (Latin bundled model).
 * Runs offline from the first launch without sending documents to external servers.
 */
class OcrTextRecognizer(private val context: Context) {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun recognizeFromUri(imageUri: Uri): Result<OcrMappedDraft> = runCatching {
        val image = InputImage.fromFilePath(context, imageUri)
        val result = recognizer.process(image).await()
        OcrFieldMapper.mapTextToDraft(result.text)
    }
}
