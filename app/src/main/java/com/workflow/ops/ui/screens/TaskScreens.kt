package com.workflow.ops.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.workflow.ops.core.common.LocalImageHelper
import com.workflow.ops.core.common.TaskStatus
import com.workflow.ops.core.common.WorkDomain
import com.workflow.ops.core.database.DepartmentEntity
import com.workflow.ops.core.database.EmployeeEntity
import com.workflow.ops.core.database.TaskChecklistEntity
import com.workflow.ops.core.database.TaskEntity
import com.workflow.ops.core.designsystem.BadgeTone
import com.workflow.ops.core.designsystem.BrandTokens
import com.workflow.ops.core.designsystem.EmptyState
import com.workflow.ops.core.designsystem.PrimaryButton
import com.workflow.ops.core.designsystem.SearchField
import com.workflow.ops.core.designsystem.SecondaryButton
import com.workflow.ops.core.designsystem.StatusBadge
import com.workflow.ops.core.designsystem.TaskCard
import com.workflow.ops.core.designsystem.WorkflowSpacing
import com.workflow.ops.core.security.ActiveSession
import com.workflow.ops.core.security.Permission
import com.workflow.ops.core.security.PermissionEngine
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// TASK-01: Daftar Pekerjaan
@Composable
fun TaskListScreen(
    session: ActiveSession,
    tasks: List<TaskEntity>,
    onOpenTask: (String) -> Unit,
    onCreateTask: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterStatus by remember { mutableStateOf("Semua") }
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale("id", "ID")) }

    val filtered = remember(tasks, query, filterStatus) {
        tasks.filter { task ->
            val matchQuery = query.isBlank() ||
                task.title.contains(query, true) ||
                task.workDomain.contains(query, true)
            val matchStatus = filterStatus == "Semua" || task.status == filterStatus
            matchQuery && matchStatus
        }
    }

    Scaffold(
        floatingActionButton = {
            if (PermissionEngine.hasPermission(session.role, Permission.CREATE_TASK)) {
                FloatingActionButton(onClick = onCreateTask) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah Pekerjaan")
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
            Text("Daftar Pekerjaan", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(WorkflowSpacing.md))
            SearchField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Cari judul atau jenis pekerjaan..."
            )
            Spacer(Modifier.height(WorkflowSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                FilterChip(selected = filterStatus == "Semua", onClick = { filterStatus = "Semua" }, label = { Text("Semua") })
                FilterChip(selected = filterStatus == TaskStatus.IN_PROGRESS.name, onClick = { filterStatus = TaskStatus.IN_PROGRESS.name }, label = { Text("Berjalan") })
                FilterChip(selected = filterStatus == TaskStatus.OVERDUE.name, onClick = { filterStatus = TaskStatus.OVERDUE.name }, label = { Text("Terlambat") })
            }
            Spacer(Modifier.height(WorkflowSpacing.md))

            if (filtered.isEmpty()) {
                EmptyState(
                    title = "Belum ada pekerjaan",
                    description = "Ubah kata kunci pencarian atau tambahkan pekerjaan baru.",
                    actionLabel = if (PermissionEngine.hasPermission(session.role, Permission.CREATE_TASK)) "Tambah Tugas" else null,
                    onAction = if (PermissionEngine.hasPermission(session.role, Permission.CREATE_TASK)) onCreateTask else null
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                    items(filtered, key = { it.id }) { task ->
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
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }
}

// TASK-02: Detail Pekerjaan
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailScreen(
    session: ActiveSession,
    task: TaskEntity?,
    checklists: List<TaskChecklistEntity>,
    onBack: () -> Unit,
    onOpenAssign: (String) -> Unit,
    onOpenChecklist: (String) -> Unit,
    onCreateReportForTask: () -> Unit,
    onUpdateTaskImage: suspend (taskId: String, imagePath: String?, imageFileName: String?) -> Result<Unit> = { _, _, _ -> Result.success(Unit) }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale("id", "ID")) }
    val canEditImage = PermissionEngine.hasPermission(session.role, Permission.ADD_TASK_IMAGE)
    val taskBitmap = remember(task?.imagePath) { LocalImageHelper.loadImageBitmap(task?.imagePath, 1024) }
    var showFullImage by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var imageNotice by remember { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val tId = task?.id ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            LocalImageHelper.copyUriToInternalMedia(context, uri, "tasks", "task")
                .onSuccess { (path, name) ->
                    scope.launch {
                        onUpdateTaskImage(tId, path, name)
                            .onSuccess { imageNotice = "Gambar tugas diperbarui." }
                            .onFailure { imageNotice = it.message }
                    }
                }
                .onFailure { imageNotice = it.message }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val tId = task?.id ?: return@rememberLauncherForActivityResult
        val file = pendingCameraFile
        if (ok && file != null) {
            LocalImageHelper.copyFileToInternalMedia(context, file, "tasks", "task")
                .onSuccess { (path, name) ->
                    scope.launch {
                        onUpdateTaskImage(tId, path, name)
                            .onSuccess { imageNotice = "Foto tugas berhasil disimpan." }
                            .onFailure { imageNotice = it.message }
                    }
                }
                .onFailure { imageNotice = it.message }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (file, uri) = LocalImageHelper.createCameraOutput(context, "task")
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        } else {
            imageNotice = "Izin kamera ditolak."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detail Pekerjaan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        if (task == null) {
            EmptyState(
                title = "Pekerjaan tidak ditemukan",
                description = "Data mungkin telah dihapus atau belum tersinkron.",
                modifier = Modifier.padding(padding)
            )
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
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(WorkflowSpacing.lg)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(label = task.workDomain, tone = BadgeTone.INFO)
                        StatusBadge(label = TaskStatus.valueOf(task.status).label, tone = BadgeTone.WARNING)
                    }
                    Spacer(Modifier.height(WorkflowSpacing.md))
                    Text(task.title, style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.height(WorkflowSpacing.sm))
                    Text(task.instruction, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(WorkflowSpacing.md))
                    Text(
                        "Lokasi: ${task.location} • Prioritas: ${task.priority} • Tenggat: ${dateFmt.format(Date(task.dueAt))}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(WorkflowSpacing.md))
                    LinearProgressIndicator(
                        progress = { task.progressPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Spacer(Modifier.height(WorkflowSpacing.xs))
                    Text("Progres: ${task.progressPercent}% • ${checklists.count { it.isDone }}/${checklists.size} checklist selesai")
                }
            }

            if (taskBitmap != null || canEditImage) {
                Card(
                    shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(WorkflowSpacing.lg),
                        verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                    ) {
                        Text("Gambar Instruksi Tugas", style = MaterialTheme.typography.titleMedium)
                        if (taskBitmap != null) {
                            Image(
                                bitmap = taskBitmap,
                                contentDescription = "Gambar instruksi ${task.title}",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(WorkflowSpacing.ButtonRadius))
                                    .clickable { showFullImage = true }
                            )
                            Text(
                                text = "Ketuk gambar untuk memperbesar",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Belum ada gambar instruksi. Khusus Owner dapat melampirkan foto referensi untuk karyawan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canEditImage) {
                            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                                SecondaryButton(
                                    text = "Galeri",
                                    icon = Icons.Outlined.PhotoLibrary,
                                    modifier = Modifier.weight(1f),
                                    onClick = { galleryLauncher.launch("image/*") }
                                )
                                SecondaryButton(
                                    text = "Kamera",
                                    icon = Icons.Outlined.AddAPhoto,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            val (file, uri) = LocalImageHelper.createCameraOutput(context, "task")
                                            pendingCameraFile = file
                                            cameraLauncher.launch(uri)
                                        } else {
                                            cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    }
                                )
                            }
                            if (!task.imagePath.isNullOrBlank()) {
                                TextButton(onClick = {
                                    scope.launch {
                                        onUpdateTaskImage(task.id, null, null)
                                            .onSuccess { imageNotice = "Gambar tugas dihapus." }
                                            .onFailure { imageNotice = it.message }
                                    }
                                }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                                    Spacer(Modifier.padding(start = 4.dp))
                                    Text("Hapus Gambar", color = BrandTokens.StatusDanger)
                                }
                            }
                        }
                        if (imageNotice != null) {
                            Text(imageNotice!!, style = MaterialTheme.typography.bodyMedium, color = BrandTokens.StatusInfo)
                        }
                    }
                }
            }

            PrimaryButton(
                text = "Buat Laporan Pekerjaan",
                modifier = Modifier.fillMaxWidth(),
                onClick = onCreateReportForTask
            )
            SecondaryButton(
                text = "Kelola Checklist (${checklists.size})",
                icon = Icons.Outlined.CheckBox,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenChecklist(task.id) }
            )
            if (PermissionEngine.hasPermission(session.role, Permission.ASSIGN_TASK)) {
                SecondaryButton(
                    text = "Pembagian Tugas Tim",
                    icon = Icons.Outlined.GroupAdd,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenAssign(task.id) }
                )
            }
        }
    }

    if (showFullImage && taskBitmap != null) {
        AlertDialog(
            onDismissRequest = { showFullImage = false },
            confirmButton = { TextButton(onClick = { showFullImage = false }) { Text("Tutup") } },
            title = { Text("Gambar Tugas") },
            text = {
                Image(
                    bitmap = taskBitmap,
                    contentDescription = "Gambar instruksi penuh",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(WorkflowSpacing.ButtonRadius))
                )
            }
        )
    }
}

