package com.workflow.ops.core.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.workflow.ops.core.common.SyncStatus
import com.workflow.ops.core.database.FinanceTransactionEntity
import com.workflow.ops.core.database.ProductionRecordEntity
import com.workflow.ops.core.database.ReportEntity
import com.workflow.ops.core.database.SyncQueueEntity
import com.workflow.ops.core.database.WorkflowDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Sinkronkan laporan kerja, produksi, dan transaksi keuangan melalui Supabase. */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val db = WorkflowDatabase.getInstance(applicationContext)
        val pending = db.systemDao().getPendingSyncItems()

        suspend fun mark(item: SyncQueueEntity, status: SyncStatus, error: String?) {
            db.systemDao().updateSyncItem(
                id = item.id,
                status = status.name,
                retryCount = if (error == null) item.retryCount else item.retryCount + 1,
                lastError = error,
                updatedAt = System.currentTimeMillis()
            )
        }

        try {
            val (token, user) = SupabaseApi.refresh(applicationContext)
                ?: run {
                    pending.forEach { mark(it, SyncStatus.PENDING, "Masuk ulang untuk sinkronisasi.") }
                    return@withContext Result.success()
                }

            var failed = false
            val waiting = mutableSetOf<String>() // laporan yang perubahannya belum terkirim
            val waitingProduction = pending
                .filter { it.entityType == "PRODUCTION" }
                .mapTo(mutableSetOf()) { it.entityId }
            val waitingFinance = pending
                .filter { it.entityType == "FINANCE" }
                .mapTo(mutableSetOf()) { it.entityId }
            pending.forEach { item ->
                if (item.entityType == "FINANCE") {
                    val transaction = db.financeDao().getTransaction(item.entityId)
                    if (transaction == null) {
                        mark(item, SyncStatus.CONFLICT_REVIEW, "Transaksi keuangan lokal tidak ditemukan.")
                        return@forEach
                    }
                    if (
                        user.role !in listOf("OWNER", "ADMIN") ||
                        transaction.createdBy != user.id
                    ) {
                        mark(item, SyncStatus.PENDING, "Menunggu akun pembuat transaksi dengan akses keuangan.")
                        return@forEach
                    }
                    try {
                        SupabaseApi.pushFinanceTransaction(token, financeToJson(transaction))
                        db.financeDao().updateSyncStatus(transaction.id, SyncStatus.SYNCED.name)
                        mark(item, SyncStatus.SYNCED, null)
                    } catch (e: Exception) {
                        val message = e.message ?: "Gagal mengirim transaksi keuangan."
                        if (
                            message.startsWith("HTTP 400") ||
                            message.startsWith("HTTP 403") ||
                            message.startsWith("HTTP 422")
                        ) {
                            db.financeDao().updateSyncStatus(
                                transaction.id,
                                SyncStatus.CONFLICT_REVIEW.name
                            )
                            mark(item, SyncStatus.CONFLICT_REVIEW, message)
                        } else {
                            failed = true
                            mark(item, SyncStatus.PENDING, message)
                        }
                    }
                    return@forEach
                }
                if (item.entityType == "PRODUCTION") {
                    val record = db.productionDao().getRecord(item.entityId)
                    if (record == null) {
                        mark(item, SyncStatus.CONFLICT_REVIEW, "Catatan produksi lokal tidak ditemukan.")
                        return@forEach
                    }
                    if (record.createdBy != user.id) {
                        mark(item, SyncStatus.PENDING, "Menunggu akun pembuat catatan produksi.")
                        return@forEach
                    }
                    try {
                        SupabaseApi.pushProductionRecord(token, productionToJson(record))
                        db.productionDao().updateSyncStatus(record.id, SyncStatus.SYNCED.name)
                        mark(item, SyncStatus.SYNCED, null)
                    } catch (e: Exception) {
                        val message = e.message ?: "Gagal mengirim catatan produksi."
                        if (
                            message.startsWith("HTTP 400") ||
                            message.startsWith("HTTP 403") ||
                            message.startsWith("HTTP 422")
                        ) {
                            db.productionDao().updateSyncStatus(
                                record.id,
                                SyncStatus.CONFLICT_REVIEW.name
                            )
                            mark(item, SyncStatus.CONFLICT_REVIEW, message)
                        } else {
                            failed = true
                            mark(item, SyncStatus.PENDING, message)
                        }
                    }
                    return@forEach
                }
                if (item.entityType != "REPORT") {
                    mark(item, SyncStatus.PENDING, "Belum didukung.")
                    return@forEach
                }
                val report = db.reportDao().getReport(item.entityId) ?: return@forEach
                try {
                    when {
                        item.operation == "CREATE" && report.authorUserId == user.id -> {
                            // Laporan baru selalu SUBMITTED; hasil review dikirim terpisah.
                            SupabaseApi.pushReport(token, toJson(report, user.departmentId).put("status", "SUBMITTED"))
                            db.reportDao().upsertReport(report.copy(syncStatus = SyncStatus.SYNCED.name))
                            mark(item, SyncStatus.SYNCED, null)
                        }
                        item.operation == "RESUBMIT" && report.authorUserId == user.id && report.id !in waiting -> {
                            val fields = JSONObject()
                                .put("status", "SUBMITTED")
                                .put("revision_note", JSONObject.NULL)
                                .put("activity_summary", report.activitySummary)
                                .put("output_quantity", report.outputQuantity)
                                .put("obstacle_note", report.obstacleNote)
                                .put("extra_note", report.extraNote)
                            if (SupabaseApi.resubmitReport(token, report.id, fields)) {
                                db.reportDao().upsertReport(report.copy(syncStatus = SyncStatus.SYNCED.name))
                                mark(item, SyncStatus.SYNCED, null)
                            } else {
                                mark(item, SyncStatus.CONFLICT_REVIEW, "Server menolak kirim ulang.")
                            }
                        }
                        item.operation == "REVIEW" && report.id !in waiting -> {
                            if (SupabaseApi.reviewReport(token, report.id, report.status, report.revisionNote)) {
                                db.reportDao().upsertReport(report.copy(syncStatus = SyncStatus.SYNCED.name))
                                mark(item, SyncStatus.SYNCED, null)
                            } else {
                                mark(item, SyncStatus.CONFLICT_REVIEW, "Server menolak: tidak berhak atau laporan tidak ada.")
                            }
                        }
                        else -> {
                            waiting.add(report.id)
                            mark(item, SyncStatus.PENDING, "Menunggu akun pembuat laporan atau antrean sebelumnya.")
                        }
                    }
                } catch (e: Exception) {
                    val message = e.message ?: "Gagal mengirim."
                    val rejected = item.operation != "CREATE" &&
                        (message.startsWith("HTTP 403") || message.startsWith("HTTP 409"))
                    if (rejected) {
                        mark(item, SyncStatus.CONFLICT_REVIEW, message)
                    } else {
                        failed = true
                        waiting.add(report.id)
                        mark(item, SyncStatus.PENDING, message)
                    }
                }
            }

            try {
                val remoteProduction = SupabaseApi.fetchProductionRecords(token)
                for (i in 0 until remoteProduction.length()) {
                    val server = productionFromJson(remoteProduction.getJSONObject(i))
                    val local = db.productionDao().getRecord(server.id)
                    when {
                        local == null -> db.productionDao().upsertRecord(server)
                        local.id in waitingProduction || local.syncStatus == SyncStatus.PENDING.name -> Unit
                        else -> db.productionDao().upsertRecord(server)
                    }
                }
            } catch (e: Exception) {
                Log.w("SyncWorker", "Production records could not be refreshed.", e)
                failed = true
            }

            if (user.role == "OWNER" || user.role == "ADMIN") {
                try {
                    val remoteFinance = SupabaseApi.fetchFinanceTransactions(token)
                    for (i in 0 until remoteFinance.length()) {
                        val server = financeFromJson(remoteFinance.getJSONObject(i))
                        val local = db.financeDao().getTransaction(server.id)
                        when {
                            local == null -> db.financeDao().upsertTransaction(server)
                            local.id in waitingFinance || local.syncStatus == SyncStatus.PENDING.name -> Unit
                            else -> db.financeDao().upsertTransaction(server)
                        }
                    }
                } catch (e: Exception) {
                    Log.w("SyncWorker", "Finance transactions could not be refreshed.", e)
                    failed = true
                }
            }

            val remote = SupabaseApi.fetchReports(token)
            for (i in 0 until remote.length()) {
                val row = remote.getJSONObject(i)
                val server = fromJson(row)
                val local = db.reportDao().getReport(server.id)
                when {
                    local == null -> db.reportDao().upsertReport(server)
                    // Perubahan lokal yang belum terkirim tidak ditimpa.
                    local.id in waiting -> Unit
                    else -> db.reportDao().upsertReport(
                        local.copy(
                            status = server.status,
                            revisionNote = server.revisionNote,
                            activitySummary = server.activitySummary,
                            outputQuantity = server.outputQuantity,
                            obstacleNote = server.obstacleNote,
                            extraNote = server.extraNote,
                            syncStatus = SyncStatus.SYNCED.name
                        )
                    )
                }
            }
            if (failed) Result.retry() else Result.success()
        } catch (e: Exception) {
            pending.forEach { mark(it, SyncStatus.PENDING, e.message ?: "Gagal menghubungi server.") }
            Result.retry()
        }
    }

    // Server memakai UTC. SimpleDateFormat dipakai karena minSdk 24.
    private fun utc() = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private fun toJson(r: ReportEntity, departmentId: String?) = JSONObject()
        .put("id", r.id)
        .put("author_id", r.authorUserId)
        .put("author_name", r.authorName)
        .put("department_id", departmentId ?: JSONObject.NULL)
        .put("report_number", r.reportNumber)
        .put("method", r.method)
        .put("activity_summary", r.activitySummary)
        .put("output_quantity", r.outputQuantity)
        .put("obstacle_note", r.obstacleNote)
        .put("extra_note", r.extraNote)
        .put("status", r.status)
        .put("created_at", utc().format(Date(r.createdAt)) + "Z")

    private fun fromJson(o: JSONObject): ReportEntity {
        val created = utc().parse(o.getString("created_at").take(19))?.time ?: System.currentTimeMillis()
        return ReportEntity(
            id = o.getString("id"),
            organizationId = WorkflowDatabase.DEMO_ORG_ID,
            reportNumber = o.getString("report_number"),
            departmentId = if (o.isNull("department_id")) "" else o.getString("department_id"),
            authorUserId = o.getString("author_id"),
            authorName = o.getString("author_name"),
            method = o.getString("method"),
            activitySummary = o.getString("activity_summary"),
            outputQuantity = o.getString("output_quantity"),
            obstacleNote = o.getString("obstacle_note"),
            extraNote = o.getString("extra_note"),
            status = o.getString("status"),
            revisionNote = if (o.isNull("revision_note")) null else o.getString("revision_note"),
            syncStatus = SyncStatus.SYNCED.name,
            createdAt = created,
            updatedAt = created,
            updatedBy = o.getString("author_id")
        )
    }

    private fun productionToJson(record: ProductionRecordEntity) = JSONObject()
        .put("id", record.id)
        .put("product_name", record.productName)
        .put("shift", record.shift)
        .put("production_date", record.productionDate)
        .put("target_quantity", record.targetQuantity)
        .put("output_quantity", record.outputQuantity)
        .put("reject_quantity", record.rejectQuantity)
        .put("material_usage", record.materialUsage)
        .put("production_cost_rupiah", record.productionCostRupiah)
        .put("notes", record.notes)

    private fun productionFromJson(o: JSONObject): ProductionRecordEntity {
        val created = utc().parse(o.getString("created_at").take(19))?.time
            ?: System.currentTimeMillis()
        return ProductionRecordEntity(
            id = o.getString("id"),
            organizationId = WorkflowDatabase.DEMO_ORG_ID,
            productName = o.getString("product_name"),
            shift = o.getString("shift"),
            productionDate = o.getString("production_date").take(10),
            targetQuantity = o.getLong("target_quantity"),
            outputQuantity = o.getLong("output_quantity"),
            rejectQuantity = o.getLong("reject_quantity"),
            materialUsage = o.optString("material_usage"),
            productionCostRupiah = o.getLong("production_cost_rupiah"),
            notes = o.optString("notes"),
            createdBy = o.getString("created_by"),
            createdByName = o.optString("created_by_name"),
            syncStatus = SyncStatus.SYNCED.name,
            createdAt = created
        )
    }

    private fun financeToJson(transaction: FinanceTransactionEntity) = JSONObject()
        .put("id", transaction.id)
        .put("transaction_type", transaction.transactionType)
        .put("category", transaction.category)
        .put("amount_rupiah", transaction.amountRupiah)
        .put("description", transaction.description)
        .put("occurred_at", java.time.Instant.ofEpochMilli(transaction.occurredAt).toString())

    private fun financeFromJson(o: JSONObject): FinanceTransactionEntity {
        val occurredAt = java.time.Instant.parse(o.getString("occurred_at")).toEpochMilli()
        val createdAt = o.optString("created_at")
            .takeIf { it.isNotBlank() }
            ?.let { java.time.Instant.parse(it).toEpochMilli() }
            ?: occurredAt
        return FinanceTransactionEntity(
            id = o.getString("id"),
            organizationId = WorkflowDatabase.DEMO_ORG_ID,
            transactionType = o.getString("transaction_type"),
            category = o.getString("category"),
            amountRupiah = o.getLong("amount_rupiah"),
            description = o.optString("description"),
            occurredAt = occurredAt,
            createdBy = o.getString("created_by"),
            syncStatus = SyncStatus.SYNCED.name,
            createdAt = createdAt
        )
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "workflow_sync_queue"

        fun enqueueSync(context: Context) {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
