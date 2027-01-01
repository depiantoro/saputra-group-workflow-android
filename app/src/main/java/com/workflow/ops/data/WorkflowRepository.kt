package com.workflow.ops.data

import android.content.Context
import com.workflow.ops.core.common.IdGenerator
import com.workflow.ops.core.common.FinanceTransactionValidation
import com.workflow.ops.core.common.ProductionRecordValidation
import com.workflow.ops.core.common.ReportMethod
import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.common.SyncStatus
import com.workflow.ops.core.common.TaskStatus
import com.workflow.ops.core.common.UserRole
import com.workflow.ops.core.database.ApprovalEntity
import com.workflow.ops.core.database.AuditLogEntity
import com.workflow.ops.core.database.EmployeeEntity
import com.workflow.ops.core.database.FinanceTransactionEntity
import com.workflow.ops.core.database.NotificationEntity
import com.workflow.ops.core.database.OcrResultEntity
import com.workflow.ops.core.database.ProductionRecordEntity
import com.workflow.ops.core.database.ReportAttachmentEntity
import com.workflow.ops.core.database.ReportEntity
import com.workflow.ops.core.database.SyncQueueEntity
import com.workflow.ops.core.database.TaskAssignmentEntity
import com.workflow.ops.core.database.TaskChecklistEntity
import com.workflow.ops.core.database.TaskEntity
import com.workflow.ops.core.database.UserEntity
import com.workflow.ops.core.database.WorkflowDatabase
import com.workflow.ops.core.security.ActiveSession
import com.workflow.ops.core.security.PasswordHasher
import com.workflow.ops.core.security.Permission
import com.workflow.ops.core.security.PermissionEngine
import com.workflow.ops.core.security.SessionManager
import com.workflow.ops.core.sync.ActivatedCloudAccount
import com.workflow.ops.core.sync.SupabaseApi
import com.workflow.ops.core.sync.SyncWorker

/**
 * Offline-first repository (Room is the single source of truth).
 */