// TASK-03: Tambah Pekerjaan
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskCreateScreen(
    departments: List<DepartmentEntity>,
    canAddTaskImage: Boolean = false,
    onBack: () -> Unit,
    onSubmit: suspend (
        title: String,
        instruction: String,
        deptId: String,
        domain: String,
        location: String,
        priority: String,
        imagePath: String?,
        imageFileName: String?
    ) -> Result<TaskEntity>,
    onCreated: (String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var instruction by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("Sedang") }
    var selectedDeptId by remember(departments) { mutableStateOf(departments.firstOrNull()?.id.orEmpty()) }
    var selectedDomain by remember { mutableStateOf(WorkDomain.MANUFACTURING.label) }
    var imagePath by remember { mutableStateOf<String?>(null) }
    var imageFileName by remember { mutableStateOf<String?>(null) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val previewBitmap = remember(imagePath) { LocalImageHelper.loadImageBitmap(imagePath, 768) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            LocalImageHelper.copyUriToInternalMedia(context, uri, "tasks", "task")
                .onSuccess { (path, name) ->
                    imagePath = path
                    imageFileName = name
                    error = null
                }
                .onFailure { error = it.message }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingCameraFile
        if (ok && file != null) {
            LocalImageHelper.copyFileToInternalMedia(context, file, "tasks", "task")
                .onSuccess { (path, name) ->
                    imagePath = path
                    imageFileName = name
                    error = null
                }
                .onFailure { error = it.message }
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val (file, uri) = LocalImageHelper.createCameraOutput(context, "task")
            pendingCameraFile = file
            cameraLauncher.launch(uri)
        } else {
            error = "Izin kamera ditolak."
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tambah Pekerjaan") },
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
            OutlinedTextField(
                value = title,
                onValueChange = { title = it; error = null },
                label = { Text("Judul Pekerjaan *") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = instruction,
                onValueChange = { instruction = it },
                label = { Text("Instruksi / Detail") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("Lokasi") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            if (canAddTaskImage) {
                Card(
                    shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(WorkflowSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                    ) {
                        Text("Gambar Instruksi Tugas (Khusus Owner)", style = MaterialTheme.typography.titleMedium)
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap,
                                contentDescription = "Pratinjau gambar tugas",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(180.dp)
                                    .clip(RoundedCornerShape(WorkflowSpacing.ButtonRadius))
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                            SecondaryButton(
                                text = "Galeri",
                                icon = Icons.Outlined.PhotoLibrary,
                                modifier = Modifier.weight(1f),
                                onClick = { galleryLauncher.launch("image/*") }
                            )
                            SecondaryButton(
                                text = "Kamera",
                                icon = Icons.Outlined.AddAPhoto,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        val (file, uri) = LocalImageHelper.createCameraOutput(context, "task")
                                        pendingCameraFile = file
                                        cameraLauncher.launch(uri)
                                    } else {
                                        cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                }
                            )
                        }
                        if (imagePath != null) {
                            TextButton(onClick = { imagePath = null; imageFileName = null }) {
                                Text("Hapus Gambar", color = BrandTokens.StatusDanger)
                            }
                        }
                    }
                }
            }
            Text("Jenis Pekerjaan", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                WorkDomain.entries.take(3).forEach { domain ->
                    FilterChip(
                        selected = selectedDomain == domain.label,
                        onClick = { selectedDomain = domain.label },
                        label = { Text(domain.label.substringBefore(" ")) }
                    )
                }
            }
            Text("Prioritas", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                listOf("Normal", "Sedang", "Tinggi").forEach { p ->
                    FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                }
            }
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
            if (error != null) {
                Text(error!!, color = BrandTokens.StatusDanger, style = MaterialTheme.typography.bodyMedium)
            }
            PrimaryButton(
                text = "Simpan Pekerjaan",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        val res = onSubmit(
                            title, instruction, selectedDeptId, selectedDomain, location, priority, imagePath, imageFileName
                        )
                        res.onSuccess { onCreated(it.id) }.onFailure { error = it.message }
                    }
                }
            )
        }
    }
}

