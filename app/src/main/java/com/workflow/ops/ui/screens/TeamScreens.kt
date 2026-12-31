package com.workflow.ops.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.workflow.ops.core.common.EmployeePayrollSummary
import com.workflow.ops.core.common.LocalImageHelper
import com.workflow.ops.core.common.PayrollCalculator
import com.workflow.ops.core.database.DepartmentEntity
import com.workflow.ops.core.database.EmployeeEntity
import com.workflow.ops.core.database.TaskAssignmentEntity
import com.workflow.ops.core.database.TaskEntity
import com.workflow.ops.core.database.TeamEntity
import com.workflow.ops.core.common.UserRole
import com.workflow.ops.core.designsystem.BadgeTone
import com.workflow.ops.core.designsystem.BrandTokens
import com.workflow.ops.core.designsystem.EmployeeCard
import com.workflow.ops.core.designsystem.EmptyState
import com.workflow.ops.core.designsystem.PrimaryButton
import com.workflow.ops.core.designsystem.SearchField
import com.workflow.ops.core.designsystem.SecondaryButton
import com.workflow.ops.core.designsystem.StatusBadge
import com.workflow.ops.core.designsystem.WorkflowSpacing
import com.workflow.ops.core.sync.ActivatedCloudAccount
import kotlinx.coroutines.launch
import java.io.File

