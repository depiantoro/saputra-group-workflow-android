package com.workflow.ops.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.workflow.ops.core.common.ReportMethod
import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.common.SyncStatus
import com.workflow.ops.core.common.TaskStatus
import com.workflow.ops.core.common.UserRole
import com.workflow.ops.core.common.WorkDomain
import com.workflow.ops.core.security.PasswordHasher

@Database(
    entities = [
        OrganizationEntity::class,
        RoleEntity::class,
        PermissionEntity::class,
        UserEntity::class,
        DepartmentEntity::class,
        TeamEntity::class,
        EmployeeEntity::class,
        ProjectEntity::class,
        TaskEntity::class,
        TaskAssignmentEntity::class,
        TaskChecklistEntity::class,
        ReportTemplateEntity::class,
        ReportEntity::class,
        ReportFieldEntity::class,
        ReportAttachmentEntity::class,
        OcrResultEntity::class,
        ApprovalEntity::class,
        NotificationEntity::class,
        AuditLogEntity::class,
        SyncQueueEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class WorkflowDatabase : RoomDatabase() {
    abstract fun organizationDao(): OrganizationDao
    abstract fun userDao(): UserDao
    abstract fun teamDao(): TeamDao
    abstract fun taskDao(): TaskDao
    abstract fun reportDao(): ReportDao
    abstract fun systemDao(): SystemDao

    companion object {
        const val DEMO_ORG_ID = "org-workflow-demo-001"
        private const val DB_NAME = "workflow_ops.db"

        @Volatile
        private var INSTANCE: WorkflowDatabase? = null

        fun getInstance(context: Context): WorkflowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WorkflowDatabase::class.java,
                    DB_NAME
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /**
         * Seeds initial multi-industry operational data only if no users exist yet.
         * Demo credentials are hashed with PBKDF2-HMAC-SHA256 (never stored in plaintext).
         */
        suspend fun seedIfEmpty(db: WorkflowDatabase) {
            if (db.userDao().countAll() > 0) return

            val now = System.currentTimeMillis()
            val day = 24L * 60 * 60 * 1000

            db.organizationDao().upsert(
                OrganizationEntity(
                    id = DEMO_ORG_ID,
                    name = "Saputra Group",
                    industryType = "Multi-Divisi (Produksi, Gudang, Lapangan, Admin)"
                )
            )

            db.organizationDao().insertRoles(
                listOf(
                    RoleEntity("role-owner", DEMO_ORG_ID, UserRole.OWNER.name, 1, "Akses menyeluruh seluruh usaha"),
                    RoleEntity("role-admin", DEMO_ORG_ID, UserRole.ADMIN.name, 2, "Pengelolaan operasional, karyawan & jadwal"),
                    RoleEntity("role-sup", DEMO_ORG_ID, UserRole.SUPERVISOR.name, 3, "Pengawasan tim & validasi laporan"),
                    RoleEntity("role-emp", DEMO_ORG_ID, UserRole.KARYAWAN.name, 4, "Pelaksanaan tugas & pelaporan harian")
                )
            )

            val departments = listOf(
                DepartmentEntity("dept-prod", DEMO_ORG_ID, "Produksi & Manufaktur", WorkDomain.MANUFACTURING.label, "Workshop Utama"),
                DepartmentEntity("dept-wh", DEMO_ORG_ID, "Toko & Gudang", WorkDomain.RETAIL_WAREHOUSE.label, "Gudang Pusat"),
                DepartmentEntity("dept-field", DEMO_ORG_ID, "Pekerjaan Lapangan", WorkDomain.FIELD_WORK.label, "Area Operasional"),
                DepartmentEntity("dept-admin", DEMO_ORG_ID, "Administrasi", WorkDomain.ADMINISTRATION.label, "Kantor Pusat")
            )
            db.teamDao().upsertDepartments(departments)

            val teams = listOf(
                TeamEntity("team-prod-a", DEMO_ORG_ID, "dept-prod", "Tim Produksi A", "usr-sup-1"),
                TeamEntity("team-wh-a", DEMO_ORG_ID, "dept-wh", "Tim Logistik & Gudang", "usr-sup-1"),
                TeamEntity("team-field-a", DEMO_ORG_ID, "dept-field", "Tim Teknisi Lapangan", "usr-sup-1")
            )
            db.teamDao().upsertTeams(teams)

            val demoPassHash = PasswordHasher.hashPassword("demo1234")
            val users = listOf(
                UserEntity("usr-owner-1", DEMO_ORG_ID, "Budi Santoso", "owner@workflow.local", demoPassHash, UserRole.OWNER.name, null),
                UserEntity("usr-admin-1", DEMO_ORG_ID, "Siti Rahma", "admin@workflow.local", demoPassHash, UserRole.ADMIN.name, "dept-admin"),
                UserEntity("usr-sup-1", DEMO_ORG_ID, "Hendra Wijaya", "supervisor@workflow.local", demoPassHash, UserRole.SUPERVISOR.name, "dept-prod"),
                UserEntity("usr-emp-1", DEMO_ORG_ID, "Rina Lestari", "karyawan@workflow.local", demoPassHash, UserRole.KARYAWAN.name, "dept-prod")
            )
            db.userDao().upsertAll(users)

            val employees = listOf(
                EmployeeEntity(
                    id = "emp-1",
                    organizationId = DEMO_ORG_ID,
                    userId = "usr-emp-1",
                    departmentId = "dept-prod",
                    teamId = "team-prod-a",
                    employeeCode = "EMP-001",
                    fullName = "Rina Lestari",
                    position = "Operator Produksi",
                    phone = "081200001001",
                    idType = "KTP",
                    idNumber = "3201000000000001",
                    address = "Jl. Merdeka No. 12, Bekasi",
                    joinDate = "2024-03-01",
                    taskRateRupiah = 75_000L,
                    bonusRupiah = 50_000L,
                    payrollStatus = "Belum",
                    payrollNote = "Data contoh lokal"
                ),
                EmployeeEntity(
                    id = "emp-2",
                    organizationId = DEMO_ORG_ID,
                    userId = null,
                    departmentId = "dept-prod",
                    teamId = "team-prod-a",
                    employeeCode = "EMP-002",
                    fullName = "Dedi Pratama",
                    position = "Quality Control",
                    phone = "081200001002",
                    idType = "KTP",
                    idNumber = "3201000000000002",
                    address = "Jl. Sudirman No. 45, Bekasi",
                    joinDate = "2024-06-15",
                    taskRateRupiah = 85_000L,
                    payrollStatus = "Belum"
                ),
                EmployeeEntity(
                    id = "emp-3",
                    organizationId = DEMO_ORG_ID,
                    userId = null,
                    departmentId = "dept-wh",
                    teamId = "team-wh-a",
                    employeeCode = "EMP-003",
                    fullName = "Andi Kurniawan",
                    position = "Staf Gudang",
                    phone = "081200001003",
                    idType = "SIM",
                    idNumber = "900100000003",
                    address = "Jl. Raya Industri No. 8, Cikarang",
                    joinDate = "2025-01-10",
                    taskRateRupiah = 65_000L,
                    payrollStatus = "Lunas",
                    lastPaidAt = now - day
                ),
                EmployeeEntity(
                    id = "emp-4",
                    organizationId = DEMO_ORG_ID,
                    userId = null,
                    departmentId = "dept-field",
                    teamId = "team-field-a",
                    employeeCode = "EMP-004",
                    fullName = "Fajar Nugroho",
                    position = "Teknisi Lapangan",
                    phone = "081200001004",
                    idType = "KTP",
                    idNumber = "3201000000000004",
                    address = "Jl. Pahlawan No. 21, Depok",
                    joinDate = "2025-02-01",
                    taskRateRupiah = 90_000L,
                    deductionRupiah = 20_000L,
                    payrollStatus = "Belum",
                    payrollNote = "Potongan keterlambatan"
                )
            )
            db.teamDao().upsertEmployees(employees)

            db.teamDao().upsertProjects(
                listOf(
                    ProjectEntity("prj-1", DEMO_ORG_ID, "Batch Operasional Q4", WorkDomain.MANUFACTURING.label, "Workshop Utama"),
                    ProjectEntity("prj-2", DEMO_ORG_ID, "Audit Stok Akhir Tahun", WorkDomain.RETAIL_WAREHOUSE.label, "Gudang Pusat")
                )
            )

            val tasks = listOf(
                TaskEntity(
                    id = "tsk-1",
                    organizationId = DEMO_ORG_ID,
                    projectId = "prj-1",
                    departmentId = "dept-prod",
                    title = "Produksi & QC Batch #104",
                    instruction = "Selesaikan proses lini A, catat output unit baik/reject, dan lampirkan foto bukti lembar kerja.",
                    workDomain = WorkDomain.MANUFACTURING.label,
                    location = "Workshop Utama",
                    status = TaskStatus.IN_PROGRESS.name,
                    priority = "Tinggi",
                    progressPercent = 65,
                    dueAt = now + day,
                    createdBy = "usr-admin-1",
                    updatedBy = "usr-sup-1"
                ),
                TaskEntity(
                    id = "tsk-2",
                    organizationId = DEMO_ORG_ID,
                    projectId = "prj-2",
                    departmentId = "dept-wh",
                    title = "Stock Opname Rak B1–B12",
                    instruction = "Hitung fisik stok barang dan cocokkan dengan kartu gudang sebelum penutupan shift.",
                    workDomain = WorkDomain.RETAIL_WAREHOUSE.label,
                    location = "Gudang Pusat",
                    status = TaskStatus.PENDING.name,
                    priority = "Sedang",
                    progressPercent = 20,
                    dueAt = now + 2 * day,
                    createdBy = "usr-admin-1",
                    updatedBy = "usr-admin-1"
                ),
                TaskEntity(
                    id = "tsk-3",
                    organizationId = DEMO_ORG_ID,
                    projectId = null,
                    departmentId = "dept-field",
                    title = "Inspeksi Rutin Lokasi Cabang Timur",
                    instruction = "Kunjungi lokasi, verifikasi checklist keselamatan, dan kirim laporan lapangan.",
                    workDomain = WorkDomain.FIELD_WORK.label,
                    location = "Cabang Timur",
                    status = TaskStatus.OVERDUE.name,
                    priority = "Tinggi",
                    progressPercent = 40,
                    dueAt = now - day,
                    createdBy = "usr-admin-1",
                    updatedBy = "usr-sup-1"
                ),
                TaskEntity(
                    id = "tsk-4",
                    organizationId = DEMO_ORG_ID,
                    projectId = null,
                    departmentId = "dept-admin",
                    title = "Rekap Dokumen Surat Jalan Mingguan",
                    instruction = "Arsipkan seluruh surat jalan yang sudah tervalidasi supervisor.",
                    workDomain = WorkDomain.ADMINISTRATION.label,
                    location = "Kantor Pusat",
                    status = TaskStatus.COMPLETED.name,
                    priority = "Normal",
                    progressPercent = 100,
                    dueAt = now - 2 * day,
                    createdBy = "usr-admin-1",
                    updatedBy = "usr-admin-1"
                )
            )
            db.taskDao().upsertAll(tasks)

            db.taskDao().insertChecklists(
                listOf(
                    TaskChecklistEntity("chk-1", DEMO_ORG_ID, "tsk-1", "Siapkan bahan baku batch #104", true, 1),
                    TaskChecklistEntity("chk-2", DEMO_ORG_ID, "tsk-1", "Jalankan pemeriksaan kualitas sampel awal", true, 2),
                    TaskChecklistEntity("chk-3", DEMO_ORG_ID, "tsk-1", "Foto lembar kerja harian & scan OCR", false, 3)
                )
            )

            db.taskDao().insertAssignments(
                listOf(
                    TaskAssignmentEntity("asg-1", DEMO_ORG_ID, "tsk-1", "emp-1", "team-prod-a", "usr-owner-1"),
                    TaskAssignmentEntity("asg-2", DEMO_ORG_ID, "tsk-1", "emp-2", "team-prod-a", "usr-owner-1"),
                    TaskAssignmentEntity("asg-3", DEMO_ORG_ID, "tsk-2", "emp-3", "team-wh-a", "usr-owner-1"),
                    TaskAssignmentEntity("asg-4", DEMO_ORG_ID, "tsk-3", "emp-4", "team-field-a", "usr-owner-1"),
                    TaskAssignmentEntity("asg-5", DEMO_ORG_ID, "tsk-4", "emp-1", "team-prod-a", "usr-owner-1"),
                    TaskAssignmentEntity("asg-6", DEMO_ORG_ID, "tsk-4", "emp-3", "team-wh-a", "usr-owner-1")
                )
            )

            db.reportDao().insertTemplates(
                listOf(
                    ReportTemplateEntity("tpl-prod", DEMO_ORG_ID, "Laporan Produksi Harian", WorkDomain.MANUFACTURING.label, "[\"Aktivitas\",\"Jumlah Hasil\",\"Reject\",\"Kendala\"]"),
                    ReportTemplateEntity("tpl-qc", DEMO_ORG_ID, "Pemeriksaan Kualitas (QC)", WorkDomain.MANUFACTURING.label, "[\"Item Cek\",\"Lolos\",\"Gagal\",\"Catatan\"]"),
                    ReportTemplateEntity("tpl-field", DEMO_ORG_ID, "Laporan Pekerjaan Lapangan", WorkDomain.FIELD_WORK.label, "[\"Lokasi\",\"Pekerjaan\",\"Kendala\",\"Tindak Lanjut\"]"),
                    ReportTemplateEntity("tpl-admin", DEMO_ORG_ID, "Laporan Administrasi", WorkDomain.ADMINISTRATION.label, "[\"Dokumen\",\"Jumlah\",\"Status\",\"Catatan\"]")
                )
            )

            db.reportDao().upsertReports(
                listOf(
                    ReportEntity(
                        id = "rpt-1",
                        organizationId = DEMO_ORG_ID,
                        reportNumber = "RPT-DEMO-0001",
                        templateId = "tpl-prod",
                        taskId = "tsk-1",
                        departmentId = "dept-prod",
                        teamId = "team-prod-a",
                        authorUserId = "usr-emp-1",
                        authorName = "Rina Lestari",
                        method = ReportMethod.OCR.name,
                        activitySummary = "Penyelesaian awal Lini A Batch #104",
                        outputQuantity = "120 unit",
                        obstacleNote = "Keterlambatan suplai kemasan 20 menit",
                        extraNote = "Hasil OCR telah diperiksa manual oleh karyawan.",
                        status = ReportStatus.SUBMITTED.name,
                        syncStatus = SyncStatus.PENDING.name,
                        updatedBy = "usr-emp-1"
                    ),
                    ReportEntity(
                        id = "rpt-2",
                        organizationId = DEMO_ORG_ID,
                        reportNumber = "RPT-DEMO-0002",
                        templateId = "tpl-admin",
                        taskId = "tsk-4",
                        departmentId = "dept-admin",
                        teamId = null,
                        authorUserId = "usr-admin-1",
                        authorName = "Siti Rahma",
                        method = ReportMethod.FORM.name,
                        activitySummary = "Rekap surat jalan mingguan selesai",
                        outputQuantity = "48 dokumen",
                        obstacleNote = "",
                        extraNote = "Seluruh arsip digital tersimpan.",
                        status = ReportStatus.APPROVED.name,
                        syncStatus = SyncStatus.SYNCED.name,
                        updatedBy = "usr-owner-1"
                    )
                )
            )

            db.systemDao().insertNotifications(
                listOf(
                    NotificationEntity("ntf-1", DEMO_ORG_ID, null, "Laporan Menunggu Pemeriksaan", "RPT-DEMO-0001 dari Rina Lestari perlu validasi supervisor."),
                    NotificationEntity("ntf-2", DEMO_ORG_ID, null, "Pekerjaan Terlambat", "Inspeksi Rutin Lokasi Cabang Timur melewati tenggat waktu.")
                )
            )

            db.systemDao().insertAuditLog(
                AuditLogEntity(
                    id = "aud-1",
                    organizationId = DEMO_ORG_ID,
                    actorUserId = "usr-owner-1",
                    actorName = "Sistem Inisialisasi",
                    action = "SEED_DATABASE",
                    targetType = "ORGANIZATION",
                    targetId = DEMO_ORG_ID,
                    detail = "Data awal multi-divisi dan 4 peran RBAC diinisialisasi secara lokal."
                )
            )

            db.systemDao().enqueueSync(
                SyncQueueEntity(
                    id = "syn-1",
                    organizationId = DEMO_ORG_ID,
                    entityType = "REPORT",
                    entityId = "rpt-1",
                    operation = "CREATE",
                    payloadVersion = 1,
                    idempotencyKey = "REPORT:rpt-1:v1",
                    status = SyncStatus.PENDING.name
                )
            )
        }
    }
}
