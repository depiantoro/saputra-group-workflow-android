package com.workflow.ops.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.workflow.ops.core.common.LocalImageHelper
import com.workflow.ops.core.common.ReportMethod
import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.database.ApprovalEntity
import com.workflow.ops.core.database.DepartmentEntity
import com.workflow.ops.core.database.ReportAttachmentEntity
import com.workflow.ops.core.database.ReportEntity
import com.workflow.ops.core.designsystem.BadgeTone
import com.workflow.ops.core.designsystem.BrandTokens
import com.workflow.ops.core.designsystem.EmptyState
import com.workflow.ops.core.designsystem.ImageAttachment
import com.workflow.ops.core.designsystem.OCRReviewField
import com.workflow.ops.core.designsystem.PrimaryButton
import com.workflow.ops.core.designsystem.ReportCard
import com.workflow.ops.core.designsystem.SecondaryButton
import com.workflow.ops.core.designsystem.StatusBadge
import com.workflow.ops.core.designsystem.WorkflowSpacing
import com.workflow.ops.core.ocr.OcrMappedDraft
import com.workflow.ops.core.security.ActiveSession
import com.workflow.ops.core.security.Permission
import com.workflow.ops.core.security.PermissionEngine
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PendingOcrPayload(
    val imageUri: Uri,
    val fileName: String,
    val draft: OcrMappedDraft
)

// List hub for Laporan (Formulir / Foto / OCR)
@Composable
fun ReportListScreen(
    reports: List<ReportEntity>,
    onOpenForm: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenOcrScanner: () -> Unit,
    onOpenReport: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = WorkflowSpacing.lg)
    ) {
        Spacer(Modifier.height(WorkflowSpacing.md))
        Text("Laporan Kerja", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Pilih metode: Formulir manual, Foto bukti, atau OCR dokumen cetak.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(WorkflowSpacing.md))
        Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
            PrimaryButton(text = "Formulir", icon = Icons.Outlined.Description, onClick = onOpenForm, modifier = Modifier.weight(1f))
            SecondaryButton(text = "Foto", icon = Icons.Outlined.CameraAlt, onClick = onOpenCamera, modifier = Modifier.weight(1f))
            SecondaryButton(text = "OCR", icon = Icons.Outlined.QrCodeScanner, onClick = onOpenOcrScanner, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(WorkflowSpacing.lg))

        if (reports.isEmpty()) {
            EmptyState("Belum ada laporan", "Gunakan Formulir, Foto, atau OCR di atas untuk mengirim laporan pertama.")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                items(reports, key = { it.id }) { r ->
                    val status = ReportStatus.valueOf(r.status)
                    val tone = when (status) {
                        ReportStatus.APPROVED -> BadgeTone.SUCCESS
                        ReportStatus.REVISION_REQUIRED -> BadgeTone.DANGER
                        ReportStatus.SUBMITTED -> BadgeTone.WARNING
                        ReportStatus.DRAFT -> BadgeTone.NEUTRAL
                    }
                    ReportCard(
                        reportNumber = r.reportNumber,
                        activitySummary = r.activitySummary,
                        authorAndDept = r.authorName,
                        methodLabel = r.method,
                        statusLabel = status.label,
                        statusTone = tone,
                        syncLabel = r.syncStatus,
                        onClick = { onOpenReport(r.id) }
                    )
                }
                item { Spacer(Modifier.height(WorkflowSpacing.xxl)) }
            }
        }
    }
}

