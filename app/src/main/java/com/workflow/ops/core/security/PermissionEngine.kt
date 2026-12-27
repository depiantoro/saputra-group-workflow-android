package com.workflow.ops.core.security

import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.common.UserRole

enum class Permission {
    VIEW_ORG_DASHBOARD,
    MANAGE_USERS,
    CREATE_TASK,
    ASSIGN_TASK,
    ADD_TASK_IMAGE,
    VIEW_PAYROLL,
    MANAGE_PAYROLL,
    SUBMIT_REPORT,
    VALIDATE_REPORT,
    VIEW_ALL_REPORTS,
    VIEW_TEAM_REPORTS,
    VIEW_ANALYTICS,
    MANAGE_SETTINGS,
    VIEW_AUDIT_LOGS
}

/**
 * RBAC engine reflecting Blueprint v1.0 matrix.
 * NOTE: Backend FastAPI MUST re-enforce every check on the server in Phase 6+.
 */
object PermissionEngine {
    private val defaultGrants: Map<UserRole, Set<Permission>> = mapOf(
        UserRole.OWNER to Permission.entries.toSet(),
        UserRole.ADMIN to setOf(
            Permission.MANAGE_USERS,
            Permission.CREATE_TASK,
            Permission.ASSIGN_TASK,
            Permission.SUBMIT_REPORT,
            Permission.VALIDATE_REPORT,
            Permission.VIEW_ALL_REPORTS,
            Permission.VIEW_TEAM_REPORTS,
            Permission.VIEW_ANALYTICS,
            Permission.MANAGE_SETTINGS,
            Permission.VIEW_AUDIT_LOGS
        ),
        UserRole.SUPERVISOR to setOf(
            Permission.CREATE_TASK,
            Permission.ASSIGN_TASK,
            Permission.SUBMIT_REPORT,
            Permission.VALIDATE_REPORT,
            Permission.VIEW_TEAM_REPORTS,
            Permission.VIEW_ANALYTICS
        ),
        UserRole.KARYAWAN to setOf(
            Permission.SUBMIT_REPORT
        )
    )

    fun hasPermission(role: UserRole, permission: Permission, extraGrants: Set<Permission> = emptySet()): Boolean {
        return defaultGrants[role]?.contains(permission) == true || extraGrants.contains(permission)
    }

    /**
     * Approved reports are immutable unless opened through a formal revision process.
     */
    fun canEditReport(status: ReportStatus, role: UserRole): Boolean {
        if (status == ReportStatus.APPROVED) return false
        return when (role) {
            UserRole.OWNER, UserRole.ADMIN -> true
            UserRole.SUPERVISOR, UserRole.KARYAWAN -> status != ReportStatus.SUBMITTED
        }
    }

    /**
     * Conflict policy: an incoming sync update must never auto-overwrite an approved report.
     */
    fun shouldQueueConflict(localStatus: ReportStatus, localVersion: Int, remoteVersion: Int): Boolean {
        return localStatus == ReportStatus.APPROVED && remoteVersion != localVersion
    }

    fun visibleModulesFor(role: UserRole): List<String> = when (role) {
        UserRole.OWNER -> listOf("Dashboard", "Pekerjaan", "Karyawan", "Laporan", "Analitik", "Pengaturan")
        UserRole.ADMIN -> listOf("Dashboard", "Pekerjaan", "Karyawan", "Laporan", "Analitik", "Pengaturan")
        UserRole.SUPERVISOR -> listOf("Dashboard", "Pekerjaan", "Tim", "Laporan", "Analitik")
        UserRole.KARYAWAN -> listOf("Dashboard", "Pekerjaan", "Laporan", "Profil")
    }
}
