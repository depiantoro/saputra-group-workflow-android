package com.workflow.ops.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.workflow.ops.core.designsystem.BrandTokens
import kotlinx.coroutines.launch
import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.common.SyncStatus
import com.workflow.ops.core.common.TaskStatus
import com.workflow.ops.core.database.AuditLogEntity
import com.workflow.ops.core.database.DepartmentEntity
import com.workflow.ops.core.database.NotificationEntity
import com.workflow.ops.core.database.ReportEntity
import com.workflow.ops.core.database.SyncQueueEntity
import com.workflow.ops.core.database.TaskEntity
import com.workflow.ops.core.database.UserEntity
import com.workflow.ops.core.designsystem.BadgeTone
import com.workflow.ops.core.designsystem.EmptyState
import com.workflow.ops.core.designsystem.PrimaryButton
import com.workflow.ops.core.designsystem.SecondaryButton
import com.workflow.ops.core.designsystem.StatusBadge
import com.workflow.ops.core.designsystem.WorkflowSpacing
import com.workflow.ops.core.security.ActiveSession
import com.workflow.ops.core.security.Permission
import com.workflow.ops.core.security.PermissionEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ANALYTIC-01
@Composable
fun AnalyticsScreen(
    tasks: List<TaskEntity>,
    reports: List<ReportEntity>,
    departments: List<DepartmentEntity>
) {
    val completionRate = if (tasks.isEmpty()) 0f else tasks.count { it.status == TaskStatus.COMPLETED.name }.toFloat() / tasks.size
    val approvedRate = if (reports.isEmpty()) 0f else reports.count { it.status == ReportStatus.APPROVED.name }.toFloat() / reports.size

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = WorkflowSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
    ) {
        item {
            Spacer(Modifier.height(WorkflowSpacing.md))
            Text("Analitik Operasional", style = MaterialTheme.typography.headlineSmall)
            Text("Ringkasan lokal seluruh data tersimpan di perangkat.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(shape = RoundedCornerShape(WorkflowSpacing.CardRadius), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(WorkflowSpacing.lg), verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                    Text("Tingkat Penyelesaian Pekerjaan: ${(completionRate * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(progress = { completionRate }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)))
                    Spacer(Modifier.height(WorkflowSpacing.xs))
                    Text("Tingkat Persetujuan Laporan: ${(approvedRate * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(progress = { approvedRate }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)))
                }
            }
        }
        item { Text("Kinerja per Divisi", style = MaterialTheme.typography.titleLarge) }
        items(departments, key = { it.id }) { dept ->
            val deptTasks = tasks.filter { it.departmentId == dept.id }
            val avg = deptTasks.takeIf { it.isNotEmpty() }?.map { it.progressPercent }?.average()?.toFloat()?.div(100f) ?: 0f
            Card(shape = RoundedCornerShape(WorkflowSpacing.CardRadius), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(WorkflowSpacing.lg), verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(dept.name, style = MaterialTheme.typography.titleMedium)
                        Text("${(avg * 100).toInt()}% (${deptTasks.size} tugas)")
                    }
                    LinearProgressIndicator(progress = { avg }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)))
                }
            }
        }
        item { Spacer(Modifier.height(WorkflowSpacing.xxl)) }
    }
}

