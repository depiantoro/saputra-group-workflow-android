package com.workflow.ops.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PendingActions
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.workflow.ops.R
import com.workflow.ops.core.common.PayrollCalculator
import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.common.TaskStatus
import com.workflow.ops.core.common.UserRole
import com.workflow.ops.core.database.AuditLogEntity
import com.workflow.ops.core.database.DepartmentEntity
import com.workflow.ops.core.database.ReportEntity
import com.workflow.ops.core.database.TaskEntity
import com.workflow.ops.core.designsystem.BadgeTone
import com.workflow.ops.core.designsystem.BrandTokens
import com.workflow.ops.core.designsystem.DashboardStatCard
import com.workflow.ops.core.designsystem.FilterBottomSheet
import com.workflow.ops.core.designsystem.PrimaryButton
import com.workflow.ops.core.designsystem.ReportCard
import com.workflow.ops.core.designsystem.SecondaryButton
import com.workflow.ops.core.designsystem.SyncStatusIndicator
import com.workflow.ops.core.designsystem.TaskCard
import com.workflow.ops.core.designsystem.WorkflowSpacing
import com.workflow.ops.core.security.ActiveSession
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shared role-aware dashboard covering DASH-01 (Owner), DASH-02 (Admin),
 * DASH-03 (Supervisor), and DASH-04 (Karyawan).
 */