// TASK-04: Pembagian Pekerjaan
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskAssignScreen(
    employees: List<EmployeeEntity>,
    onBack: () -> Unit,
    onAssign: suspend (employeeId: String, teamId: String?) -> Result<Unit>
) {
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pembagian Tugas Tim") },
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
                .padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            if (message != null) {
                Text(message!!, color = BrandTokens.StatusSuccess, style = MaterialTheme.typography.bodyMedium)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                items(employees, key = { it.id }) { emp ->
                    Card(
                        shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(WorkflowSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(emp.fullName, style = MaterialTheme.typography.titleMedium)
                                Text(emp.position, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SecondaryButton(
                                text = "Tugaskan",
                                onClick = {
                                    scope.launch {
                                        onAssign(emp.id, emp.teamId)
                                            .onSuccess { message = "Berhasil menugaskan ${emp.fullName}" }
                                            .onFailure { message = it.message }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// TASK-05: Checklist Pekerjaan
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskChecklistScreen(
    checklists: List<TaskChecklistEntity>,
    onBack: () -> Unit,
    onAdd: suspend (String) -> Unit,
    onToggle: suspend (TaskChecklistEntity, Boolean) -> Unit
) {
    var newItem by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Checklist Pekerjaan") },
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
                .padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                OutlinedTextField(
                    value = newItem,
                    onValueChange = { newItem = it },
                    label = { Text("Aktivitas baru") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
                )
                PrimaryButton(
                    text = "Tambah",
                    onClick = {
                        val txt = newItem
                        newItem = ""
                        scope.launch { onAdd(txt) }
                    }
                )
            }
            if (checklists.isEmpty()) {
                EmptyState("Belum ada checklist", "Tambahkan daftar aktivitas untuk melacak progres otomatis.")
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                    items(checklists, key = { it.id }) { item ->
                        Card(
                            shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(WorkflowSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = item.isDone,
                                    onCheckedChange = { checked ->
                                        scope.launch { onToggle(item, checked) }
                                    }
                                )
                                Text(item.title, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}