// REPORT-01: Form Laporan Manual
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportFormScreen(
    departments: List<DepartmentEntity>,
    attachedPhotoName: String? = null,
    attachedPhotoPath: String? = null,
    onBack: () -> Unit,
    onSubmit: suspend (
        departmentId: String,
        method: ReportMethod,
        activity: String,
        quantity: String,
        obstacle: String,
        note: String,
        photoPath: String?,
        photoName: String?
    ) -> Result<ReportEntity>,
    onSubmitted: (String) -> Unit
) {
    var activity by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var obstacle by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var selectedDeptId by remember(departments) { mutableStateOf(departments.firstOrNull()?.id.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Formulir Laporan") },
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
            if (!attachedPhotoName.isNullOrBlank()) {
                ImageAttachment(fileName = attachedPhotoName, subtitle = "Foto bukti tersimpan lokal & terkunci")
            }
            Text("Divisi", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                departments.take(3).forEach { dept ->
                    FilterChip(
                        selected = selectedDeptId == dept.id,
                        onClick = { selectedDeptId = dept.id },
                        label = { Text(dept.name.substringBefore(" ")) }
                    )
                }
            }
            OutlinedTextField(
                value = activity,
                onValueChange = { activity = it; error = null },
                label = { Text("Aktivitas yang dilakukan *") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = quantity,
                onValueChange = { quantity = it },
                label = { Text("Jumlah hasil pekerjaan (opsional)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = obstacle,
                onValueChange = { obstacle = it },
                label = { Text("Kendala (jika ada)") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan tambahan") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            if (error != null) {
                Text(error!!, color = BrandTokens.StatusDanger)
            }
            PrimaryButton(
                text = "Kirim Laporan (Offline-First)",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        val method = if (attachedPhotoPath != null) ReportMethod.PHOTO else ReportMethod.FORM
                        onSubmit(selectedDeptId, method, activity, quantity, obstacle, note, attachedPhotoPath, attachedPhotoName)
                            .onSuccess { onSubmitted(it.id) }
                            .onFailure { error = it.message }
                    }
                }
            )
        }
    }
}

// REPORT-02: Kamera Laporan
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportCameraScreen(
    onBack: () -> Unit,
    onPhotoCaptured: (localPath: String, fileName: String) -> Unit
) {
    val context = LocalContext.current
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var statusText by remember { mutableStateOf("Ambil foto bukti pekerjaan menggunakan kamera perangkat.") }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingFile
        if (ok && file != null && file.exists()) {
            onPhotoCaptured(file.absolutePath, file.name)
        } else {
            statusText = "Pengambilan foto dibatalkan."
        }
    }

    fun launchCamera() {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "bukti_${System.currentTimeMillis()}.jpg")
        pendingFile = file
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraLauncher.launch(uri)
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else statusText = "Izin kamera diperlukan untuk mengambil foto bukti."
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kamera Laporan") },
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
                .padding(WorkflowSpacing.xxl),
            verticalArrangement = Arrangement.Center
        ) {
            Text(statusText, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(WorkflowSpacing.lg))
            PrimaryButton(
                text = "Buka Kamera",
                icon = Icons.Outlined.CameraAlt,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) launchCamera() else permLauncher.launch(Manifest.permission.CAMERA)
                }
            )
        }
    }
}

// REPORT-03: OCR Scanner (ML Kit Latin Bundled)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportOcrScannerScreen(
    onBack: () -> Unit,
    onRecognize: suspend (Uri) -> Result<OcrMappedDraft>,
    onOcrReady: (PendingOcrPayload) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun processUri(uri: Uri, fileName: String) {
        isProcessing = true
        errorMsg = null
        scope.launch {
            val res = onRecognize(uri)
            isProcessing = false
            res.onSuccess { draft ->
                onOcrReady(PendingOcrPayload(uri, fileName, draft))
            }.onFailure {
                errorMsg = it.message ?: "Gagal membaca teks dokumen."
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingFile
        if (ok && file != null && file.exists()) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            processUri(uri, file.name)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            processUri(uri, "ocr_galeri_${System.currentTimeMillis()}.jpg")
        }
    }

    fun startCamera() {
        val dir = File(context.filesDir, "reports").apply { mkdirs() }
        val file = File(dir, "ocr_${System.currentTimeMillis()}.jpg")
        pendingFile = file
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraLauncher.launch(uri)
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else errorMsg = "Izin kamera ditolak."
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("OCR Scanner (Offline)") },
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
                .padding(WorkflowSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            Text(
                "Gunakan foto dokumen cetak yang jelas. Pemrosesan menggunakan Google ML Kit Latin secara lokal (offline-first). Hasil selalu wajib diperiksa manual.",
                style = MaterialTheme.typography.bodyLarge
            )
            if (isProcessing) {
                Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)) {
                    CircularProgressIndicator()
                    Text("Membaca teks dokumen secara lokal...")
                }
            }
            if (errorMsg != null) {
                Text(errorMsg!!, color = BrandTokens.StatusDanger)
            }
            PrimaryButton(
                text = "Ambil Foto Lembar Kerja",
                icon = Icons.Outlined.CameraAlt,
                enabled = !isProcessing,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                        PackageManager.PERMISSION_GRANTED
                    if (granted) startCamera() else permLauncher.launch(Manifest.permission.CAMERA)
                }
            )
            SecondaryButton(
                text = "Pilih dari Galeri",
                enabled = !isProcessing,
                modifier = Modifier.fillMaxWidth(),
                onClick = { galleryLauncher.launch("image/*") }
            )
        }
    }
}

