package com.workflow.ops.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.workflow.ops.BuildConfig
import com.workflow.ops.core.common.SyncStatus
import com.workflow.ops.core.database.WorkflowDatabase

/**
 * Background WorkManager sync worker.
 * - When SYNC_API_BASE_URL is blank (default offline-first build), items remain honestly PENDING.
 * - Once SYNC_API_BASE_URL and a bearer token are provided, SyncApiClient.pushBatch executes
 *   idempotent sync against FastAPI POST /sync/batch and respects CONFLICT_REVIEW responses.
 */
class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = WorkflowDatabase.getInstance(applicationContext)
        val pending = db.systemDao().getPendingSyncItems()
        if (pending.isEmpty()) return Result.success()

        val baseUrl = BuildConfig.SYNC_API_BASE_URL.trim()
        val token = inputData.getString(KEY_BEARER_TOKEN).orEmpty().trim()
        if (baseUrl.isBlank() || token.isBlank()) {
            val note = if (baseUrl.isBlank()) {
                "Backend server belum dikonfigurasi (mode offline-first)."
            } else {
                "Token sesi sinkronisasi belum tersedia. Masuk ulang saat online."
            }
            pending.forEach { item ->
                db.systemDao().updateSyncItem(
                    id = item.id,
                    status = SyncStatus.PENDING.name,
                    retryCount = item.retryCount,
                    lastError = note,
                    updatedAt = System.currentTimeMillis()
                )
            }
            return Result.success()
        }

        val remote = SyncApiClient.pushBatch(baseUrl = baseUrl, bearerToken = token, items = pending)
        val now = System.currentTimeMillis()
        remote.onSuccess { results ->
            val byKey = results.associateBy { it.idempotencyKey }
            pending.forEach { item ->
                val res = byKey[item.idempotencyKey]
                val nextStatus = when (res?.status) {
                    "SYNCED", "DUPLICATE_IGNORED" -> SyncStatus.SYNCED.name
                    "CONFLICT_REVIEW" -> SyncStatus.CONFLICT_REVIEW.name
                    else -> SyncStatus.PENDING.name
                }
                db.systemDao().updateSyncItem(
                    id = item.id,
                    status = nextStatus,
                    retryCount = if (nextStatus == SyncStatus.PENDING.name) item.retryCount + 1 else item.retryCount,
                    lastError = if (nextStatus == SyncStatus.SYNCED.name) null else res?.message,
                    updatedAt = now
                )
            }
        }.onFailure { err ->
            pending.forEach { item ->
                db.systemDao().updateSyncItem(
                    id = item.id,
                    status = SyncStatus.PENDING.name,
                    retryCount = item.retryCount + 1,
                    lastError = err.message ?: "Gagal menghubungi server.",
                    updatedAt = now
                )
            }
            return Result.retry()
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "workflow_sync_queue"
        const val KEY_BEARER_TOKEN = "bearer_token"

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
                ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
