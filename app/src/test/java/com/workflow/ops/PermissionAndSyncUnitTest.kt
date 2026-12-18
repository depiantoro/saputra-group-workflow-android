package com.workflow.ops

import com.workflow.ops.core.common.IdGenerator
import com.workflow.ops.core.common.ReportStatus
import com.workflow.ops.core.common.UserRole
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
}
