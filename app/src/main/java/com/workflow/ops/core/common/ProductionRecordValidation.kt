package com.workflow.ops.core.common

import java.time.LocalDate

object ProductionRecordValidation {
    val shifts = listOf("Pagi", "Siang", "Malam")
    private const val MAX_SAFE_INTEGER = 9_007_199_254_740_991L

    fun error(
        productName: String,
        shift: String,
        productionDate: String,
        targetQuantity: Long?,
        outputQuantity: Long?,
        rejectQuantity: Long?,
        materialUsage: String,
        productionCostRupiah: Long?,
        notes: String
    ): String? {
        if (productName.isBlank() || productName.trim().length > 120) {
            return "Nama produk wajib diisi (maksimal 120 karakter)."
        }
        if (shift !in shifts) return "Pilih shift yang tersedia."
        if (runCatching { LocalDate.parse(productionDate) }.isFailure) {
            return "Tanggal harus memakai format YYYY-MM-DD."
        }
        if (targetQuantity == null || targetQuantity !in 0..MAX_SAFE_INTEGER) {
            return "Target harus berupa angka aman nol atau lebih."
        }
        if (outputQuantity == null || outputQuantity !in 0..MAX_SAFE_INTEGER) {
            return "Hasil harus berupa angka aman nol atau lebih."
        }
        if (rejectQuantity == null || rejectQuantity !in 0..MAX_SAFE_INTEGER) {
            return "Jumlah reject harus berupa angka aman nol atau lebih."
        }
        if (materialUsage.length > 1000) return "Pemakaian bahan maksimal 1.000 karakter."
        if (productionCostRupiah == null || productionCostRupiah !in 0..MAX_SAFE_INTEGER) {
            return "Biaya produksi harus berupa angka rupiah aman nol atau lebih."
        }
        if (notes.length > 1000) return "Catatan maksimal 1.000 karakter."
        return null
    }
}
