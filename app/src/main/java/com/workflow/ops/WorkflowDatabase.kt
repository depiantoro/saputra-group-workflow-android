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
                    // Hanya versi 1 yang boleh dihapus. Perubahan skema berikutnya wajib punya Migration.
                    .fallbackToDestructiveMigrationFrom(1)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        /** Data referensi awal (organisasi, peran, divisi, tim, templat). Tanpa akun atau data contoh. */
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
                TeamEntity("team-prod-a", DEMO_ORG_ID, "dept-prod", "Tim Produksi A", ""),
                TeamEntity("team-wh-a", DEMO_ORG_ID, "dept-wh", "Tim Logistik & Gudang", ""),
                TeamEntity("team-field-a", DEMO_ORG_ID, "dept-field", "Tim Teknisi Lapangan", "")
            )
            db.teamDao().upsertTeams(teams)

            db.reportDao().insertTemplates(
                listOf(
                    ReportTemplateEntity("tpl-prod", DEMO_ORG_ID, "Laporan Produksi Harian", WorkDomain.MANUFACTURING.label, "[\"Aktivitas\",\"Jumlah Hasil\",\"Reject\",\"Kendala\"]"),
                    ReportTemplateEntity("tpl-qc", DEMO_ORG_ID, "Pemeriksaan Kualitas (QC)", WorkDomain.MANUFACTURING.label, "[\"Item Cek\",\"Lolos\",\"Gagal\",\"Catatan\"]"),
                    ReportTemplateEntity("tpl-field", DEMO_ORG_ID, "Laporan Pekerjaan Lapangan", WorkDomain.FIELD_WORK.label, "[\"Lokasi\",\"Pekerjaan\",\"Kendala\",\"Tindak Lanjut\"]"),
                    ReportTemplateEntity("tpl-admin", DEMO_ORG_ID, "Laporan Administrasi", WorkDomain.ADMINISTRATION.label, "[\"Dokumen\",\"Jumlah\",\"Status\",\"Catatan\"]")
                )
            )
        }
    }
}
