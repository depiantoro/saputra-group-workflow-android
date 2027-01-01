package com.workflow.ops.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// 1. organizations
@Entity(tableName = "organizations")
data class OrganizationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val industryType: String,
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

// 2. roles
@Entity(
    tableName = "roles",
    indices = [Index("organizationId")]
)
data class RoleEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val name: String,
    val level: Int,
    val description: String
)

// 3. permissions
@Entity(
    tableName = "permissions",
    indices = [Index("organizationId"), Index("roleId")]
)
data class PermissionEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val roleId: String,
    val permissionKey: String,
    val isAllowed: Boolean
)

// 4. users
@Entity(
    tableName = "users",
    indices = [Index("organizationId"), Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val role: String,
    val departmentId: String? = null,
    val isActive: Boolean = true,
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

// 5. departments
@Entity(
    tableName = "departments",
    indices = [Index("organizationId")]
)
data class DepartmentEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val name: String,
    val workDomain: String,
    val location: String,
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

// 6. teams
@Entity(
    tableName = "teams",
    indices = [Index("organizationId"), Index("departmentId")]
)
data class TeamEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val departmentId: String,
    val name: String,
    val supervisorUserId: String? = null
)

// 7. employees
@Entity(
    tableName = "employees",
    indices = [Index("organizationId"), Index("departmentId")]
)
data class EmployeeEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val userId: String? = null,
    val departmentId: String,
    val teamId: String? = null,
    val employeeCode: String,
    val fullName: String,
    val position: String,
    val phone: String = "",
    val status: String = "Aktif",
    val idType: String = "KTP",
    val idNumber: String = "",
    val idPhotoPath: String = "",
    val profilePhotoPath: String = "",
    val address: String = "",
    val joinDate: String = "",
    val taskRateRupiah: Long = 50_000L,
    val bonusRupiah: Long = 0L,
    val deductionRupiah: Long = 0L,
    val payrollStatus: String = "Belum",
    val payrollNote: String = "",
    val lastPaidAt: Long? = null,
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

// 8. projects
@Entity(
    tableName = "projects",
    indices = [Index("organizationId")]
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val name: String,
    val workDomain: String,
    val location: String,
    val status: String = "Aktif",
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

// 9. tasks
@Entity(
    tableName = "tasks",
    indices = [Index("organizationId"), Index("departmentId"), Index("status")]
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val projectId: String? = null,
    val departmentId: String,
    val title: String,
    val instruction: String,
    val workDomain: String,
    val location: String,
    val status: String,
    val priority: String = "Sedang",
    val progressPercent: Int = 0,
    val dueAt: Long,
    val imagePath: String? = null,
    val imageFileName: String? = null,
    val createdBy: String,
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String
)

// 10. task_assignments
@Entity(
    tableName = "task_assignments",
    indices = [Index("organizationId"), Index("taskId"), Index("employeeId")]
)
data class TaskAssignmentEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val taskId: String,
    val employeeId: String,
    val teamId: String? = null,
    val assignedBy: String,
    val assignedAt: Long = System.currentTimeMillis()
)

// 11. task_checklists
@Entity(
    tableName = "task_checklists",
    indices = [Index("organizationId"), Index("taskId")]
)
data class TaskChecklistEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val taskId: String,
    val title: String,
    val isDone: Boolean = false,
    val sortOrder: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

// 12. report_templates
@Entity(
    tableName = "report_templates",
    indices = [Index("organizationId")]
)
data class ReportTemplateEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val name: String,
    val workDomain: String,
    val schemaJson: String,
    val isActive: Boolean = true
)

// 13. reports
@Entity(
    tableName = "reports",
    indices = [Index("organizationId"), Index("taskId"), Index("status"), Index(value = ["reportNumber"], unique = true)]
)
data class ReportEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val reportNumber: String,
    val templateId: String? = null,
    val taskId: String? = null,
    val departmentId: String,
    val teamId: String? = null,
    val authorUserId: String,
    val authorName: String,
    val method: String,
    val activitySummary: String,
    val outputQuantity: String = "",
    val obstacleNote: String = "",
    val extraNote: String = "",
    val status: String,
    val syncStatus: String,
    val revisionNote: String? = null,
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String
)

// 14. report_fields
@Entity(
    tableName = "report_fields",
    indices = [Index("organizationId"), Index("reportId")]
)
data class ReportFieldEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val reportId: String,
    val fieldKey: String,
    val fieldLabel: String,
    val fieldValue: String,
    val source: String = "MANUAL" // MANUAL or OCR_REVIEWED
)

// 15. report_attachments
@Entity(
    tableName = "report_attachments",
    indices = [Index("organizationId"), Index("reportId")]
)
data class ReportAttachmentEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val reportId: String,
    val fileName: String,
    val localPath: String,
    val mimeType: String = "image/jpeg",
    val isEvidenceLocked: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "production_records",
    indices = [
        Index("organizationId"),
        Index(value = ["productionDate", "shift"]),
        Index("syncStatus")
    ]
)
data class ProductionRecordEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val productName: String,
    val shift: String,
    val productionDate: String,
    val targetQuantity: Long,
    val outputQuantity: Long,
    val rejectQuantity: Long,
    val materialUsage: String,
    val productionCostRupiah: Long,
    val notes: String,
    val createdBy: String,
    val createdByName: String,
    val syncStatus: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "finance_transactions",
    indices = [
        Index("organizationId"),
        Index(value = ["occurredAt"]),
        Index("syncStatus")
    ]
)
data class FinanceTransactionEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val transactionType: String,
    val category: String,
    val amountRupiah: Long,
    val description: String,
    val occurredAt: Long,
    val createdBy: String,
    val syncStatus: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 16. ocr_results
@Entity(
    tableName = "ocr_results",
    indices = [Index("organizationId"), Index("reportId")]
)
data class OcrResultEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val reportId: String?,
    val imagePath: String,
    val rawText: String,
    val mappedJson: String,
    val qualityWarning: String? = null,
    val isReviewedByUser: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

// 17. approvals
@Entity(
    tableName = "approvals",
    indices = [Index("organizationId"), Index("reportId")]
)
data class ApprovalEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val reportId: String,
    val reviewerUserId: String,
    val reviewerName: String,
    val decision: String, // APPROVED or REVISION_REQUIRED
    val note: String = "",
    val reviewedAt: Long = System.currentTimeMillis()
)

// 18. notifications
@Entity(
    tableName = "notifications",
    indices = [Index("organizationId"), Index("targetUserId")]
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val targetUserId: String? = null,
    val title: String,
    val message: String,
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

// 19. audit_logs
@Entity(
    tableName = "audit_logs",
    indices = [Index("organizationId"), Index("createdAt")]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val actorUserId: String,
    val actorName: String,
    val action: String,
    val targetType: String,
    val targetId: String,
    val detail: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 20. sync_queue
@Entity(
    tableName = "sync_queue",
    indices = [Index("organizationId"), Index(value = ["idempotencyKey"], unique = true), Index("status")]
)
data class SyncQueueEntity(
    @PrimaryKey val id: String,
    val organizationId: String,
    val entityType: String,
    val entityId: String,
    val operation: String, // CREATE, UPDATE, APPROVE
    val payloadVersion: Int,
    val idempotencyKey: String,
    val status: String, // PENDING, SYNCED, CONFLICT_REVIEW
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
