package com.workflow.ops.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.workflow.ops.core.common.SyncStatus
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

/** Kirim laporan milik pengguna ke Supabase, lalu ambil laporan yang boleh ia lihat. */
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
            pending.forEach { item ->
                val report = if (item.entityType == "REPORT" && item.operation == "CREATE") {
                    db.reportDao().getReport(item.entityId)
                } else null
                if (report == null || report.authorUserId != user.id) {
                    mark(item, SyncStatus.PENDING, "Belum dikirim: data demo lama atau belum didukung.")
                } else {
                    try {
                        SupabaseApi.pushReport(token, toJson(report, user.departmentId))
                        db.reportDao().upsertReport(report.copy(syncStatus = SyncStatus.SYNCED.name))
                        mark(item, SyncStatus.SYNCED, null)
                    } catch (e: Exception) {
                        failed = true
                        mark(item, SyncStatus.PENDING, e.message ?: "Gagal mengirim.")
                    }
                }
            }

            val remote = SupabaseApi.fetchReports(token)
            for (i in 0 until remote.length()) {
                val row = remote.getJSONObject(i)
                // Data lokal tidak ditimpa agar status pemeriksaan di HP ini tetap.
                if (db.reportDao().getReport(row.getString("id")) == null) {
                    db.reportDao().upsertReport(fromJson(row))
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
            syncStatus = SyncStatus.SYNCED.name,
            createdAt = created,
            updatedAt = created,
            updatedBy = o.getString("author_id")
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
