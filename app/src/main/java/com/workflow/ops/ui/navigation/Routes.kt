package com.workflow.ops.ui.navigation

/**
 * Complete route registry for all 28 screens specified in Blueprint v1.0.
 */
object Routes {
    // Auth
    const val SPLASH = "auth_01_splash"
    const val LOGIN = "auth_02_login"
    const val RECOVERY = "auth_03_recovery"
    const val INITIAL_PASSWORD_CHANGE = "auth_04_initial_password_change"

    // Dashboards (4 roles)
    const val DASH_OWNER = "dash_01_owner"
    const val DASH_ADMIN = "dash_02_admin"
    const val DASH_SUPERVISOR = "dash_03_supervisor"
    const val DASH_EMPLOYEE = "dash_04_employee"

    // Tasks
    const val TASK_LIST = "task_01_list"
    const val TASK_DETAIL = "task_02_detail/{taskId}"
    const val TASK_CREATE = "task_03_create"
    const val TASK_ASSIGN = "task_04_assign/{taskId}"
    const val TASK_CHECKLIST = "task_05_checklist/{taskId}"

    // Team & Payroll
    const val TEAM_LIST = "team_01_list"
    const val TEAM_DETAIL = "team_02_detail/{employeeId}"
    const val TEAM_ORG = "team_03_org"
    const val TEAM_CREATE = "team_04_create"
    const val TEAM_EDIT = "team_04_edit/{employeeId}"
    const val PAYROLL = "payroll_01_list"

    // Reports
    const val REPORT_LIST = "report_list"
    const val REPORT_FORM = "report_01_form"
    const val REPORT_CAMERA = "report_02_camera"
    const val REPORT_OCR_SCAN = "report_03_ocr_scan"
    const val REPORT_OCR_REVIEW = "report_04_ocr_review"
    const val REPORT_DETAIL = "report_05_detail/{reportId}"
    const val REPORT_APPROVAL = "report_06_approval/{reportId}"

    // Analytics & System
    const val ANALYTICS = "analytic_01"
    const val NOTIFICATIONS = "notif_01"
    const val SETTINGS = "set_01_settings"
    const val ACCESS_CONTROL = "set_02_access"
    const val SYNC_STATUS = "sync_01_status"
    const val AUDIT_LOG = "audit_01_log"

    fun taskDetail(taskId: String) = "task_02_detail/$taskId"
    fun taskAssign(taskId: String) = "task_04_assign/$taskId"
    fun taskChecklist(taskId: String) = "task_05_checklist/$taskId"
    fun teamDetail(employeeId: String) = "team_02_detail/$employeeId"
    fun teamEdit(employeeId: String) = "team_04_edit/$employeeId"
    fun reportDetail(reportId: String) = "report_05_detail/$reportId"

    const val FINANCE = "finance"
    const val PRODUCTION = "production"
    fun reportApproval(reportId: String) = "report_06_approval/$reportId"
}