@Composable
fun RoleDashboardScreen(
    session: ActiveSession,
    orgName: String,
    tasks: List<TaskEntity>,
    reports: List<ReportEntity>,
    departments: List<DepartmentEntity>,
    auditLogs: List<AuditLogEntity>,
    pendingSyncCount: Int,
    onOpenTask: (String) -> Unit,
    onOpenReport: (String) -> Unit,
    onOpenNewReport: () -> Unit,
    onOpenOcrScanner: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSyncStatus: () -> Unit,
    onOpenCreateTask: () -> Unit,
    totalPayrollRupiah: Long = 0L,
    unpaidEmployeeCount: Int = 0,
    onOpenPayroll: () -> Unit = {},
    onOpenFinance: () -> Unit = {},
    onOpenProduction: () -> Unit = {}
) {
    var selectedDept by remember { mutableStateOf("Semua Divisi") }
    var showFilterSheet by remember { mutableStateOf(false) }

    val deptOptions = remember(departments) {
        listOf("Semua Divisi") + departments.map { it.name }
    }
    val deptIdByName = remember(departments) { departments.associate { it.name to it.id } }

    val filteredTasks = remember(tasks, selectedDept, session.role) {
        val roleScoped = when (session.role) {
            UserRole.SUPERVISOR, UserRole.KARYAWAN ->
                tasks.filter { session.departmentId == null || it.departmentId == session.departmentId }
            else -> tasks
        }
        val filterId = deptIdByName[selectedDept]
        if (filterId == null) roleScoped else roleScoped.filter { it.departmentId == filterId }
    }

    val total = filteredTasks.size
    val running = filteredTasks.count { it.status == TaskStatus.IN_PROGRESS.name }
    val done = filteredTasks.count { it.status == TaskStatus.COMPLETED.name }
    val overdue = filteredTasks.count { it.status == TaskStatus.OVERDUE.name }
    val pendingReviewReports = reports.filter { it.status == ReportStatus.SUBMITTED.name }
    val avgProgress = if (total == 0) 0f else filteredTasks.map { it.progressPercent }.average().toFloat() / 100f

    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale("id", "ID")) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = WorkflowSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
    ) {
        item {
            Spacer(Modifier.height(WorkflowSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        shadowElevation = 1.dp
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.brand_logo_productionku),
                            contentDescription = "Logo ProductionKu",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .size(width = 52.dp, height = 36.dp)
                        )
                    }
                    Spacer(Modifier.width(WorkflowSpacing.md))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = orgName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Halo, ${session.fullName.substringBefore(" ")}",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Dashboard ${session.role.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onOpenNotifications) {
                    Icon(Icons.Outlined.Notifications, contentDescription = "Notifikasi")
                }
            }
            Spacer(Modifier.height(WorkflowSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SyncStatusIndicator(
                    isOnline = true,
                    pendingCount = pendingSyncCount,
                    onClick = onOpenSyncStatus
                )
                if (session.role == UserRole.OWNER || session.role == UserRole.ADMIN) {
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(Icons.Outlined.FilterList, contentDescription = "Filter Divisi")
                    }
                }
            }
        }

        // KPI Grid (Total, Berjalan, Selesai, Terlambat)
        item {
            SecondaryButton(
                text = "Produksi per Shift",
                icon = Icons.Outlined.Assignment,
                onClick = onOpenProduction,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                DashboardStatCard(
                    label = "Total Pekerjaan",
                    value = "$total",
                    icon = Icons.Outlined.Assignment,
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                DashboardStatCard(
                    label = "Berjalan",
                    value = "$running",
                    icon = Icons.Outlined.PlayCircleOutline,
                    accent = BrandTokens.StatusInfo,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(WorkflowSpacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                DashboardStatCard(
                    label = "Selesai",
                    value = "$done",
                    icon = Icons.Outlined.CheckCircle,
                    accent = BrandTokens.StatusSuccess,
                    modifier = Modifier.weight(1f)
                )
                DashboardStatCard(
                    label = "Terlambat",
                    value = "$overdue",
                    icon = Icons.Outlined.WarningAmber,
                    accent = BrandTokens.StatusDanger,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Operational Progress Bar
        item {
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(WorkflowSpacing.lg)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Progres Operasional", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${(avgProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.height(WorkflowSpacing.sm))
                    LinearProgressIndicator(
                        progress = { avgProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(WorkflowSpacing.xs))
                    Text(
                        text = "Filter aktif: $selectedDept • ${pendingReviewReports.size} laporan menunggu pemeriksaan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Quick Actions tailored per role
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                when (session.role) {
                    UserRole.OWNER, UserRole.ADMIN -> {
                        PrimaryButton(
                            text = "Tambah Tugas",
                            onClick = onOpenCreateTask,
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryButton(
                            text = "Scan OCR",
                            icon = Icons.Outlined.QrCodeScanner,
                            onClick = onOpenOcrScanner,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    UserRole.SUPERVISOR, UserRole.KARYAWAN -> {
                        PrimaryButton(
                            text = "Isi Laporan",
                            icon = Icons.Outlined.PendingActions,
                            onClick = onOpenNewReport,
                            modifier = Modifier.weight(1f)
                        )
                        SecondaryButton(
                            text = "Scan OCR",
                            icon = Icons.Outlined.QrCodeScanner,
                            onClick = onOpenOcrScanner,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Owner-only payroll quick card
        if (session.role == UserRole.OWNER || session.role == UserRole.ADMIN) {
            item {
                SecondaryButton(
                    text = "Keuangan & Rekening Upah",
                    icon = Icons.Outlined.Payments,
                    onClick = onOpenFinance,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (session.role == UserRole.OWNER) {
            item {
                Card(
                    shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(WorkflowSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Total Upah Semua Karyawan", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = PayrollCalculator.formatRupiah(totalPayrollRupiah),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "$unpaidEmployeeCount karyawan belum lunas • hitung otomatis dari tugas selesai",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        SecondaryButton(
                            text = "Cek Upah Semua Karyawan",
                            icon = Icons.Outlined.Payments,
                            onClick = onOpenPayroll,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        if (session.role == UserRole.OWNER) {
            item { AiSummaryCard() }
        }

        // Division summary for Owner/Admin
        if (session.role == UserRole.OWNER || session.role == UserRole.ADMIN) {
            item {
                Text("Ringkasan Divisi", style = MaterialTheme.typography.titleLarge)
            }
            items(departments) { dept ->
                val count = tasks.count { it.departmentId == dept.id }
                val avg = tasks.filter { it.departmentId == dept.id }
                    .takeIf { it.isNotEmpty() }
                    ?.map { it.progressPercent }?.average()?.toInt() ?: 0
                Card(
                    shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(WorkflowSpacing.lg)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(dept.name, style = MaterialTheme.typography.titleMedium)
                            Text("$count tugas • $avg%", style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            "${dept.workDomain} • ${dept.location}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Active Tasks section
        item {
            Text(
                text = if (session.role == UserRole.KARYAWAN) "Tugas Saya" else "Pekerjaan Prioritas",
                style = MaterialTheme.typography.titleLarge
            )
        }
        items(filteredTasks.take(4)) { task ->
            val tone = when (task.status) {
                TaskStatus.COMPLETED.name -> BadgeTone.SUCCESS
                TaskStatus.OVERDUE.name -> BadgeTone.DANGER
                TaskStatus.IN_PROGRESS.name -> BadgeTone.INFO
                else -> BadgeTone.WARNING
            }
            TaskCard(
                title = task.title,
                subtitle = task.instruction,
                category = task.workDomain,
                statusLabel = TaskStatus.valueOf(task.status).label,
                statusTone = tone,
                progress = task.progressPercent / 100f,
                dueLabel = "Tenggat ${dateFmt.format(Date(task.dueAt))}",
                onClick = { onOpenTask(task.id) }
            )
        }

        // Pending reports preview for Supervisor / Admin / Owner
        if (session.role != UserRole.KARYAWAN && pendingReviewReports.isNotEmpty()) {
            item {
                Text("Menunggu Validasi Laporan", style = MaterialTheme.typography.titleLarge)
            }
            items(pendingReviewReports.take(3)) { report ->
                ReportCard(
                    reportNumber = report.reportNumber,
                    activitySummary = report.activitySummary,
                    authorAndDept = report.authorName,
                    methodLabel = report.method,
                    statusLabel = ReportStatus.valueOf(report.status).label,
                    statusTone = BadgeTone.WARNING,
                    syncLabel = report.syncStatus,
                    onClick = { onOpenReport(report.id) }
                )
            }
        }

        // Recent Activity for Owner
        if (session.role == UserRole.OWNER && auditLogs.isNotEmpty()) {
            item {
                Text("Aktivitas Terbaru", style = MaterialTheme.typography.titleLarge)
            }
            items(auditLogs.take(4)) { log ->
                Card(
                    shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(WorkflowSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(log.detail, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.width(WorkflowSpacing.sm))
                        Text(
                            dateFmt.format(Date(log.createdAt)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(WorkflowSpacing.xxl)) }
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            title = "Filter Divisi",
            options = deptOptions,
            selectedOption = selectedDept,
            onSelect = { selectedDept = it },
            onDismiss = { showFilterSheet = false }
        )
    }
}
