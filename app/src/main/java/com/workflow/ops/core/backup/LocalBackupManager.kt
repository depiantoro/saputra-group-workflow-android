package com.workflow.ops.core.backup

import android.content.Context
import com.workflow.ops.core.database.WorkflowDatabase
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local JSON backup exporter for offline-first resilience (Quality Gate #11 foundation).
 * Never exports password hashes.
 */
class LocalBackupManager(
    private val context: Context,
    private val db: WorkflowDatabase
) {
    suspend fun exportOrganizationSnapshot(organizationId: String): Result<File> = runCatching {
        val org = db.organizationDao().observeOrganization(organizationId).first()
        val departments = db.teamDao().observeDepartments(organizationId).first()
        val tasks = db.taskDao().observeTasks(organizationId).first()
        val reports = db.reportDao().observeReports(organizationId).first()
        val productionRecords = db.productionDao().observeRecords(organizationId).first()
        val financeTransactions = db.financeDao().observeTransactions(organizationId).first()

        val root = JSONObject().apply {
            put("schemaVersion", 1)
            put("exportedAtMillis", System.currentTimeMillis())
            put("organizationId", organizationId)
            put("organizationName", org?.name.orEmpty())
            put("departments", JSONArray().apply {
                departments.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("name", d.name)
                        put("workDomain", d.workDomain)
                        put("location", d.location)
                    })
                }
            })
            put("tasks", JSONArray().apply {
                tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("departmentId", t.departmentId)
                        put("title", t.title)
                        put("status", t.status)
                        put("progressPercent", t.progressPercent)
                        put("version", t.version)
                    })
                }
            })
            put("reports", JSONArray().apply {
                reports.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("reportNumber", r.reportNumber)
                        put("method", r.method)
                        put("activitySummary", r.activitySummary)
                        put("status", r.status)
                        put("version", r.version)
                    })
                }
            })
            put("productionRecords", JSONArray().apply {
                productionRecords.forEach { record ->
                    put(JSONObject().apply {
                        put("id", record.id)
                        put("productName", record.productName)
                        put("shift", record.shift)
                        put("productionDate", record.productionDate)
                        put("targetQuantity", record.targetQuantity)
                        put("outputQuantity", record.outputQuantity)
                        put("rejectQuantity", record.rejectQuantity)
                        put("materialUsage", record.materialUsage)
                        put("productionCostRupiah", record.productionCostRupiah)
                        put("notes", record.notes)
                        put("createdByName", record.createdByName)
                        put("syncStatus", record.syncStatus)
                    })
                }
            })
            put("financeTransactions", JSONArray().apply {
                financeTransactions.forEach { transaction ->
                    put(JSONObject().apply {
                        put("id", transaction.id)
                        put("type", transaction.transactionType)
                        put("category", transaction.category)
                        put("amountRupiah", transaction.amountRupiah)
                        put("description", transaction.description)
                        put("occurredAt", transaction.occurredAt)
                        put("syncStatus", transaction.syncStatus)
                    })
                }
            })
        }

        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        val file = File(dir, "saputra_backup_${System.currentTimeMillis()}.json")
        file.writeText(root.toString(2), Charsets.UTF_8)
        file
    }

    fun listBackups(): List<File> {
        val dir = File(context.filesDir, "backups")
        return dir.listFiles()?.filter { it.extension == "json" }?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }
}