class WorkflowRepository(
    private val context: Context,
    val db: WorkflowDatabase,
    val sessionManager: SessionManager
) {
    suspend fun initialize() {
        WorkflowDatabase.seedIfEmpty(db)
    }

    suspend fun createProductionRecord(
        session: ActiveSession,
        productName: String,
        shift: String,
        productionDate: String,
        targetQuantity: Long?,
        outputQuantity: Long?,
        rejectQuantity: Long?,
        materialUsage: String,
        productionCostRupiah: Long?,
        notes: String
    ): Result<ProductionRecordEntity> = runCatching {
        val validationError = ProductionRecordValidation.error(
            productName,
            shift,
            productionDate,
            targetQuantity,
            outputQuantity,
            rejectQuantity,
            materialUsage,
            productionCostRupiah,
            notes
        )
        require(validationError == null) { validationError.orEmpty() }
        require(session.organizationId.isNotBlank()) { "Organisasi pengguna tidak valid." }
        val safeTarget = requireNotNull(targetQuantity)
        val safeOutput = requireNotNull(outputQuantity)
        val safeReject = requireNotNull(rejectQuantity)
        val safeCost = requireNotNull(productionCostRupiah)

        val record = ProductionRecordEntity(
            id = IdGenerator.uuid(),
            organizationId = session.organizationId,
            productName = productName.trim(),
            shift = shift,
            productionDate = productionDate,
            targetQuantity = safeTarget,
            outputQuantity = safeOutput,
            rejectQuantity = safeReject,
            materialUsage = materialUsage.trim(),
            productionCostRupiah = safeCost,
            notes = notes.trim(),
            createdBy = session.userId,
            createdByName = session.fullName,
            syncStatus = SyncStatus.PENDING.name
        )
        db.productionDao().upsertRecord(record)
        db.systemDao().enqueueSync(
            SyncQueueEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                entityType = "PRODUCTION",
                entityId = record.id,
                operation = "CREATE",
                payloadVersion = 1,
                idempotencyKey = IdGenerator.idempotencyKey("PRODUCTION", record.id, 1),
                status = SyncStatus.PENDING.name
            )
        )
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = "CREATE_PRODUCTION_RECORD",
                targetType = "PRODUCTION_RECORD",
                targetId = record.id,
                detail = "${record.productName}, ${record.shift}, ${record.productionDate}; output ${record.outputQuantity}; reject ${record.rejectQuantity}."
            )
        )
        SyncWorker.enqueueSync(context)
        record
    }

    suspend fun createFinanceTransaction(
        session: ActiveSession,
        transactionType: String,
        category: String,
        amountRupiah: Long?,
        description: String,
        occurredAt: String
    ): Result<FinanceTransactionEntity> = runCatching {
        require(session.role == UserRole.OWNER || session.role == UserRole.ADMIN) {
            "Fitur keuangan hanya tersedia untuk Owner/Admin."
        }
        val validationError = FinanceTransactionValidation.error(
            transactionType,
            category,
            amountRupiah,
            description,
            occurredAt
        )
        require(validationError == null) { validationError.orEmpty() }
        val safeAmount = requireNotNull(amountRupiah)
        val transaction = FinanceTransactionEntity(
            id = IdGenerator.uuid(),
            organizationId = session.organizationId,
            transactionType = transactionType,
            category = category.trim(),
            amountRupiah = safeAmount,
            description = description.trim(),
            occurredAt = java.time.Instant.parse(occurredAt).toEpochMilli(),
            createdBy = session.userId,
            syncStatus = SyncStatus.PENDING.name
        )
        db.financeDao().upsertTransaction(transaction)
        db.systemDao().enqueueSync(
            SyncQueueEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                entityType = "FINANCE",
                entityId = transaction.id,
                operation = "CREATE",
                payloadVersion = 1,
                idempotencyKey = IdGenerator.idempotencyKey("FINANCE", transaction.id, 1),
                status = SyncStatus.PENDING.name
            )
        )
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = "CREATE_FINANCE_TRANSACTION",
                targetType = "FINANCE_TRANSACTION",
                targetId = transaction.id,
                detail = "${transaction.transactionType}: ${transaction.category}, Rp${transaction.amountRupiah}."
            )
        )
        SyncWorker.enqueueSync(context)
        transaction
    }

    suspend fun login(email: String, password: String): Result<ActiveSession> = runCatching {
        val cloud = SupabaseApi.signIn(context, email.trim(), password)
        val user = UserEntity(
            cloud.id, WorkflowDatabase.DEMO_ORG_ID,
            cloud.fullName.ifBlank { email.trim().substringBefore('@') },
            email.trim().lowercase(), "", cloud.role, cloud.departmentId
        )
        db.userDao().upsertAll(listOf(user))
        cloud.employeeId?.let { employeeId ->
            db.teamDao().findEmployee(employeeId)
                ?.takeIf { it.organizationId == user.organizationId }
                ?.let { employee ->
                    if (employee.userId != cloud.id) {
                        db.teamDao().upsertEmployee(employee.copy(userId = cloud.id))
                    }
                }
        }
        val role = UserRole.fromName(user.role)
        sessionManager.saveSession(
            userId = user.id,
            organizationId = user.organizationId,
            fullName = user.fullName,
            email = user.email,
            role = role,
            departmentId = user.departmentId,
            mustChangePassword = cloud.mustChangePassword
        )
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = user.organizationId,
                actorUserId = user.id,
                actorName = user.fullName,
                action = "LOGIN",
                targetType = "USER",
                targetId = user.id,
                detail = "Masuk sebagai ${role.label}"
            )
        )
        SyncWorker.enqueueSync(context)
        ActiveSession(
            userId = user.id,
            organizationId = user.organizationId,
            fullName = user.fullName,
            email = user.email,
            role = role,
            departmentId = user.departmentId,
            expiresAtMillis = System.currentTimeMillis() + 12L * 60 * 60 * 1000,
            mustChangePassword = cloud.mustChangePassword
        )
    }

    suspend fun activateEmployeeAccount(
        session: ActiveSession,
        employee: EmployeeEntity,
        email: String,
        role: UserRole
    ): Result<ActivatedCloudAccount> = runCatching {
        require(PermissionEngine.hasPermission(session.role, Permission.MANAGE_USERS)) {
            "Anda tidak memiliki izin mengaktifkan akun."
        }
        require(employee.organizationId == session.organizationId) {
            "Data karyawan bukan bagian dari organisasi Anda."
        }
        require(employee.userId == null) { "Karyawan ini sudah terhubung ke akun." }
        require(email.trim().matches(Regex("^[A-Za-z0-9.!#\$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))) {
            "Masukkan alamat email yang valid."
        }
        require(role == UserRole.KARYAWAN || role == UserRole.SUPERVISOR) {
            "Akun hanya dapat dibuat dengan peran Karyawan atau Supervisor."
        }
        val account = SupabaseApi.activateEmployeeAccount(
            context,
            employee.id,
            employee.fullName,
            email.trim().lowercase(),
            role.name,
            employee.departmentId
        )
        val updatedEmployee = employee.copy(
            userId = account.userId,
            version = employee.version + 1,
            updatedAt = System.currentTimeMillis()
        )
        db.teamDao().upsertEmployee(updatedEmployee)
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = "ACTIVATE_EMPLOYEE_ACCOUNT",
                targetType = "EMPLOYEE",
                targetId = employee.id,
                detail = "Mengaktifkan akun ${employee.fullName} dengan peran ${role.label}."
            )
        )
        account
    }

    suspend fun changeInitialPassword(newPassword: String): Result<Unit> = runCatching {
        require(newPassword.length >= 12) { "Kata sandi baru minimal 12 karakter." }
        SupabaseApi.changePassword(context, newPassword)
        sessionManager.markPasswordChanged()
    }

    suspend fun logout(session: ActiveSession?) {
        if (session != null) {
            db.systemDao().insertAuditLog(
                AuditLogEntity(
                    id = IdGenerator.uuid(),
                    organizationId = session.organizationId,
                    actorUserId = session.userId,
                    actorName = session.fullName,
                    action = "LOGOUT",
                    targetType = "USER",
                    targetId = session.userId,
                    detail = "Sesi ditutup oleh pengguna."
                )
            )
        }
        SupabaseApi.signOut(context)
        sessionManager.clearSession()
    }

    suspend fun createTask(
        session: ActiveSession,
        title: String,
        instruction: String,
        departmentId: String,
        workDomain: String,
        location: String,
        priority: String,
        dueAt: Long,
        imagePath: String? = null,
        imageFileName: String? = null
    ): Result<TaskEntity> = runCatching {
        require(PermissionEngine.hasPermission(session.role, Permission.CREATE_TASK)) {
            "Anda tidak memiliki izin membuat pekerjaan."
        }
        if (!imagePath.isNullOrBlank()) {
            require(PermissionEngine.hasPermission(session.role, Permission.ADD_TASK_IMAGE)) {
                "Hanya Owner yang dapat menambahkan gambar pada tugas."
            }
        }
        require(title.isNotBlank()) { "Judul pekerjaan wajib diisi." }
        val task = TaskEntity(
            id = IdGenerator.uuid(),
            organizationId = session.organizationId,
            departmentId = departmentId,
            title = title.trim(),
            instruction = instruction.trim(),
            workDomain = workDomain,
            location = location.trim().ifEmpty { "Lokasi Utama" },
            status = TaskStatus.PENDING.name,
            priority = priority,
            progressPercent = 0,
            dueAt = dueAt,
            imagePath = imagePath?.takeIf { it.isNotBlank() },
            imageFileName = imageFileName?.takeIf { it.isNotBlank() },
            createdBy = session.userId,
            updatedBy = session.userId
        )
        db.taskDao().upsert(task)
        db.systemDao().enqueueSync(
            SyncQueueEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                entityType = "TASK",
                entityId = task.id,
                operation = "CREATE",
                payloadVersion = task.version,
                idempotencyKey = IdGenerator.idempotencyKey("TASK", task.id, task.version),
                status = SyncStatus.PENDING.name
            )
        )
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = "CREATE_TASK",
                targetType = "TASK",
                targetId = task.id,
                detail = "Membuat pekerjaan: ${task.title}"
            )
        )
        SyncWorker.enqueueSync(context)
        task
    }

    suspend fun assignTask(session: ActiveSession, taskId: String, employeeId: String, teamId: String?): Result<Unit> = runCatching {
        require(PermissionEngine.hasPermission(session.role, Permission.ASSIGN_TASK)) {
            "Anda tidak memiliki izin membagikan tugas."
        }
        db.taskDao().insertAssignment(
            TaskAssignmentEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                taskId = taskId,
                employeeId = employeeId,
                teamId = teamId,
                assignedBy = session.userId
            )
        )
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = "ASSIGN_TASK",
                targetType = "TASK",
                targetId = taskId,
                detail = "Menugaskan karyawan ID $employeeId"
            )
        )
    }

    suspend fun addChecklist(session: ActiveSession, taskId: String, title: String, order: Int) {
        if (title.isBlank()) return
        db.taskDao().insertChecklist(
            TaskChecklistEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                taskId = taskId,
                title = title.trim(),
                sortOrder = order
            )
        )
    }

    suspend fun toggleChecklist(session: ActiveSession, checklistId: String, isDone: Boolean, taskId: String, allDoneCount: Int, totalCount: Int) {
        val now = System.currentTimeMillis()
        db.taskDao().updateChecklistState(checklistId, isDone, now)
        if (totalCount > 0) {
            val pct = (allDoneCount * 100) / totalCount
            val status = when {
                pct >= 100 -> TaskStatus.COMPLETED.name
                pct > 0 -> TaskStatus.IN_PROGRESS.name
                else -> TaskStatus.PENDING.name
            }
            db.taskDao().updateProgress(taskId, pct, status, now, session.userId)
        }
    }

    suspend fun submitReport(
        session: ActiveSession,
        departmentId: String,
        taskId: String?,
        method: ReportMethod,
        activitySummary: String,
        outputQuantity: String,
        obstacleNote: String,
        extraNote: String,
        attachmentLocalPath: String? = null,
        attachmentFileName: String? = null,
        ocrRawText: String? = null,
        ocrQualityWarning: String? = null
    ): Result<ReportEntity> = runCatching {
        require(activitySummary.isNotBlank()) { "Aktivitas pekerjaan wajib diisi." }
        val reportId = IdGenerator.uuid()
        val report = ReportEntity(
            id = reportId,
            organizationId = session.organizationId,
            reportNumber = IdGenerator.reportNumber(),
            taskId = taskId,
            departmentId = departmentId,
            authorUserId = session.userId,
            authorName = session.fullName,
            method = method.name,
            activitySummary = activitySummary.trim(),
            outputQuantity = outputQuantity.trim(),
            obstacleNote = obstacleNote.trim(),
            extraNote = extraNote.trim(),
            // Reports always enter SUBMITTED (never auto-APPROVED even when OCR succeeds).
            status = ReportStatus.SUBMITTED.name,
            syncStatus = SyncStatus.PENDING.name,
            updatedBy = session.userId
        )
        db.reportDao().upsertReport(report)

        if (!attachmentLocalPath.isNullOrBlank() && !attachmentFileName.isNullOrBlank()) {
            db.reportDao().insertAttachment(
                ReportAttachmentEntity(
                    id = IdGenerator.uuid(),
                    organizationId = session.organizationId,
                    reportId = reportId,
                    fileName = attachmentFileName,
                    localPath = attachmentLocalPath,
                    isEvidenceLocked = true
                )
            )
        }

        if (!ocrRawText.isNullOrBlank()) {
            db.reportDao().insertOcrResult(
                OcrResultEntity(
                    id = IdGenerator.uuid(),
                    organizationId = session.organizationId,
                    reportId = reportId,
                    imagePath = attachmentLocalPath.orEmpty(),
                    rawText = ocrRawText,
                    mappedJson = "{\"activity\":\"${activitySummary.replace("\"", "'")}\",\"quantity\":\"${outputQuantity.replace("\"", "'")}\"}",
                    qualityWarning = ocrQualityWarning,
                    isReviewedByUser = true
                )
            )
        }

        db.systemDao().enqueueSync(
            SyncQueueEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                entityType = "REPORT",
                entityId = report.id,
                operation = "CREATE",
                payloadVersion = report.version,
                idempotencyKey = IdGenerator.idempotencyKey("REPORT", report.id, report.version),
                status = SyncStatus.PENDING.name
            )
        )

        db.systemDao().insertNotification(
            NotificationEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                title = "Laporan Baru (${method.label})",
                message = "${report.reportNumber} dikirim oleh ${session.fullName} dan menunggu pemeriksaan."
            )
        )

        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = "SUBMIT_REPORT",
                targetType = "REPORT",
                targetId = report.id,
                detail = "Mengirim ${report.reportNumber} via ${method.label}"
            )
        )
        SyncWorker.enqueueSync(context)
        report
    }

    suspend fun resubmitReport(
        session: ActiveSession,
        reportId: String,
        activitySummary: String,
        outputQuantity: String,
        obstacleNote: String,
        extraNote: String
    ): Result<Unit> = runCatching {
        require(activitySummary.isNotBlank()) { "Aktivitas pekerjaan wajib diisi." }
        val report = db.reportDao().getReport(reportId)
            ?: throw IllegalStateException("Laporan tidak ditemukan.")
        require(report.authorUserId == session.userId) { "Hanya pembuat laporan yang bisa mengirim ulang." }
        require(report.status == ReportStatus.REVISION_REQUIRED.name) { "Laporan ini tidak sedang menunggu revisi." }
        val updated = report.copy(
            activitySummary = activitySummary.trim(),
            outputQuantity = outputQuantity.trim(),
            obstacleNote = obstacleNote.trim(),
            extraNote = extraNote.trim(),
            status = ReportStatus.SUBMITTED.name,
            revisionNote = null,
            version = report.version + 1,
            syncStatus = SyncStatus.PENDING.name,
            updatedAt = System.currentTimeMillis(),
            updatedBy = session.userId
        )
        db.reportDao().upsertReport(updated)
        db.systemDao().enqueueSync(
            SyncQueueEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                entityType = "REPORT",
                entityId = reportId,
                operation = "RESUBMIT",
                payloadVersion = updated.version,
                idempotencyKey = IdGenerator.idempotencyKey("REPORT", reportId, updated.version),
                status = SyncStatus.PENDING.name
            )
        )
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = "RESUBMIT_REPORT",
                targetType = "REPORT",
                targetId = reportId,
                detail = "Mengirim ulang ${report.reportNumber}"
            )
        )
        SyncWorker.enqueueSync(context)
    }

    suspend fun reviewReport(
        session: ActiveSession,
        reportId: String,
        approve: Boolean,
        note: String
    ): Result<Unit> = runCatching {
        require(PermissionEngine.hasPermission(session.role, Permission.VALIDATE_REPORT)) {
            "Anda tidak memiliki izin memvalidasi laporan."
        }
        val report = db.reportDao().getReport(reportId)
            ?: throw IllegalStateException("Laporan tidak ditemukan.")
        val newStatus = if (approve) ReportStatus.APPROVED else ReportStatus.REVISION_REQUIRED
        if (!approve && note.isBlank()) {
            throw IllegalArgumentException("Catatan revisi wajib diisi jika laporan dikembalikan.")
        }
        val updated = report.copy(
            status = newStatus.name,
            revisionNote = if (approve) null else note.trim(),
            version = report.version + 1,
            syncStatus = SyncStatus.PENDING.name,
            updatedAt = System.currentTimeMillis(),
            updatedBy = session.userId
        )
        db.reportDao().upsertReport(updated)
        db.systemDao().enqueueSync(
            SyncQueueEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                entityType = "REPORT",
                entityId = reportId,
                operation = "REVIEW",
                payloadVersion = updated.version,
                idempotencyKey = IdGenerator.idempotencyKey("REPORT", reportId, updated.version),
                status = SyncStatus.PENDING.name
            )
        )
        db.reportDao().insertApproval(
            ApprovalEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                reportId = reportId,
                reviewerUserId = session.userId,
                reviewerName = session.fullName,
                decision = newStatus.name,
                note = note.trim()
            )
        )
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = if (approve) "APPROVE_REPORT" else "REQUEST_REVISION",
                targetType = "REPORT",
                targetId = reportId,
                detail = "${report.reportNumber}: ${newStatus.label} (${note.trim()})"
            )
        )
        SyncWorker.enqueueSync(context)
    }

    suspend fun updateTaskImage(
        session: ActiveSession,
        taskId: String,
        imagePath: String?,
        imageFileName: String?
    ): Result<Unit> = runCatching {
        require(PermissionEngine.hasPermission(session.role, Permission.ADD_TASK_IMAGE)) {
            "Hanya Owner yang dapat menambahkan atau mengubah gambar tugas."
        }
        val now = System.currentTimeMillis()
        db.taskDao().updateImage(taskId, imagePath?.takeIf { it.isNotBlank() }, imageFileName?.takeIf { it.isNotBlank() }, now, session.userId)
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = if (imagePath.isNullOrBlank()) "REMOVE_TASK_IMAGE" else "SET_TASK_IMAGE",
                targetType = "TASK",
                targetId = taskId,
                detail = if (imagePath.isNullOrBlank()) "Menghapus gambar instruksi tugas" else "Menambahkan gambar instruksi tugas"
            )
        )
    }

    suspend fun saveEmployee(
        session: ActiveSession,
        existing: EmployeeEntity?,
        employeeCode: String,
        fullName: String,
        position: String,
        departmentId: String,
        phone: String,
        status: String,
        idType: String,
        idNumber: String,
        idPhotoPath: String,
        profilePhotoPath: String,
        address: String,
        joinDate: String,
        taskRateRupiah: Long
    ): Result<EmployeeEntity> = runCatching {
        require(PermissionEngine.hasPermission(session.role, Permission.MANAGE_USERS)) {
            "Anda tidak memiliki izin mengelola data karyawan."
        }
        require(fullName.isNotBlank()) { "Nama lengkap karyawan wajib diisi." }
        require(employeeCode.isNotBlank()) { "Kode karyawan wajib diisi." }
        require(departmentId.isNotBlank()) { "Divisi karyawan wajib dipilih." }

        val now = System.currentTimeMillis()
        val entity = (existing ?: EmployeeEntity(
            id = IdGenerator.uuid(),
            organizationId = session.organizationId,
            departmentId = departmentId,
            employeeCode = employeeCode.trim(),
            fullName = fullName.trim(),
            position = position.trim()
        )).copy(
            departmentId = departmentId,
            employeeCode = employeeCode.trim(),
            fullName = fullName.trim(),
            position = position.trim().ifEmpty { "Staf" },
            phone = phone.trim(),
            status = status.ifBlank { "Aktif" },
            idType = idType.ifBlank { "KTP" },
            idNumber = idNumber.trim(),
            idPhotoPath = idPhotoPath.trim(),
            profilePhotoPath = profilePhotoPath.trim(),
            address = address.trim(),
            joinDate = joinDate.trim(),
            taskRateRupiah = taskRateRupiah.coerceAtLeast(0L),
            version = (existing?.version ?: 0) + 1,
            updatedAt = now
        )
        db.teamDao().upsertEmployee(entity)
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = if (existing == null) "CREATE_EMPLOYEE" else "UPDATE_EMPLOYEE",
                targetType = "EMPLOYEE",
                targetId = entity.id,
                detail = "${if (existing == null) "Menambah" else "Memperbarui"} data karyawan: ${entity.fullName} (${entity.employeeCode})"
            )
        )
        entity
    }

    suspend fun updateEmployeePayroll(
        session: ActiveSession,
        employeeId: String,
        employeeName: String,
        taskRateRupiah: Long,
        bonusRupiah: Long,
        deductionRupiah: Long,
        payrollStatus: String,
        payrollNote: String
    ): Result<Unit> = runCatching {
        require(PermissionEngine.hasPermission(session.role, Permission.MANAGE_PAYROLL)) {
            "Hanya Owner yang dapat mengelola upah karyawan."
        }
        val now = System.currentTimeMillis()
        val normalizedStatus = if (payrollStatus == "Lunas") "Lunas" else "Belum"
        val paidAt = if (normalizedStatus == "Lunas") now else null
        db.teamDao().updatePayroll(
            employeeId = employeeId,
            taskRate = taskRateRupiah.coerceAtLeast(0L),
            bonus = bonusRupiah.coerceAtLeast(0L),
            deduction = deductionRupiah.coerceAtLeast(0L),
            status = normalizedStatus,
            note = payrollNote.trim(),
            lastPaidAt = paidAt,
            updatedAt = now
        )
        db.systemDao().insertAuditLog(
            AuditLogEntity(
                id = IdGenerator.uuid(),
                organizationId = session.organizationId,
                actorUserId = session.userId,
                actorName = session.fullName,
                action = "UPDATE_PAYROLL",
                targetType = "EMPLOYEE",
                targetId = employeeId,
                detail = "Memperbarui upah $employeeName (status: $normalizedStatus)"
            )
        )
    }

    fun triggerManualSync() {
        SyncWorker.enqueueSync(context)
    }
}
