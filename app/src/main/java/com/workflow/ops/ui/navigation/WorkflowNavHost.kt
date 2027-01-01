package com.workflow.ops.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.workflow.ops.WorkflowApplication
import com.workflow.ops.core.common.IdGenerator
import com.workflow.ops.core.common.PayrollCalculator
import com.workflow.ops.core.common.ReportMethod
import com.workflow.ops.core.common.SyncStatus
import com.workflow.ops.core.common.UserRole
import com.workflow.ops.core.database.AuditLogEntity
import com.workflow.ops.core.database.WorkflowDatabase
import com.workflow.ops.core.security.Permission
import com.workflow.ops.core.security.PermissionEngine
import com.workflow.ops.ui.screens.AccessControlScreen
import com.workflow.ops.ui.screens.AnalyticsScreen
import com.workflow.ops.ui.screens.AuditLogScreen
import com.workflow.ops.ui.screens.EmployeeFormScreen
import com.workflow.ops.ui.screens.FinanceScreen
import com.workflow.ops.ui.screens.InitialPasswordChangeScreen
import com.workflow.ops.ui.screens.LoginScreen
import com.workflow.ops.ui.screens.NotificationsScreen
import com.workflow.ops.ui.screens.OrganizationStructureScreen
import com.workflow.ops.ui.screens.PayrollScreen
import com.workflow.ops.ui.screens.ProductionScreen
import com.workflow.ops.ui.screens.PendingOcrPayload
import com.workflow.ops.ui.screens.RecoveryScreen
import com.workflow.ops.ui.screens.ReportApprovalScreen
import com.workflow.ops.ui.screens.ReportCameraScreen
import com.workflow.ops.ui.screens.ReportDetailScreen
import com.workflow.ops.ui.screens.ReportFormScreen
import com.workflow.ops.ui.screens.ReportListScreen
import com.workflow.ops.ui.screens.ReportOcrReviewScreen
import com.workflow.ops.ui.screens.ReportOcrScannerScreen
import com.workflow.ops.ui.screens.RoleDashboardScreen
import com.workflow.ops.ui.screens.SettingsScreen
import com.workflow.ops.ui.screens.SplashScreen
import com.workflow.ops.ui.screens.SyncStatusScreen
import com.workflow.ops.ui.screens.TaskAssignScreen
import com.workflow.ops.ui.screens.TaskChecklistScreen
import com.workflow.ops.ui.screens.TaskCreateScreen
import com.workflow.ops.ui.screens.TaskDetailScreen
import com.workflow.ops.ui.screens.TaskListScreen
import com.workflow.ops.ui.screens.TeamDetailScreen
import com.workflow.ops.ui.screens.TeamListScreen
import kotlinx.coroutines.launch

private data class BottomNavTab(val route: String, val label: String, val icon: ImageVector)

