package com.workflow.ops.core.common

import java.time.Instant

object FinanceTransactionValidation {
    private const val MAX_SAFE_INTEGER = 9_007_199_254_740_991L

    fun error(
        transactionType: String,
        category: String,
        amountRupiah: Long?,
        description: String,
        occurredAt: String
    ): String? {
        if (transactionType != "INCOME" && transactionType != "EXPENSE") {
            return "Pilih jenis transaksi yang valid."
        }
        if (category.isBlank() || category.trim().length > 100) {
            return "Kategori wajib diisi (maksimal 100 karakter)."
        }
        if (amountRupiah == null || amountRupiah !in 1..MAX_SAFE_INTEGER) {
            return "Jumlah rupiah harus berupa angka positif yang valid."
        }
        if (description.length > 1000) return "Keterangan maksimal 1.000 karakter."
        if (runCatching { Instant.parse(occurredAt) }.isFailure) {
            return "Tanggal transaksi tidak valid."
        }
        return null
    }
}
