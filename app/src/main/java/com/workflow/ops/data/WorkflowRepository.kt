package com.workflow.ops.data

import android.content.Context
import com.workflow.ops.BuildConfig
import com.workflow.ops.core.common.IdGenerator
import com.workflow.ops.core.common.ReportMethod
import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.common.SyncStatus
import com.workflow.ops.core.common.TaskStatus
import com.workflow.ops.core.common.UserRole
import com.workflow.ops.core.database.ApprovalEntity
import com.workflow.ops.core.database.AuditLogEntity
import com.workflow.ops.core.database.NotificationEntity
import com.workflow.ops.core.database.OcrResultEntity
import com.workflow.ops.core.database.ReportAttachmentEntity
import com.workflow.ops.core.database.ReportEntity
import com.workflow.ops.core.database.SyncQueueEntity
import com.workflow.ops.core.database.TaskAssignmentEntity
import com.workflow.ops.core.database.TaskChecklistEntity
import com.workflow.ops.core.database.TaskEntity
import com.workflow.ops.core.database.WorkflowDatabase
import com.workflow.ops.core.security.ActiveSession
import com.workflow.ops.core.security.PasswordHasher
import com.workflow.ops.core.security.Permission
import com.workflow.ops.core.security.PermissionEngine
import com.workflow.ops.core.security.SessionManager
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
        // Demo users share a published password; never seed them into a release APK.
        if (BuildConfig.DEBUG) WorkflowDatabase.seedIfEmpty(db)
    }

    suspend fun login(email: String, password: String): Result<ActiveSession> = runCatching {
        val normalizedEmail = email.trim()
        require(BuildConfig.DEBUG || !normalizedEmail.endsWith("@workflow.local", ignoreCase = true)) {
            "Akun demo hanya tersedia pada build pengujian. Hubungkan autentikasi organisasi sebelum rilis."
        }
        val user = db.userDao().findByEmail(normalizedEmail)
            ?: throw IllegalArgumentException("Akun tidak ditemukan.")
        if (!user.isActive) {
            throw IllegalStateException("Akun dinonaktifkan. Hubungi Administrator.")
        }
        if (!PasswordHasher.verifyPassword(password, user.passwordHash)) {
            throw IllegalArgumentException("Email atau kata sandi tidak sesuai.")
        }
        val role = UserRole.fromName(user.role)
        sessionManager.saveSession(
            userId = user.id,
            organizationId = user.organizationId,
            fullName = user.fullName,
            email = user.email,
            role = role,
            departmentId = user.departmentId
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
        ActiveSession(
            userId = user.id,
            organizationId = user.organizationId,
            fullName = user.fullName,
            email = user.email,
            role = role,
            departmentId = user.departmentId,
            expiresAtMillis = System.currentTimeMillis() + 12L * 60 * 60 * 1000
        )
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
        dueAt: Long
    ): Result<TaskEntity> = runCatching {
        require(PermissionEngine.hasPermission(session.role, Permission.CREATE_TASK)) {
            "Anda tidak memiliki izin membuat pekerjaan."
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

    fun triggerManualSync() {
        SyncWorker.enqueueSync(context)
    }
}