@Composable
fun WorkflowNavHost(app: WorkflowApplication) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val session by app.sessionManager.sessionFlow.collectAsState(initial = null)
    val darkMode by app.sessionManager.darkModeFlow.collectAsState(initial = false)

    val orgId = session?.organizationId ?: WorkflowDatabase.DEMO_ORG_ID
    val org by app.database.organizationDao().observeOrganization(orgId).collectAsState(initial = null)
    val tasks by app.database.taskDao().observeTasks(orgId).collectAsState(initial = emptyList())
    val taskAssignments by app.database.taskDao().observeAllAssignments(orgId).collectAsState(initial = emptyList())
    val reports by app.database.reportDao().observeReports(orgId).collectAsState(initial = emptyList())
    val productionRecords by app.database.productionDao().observeRecords(orgId).collectAsState(initial = emptyList())
    val departments by app.database.teamDao().observeDepartments(orgId).collectAsState(initial = emptyList())
    val teams by app.database.teamDao().observeTeams(orgId).collectAsState(initial = emptyList())
    val employees by app.database.teamDao().observeEmployees(orgId).collectAsState(initial = emptyList())
    val users by app.database.userDao().observeUsers(orgId).collectAsState(initial = emptyList())
    val notifications by app.database.systemDao().observeNotifications(orgId).collectAsState(initial = emptyList())
    val auditLogs by app.database.systemDao().observeAuditLogs(orgId).collectAsState(initial = emptyList())
    val syncQueue by app.database.systemDao().observeSyncQueue(orgId).collectAsState(initial = emptyList())

    val payrollSummaries = remember(employees, tasks, taskAssignments) {
        employees.map { PayrollCalculator.calculate(it, tasks, taskAssignments) }
    }
    val totalPayrollRupiah = remember(payrollSummaries) { payrollSummaries.sumOf { it.totalWageRupiah } }
    val unpaidEmployeeCount = remember(employees) { employees.count { it.payrollStatus != "Lunas" } }

    var pendingPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingOcr by remember { mutableStateOf<PendingOcrPayload?>(null) }

    val dashboardRoute = when (session?.role) {
        UserRole.OWNER -> Routes.DASH_OWNER
        UserRole.ADMIN -> Routes.DASH_ADMIN
        UserRole.SUPERVISOR -> Routes.DASH_SUPERVISOR
        else -> Routes.DASH_EMPLOYEE
    }

    val bottomTabs = remember(session?.role, dashboardRoute) {
        val role = session?.role ?: UserRole.KARYAWAN
        buildList {
            add(BottomNavTab(dashboardRoute, "Beranda", Icons.Outlined.Dashboard))
            add(BottomNavTab(Routes.TASK_LIST, "Tugas", Icons.Outlined.Assignment))
            if (role != UserRole.KARYAWAN) {
                add(BottomNavTab(Routes.TEAM_LIST, "Tim", Icons.Outlined.Groups))
            }
            add(BottomNavTab(Routes.REPORT_LIST, "Laporan", Icons.Outlined.Description))
            if (role != UserRole.KARYAWAN) {
                add(BottomNavTab(Routes.ANALYTICS, "Analitik", Icons.Outlined.Analytics))
            } else {
                add(BottomNavTab(Routes.SETTINGS, "Profil", Icons.Outlined.Settings))
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    // Bar tetap tampil di semua rute dashboard (walau beda dari peran) dan di layar Atur.
    val dashRoutes = listOf(Routes.DASH_OWNER, Routes.DASH_ADMIN, Routes.DASH_SUPERVISOR, Routes.DASH_EMPLOYEE)
    val showBottomBar = session != null && (currentRoute in dashRoutes ||
        currentRoute == Routes.SETTINGS || bottomTabs.any { it.route == currentRoute })

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route ||
                                (tab.route == dashboardRoute && currentRoute in dashRoutes),
                            onClick = {
                                navController.navigate(tab.route) {
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                    if (session?.role != UserRole.KARYAWAN) {
                        NavigationBarItem(
                            selected = currentRoute == Routes.SETTINGS,
                            onClick = {
                                navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
                            },
                            icon = { Icon(Icons.Outlined.Settings, contentDescription = "Pengaturan") },
                            label = { Text("Atur") }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.SPLASH,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Routes.SPLASH) {
                val splashSession = session
                SplashScreen(onFinished = {
                    val target = when {
                        splashSession == null -> Routes.LOGIN
                        splashSession.mustChangePassword -> Routes.INITIAL_PASSWORD_CHANGE
                        else -> dashboardRoute
                    }
                    navController.navigate(target) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                })
            }

            composable(Routes.LOGIN) {
                LoginScreen(
                    onLoginAttempt = { email, password -> app.repository.login(email, password) },
                    onLoginSuccess = { active ->
                        val dash = when (active.role) {
                            UserRole.OWNER -> Routes.DASH_OWNER
                            UserRole.ADMIN -> Routes.DASH_ADMIN
                            UserRole.SUPERVISOR -> Routes.DASH_SUPERVISOR
                            UserRole.KARYAWAN -> Routes.DASH_EMPLOYEE
                        }
                        val target = if (active.mustChangePassword) Routes.INITIAL_PASSWORD_CHANGE else dash
                        navController.navigate(target) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    },
                    onForgotPassword = { navController.navigate(Routes.RECOVERY) }
                )
            }

            composable(Routes.RECOVERY) {
                RecoveryScreen(onBack = { navController.popBackStack() })
            }

            composable(Routes.FINANCE) {
                val active = session ?: return@composable
                FinanceScreen(
                    session = active,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.PRODUCTION) {
                val active = session ?: return@composable
                ProductionScreen(
                    records = if (active.role == UserRole.OWNER || active.role == UserRole.ADMIN) {
                        productionRecords
                    } else {
                        productionRecords.filter { it.createdBy == active.userId }
                    },
                    onBack = { navController.popBackStack() },
                    onSave = { product, shift, date, target, output, reject, materials, cost, note ->
                        app.repository.createProductionRecord(
                            active,
                            product,
                            shift,
                            date,
                            target,
                            output,
                            reject,
                            materials,
                            cost,
                            note
                        )
                    }
                )
            }

            composable(Routes.INITIAL_PASSWORD_CHANGE) {
                InitialPasswordChangeScreen(
                    onSubmit = { newPassword -> app.repository.changeInitialPassword(newPassword) },
                    onCompleted = {
                        navController.navigate(dashboardRoute) {
                            popUpTo(Routes.INITIAL_PASSWORD_CHANGE) { inclusive = true }
                        }
                    }
                )
            }

            listOf(Routes.DASH_OWNER, Routes.DASH_ADMIN, Routes.DASH_SUPERVISOR, Routes.DASH_EMPLOYEE).forEach { dashRoute ->
                composable(dashRoute) {
                    val active = session ?: return@composable
                    RoleDashboardScreen(
                        session = active,
                        orgName = org?.name ?: "WORKFLOW",
                        tasks = tasks,
                        reports = reports,
                        departments = departments,
                        auditLogs = auditLogs,
                        pendingSyncCount = syncQueue.count { it.status == SyncStatus.PENDING.name },
                        onOpenTask = { navController.navigate(Routes.taskDetail(it)) },
                        onOpenReport = { navController.navigate(Routes.reportDetail(it)) },
                        onOpenNewReport = { navController.navigate(Routes.REPORT_FORM) },
                        onOpenOcrScanner = { navController.navigate(Routes.REPORT_OCR_SCAN) },
                        onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                        onOpenSyncStatus = { navController.navigate(Routes.SYNC_STATUS) },
                        onOpenCreateTask = { navController.navigate(Routes.TASK_CREATE) },
                        totalPayrollRupiah = totalPayrollRupiah,
                        unpaidEmployeeCount = unpaidEmployeeCount,
                        onOpenPayroll = { navController.navigate(Routes.PAYROLL) },
                        onOpenFinance = { navController.navigate(Routes.FINANCE) },
                        onOpenProduction = { navController.navigate(Routes.PRODUCTION) }
                    )
                }
            }

            composable(Routes.TASK_LIST) {
                val active = session ?: return@composable
                TaskListScreen(
                    session = active,
                    tasks = tasks,
                    onOpenTask = { navController.navigate(Routes.taskDetail(it)) },
                    onCreateTask = { navController.navigate(Routes.TASK_CREATE) }
                )
            }

            composable(Routes.TASK_DETAIL) { backStack ->
                val active = session ?: return@composable
                val taskId = backStack.arguments?.getString("taskId").orEmpty()
                val task by app.database.taskDao().observeTask(taskId).collectAsState(initial = null)
                val checklists by app.database.taskDao().observeChecklists(orgId, taskId).collectAsState(initial = emptyList())
                TaskDetailScreen(
                    session = active,
                    task = task,
                    checklists = checklists,
                    onBack = { navController.popBackStack() },
                    onOpenAssign = { navController.navigate(Routes.taskAssign(it)) },
                    onOpenChecklist = { navController.navigate(Routes.taskChecklist(it)) },
                    onCreateReportForTask = { navController.navigate(Routes.REPORT_FORM) },
                    onUpdateTaskImage = { id, imgPath, imgName ->
                        app.repository.updateTaskImage(active, id, imgPath, imgName)
                    }
                )
            }

            composable(Routes.TASK_CREATE) {
                val active = session ?: return@composable
                TaskCreateScreen(
                    departments = departments,
                    canAddTaskImage = PermissionEngine.hasPermission(active.role, Permission.ADD_TASK_IMAGE),
                    onBack = { navController.popBackStack() },
                    onSubmit = { title, instruction, deptId, domain, location, priority, imgPath, imgName ->
                        app.repository.createTask(
                            session = active,
                            title = title,
                            instruction = instruction,
                            departmentId = deptId,
                            workDomain = domain,
                            location = location,
                            priority = priority,
                            dueAt = System.currentTimeMillis() + 2L * 24 * 60 * 60 * 1000,
                            imagePath = imgPath,
                            imageFileName = imgName
                        )
                    },
                    onCreated = { id ->
                        navController.navigate(Routes.taskDetail(id)) {
                            popUpTo(Routes.TASK_CREATE) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.TASK_ASSIGN) { backStack ->
                val active = session ?: return@composable
                val taskId = backStack.arguments?.getString("taskId").orEmpty()
                TaskAssignScreen(
                    employees = employees,
                    onBack = { navController.popBackStack() },
                    onAssign = { empId, teamId -> app.repository.assignTask(active, taskId, empId, teamId) }
                )
            }

            composable(Routes.TASK_CHECKLIST) { backStack ->
                val active = session ?: return@composable
                val taskId = backStack.arguments?.getString("taskId").orEmpty()
                val checklists by app.database.taskDao().observeChecklists(orgId, taskId).collectAsState(initial = emptyList())
                TaskChecklistScreen(
                    checklists = checklists,
                    onBack = { navController.popBackStack() },
                    onAdd = { title -> app.repository.addChecklist(active, taskId, title, checklists.size + 1) },
                    onToggle = { item, done ->
                        val newDoneCount = checklists.count { if (it.id == item.id) done else it.isDone }
                        app.repository.toggleChecklist(active, item.id, done, taskId, newDoneCount, checklists.size)
                    }
                )
            }

            composable(Routes.TEAM_LIST) {
                val active = session ?: return@composable
                TeamListScreen(
                    employees = employees,
                    departments = departments,
                    canManageEmployees = PermissionEngine.hasPermission(active.role, Permission.MANAGE_USERS),
                    canViewPayroll = PermissionEngine.hasPermission(active.role, Permission.VIEW_PAYROLL),
                    onOpenEmployee = { navController.navigate(Routes.teamDetail(it)) },
                    onOpenOrgStructure = { navController.navigate(Routes.TEAM_ORG) },
                    onAddEmployee = { navController.navigate(Routes.TEAM_CREATE) },
                    onOpenPayroll = { navController.navigate(Routes.PAYROLL) }
                )
            }

            composable(Routes.TEAM_DETAIL) { backStack ->
                val active = session ?: return@composable
                val empId = backStack.arguments?.getString("employeeId").orEmpty()
                val emp = employees.firstOrNull { it.id == empId }
                val deptName = departments.firstOrNull { it.id == emp?.departmentId }?.name ?: "Divisi"
                val empPayroll = emp?.let { e -> payrollSummaries.firstOrNull { it.employee.id == e.id } }
                TeamDetailScreen(
                    employee = emp,
                    departmentName = deptName,
                    canManageEmployees = PermissionEngine.hasPermission(active.role, Permission.MANAGE_USERS),
                    canViewPayroll = PermissionEngine.hasPermission(active.role, Permission.VIEW_PAYROLL),
                    payrollSummary = empPayroll,
                    onBack = { navController.popBackStack() },
                    onEditEmployee = { navController.navigate(Routes.teamEdit(it)) },
                    onOpenPayroll = { navController.navigate(Routes.PAYROLL) },
                    onActivateEmployee = { email, role ->
                        emp?.let { app.repository.activateEmployeeAccount(active, it, email, role) }
                            ?: Result.failure(IllegalStateException("Data karyawan tidak ditemukan."))
                    }
                )
            }

            composable(Routes.TEAM_CREATE) {
                val active = session ?: return@composable
                EmployeeFormScreen(
                    existing = null,
                    departments = departments,
                    onBack = { navController.popBackStack() },
                    onSave = { code, name, pos, deptId, phone, st, idType, idNo, idPhoto, profPhoto, addr, joinDate, rate ->
                        app.repository.saveEmployee(
                            active, null, code, name, pos, deptId, phone, st, idType, idNo, idPhoto, profPhoto, addr, joinDate, rate
                        )
                    },
                    onSaved = { empId ->
                        navController.navigate(Routes.teamDetail(empId)) {
                            popUpTo(Routes.TEAM_CREATE) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.TEAM_EDIT) { backStack ->
                val active = session ?: return@composable
                val empId = backStack.arguments?.getString("employeeId").orEmpty()
                val existing = employees.firstOrNull { it.id == empId }
                EmployeeFormScreen(
                    existing = existing,
                    departments = departments,
                    onBack = { navController.popBackStack() },
                    onSave = { code, name, pos, deptId, phone, st, idType, idNo, idPhoto, profPhoto, addr, joinDate, rate ->
                        app.repository.saveEmployee(
                            active, existing, code, name, pos, deptId, phone, st, idType, idNo, idPhoto, profPhoto, addr, joinDate, rate
                        )
                    },
                    onSaved = { navController.popBackStack() }
                )
            }

            composable(Routes.PAYROLL) {
                val active = session ?: return@composable
                PayrollScreen(
                    employees = employees,
                    tasks = tasks,
                    assignments = taskAssignments,
                    canManagePayroll = PermissionEngine.hasPermission(active.role, Permission.MANAGE_PAYROLL),
                    onBack = { navController.popBackStack() },
                    onUpdatePayroll = { empId, empName, rate, bonus, deduction, st, note ->
                        app.repository.updateEmployeePayroll(active, empId, empName, rate, bonus, deduction, st, note)
                    }
                )
            }

            composable(Routes.TEAM_ORG) {
                OrganizationStructureScreen(departments = departments, teams = teams, onBack = { navController.popBackStack() })
            }

            composable(Routes.REPORT_LIST) {
                ReportListScreen(
                    reports = reports,
                    onOpenForm = { pendingPhoto = null; navController.navigate(Routes.REPORT_FORM) },
                    onOpenCamera = { navController.navigate(Routes.REPORT_CAMERA) },
                    onOpenOcrScanner = { navController.navigate(Routes.REPORT_OCR_SCAN) },
                    onOpenReport = { navController.navigate(Routes.reportDetail(it)) }
                )
            }

            composable(Routes.REPORT_FORM) {
                val active = session ?: return@composable
                ReportFormScreen(
                    departments = departments,
                    attachedPhotoName = pendingPhoto?.second,
                    attachedPhotoPath = pendingPhoto?.first,
                    onBack = { navController.popBackStack() },
                    onSubmit = { deptId, method, activity, qty, obstacle, note, pPath, pName ->
                        app.repository.submitReport(active, deptId, null, method, activity, qty, obstacle, note, pPath, pName)
                    },
                    onSubmitted = { id ->
                        pendingPhoto = null
                        navController.navigate(Routes.reportDetail(id)) {
                            popUpTo(Routes.REPORT_FORM) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.REPORT_CAMERA) {
                ReportCameraScreen(
                    onBack = { navController.popBackStack() },
                    onPhotoCaptured = { path, name ->
                        pendingPhoto = path to name
                        navController.navigate(Routes.REPORT_FORM) {
                            popUpTo(Routes.REPORT_CAMERA) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.REPORT_OCR_SCAN) {
                ReportOcrScannerScreen(
                    onBack = { navController.popBackStack() },
                    onRecognize = { uri -> app.ocrRecognizer.recognizeFromUri(uri) },
                    onOcrReady = { payload ->
                        pendingOcr = payload
                        navController.navigate(Routes.REPORT_OCR_REVIEW) {
                            popUpTo(Routes.REPORT_OCR_SCAN) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.REPORT_OCR_REVIEW) {
                val active = session ?: return@composable
                ReportOcrReviewScreen(
                    payload = pendingOcr,
                    departments = departments,
                    onBack = { navController.popBackStack() },
                    onSubmitOcrReport = { deptId, act, qty, obs, note, imgPath, fName, raw, warn ->
                        app.repository.submitReport(
                            active, deptId, null, ReportMethod.OCR, act, qty, obs, note, imgPath, fName, raw, warn
                        )
                    },
                    onSubmitted = { id ->
                        pendingOcr = null
                        navController.navigate(Routes.reportDetail(id)) {
                            popUpTo(Routes.REPORT_OCR_REVIEW) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.REPORT_DETAIL) { backStack ->
                val active = session ?: return@composable
                val rId = backStack.arguments?.getString("reportId").orEmpty()
                val report by app.database.reportDao().observeReport(rId).collectAsState(initial = null)
                val attachments by app.database.reportDao().observeAttachments(rId).collectAsState(initial = emptyList())
                val approvals by app.database.reportDao().observeApprovals(rId).collectAsState(initial = emptyList())
                ReportDetailScreen(
                    session = active,
                    report = report,
                    attachments = attachments,
                    approvals = approvals,
                    onBack = { navController.popBackStack() },
                    onOpenApproval = { navController.navigate(Routes.reportApproval(it)) },
                    onResubmit = { activity, quantity, obstacle, note ->
                        app.repository.resubmitReport(active, rId, activity, quantity, obstacle, note)
                    }
                )
            }

            composable(Routes.REPORT_APPROVAL) { backStack ->
                val active = session ?: return@composable
                val rId = backStack.arguments?.getString("reportId").orEmpty()
                val report by app.database.reportDao().observeReport(rId).collectAsState(initial = null)
                ReportApprovalScreen(
                    report = report,
                    onBack = { navController.popBackStack() },
                    onReview = { approve, note -> app.repository.reviewReport(active, rId, approve, note) },
                    onDone = { navController.popBackStack() }
                )
            }

            composable(Routes.ANALYTICS) {
                AnalyticsScreen(tasks = tasks, reports = reports, departments = departments)
            }

            composable(Routes.NOTIFICATIONS) {
                NotificationsScreen(
                    notifications = notifications,
                    onBack = { navController.popBackStack() },
                    onMarkRead = { id -> scope.launch { app.database.systemDao().markNotificationRead(id) } }
                )
            }

            composable(Routes.SETTINGS) {
                val active = session ?: return@composable
                var backupCount by remember { mutableStateOf(app.backupManager.listBackups().size) }
                SettingsScreen(
                    session = active,
                    darkMode = darkMode,
                    backupCount = backupCount,
                    onToggleDarkMode = { enabled -> scope.launch { app.sessionManager.setDarkMode(enabled) } },
                    onExportBackup = {
                        app.backupManager.exportOrganizationSnapshot(active.organizationId).map { file ->
                            backupCount = app.backupManager.listBackups().size
                            app.database.systemDao().insertAuditLog(
                                AuditLogEntity(
                                    id = IdGenerator.uuid(),
                                    organizationId = active.organizationId,
                                    actorUserId = active.userId,
                                    actorName = active.fullName,
                                    action = "EXPORT_BACKUP",
                                    targetType = "BACKUP",
                                    targetId = file.name,
                                    detail = "Backup lokal JSON disimpan (${file.length()} bytes)."
                                )
                            )
                            file.name
                        }
                    },
                    onOpenAccessControl = { navController.navigate(Routes.ACCESS_CONTROL) },
                    onOpenSync = { navController.navigate(Routes.SYNC_STATUS) },
                    onOpenAuditLog = { navController.navigate(Routes.AUDIT_LOG) },
                    onLogout = {
                        scope.launch {
                            app.repository.logout(active)
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
                )
            }

            composable(Routes.ACCESS_CONTROL) {
                AccessControlScreen(users = users, onBack = { navController.popBackStack() })
            }

            composable(Routes.SYNC_STATUS) {
                SyncStatusScreen(
                    queue = syncQueue,
                    onBack = { navController.popBackStack() },
                    onTriggerSync = { app.repository.triggerManualSync() }
                )
            }

            composable(Routes.AUDIT_LOG) {
                AuditLogScreen(logs = auditLogs, onBack = { navController.popBackStack() })
            }
        }
    }
}
