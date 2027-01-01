package com.workflow.ops

import com.workflow.ops.core.common.IdGenerator
import com.workflow.ops.core.common.PayrollCalculator
import com.workflow.ops.core.common.FinanceTransactionValidation
import com.workflow.ops.core.common.ProductionRecordValidation
import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.common.TaskStatus
import com.workflow.ops.core.common.UserRole
import com.workflow.ops.core.database.EmployeeEntity
import com.workflow.ops.core.database.TaskAssignmentEntity
import com.workflow.ops.core.database.TaskEntity
import com.workflow.ops.core.ocr.OcrFieldMapper
import com.workflow.ops.core.security.PasswordHasher
import com.workflow.ops.core.security.Permission
import com.workflow.ops.core.security.PermissionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionAndSyncUnitTest {

    @Test
    fun passwordHasher_usesUniqueSaltAndVerifiesCorrectly() {
        val h1 = PasswordHasher.hashPassword("SandiKuat#2026")
        val h2 = PasswordHasher.hashPassword("SandiKuat#2026")
        assertNotEquals(h1, h2)
        assertTrue(PasswordHasher.verifyPassword("SandiKuat#2026", h1))
        assertFalse(PasswordHasher.verifyPassword("Salah", h1))
    }

    @Test
    fun permissionEngine_enforcesFourRoleMatrix() {
        assertTrue(PermissionEngine.hasPermission(UserRole.OWNER, Permission.VIEW_ORG_DASHBOARD))
        assertTrue(PermissionEngine.hasPermission(UserRole.OWNER, Permission.MANAGE_SETTINGS))

        assertTrue(PermissionEngine.hasPermission(UserRole.ADMIN, Permission.MANAGE_USERS))
        assertFalse(PermissionEngine.hasPermission(UserRole.ADMIN, Permission.VIEW_ORG_DASHBOARD))

        assertTrue(PermissionEngine.hasPermission(UserRole.SUPERVISOR, Permission.VALIDATE_REPORT))
        assertFalse(PermissionEngine.hasPermission(UserRole.SUPERVISOR, Permission.MANAGE_USERS))

        assertTrue(PermissionEngine.hasPermission(UserRole.KARYAWAN, Permission.SUBMIT_REPORT))
        assertFalse(PermissionEngine.hasPermission(UserRole.KARYAWAN, Permission.VALIDATE_REPORT))
        assertFalse(PermissionEngine.hasPermission(UserRole.KARYAWAN, Permission.CREATE_TASK))
    }

    @Test
    fun approvedReport_isImmutableAndQueuesConflictOnVersionMismatch() {
        assertFalse(PermissionEngine.canEditReport(ReportStatus.APPROVED, UserRole.OWNER))
        assertFalse(PermissionEngine.canEditReport(ReportStatus.APPROVED, UserRole.ADMIN))
        assertFalse(PermissionEngine.canEditReport(ReportStatus.APPROVED, UserRole.SUPERVISOR))
        assertFalse(PermissionEngine.canEditReport(ReportStatus.APPROVED, UserRole.KARYAWAN))

        assertTrue(PermissionEngine.shouldQueueConflict(ReportStatus.APPROVED, localVersion = 2, remoteVersion = 3))
        assertFalse(PermissionEngine.shouldQueueConflict(ReportStatus.APPROVED, localVersion = 2, remoteVersion = 2))
        assertFalse(PermissionEngine.shouldQueueConflict(ReportStatus.DRAFT, localVersion = 1, remoteVersion = 2))
    }

    @Test
    fun idempotencyKey_isDeterministicPerEntityAndVersion() {
        val k1 = IdGenerator.idempotencyKey("REPORT", "abc-123", 1)
        val k2 = IdGenerator.idempotencyKey("REPORT", "abc-123", 1)
        val k3 = IdGenerator.idempotencyKey("REPORT", "abc-123", 2)
        assertEquals(k1, k2)
        assertNotEquals(k1, k3)
    }

    @Test
    fun ocrFieldMapper_extractsStructuredFieldsAndWarnsManualReview() {
        val sample = """
            Aktivitas: Produksi Batch 104 Lini A
            Jumlah: 150 pcs
            Kendala: Tidak ada
            Catatan: Selesai tepat waktu
        """.trimIndent()
        val mapped = OcrFieldMapper.mapTextToDraft(sample)
        assertEquals("Produksi Batch 104 Lini A", mapped.activity)
        assertEquals("150 pcs", mapped.quantity)
        assertEquals("Tidak ada", mapped.obstacle)
        assertEquals("Selesai tepat waktu", mapped.extraNote)
        assertTrue(mapped.qualityWarning?.contains("Wajib diperiksa") == true)
    }

    @Test
    fun userRole_shortCodesMatchOwnerApprovedAbbreviations() {
        assertEquals("OWN", UserRole.OWNER.shortCode)
        assertEquals("ADM", UserRole.ADMIN.shortCode)
        assertEquals("SPV", UserRole.SUPERVISOR.shortCode)
        assertEquals("KRY", UserRole.KARYAWAN.shortCode)
    }

    @Test
    fun ownerOnlyPermissions_restrictTaskImageAndPayroll() {
        assertTrue(PermissionEngine.hasPermission(UserRole.OWNER, Permission.ADD_TASK_IMAGE))
        assertTrue(PermissionEngine.hasPermission(UserRole.OWNER, Permission.VIEW_PAYROLL))
        assertTrue(PermissionEngine.hasPermission(UserRole.OWNER, Permission.MANAGE_PAYROLL))

        listOf(UserRole.ADMIN, UserRole.SUPERVISOR, UserRole.KARYAWAN).forEach { role ->
            assertFalse(PermissionEngine.hasPermission(role, Permission.ADD_TASK_IMAGE))
            assertFalse(PermissionEngine.hasPermission(role, Permission.VIEW_PAYROLL))
            assertFalse(PermissionEngine.hasPermission(role, Permission.MANAGE_PAYROLL))
        }
    }

    @Test
    fun payrollCalculator_countsDistinctCompletedTasksWithBonusAndDeduction() {
        val emp = EmployeeEntity(
            id = "e1",
            organizationId = "org1",
            departmentId = "d1",
            employeeCode = "EMP-001",
            fullName = "Rina",
            position = "Operator",
            taskRateRupiah = 75_000L,
            bonusRupiah = 50_000L,
            deductionRupiah = 20_000L
        )
        val tasks = listOf(
            TaskEntity("t1", "org1", null, "d1", "A", "", "", "", TaskStatus.COMPLETED.name, "Sedang", 100, 0L, null, null, "u1", 1, 0L, "u1"),
            TaskEntity("t2", "org1", null, "d1", "B", "", "", "", TaskStatus.COMPLETED.name, "Sedang", 100, 0L, null, null, "u1", 1, 0L, "u1"),
            TaskEntity("t3", "org1", null, "d1", "C", "", "", "", TaskStatus.IN_PROGRESS.name, "Sedang", 50, 0L, null, null, "u1", 1, 0L, "u1")
        )
        val assignments = listOf(
            TaskAssignmentEntity("a1", "org1", "t1", "e1", null, "u1"),
            TaskAssignmentEntity("a2", "org1", "t1", "e1", null, "u1"), // duplicate should count once
            TaskAssignmentEntity("a3", "org1", "t2", "e1", null, "u1"),
            TaskAssignmentEntity("a4", "org1", "t3", "e1", null, "u1")  // not completed
        )

        val summary = PayrollCalculator.calculate(emp, tasks, assignments)
        assertEquals(2, summary.completedTaskCount)
        assertEquals(150_000L, summary.baseWageRupiah)
        assertEquals(180_000L, summary.totalWageRupiah)
    }

    @Test
    fun maskIdNumber_hidesAllExceptLastFourDigits() {
        assertEquals("************0001", PayrollCalculator.maskIdNumber("3201000000000001"))
        assertEquals("-", PayrollCalculator.maskIdNumber(""))
        assertEquals("****", PayrollCalculator.maskIdNumber("1234"))
    }

    @Test
    fun productionRecordValidation_acceptsZeroRejectAndCost() {
        assertEquals(
            null,
            ProductionRecordValidation.error(
                productName = "Produk A",
                shift = "Pagi",
                productionDate = "2027-01-01",
                targetQuantity = 100,
                outputQuantity = 100,
                rejectQuantity = 0,
                materialUsage = "Bahan baku",
                productionCostRupiah = 0,
                notes = ""
            )
        )
    }

    @Test
    fun productionRecordValidation_rejectsInvalidShiftDateAndNegativeAmounts() {
        assertEquals(
            "Pilih shift yang tersedia.",
            ProductionRecordValidation.error(
                "Produk A", "Dini hari", "2027-01-01", 100, 90, 2, "", 0, ""
            )
        )
        assertEquals(
            "Tanggal harus memakai format YYYY-MM-DD.",
            ProductionRecordValidation.error(
                "Produk A", "Pagi", "01-01-2027", 100, 90, 2, "", 0, ""
            )
        )
        assertEquals(
            "Jumlah reject harus berupa angka aman nol atau lebih.",
            ProductionRecordValidation.error(
                "Produk A", "Pagi", "2027-01-01", 100, 90, -1, "", 0, ""
            )
        )
    }

    @Test
    fun financeTransactionValidation_requiresPositiveAmountAndKnownType() {
        assertEquals(
            null,
            FinanceTransactionValidation.error(
                transactionType = "INCOME",
                category = "Penjualan",
                amountRupiah = 125_000,
                description = "Pembayaran",
                occurredAt = "2027-01-01T00:00:00Z"
            )
        )
        assertEquals(
            "Jumlah rupiah harus berupa angka positif yang valid.",
            FinanceTransactionValidation.error(
                transactionType = "EXPENSE",
                category = "Bahan",
                amountRupiah = 0,
                description = "",
                occurredAt = "2027-01-01T00:00:00Z"
            )
        )
    }
}
