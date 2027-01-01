package com.workflow.ops.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OrganizationDao {
    @Query("SELECT * FROM organizations WHERE id = :orgId LIMIT 1")
    fun observeOrganization(orgId: String): Flow<OrganizationEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(org: OrganizationEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRoles(roles: List<RoleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPermissions(permissions: List<PermissionEntity>)

    @Query("SELECT * FROM roles WHERE organizationId = :orgId ORDER BY level ASC")
    fun observeRoles(orgId: String): Flow<List<RoleEntity>>

    @Query("SELECT * FROM permissions WHERE organizationId = :orgId")
    fun observePermissions(orgId: String): Flow<List<PermissionEntity>>
}

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE organizationId = :orgId ORDER BY fullName ASC")
    fun observeUsers(orgId: String): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(users: List<UserEntity>)

    @Update
    suspend fun update(user: UserEntity)
}

@Dao
interface TeamDao {
    @Query("SELECT * FROM departments WHERE organizationId = :orgId ORDER BY name ASC")
    fun observeDepartments(orgId: String): Flow<List<DepartmentEntity>>

    @Query("SELECT * FROM teams WHERE organizationId = :orgId ORDER BY name ASC")
    fun observeTeams(orgId: String): Flow<List<TeamEntity>>

    @Query("SELECT * FROM employees WHERE organizationId = :orgId ORDER BY fullName ASC")
    fun observeEmployees(orgId: String): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employees WHERE id = :employeeId LIMIT 1")
    fun observeEmployee(employeeId: String): Flow<EmployeeEntity?>

    @Query("SELECT * FROM employees WHERE id = :employeeId LIMIT 1")
    suspend fun findEmployee(employeeId: String): EmployeeEntity?

    @Query("SELECT * FROM projects WHERE organizationId = :orgId ORDER BY name ASC")
    fun observeProjects(orgId: String): Flow<List<ProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDepartments(items: List<DepartmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTeams(items: List<TeamEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployee(item: EmployeeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmployees(items: List<EmployeeEntity>)

    @Query(
        "UPDATE employees SET taskRateRupiah = :taskRate, bonusRupiah = :bonus, deductionRupiah = :deduction, " +
            "payrollStatus = :status, payrollNote = :note, lastPaidAt = :lastPaidAt, " +
            "version = version + 1, updatedAt = :updatedAt WHERE id = :employeeId"
    )
    suspend fun updatePayroll(
        employeeId: String,
        taskRate: Long,
        bonus: Long,
        deduction: Long,
        status: String,
        note: String,
        lastPaidAt: Long?,
        updatedAt: Long
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjects(items: List<ProjectEntity>)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE organizationId = :orgId ORDER BY dueAt ASC")
    fun observeTasks(orgId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    fun observeTask(taskId: String): Flow<TaskEntity?>

    @Query("SELECT * FROM task_assignments WHERE organizationId = :orgId")
    fun observeAllAssignments(orgId: String): Flow<List<TaskAssignmentEntity>>

    @Query("SELECT * FROM task_assignments WHERE organizationId = :orgId AND taskId = :taskId")
    fun observeAssignments(orgId: String, taskId: String): Flow<List<TaskAssignmentEntity>>

    @Query("SELECT * FROM task_checklists WHERE organizationId = :orgId AND taskId = :taskId ORDER BY sortOrder ASC")
    fun observeChecklists(orgId: String, taskId: String): Flow<List<TaskChecklistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAssignment(assignment: TaskAssignmentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssignments(assignments: List<TaskAssignmentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklist(item: TaskChecklistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklists(items: List<TaskChecklistEntity>)

    @Query("UPDATE task_checklists SET isDone = :isDone, updatedAt = :updatedAt WHERE id = :checklistId")
    suspend fun updateChecklistState(checklistId: String, isDone: Boolean, updatedAt: Long)

    @Query("UPDATE tasks SET progressPercent = :progress, status = :status, version = version + 1, updatedAt = :updatedAt, updatedBy = :updatedBy WHERE id = :taskId")
    suspend fun updateProgress(taskId: String, progress: Int, status: String, updatedAt: Long, updatedBy: String)

    @Query("UPDATE tasks SET imagePath = :imagePath, imageFileName = :imageFileName, version = version + 1, updatedAt = :updatedAt, updatedBy = :updatedBy WHERE id = :taskId")
    suspend fun updateImage(taskId: String, imagePath: String?, imageFileName: String?, updatedAt: Long, updatedBy: String)
}

@Dao
interface ReportDao {
    @Query("SELECT * FROM report_templates WHERE organizationId = :orgId AND isActive = 1")
    fun observeTemplates(orgId: String): Flow<List<ReportTemplateEntity>>

    @Query("SELECT * FROM reports WHERE organizationId = :orgId ORDER BY createdAt DESC")
    fun observeReports(orgId: String): Flow<List<ReportEntity>>

    @Query("SELECT * FROM reports WHERE id = :reportId LIMIT 1")
    fun observeReport(reportId: String): Flow<ReportEntity?>

    @Query("SELECT * FROM reports WHERE id = :reportId LIMIT 1")
    suspend fun getReport(reportId: String): ReportEntity?

    @Query("SELECT * FROM report_fields WHERE reportId = :reportId")
    fun observeFields(reportId: String): Flow<List<ReportFieldEntity>>

    @Query("SELECT * FROM report_attachments WHERE reportId = :reportId ORDER BY createdAt DESC")
    fun observeAttachments(reportId: String): Flow<List<ReportAttachmentEntity>>

    @Query("SELECT * FROM ocr_results WHERE organizationId = :orgId ORDER BY createdAt DESC")
    fun observeOcrResults(orgId: String): Flow<List<OcrResultEntity>>

    @Query("SELECT * FROM approvals WHERE reportId = :reportId ORDER BY reviewedAt DESC")
    fun observeApprovals(reportId: String): Flow<List<ApprovalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(items: List<ReportTemplateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReport(report: ReportEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReports(reports: List<ReportEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFields(fields: List<ReportFieldEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttachment(attachment: ReportAttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOcrResult(ocr: OcrResultEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApproval(approval: ApprovalEntity)
}

@Dao
interface ProductionDao {
    @Query(
        "SELECT * FROM production_records WHERE organizationId = :orgId " +
            "ORDER BY productionDate DESC, createdAt DESC"
    )
    fun observeRecords(orgId: String): Flow<List<ProductionRecordEntity>>

    @Query("SELECT * FROM production_records WHERE id = :recordId LIMIT 1")
    suspend fun getRecord(recordId: String): ProductionRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: ProductionRecordEntity)

    @Query("UPDATE production_records SET syncStatus = :status WHERE id = :recordId")
    suspend fun updateSyncStatus(recordId: String, status: String)
}

@Dao
interface FinanceDao {
    @Query(
        "SELECT * FROM finance_transactions WHERE organizationId = :orgId " +
            "ORDER BY occurredAt DESC, createdAt DESC"
    )
    fun observeTransactions(orgId: String): Flow<List<FinanceTransactionEntity>>

    @Query("SELECT * FROM finance_transactions WHERE id = :transactionId LIMIT 1")
    suspend fun getTransaction(transactionId: String): FinanceTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(transaction: FinanceTransactionEntity)

    @Query("UPDATE finance_transactions SET syncStatus = :status WHERE id = :transactionId")
    suspend fun updateSyncStatus(transactionId: String, status: String)
}

@Dao
interface SystemDao {
    @Query("SELECT * FROM notifications WHERE organizationId = :orgId ORDER BY createdAt DESC")
    fun observeNotifications(orgId: String): Flow<List<NotificationEntity>>

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: String)

    @Query("SELECT * FROM audit_logs WHERE organizationId = :orgId ORDER BY createdAt DESC")
    fun observeAuditLogs(orgId: String): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM sync_queue WHERE organizationId = :orgId ORDER BY createdAt DESC")
    fun observeSyncQueue(orgId: String): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue WHERE status = 'PENDING' ORDER BY createdAt ASC")
    suspend fun getPendingSyncItems(): List<SyncQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<NotificationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun enqueueSync(item: SyncQueueEntity)

    @Query("UPDATE sync_queue SET status = :status, retryCount = :retryCount, lastError = :lastError, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateSyncItem(id: String, status: String, retryCount: Int, lastError: String?, updatedAt: Long)
}
