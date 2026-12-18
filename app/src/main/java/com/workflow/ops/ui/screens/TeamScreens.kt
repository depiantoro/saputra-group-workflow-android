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
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.workflow.ops.core.database.DepartmentEntity
import com.workflow.ops.core.database.EmployeeEntity
import com.workflow.ops.core.database.TeamEntity
import com.workflow.ops.core.designsystem.BadgeTone
import com.workflow.ops.core.designsystem.EmployeeCard
import com.workflow.ops.core.designsystem.EmptyState
import com.workflow.ops.core.designsystem.SearchField
import com.workflow.ops.core.designsystem.SecondaryButton
import com.workflow.ops.core.designsystem.StatusBadge
import com.workflow.ops.core.designsystem.WorkflowSpacing

// TEAM-01: Daftar Karyawan
@Composable
fun TeamListScreen(
    employees: List<EmployeeEntity>,
    departments: List<DepartmentEntity>,
    onOpenEmployee: (String) -> Unit,
    onOpenOrgStructure: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val deptNameMap = remember(departments) { departments.associate { it.id to it.name } }
    val filtered = remember(employees, query) {
        employees.filter { query.isBlank() || it.fullName.contains(query, true) || it.position.contains(query, true) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = WorkflowSpacing.lg)
    ) {
        Spacer(Modifier.height(WorkflowSpacing.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Tim & Karyawan", style = MaterialTheme.typography.headlineSmall)
            SecondaryButton(
                text = "Struktur",
                icon = Icons.Outlined.AccountTree,
                onClick = onOpenOrgStructure
            )
        }
        Spacer(Modifier.height(WorkflowSpacing.md))
        SearchField(query = query, onQueryChange = { query = it }, placeholder = "Cari nama atau jabatan...")
        Spacer(Modifier.height(WorkflowSpacing.md))

        if (filtered.isEmpty()) {
            EmptyState("Data karyawan kosong", "Tidak ditemukan karyawan sesuai pencarian.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                items(filtered, key = { it.id }) { emp ->
                    EmployeeCard(
                        name = emp.fullName,
                        position = emp.position,
                        department = deptNameMap[emp.departmentId] ?: "Divisi",
                        statusLabel = emp.status,
                        statusTone = BadgeTone.SUCCESS,
                        onClick = { onOpenEmployee(emp.id) }
                    )
                }
                item { Spacer(Modifier.height(WorkflowSpacing.xxl)) }
            }
        }
    }
}

// TEAM-02: Detail Karyawan
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDetailScreen(
    employee: EmployeeEntity?,
    departmentName: String,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detail Karyawan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        if (employee == null) {
            EmptyState("Karyawan tidak ditemukan", "Periksa kembali data tim.", modifier = Modifier.padding(padding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(WorkflowSpacing.lg), verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(employee.employeeCode, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        StatusBadge(employee.status, BadgeTone.SUCCESS)
                    }
                    Text(employee.fullName, style = MaterialTheme.typography.headlineSmall)
                    Text("Jabatan: ${employee.position}", style = MaterialTheme.typography.bodyLarge)
                    Text("Divisi: $departmentName", style = MaterialTheme.typography.bodyLarge)
                    Text("Telepon: ${employee.phone.ifBlank { "-" }}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

// TEAM-03: Divisi & Kelompok
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizationStructureScreen(
    departments: List<DepartmentEntity>,
    teams: List<TeamEntity>,
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Divisi & Kelompok") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            items(departments, key = { it.id }) { dept ->
                val deptTeams = teams.filter { it.departmentId == dept.id }
                Card(
                    shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(WorkflowSpacing.lg), verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)) {
                        Text(dept.name, style = MaterialTheme.typography.titleLarge)
                        Text("${dept.workDomain} • ${dept.location}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(WorkflowSpacing.xs))
                        if (deptTeams.isEmpty()) {
                            Text("Belum ada kelompok kerja.", style = MaterialTheme.typography.labelMedium)
                        } else {
                            deptTeams.forEach { t ->
                                StatusBadge(label = t.name, tone = BadgeTone.INFO)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(WorkflowSpacing.xxl)) }
        }
    }
}