// REPORT-04: Pemeriksaan & Koreksi OCR
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportOcrReviewScreen(
    payload: PendingOcrPayload?,
    departments: List<DepartmentEntity>,
    onBack: () -> Unit,
    onSubmitOcrReport: suspend (
        departmentId: String,
        activity: String,
        quantity: String,
        obstacle: String,
        extraNote: String,
        imagePath: String,
        fileName: String,
        rawText: String,
        qualityWarning: String?
    ) -> Result<ReportEntity>,
    onSubmitted: (String) -> Unit
) {
    if (payload == null) {
        EmptyState("Belum ada hasil OCR", "Silakan lakukan pemindaian dokumen terlebih dahulu.", "Kembali", onBack)
        return
    }
    var activity by remember { mutableStateOf(payload.draft.activity) }
    var quantity by remember { mutableStateOf(payload.draft.quantity) }
    var obstacle by remember { mutableStateOf(payload.draft.obstacle) }
    var note by remember { mutableStateOf(payload.draft.extraNote) }
    val deptId = departments.firstOrNull()?.id.orEmpty()
    val warning = payload.draft.qualityWarning ?: "Periksa setiap kolom sebelum menyimpan."
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pemeriksaan Hasil OCR") },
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
            ImageAttachment(fileName = payload.fileName, subtitle = "Foto asli tetap disimpan sebagai bukti")
            OCRReviewField("Aktivitas *", activity, warning, { activity = it })
            OCRReviewField("Jumlah Hasil", quantity, "Koreksi angka jika hasil OCR berbeda.", { quantity = it })
            OCRReviewField("Kendala", obstacle, "Kosongkan bila tidak ada kendala.", { obstacle = it })
            OCRReviewField("Catatan Tambahan", note, "Opsional.", { note = it })
            if (error != null) Text(error!!, color = BrandTokens.StatusDanger)
            PrimaryButton(
                text = "Konfirmasi & Kirim Laporan",
                icon = Icons.Outlined.CheckCircle,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        val (imagePath, fileName) = LocalImageHelper.copyUriToInternalMedia(
                            context,
                            payload.imageUri,
                            "reports",
                            "ocr"
                        ).getOrElse {
                            error = it.message ?: "Gagal menyimpan gambar bukti OCR."
                            return@launch
                        }
                        onSubmitOcrReport(
                            deptId,
                            activity,
                            quantity,
                            obstacle,
                            note,
                            imagePath,
                            fileName,
                            payload.draft.rawText,
                            payload.draft.qualityWarning
                        ).onSuccess { onSubmitted(it.id) }.onFailure { error = it.message }
                    }
                }
            )
        }
    }
}