// TEAM-01: Daftar Karyawan
@Composable
fun TeamListScreen(
    employees: List<EmployeeEntity>,
    departments: List<DepartmentEntity>,
    canManageEmployees: Boolean = false,
    canViewPayroll: Boolean = false,
    onOpenEmployee: (String) -> Unit,
    onOpenOrgStructure: () -> Unit,
    onAddEmployee: () -> Unit = {},
    onOpenPayroll: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    val deptNameMap = remember(departments) { departments.associate { it.id to it.name } }
    val filtered = remember(employees, query) {
        employees.filter {
            query.isBlank() ||
                it.fullName.contains(query, true) ||
                it.position.contains(query, true) ||
                it.employeeCode.contains(query, true)
        }
    }

    Scaffold(
        floatingActionButton = {
            if (canManageEmployees) {
                FloatingActionButton(onClick = onAddEmployee) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah Karyawan")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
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
            if (canViewPayroll) {
                Spacer(Modifier.height(WorkflowSpacing.sm))
                SecondaryButton(
                    text = "Cek Upah Semua Karyawan",
                    icon = Icons.Outlined.Payments,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenPayroll
                )
            }
            Spacer(Modifier.height(WorkflowSpacing.md))
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Cari nama, kode, atau jabatan..."
            )
            Spacer(Modifier.height(WorkflowSpacing.md))

            if (filtered.isEmpty()) {
                EmptyState(
                    title = "Data karyawan kosong",
                    description = "Tidak ditemukan karyawan sesuai pencarian.",
                    actionLabel = if (canManageEmployees) "Tambah Karyawan" else null,
                    onAction = if (canManageEmployees) onAddEmployee else null
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                    items(filtered, key = { it.id }) { emp ->
                        val tone = if (emp.status == "Aktif") BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                        EmployeeCard(
                            name = emp.fullName,
                            position = emp.position,
                            department = deptNameMap[emp.departmentId] ?: "Divisi",
                            statusLabel = emp.status,
                            statusTone = tone,
                            photoPath = emp.profilePhotoPath,
                            onClick = { onOpenEmployee(emp.id) }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

// TEAM-02: Detail Karyawan (Lengkap: Biodata, Tanda Pengenal, Pas Foto, dan Ringkasan Upah Owner)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamDetailScreen(
    employee: EmployeeEntity?,
    departmentName: String,
    canManageEmployees: Boolean = false,
    canViewPayroll: Boolean = false,
    payrollSummary: EmployeePayrollSummary? = null,
    onBack: () -> Unit,
    onEditEmployee: (String) -> Unit = {},
    onOpenPayroll: () -> Unit = {},
    onActivateEmployee: suspend (String, UserRole) -> Result<ActivatedCloudAccount> = { _, _ ->
        Result.failure(IllegalStateException("Aktivasi akun tidak tersedia."))
    }
) {
    val profileBitmap = remember(employee?.profilePhotoPath) {
        LocalImageHelper.loadImageBitmap(employee?.profilePhotoPath, 512)
    }
    val idBitmap = remember(employee?.idPhotoPath) {
        LocalImageHelper.loadImageBitmap(employee?.idPhotoPath, 1024)
    }
    var previewTitle by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var showActivationDialog by remember { mutableStateOf(false) }
    var activatedAccount by remember { mutableStateOf<ActivatedCloudAccount?>(null) }
    var activationEmail by remember { mutableStateOf("") }
    var activationRole by remember { mutableStateOf(UserRole.KARYAWAN) }
    var activationLoading by remember { mutableStateOf(false) }
    var activationError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detail Karyawan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                },
                actions = {
                    if (employee != null && canManageEmployees) {
                        IconButton(onClick = { onEditEmployee(employee.id) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = "Edit Data Karyawan")
                        }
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
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            // Pas Foto & Biodata Utama
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(WorkflowSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .clickable(enabled = profileBitmap != null) {
                                    previewTitle = "Pas Foto - ${employee.fullName}"
                                    previewBitmap = profileBitmap
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (profileBitmap != null) {
                                Image(
                                    bitmap = profileBitmap,
                                    contentDescription = "Pas foto ${employee.fullName}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                val initials = employee.fullName.split(" ")
                                    .filter { it.isNotBlank() }
                                    .take(2)
                                    .joinToString("") { it.first().uppercase() }
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Spacer(Modifier.width(WorkflowSpacing.md))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    employee.employeeCode,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                StatusBadge(
                                    employee.status,
                                    if (employee.status == "Aktif") BadgeTone.SUCCESS else BadgeTone.NEUTRAL
                                )
                            }
                            Text(employee.fullName, style = MaterialTheme.typography.titleLarge)
                            Text(employee.position, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(WorkflowSpacing.xs))
                    DetailInfoRow("Divisi", departmentName)
                    DetailInfoRow("No. Telepon", employee.phone.ifBlank { "-" })
                    DetailInfoRow("Alamat", employee.address.ifBlank { "-" })
                    DetailInfoRow("Tanggal Masuk", employee.joinDate.ifBlank { "-" })
                }
            }

            // Kartu Tanda Pengenal (ID)
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(WorkflowSpacing.lg),
                    verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(WorkflowSpacing.sm))
                        Text("Tanda Pengenal", style = MaterialTheme.typography.titleMedium)
                    }
                    DetailInfoRow("Jenis Identitas", employee.idType.ifBlank { "KTP" })
                    DetailInfoRow(
                        "Nomor ID",
                        if (canManageEmployees) employee.idNumber.ifBlank { "-" }
                        else PayrollCalculator.maskIdNumber(employee.idNumber)
                    )
                    if (canManageEmployees) {
                        if (idBitmap != null) {
                            Spacer(Modifier.height(WorkflowSpacing.xs))
                            Image(
                                bitmap = idBitmap,
                                contentDescription = "Foto tanda pengenal ${employee.fullName}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(WorkflowSpacing.ButtonRadius))
                                    .clickable {
                                        previewTitle = "Foto ${employee.idType} - ${employee.fullName}"
                                        previewBitmap = idBitmap
                                    }
                            )
                            Text(
                                "Ketuk foto tanda pengenal untuk memperbesar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                "Belum ada foto tanda pengenal.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            "Nomor penuh & foto tanda pengenal hanya dapat dilihat oleh Owner/Admin.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Ringkasan Upah Khusus Owner
            if (canViewPayroll && payrollSummary != null) {
                Card(
                    shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(WorkflowSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Ringkasan Upah (Khusus Owner)", style = MaterialTheme.typography.titleMedium)
                            StatusBadge(
                                label = employee.payrollStatus,
                                tone = if (employee.payrollStatus == "Lunas") BadgeTone.SUCCESS else BadgeTone.WARNING
                            )
                        }
                        DetailInfoRow("Tugas Selesai", "${payrollSummary.completedTaskCount} tugas")
                        DetailInfoRow("Tarif per Tugas", PayrollCalculator.formatRupiah(employee.taskRateRupiah))
                        DetailInfoRow("Bonus", PayrollCalculator.formatRupiah(payrollSummary.bonusRupiah))
                        DetailInfoRow("Potongan", PayrollCalculator.formatRupiah(payrollSummary.deductionRupiah))
                        DetailInfoRow("Total Upah", PayrollCalculator.formatRupiah(payrollSummary.totalWageRupiah))
                        SecondaryButton(
                            text = "Kelola Upah Karyawan",
                            icon = Icons.Outlined.Payments,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = onOpenPayroll
                        )
                    }
                }
            }

            if (canManageEmployees) {
                if (employee.userId == null) {
                    PrimaryButton(
                        text = "Aktifkan Akun",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            activationEmail = ""
                            activationError = null
                            showActivationDialog = true
                        }
                    )
                } else {
                    DetailInfoRow("Akun", "Sudah aktif")
                }
                PrimaryButton(
                    text = "Edit Data Karyawan",
                    icon = Icons.Outlined.Edit,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onEditEmployee(employee.id) }
                )
            }
        }
    }

    if (previewBitmap != null && previewTitle != null) {
        AlertDialog(
            onDismissRequest = { previewBitmap = null; previewTitle = null },
            confirmButton = { TextButton(onClick = { previewBitmap = null; previewTitle = null }) { Text("Tutup") } },
            title = { Text(previewTitle!!) },
            text = {
                Image(
                    bitmap = previewBitmap!!,
                    contentDescription = previewTitle,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(WorkflowSpacing.ButtonRadius))
                )
            }
        )
    }

    if (showActivationDialog) {
        AlertDialog(
            onDismissRequest = { if (!activationLoading) showActivationDialog = false },
            title = { Text("Aktifkan Akun Karyawan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                    Text("Buat akun login untuk ${employee?.fullName.orEmpty()}. Password sementara hanya ditampilkan sekali.")
                    OutlinedTextField(
                        value = activationEmail,
                        onValueChange = { activationEmail = it; activationError = null },
                        label = { Text("Email login") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Peran akun", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                        FilterChip(
                            selected = activationRole == UserRole.KARYAWAN,
                            onClick = { activationRole = UserRole.KARYAWAN },
                            label = { Text("Karyawan") }
                        )
                        FilterChip(
                            selected = activationRole == UserRole.SUPERVISOR,
                            onClick = { activationRole = UserRole.SUPERVISOR },
                            label = { Text("Supervisor") }
                        )
                    }
                    if (activationError != null) {
                        Text(activationError.orEmpty(), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !activationLoading && activationEmail.isNotBlank(),
                    onClick = {
                        activationLoading = true
                        activationError = null
                        scope.launch {
                            onActivateEmployee(activationEmail, activationRole)
                                .onSuccess {
                                    activatedAccount = it
                                    showActivationDialog = false
                                }
                                .onFailure {
                                    activationError = it.message ?: "Gagal mengaktifkan akun."
                                }
                            activationLoading = false
                        }
                    }
                ) {
                    Text(if (activationLoading) "Membuat akun..." else "Buat Akun")
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !activationLoading,
                    onClick = { showActivationDialog = false }
                ) { Text("Batal") }
            }
        )
    }

    activatedAccount?.let { account ->
        AlertDialog(
            onDismissRequest = { activatedAccount = null },
            title = { Text("Akun Berhasil Diaktifkan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                    Text("Email: ${activationEmail.trim().lowercase()}")
                    Text("Password sementara (tampilkan sekali):")
                    Text(account.temporaryPassword, style = MaterialTheme.typography.titleMedium)
                    Text("Sampaikan dengan aman. Karyawan wajib mengganti password saat login pertama.")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(
                        android.content.ClipData.newPlainText("Password sementara", account.temporaryPassword)
                    )
                }) { Text("Salin Password") }
            },
            dismissButton = {
                TextButton(onClick = { activatedAccount = null }) { Text("Selesai") }
            }
        )
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(WorkflowSpacing.md))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

// TEAM-04: Tambah / Edit Data Karyawan Lengkap (Tanda Pengenal -> Pas Foto)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeFormScreen(
    existing: EmployeeEntity?,
    departments: List<DepartmentEntity>,
    onBack: () -> Unit,
    onSave: suspend (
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
    ) -> Result<EmployeeEntity>,
    onSaved: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var employeeCode by remember(existing) { mutableStateOf(existing?.employeeCode ?: "EMP-005") }
    var fullName by remember(existing) { mutableStateOf(existing?.fullName.orEmpty()) }
    var position by remember(existing) { mutableStateOf(existing?.position.orEmpty()) }
    var selectedDeptId by remember(existing, departments) {
        mutableStateOf(existing?.departmentId ?: departments.firstOrNull()?.id.orEmpty())
    }
    var phone by remember(existing) { mutableStateOf(existing?.phone.orEmpty()) }
    var status by remember(existing) { mutableStateOf(existing?.status ?: "Aktif") }
    var idType by remember(existing) { mutableStateOf(existing?.idType ?: "KTP") }
    var idNumber by remember(existing) { mutableStateOf(existing?.idNumber.orEmpty()) }
    var idPhotoPath by remember(existing) { mutableStateOf(existing?.idPhotoPath.orEmpty()) }
    var profilePhotoPath by remember(existing) { mutableStateOf(existing?.profilePhotoPath.orEmpty()) }
    var address by remember(existing) { mutableStateOf(existing?.address.orEmpty()) }
    var joinDate by remember(existing) { mutableStateOf(existing?.joinDate.orEmpty()) }
    var taskRateText by remember(existing) { mutableStateOf((existing?.taskRateRupiah ?: 50_000L).toString()) }
    var error by remember { mutableStateOf<String?>(null) }

    // Track whether gallery/camera pick targets pas foto ("profile") or tanda pengenal ("id")
    var pickTarget by remember { mutableStateOf("profile") }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    val profileBitmap = remember(profilePhotoPath) { LocalImageHelper.loadImageBitmap(profilePhotoPath, 512) }
    val idBitmap = remember(idPhotoPath) { LocalImageHelper.loadImageBitmap(idPhotoPath, 768) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val folder = if (pickTarget == "profile") "employees_photo" else "employees_id"
            LocalImageHelper.copyUriToInternalMedia(context, uri, folder, pickTarget)
                .onSuccess { (path, _) ->
                    if (pickTarget == "profile") profilePhotoPath = path else idPhotoPath = path
                    error = null
                }
                .onFailure { error = it.message }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingCameraFile
        if (ok && file != null) {
            val folder = if (pickTarget == "profile") "employees_photo" else "employees_id"
            LocalImageHelper.copyFileToInternalMedia(context, file, folder, pickTarget)
                .onSuccess { (path, _) ->
                    if (pickTarget == "profile") profilePhotoPath = path else idPhotoPath = path
                    error = null
                }
                .onFailure { error = it.message }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (file, uri) = LocalImageHelper.createCameraOutput(context, pickTarget)
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        } else {
            error = "Izin kamera ditolak."
        }
    }

    fun launchCamera(target: String) {
        pickTarget = target
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val (file, uri) = LocalImageHelper.createCameraOutput(context, target)
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "Tambah Karyawan" else "Edit Data Karyawan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            // Pas Foto
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(WorkflowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                ) {
                    Text("Pas Foto Karyawan", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            if (profileBitmap != null) {
                                Image(
                                    bitmap = profileBitmap,
                                    contentDescription = "Pratinjau pas foto",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text("FOTO", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)) {
                            SecondaryButton(
                                text = "Galeri",
                                icon = Icons.Outlined.PhotoLibrary,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { pickTarget = "profile"; galleryLauncher.launch("image/*") }
                            )
                            SecondaryButton(
                                text = "Kamera",
                                icon = Icons.Outlined.AddAPhoto,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { launchCamera("profile") }
                            )
                        }
                    }
                    if (profilePhotoPath.isNotBlank()) {
                        TextButton(onClick = { profilePhotoPath = "" }) {
                            Text("Hapus Pas Foto", color = BrandTokens.StatusDanger)
                        }
                    }
                }
            }

            // Biodata Kerja
            OutlinedTextField(
                value = employeeCode,
                onValueChange = { employeeCode = it; error = null },
                label = { Text("Kode Karyawan *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; error = null },
                label = { Text("Nama Lengkap *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = position,
                onValueChange = { position = it },
                label = { Text("Jabatan") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("No. Telepon") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Alamat Lengkap") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = joinDate,
                onValueChange = { joinDate = it },
                label = { Text("Tanggal Masuk (cth: 2026-01-15)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = taskRateText,
                onValueChange = { taskRateText = it.filter(Char::isDigit) },
                label = { Text("Tarif Upah per Tugas Selesai (Rp)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )

            Text("Divisi", style = MaterialTheme.typography.titleMedium)
            Column(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)) {
                departments.forEach { dept ->
                    FilterChip(
                        selected = selectedDeptId == dept.id,
                        onClick = { selectedDeptId = dept.id },
                        label = { Text(dept.name) }
                    )
                }
            }

            Text("Status Karyawan", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                listOf("Aktif", "Nonaktif").forEach { st ->
                    FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                }
            }

            // Tanda Pengenal (Jenis, Nomor, Foto)
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(WorkflowSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                ) {
                    Text("Tanda Pengenal (Disimpan Lokal)", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)) {
                        listOf("KTP", "SIM", "Paspor", "Lainnya").forEach { t ->
                            FilterChip(
                                selected = idType == t,
                                onClick = { idType = t },
                                label = { Text(t, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = idNumber,
                        onValueChange = { idNumber = it },
                        label = { Text("Nomor $idType") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
                    )
                    if (idBitmap != null) {
                        Image(
                            bitmap = idBitmap,
                            contentDescription = "Pratinjau foto tanda pengenal",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(WorkflowSpacing.ButtonRadius))
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                        SecondaryButton(
                            text = "Galeri ID",
                            icon = Icons.Outlined.PhotoLibrary,
                            modifier = Modifier.weight(1f),
                            onClick = { pickTarget = "id"; galleryLauncher.launch("image/*") }
                        )
                        SecondaryButton(
                            text = "Kamera ID",
                            icon = Icons.Outlined.AddAPhoto,
                            modifier = Modifier.weight(1f),
                            onClick = { launchCamera("id") }
                        )
                    }
                    if (idPhotoPath.isNotBlank()) {
                        TextButton(onClick = { idPhotoPath = "" }) {
                            Text("Hapus Foto ID", color = BrandTokens.StatusDanger)
                        }
                    }
                }
            }

            if (error != null) {
                Text(error!!, color = BrandTokens.StatusDanger, style = MaterialTheme.typography.bodyMedium)
            }

            PrimaryButton(
                text = "Simpan Data Karyawan",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val rate = taskRateText.toLongOrNull() ?: 0L
                    scope.launch {
                        onSave(
                            employeeCode,
                            fullName,
                            position,
                            selectedDeptId,
                            phone,
                            status,
                            idType,
                            idNumber,
                            idPhotoPath,
                            profilePhotoPath,
                            address,
                            joinDate,
                            rate
                        ).onSuccess { onSaved(it.id) }.onFailure { error = it.message }
                    }
                }
            )
            Spacer(Modifier.height(WorkflowSpacing.lg))
        }
    }
}

// PAYROLL-01: Cek & Kelola Upah Semua Karyawan (Khusus Owner, per tugas selesai + bonus/potongan)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayrollScreen(
    employees: List<EmployeeEntity>,
    tasks: List<TaskEntity>,
    assignments: List<TaskAssignmentEntity>,
    canManagePayroll: Boolean,
    onBack: () -> Unit,
    onUpdatePayroll: suspend (
        employeeId: String,
        employeeName: String,
        taskRateRupiah: Long,
        bonusRupiah: Long,
        deductionRupiah: Long,
        payrollStatus: String,
        payrollNote: String
    ) -> Result<Unit>
) {
    var query by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("Semua") }
    var editingSummary by remember { mutableStateOf<EmployeePayrollSummary?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val summaries = remember(employees, tasks, assignments) {
        employees.map { PayrollCalculator.calculate(it, tasks, assignments) }
    }
    val totalAllWages = remember(summaries) { summaries.sumOf { it.totalWageRupiah } }
    val unpaidCount = remember(summaries) { summaries.count { it.employee.payrollStatus != "Lunas" } }
    val paidCount = remember(summaries) { summaries.count { it.employee.payrollStatus == "Lunas" } }

    val filtered = remember(summaries, query, filterStatus) {
        summaries.filter { s ->
            val matchQuery = query.isBlank() ||
                s.employee.fullName.contains(query, true) ||
                s.employee.position.contains(query, true)
            val matchStatus = filterStatus == "Semua" || s.employee.payrollStatus == filterStatus
            matchQuery && matchStatus
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Upah Semua Karyawan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        if (!canManagePayroll) {
            EmptyState(
                title = "Akses Dibatasi",
                description = "Halaman upah semua karyawan hanya dapat diakses oleh Owner.",
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding)
                .padding(horizontal = WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(WorkflowSpacing.lg), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Total Upah (Tugas Selesai + Bonus - Potongan)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        PayrollCalculator.formatRupiah(totalAllWages),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        "$paidCount lunas • $unpaidCount belum lunas • ${employees.size} karyawan",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (notice != null) {
                Text(notice!!, color = BrandTokens.StatusSuccess, style = MaterialTheme.typography.bodyMedium)
            }

            SearchField(query = query, onQueryChange = { query = it }, placeholder = "Cari nama atau jabatan karyawan...")

            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                listOf("Semua", "Belum", "Lunas").forEach { st ->
                    FilterChip(selected = filterStatus == st, onClick = { filterStatus = st }, label = { Text(st) })
                }
            }

            if (filtered.isEmpty()) {
                EmptyState("Tidak ada data upah", "Ubah kata kunci pencarian atau filter status.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                    items(filtered, key = { it.employee.id }) { s ->
                        val emp = s.employee
                        val avatarBitmap = remember(emp.profilePhotoPath) {
                            LocalImageHelper.loadImageBitmap(emp.profilePhotoPath, 200)
                        }
                        Card(
                            shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier.padding(WorkflowSpacing.lg),
                                verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (avatarBitmap != null) {
                                            Image(
                                                bitmap = avatarBitmap,
                                                contentDescription = emp.fullName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Text(
                                                emp.fullName.take(2).uppercase(),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(WorkflowSpacing.sm))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(emp.fullName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "${emp.employeeCode} • ${emp.position}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusBadge(
                                        label = emp.payrollStatus,
                                        tone = if (emp.payrollStatus == "Lunas") BadgeTone.SUCCESS else BadgeTone.WARNING
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                DetailInfoRow(
                                    "${s.completedTaskCount} tugas × ${PayrollCalculator.formatRupiah(emp.taskRateRupiah)}",
                                    PayrollCalculator.formatRupiah(s.baseWageRupiah)
                                )
                                DetailInfoRow("Bonus", "+ ${PayrollCalculator.formatRupiah(s.bonusRupiah)}")
                                DetailInfoRow("Potongan", "- ${PayrollCalculator.formatRupiah(s.deductionRupiah)}")
                                DetailInfoRow("Total Upah", PayrollCalculator.formatRupiah(s.totalWageRupiah))
                                if (emp.payrollNote.isNotBlank()) {
                                    Text(
                                        "Catatan: ${emp.payrollNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(WorkflowSpacing.xs))
                                SecondaryButton(
                                    text = "Atur Upah / Status Bayar",
                                    icon = Icons.Outlined.Edit,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { editingSummary = s }
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(WorkflowSpacing.xxl)) }
                }
            }
        }
    }

    editingSummary?.let { target ->
        val emp = target.employee
        var rateInput by remember(emp.id) { mutableStateOf(emp.taskRateRupiah.toString()) }
        var bonusInput by remember(emp.id) { mutableStateOf(emp.bonusRupiah.toString()) }
        var deductionInput by remember(emp.id) { mutableStateOf(emp.deductionRupiah.toString()) }
        var noteInput by remember(emp.id) { mutableStateOf(emp.payrollNote) }
        var statusInput by remember(emp.id) { mutableStateOf(emp.payrollStatus) }

        val previewTotal = ((target.completedTaskCount * (rateInput.toLongOrNull() ?: 0L)) +
            (bonusInput.toLongOrNull() ?: 0L) -
            (deductionInput.toLongOrNull() ?: 0L)).coerceAtLeast(0L)

        AlertDialog(
            onDismissRequest = { editingSummary = null },
            title = { Text("Atur Upah • ${emp.fullName}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                ) {
                    Text(
                        "Tugas selesai: ${target.completedTaskCount} • Estimasi total: ${PayrollCalculator.formatRupiah(previewTotal)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = rateInput,
                        onValueChange = { rateInput = it.filter(Char::isDigit) },
                        label = { Text("Tarif per Tugas (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bonusInput,
                        onValueChange = { bonusInput = it.filter(Char::isDigit) },
                        label = { Text("Bonus Manual (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = deductionInput,
                        onValueChange = { deductionInput = it.filter(Char::isDigit) },
                        label = { Text("Potongan Manual (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Catatan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                        listOf("Belum", "Lunas").forEach { st ->
                            FilterChip(
                                selected = statusInput == st,
                                onClick = { statusInput = st },
                                label = { Text(st) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val rate = rateInput.toLongOrNull() ?: 0L
                    val bonus = bonusInput.toLongOrNull() ?: 0L
                    val deduction = deductionInput.toLongOrNull() ?: 0L
                    scope.launch {
                        onUpdatePayroll(emp.id, emp.fullName, rate, bonus, deduction, statusInput, noteInput)
                            .onSuccess {
                                notice = "Upah ${emp.fullName} berhasil diperbarui ($statusInput)."
                                editingSummary = null
                            }
                            .onFailure {
                                notice = it.message
                                editingSummary = null
                            }
                    }
                }) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingSummary = null }) { Text("Batal") }
            }
        )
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