// NOTIF-01
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<NotificationEntity>,
    onBack: () -> Unit,
    onMarkRead: (String) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Notifikasi") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) }
                }
            )
        }
    ) { padding ->
        if (notifications.isEmpty()) {
            EmptyState("Tidak ada notifikasi", "Semua pembaruan telah dibaca.", modifier = Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
        ) {
            items(notifications, key = { it.id }) { n ->
                Card(
                    shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                    colors = CardDefaults.cardColors(
                        containerColor = if (n.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    ),
                    onClick = { onMarkRead(n.id) }
                ) {
                    Column(modifier = Modifier.padding(WorkflowSpacing.lg)) {
                        Text(n.title, style = MaterialTheme.typography.titleMedium)
                        Text(n.message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

// SET-01: Pengaturan & Profil
@Composable
fun SettingsScreen(
    session: ActiveSession,
    darkMode: Boolean,
    backupCount: Int,
    onToggleDarkMode: (Boolean) -> Unit,
    onExportBackup: suspend () -> Result<String>,
    onOpenAccessControl: () -> Unit,
    onOpenSync: () -> Unit,
    onOpenAuditLog: () -> Unit,
    onLogout: () -> Unit
) {
    var backupMessage by remember { mutableStateOf<String?>(null) }
    var backupIsError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(WorkflowSpacing.lg),
        verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
    ) {
        Text("Pengaturan & Profil", style = MaterialTheme.typography.headlineSmall)
        Card(shape = RoundedCornerShape(WorkflowSpacing.CardRadius), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(modifier = Modifier.padding(WorkflowSpacing.lg), verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)) {
                Text(session.fullName, style = MaterialTheme.typography.titleLarge)
                Text(session.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                StatusBadge(session.role.label, BadgeTone.INFO)
            }
        }

        Card(shape = RoundedCornerShape(WorkflowSpacing.CardRadius), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(WorkflowSpacing.lg),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Mode Gelap (Dark Theme)", style = MaterialTheme.typography.titleMedium)
                Switch(checked = darkMode, onCheckedChange = onToggleDarkMode)
            }
        }

        SecondaryButton(text = "Status Sinkronisasi", icon = Icons.Outlined.CloudSync, modifier = Modifier.fillMaxWidth(), onClick = onOpenSync)
        SecondaryButton(
            text = "Ekspor Backup Lokal ($backupCount file)",
            icon = Icons.Outlined.Download,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                scope.launch {
                    onExportBackup()
                        .onSuccess { path ->
                            backupIsError = false
                            backupMessage = "Backup berhasil disimpan: $path"
                        }
                        .onFailure { err ->
                            backupIsError = true
                            backupMessage = err.message ?: "Gagal membuat backup."
                        }
                }
            }
        )
        if (backupMessage != null) {
            Text(
                text = backupMessage!!,
                color = if (backupIsError) BrandTokens.StatusDanger else BrandTokens.StatusSuccess,
                style = MaterialTheme.typography.labelMedium
            )
        }
        if (PermissionEngine.hasPermission(session.role, Permission.MANAGE_USERS)) {
            SecondaryButton(text = "Pengguna & Hak Akses", icon = Icons.Outlined.Security, modifier = Modifier.fillMaxWidth(), onClick = onOpenAccessControl)
        }
        if (PermissionEngine.hasPermission(session.role, Permission.VIEW_AUDIT_LOGS)) {
            SecondaryButton(text = "Riwayat Aktivitas (Audit Log)", icon = Icons.Outlined.History, modifier = Modifier.fillMaxWidth(), onClick = onOpenAuditLog)
        }
        Spacer(Modifier.height(WorkflowSpacing.md))
        PrimaryButton(text = "Keluar dari Akun", modifier = Modifier.fillMaxWidth(), onClick = onLogout)
    }
}

// SET-02: Pengguna & Hak Akses
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccessControlScreen(
    users: List<UserEntity>,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pengguna & Hak Akses") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
        ) {
            items(users, key = { it.id }) { u ->
                Card(shape = RoundedCornerShape(WorkflowSpacing.CardRadius), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(WorkflowSpacing.lg),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(u.fullName, style = MaterialTheme.typography.titleMedium)
                            Text(u.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        StatusBadge(u.role, BadgeTone.INFO)
                    }
                }
            }
        }
    }
}

// SYNC-01: Status Sinkronisasi
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncStatusScreen(
    queue: List<SyncQueueEntity>,
    onBack: () -> Unit,
    onTriggerSync: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sinkronisasi Offline–Online") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            PrimaryButton(
                text = "Jalankan Sinkronisasi Sekarang",
                icon = Icons.Outlined.CloudSync,
                modifier = Modifier.fillMaxWidth(),
                onClick = onTriggerSync
            )
            if (queue.isEmpty()) {
                EmptyState("Antrean kosong", "Semua perubahan lokal aman tersimpan.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                    items(queue, key = { it.id }) { item ->
                        val tone = when (item.status) {
                            SyncStatus.SYNCED.name -> BadgeTone.SUCCESS
                            SyncStatus.CONFLICT_REVIEW.name -> BadgeTone.DANGER
                            else -> BadgeTone.WARNING
                        }
                        Card(shape = RoundedCornerShape(WorkflowSpacing.CardRadius)) {
                            Column(modifier = Modifier.padding(WorkflowSpacing.md), verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${item.entityType} • ${item.operation}", style = MaterialTheme.typography.titleMedium)
                                    StatusBadge(item.status, tone)
                                }
                                Text("Idempotency: ${item.idempotencyKey}", style = MaterialTheme.typography.labelSmall)
                                if (!item.lastError.isNullOrBlank()) {
                                    Text(item.lastError, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// AUDIT-01: Audit Log
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditLogScreen(
    logs: List<AuditLogEntity>,
    onBack: () -> Unit
) {
    val fmt = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID"))
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Riwayat Aktivitas (Audit)") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, null) } }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
        ) {
            items(logs, key = { it.id }) { log ->
                Card(shape = RoundedCornerShape(WorkflowSpacing.CardRadius)) {
                    Column(modifier = Modifier.padding(WorkflowSpacing.md)) {
                        Text("${log.action} • ${log.actorName}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(log.detail, style = MaterialTheme.typography.bodyMedium)
                        Text(fmt.format(Date(log.createdAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