// REPORT-05: Detail Laporan
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportDetailScreen(
    session: ActiveSession,
    report: ReportEntity?,
    attachments: List<ReportAttachmentEntity>,
    approvals: List<ApprovalEntity>,
    onBack: () -> Unit,
    onOpenApproval: (String) -> Unit,
    onResubmit: suspend (activity: String, quantity: String, obstacle: String, note: String) -> Result<Unit>
) {
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Detail Laporan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        if (report == null) {
            EmptyState("Laporan tidak ditemukan", "Data tidak tersedia.", modifier = Modifier.padding(padding))
            return@Scaffold
        }
        val status = ReportStatus.valueOf(report.status)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            Card(
                shape = RoundedCornerShape(WorkflowSpacing.CardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(WorkflowSpacing.lg), verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.xs)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(report.reportNumber, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        StatusBadge(status.label, if (status == ReportStatus.APPROVED) BadgeTone.SUCCESS else BadgeTone.WARNING)
                    }
                    Text(report.activitySummary, style = MaterialTheme.typography.headlineSmall)
                    Text("Pengirim: ${report.authorName} • Metode: ${report.method}", style = MaterialTheme.typography.bodyMedium)
                    Text("Hasil: ${report.outputQuantity.ifBlank { "-" }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Kendala: ${report.obstacleNote.ifBlank { "-" }}", style = MaterialTheme.typography.bodyMedium)
                    Text("Catatan: ${report.extraNote.ifBlank { "-" }}", style = MaterialTheme.typography.bodyMedium)
                    if (!report.revisionNote.isNullOrBlank()) {
                        Text("Catatan Revisi: ${report.revisionNote}", color = BrandTokens.StatusDanger, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("Versi v${report.version} • Sinkronisasi: ${report.syncStatus}", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (attachments.isNotEmpty()) {
                Text("Bukti Terlampir", style = MaterialTheme.typography.titleMedium)
                attachments.forEach { att ->
                    ImageAttachment(
                        fileName = att.fileName,
                        subtitle = if (att.isEvidenceLocked) "Bukti asli • Ketuk untuk melihat" else "Ketuk untuk melihat",
                        imagePath = att.localPath
                    )
                }
            }

            if (approvals.isNotEmpty()) {
                Text("Riwayat Pemeriksaan", style = MaterialTheme.typography.titleMedium)
                approvals.forEach { ap ->
                    Card(shape = RoundedCornerShape(WorkflowSpacing.CardRadius)) {
                        Column(modifier = Modifier.padding(WorkflowSpacing.md)) {
                            Text("${ap.reviewerName} • ${ap.decision}", style = MaterialTheme.typography.labelMedium)
                            Text(ap.note.ifBlank { "Tanpa catatan." }, style = MaterialTheme.typography.bodyMedium)
                            Text(dateFmt.format(Date(ap.reviewedAt)), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (status == ReportStatus.REVISION_REQUIRED && report.authorUserId == session.userId) {
                var activity by remember(report.id) { mutableStateOf(report.activitySummary) }
                var quantity by remember(report.id) { mutableStateOf(report.outputQuantity) }
                var obstacle by remember(report.id) { mutableStateOf(report.obstacleNote) }
                var note by remember(report.id) { mutableStateOf(report.extraNote) }
                var error by remember(report.id) { mutableStateOf<String?>(null) }
                val scope = rememberCoroutineScope()

                Text("Perbaiki Laporan", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(activity, { activity = it; error = null }, Modifier.fillMaxWidth(), label = { Text("Aktivitas *") })
                OutlinedTextField(quantity, { quantity = it }, Modifier.fillMaxWidth(), label = { Text("Jumlah Hasil") })
                OutlinedTextField(obstacle, { obstacle = it }, Modifier.fillMaxWidth(), label = { Text("Kendala") })
                OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Catatan Tambahan") })
                error?.let { Text(it, color = BrandTokens.StatusDanger) }
                PrimaryButton(
                    text = "Kirim Ulang Laporan",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        scope.launch {
                            onResubmit(activity, quantity, obstacle, note).onFailure { error = it.message }
                        }
                    }
                )
            }

            if (PermissionEngine.hasPermission(session.role, Permission.VALIDATE_REPORT) && status != ReportStatus.APPROVED) {
                PrimaryButton(
                    text = "Periksa / Validasi Laporan",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenApproval(report.id) }
                )
            }
        }
    }
}

// REPORT-06: Persetujuan & Revisi Laporan
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportApprovalScreen(
    report: ReportEntity?,
    onBack: () -> Unit,
    onReview: suspend (approve: Boolean, note: String) -> Result<Unit>,
    onDone: () -> Unit
) {
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Persetujuan Laporan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        if (report == null) return@Scaffold
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            Text(report.reportNumber, style = MaterialTheme.typography.titleLarge)
            Text(report.activitySummary, style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(
                value = note,
                onValueChange = { note = it; error = null },
                label = { Text("Catatan pemeriksaan (wajib jika revisi)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(WorkflowSpacing.ButtonRadius)
            )
            if (error != null) Text(error!!, color = BrandTokens.StatusDanger)
            PrimaryButton(
                text = "Setujui & Kunci Laporan",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        onReview(true, note).onSuccess { onDone() }.onFailure { error = it.message }
                    }
                }
            )
            SecondaryButton(
                text = "Kembalikan untuk Revisi",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        onReview(false, note).onSuccess { onDone() }.onFailure { error = it.message }
                    }
                }
            )
        }
    }
}
