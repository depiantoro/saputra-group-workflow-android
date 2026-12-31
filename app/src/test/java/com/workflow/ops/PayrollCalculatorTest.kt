package com.workflow.ops.core.common

import com.workflow.ops.core.database.EmployeeEntity
import com.workflow.ops.core.database.TaskAssignmentEntity
import com.workflow.ops.core.database.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unit test PayrollCalculator — payroll adalah uang karyawan, wajib teruji.
 * Rumus: total = max(0, (tugas COMPLETED unik * taskRateRupiah) + bonus - potongan)
 */
class PayrollCalculatorTest {

    private val org = "org-1"

    private fun employee(
        rate: Long = 50_000L,
        bonus: Long = 0L,
        deduction: Long = 0L
    ) = EmployeeEntity(
        id = "e1", organizationId = org, departmentId = "d1",
        employeeCode = "EMP-001", fullName = "Budi", position = "Operator",
        taskRateRupiah = rate, bonusRupiah = bonus, deductionRupiah = deduction
    )

    private fun task(id: String, status: String) = TaskEntity(
        id = id, organizationId = org, departmentId = "d1",
        title = "T$id", instruction = "-", workDomain = "Lapangan",
        location = "Site", status = status, dueAt = 0L,
        createdBy = "u1", updatedBy = "u1"
    )

    private fun assignment(id: String, taskId: String, employeeId: String = "e1") =
        TaskAssignmentEntity(
            id = id, organizationId = org, taskId = taskId,
            employeeId = employeeId, assignedBy = "u1"
        )

    @Test
    fun `hanya tugas COMPLETED yang dihitung sebagai upah`() {
        val tasks = listOf(task("t1", "COMPLETED"), task("t2", "IN_PROGRESS"), task("t3", "COMPLETED"))
        val assignments = listOf(assignment("a1", "t1"), assignment("a2", "t2"), assignment("a3", "t3"))
        val summary = PayrollCalculator.calculate(employee(rate = 50_000L), tasks, assignments)
        assertEquals(2, summary.completedTaskCount)
        assertEquals(100_000L, summary.baseWageRupiah)
        assertEquals(100_000L, summary.totalWageRupiah)
    }

    @Test
    fun `tugas yang sama dihitung sekali meski punya banyak penugasan`() {
        val tasks = listOf(task("t1", "COMPLETED"))
        val assignments = listOf(assignment("a1", "t1"), assignment("a2", "t1"))
        val summary = PayrollCalculator.calculate(employee(), tasks, assignments)
        assertEquals(1, summary.completedTaskCount)
        assertEquals(50_000L, summary.totalWageRupiah)
    }

    @Test
    fun `penugasan karyawan lain tidak ikut dihitung`() {
        val tasks = listOf(task("t1", "COMPLETED"))
        val assignments = listOf(assignment("a1", "t1", employeeId = "e2"))
        val summary = PayrollCalculator.calculate(employee(), tasks, assignments)
        assertEquals(0, summary.completedTaskCount)
        assertEquals(0L, summary.totalWageRupiah)
    }

    @Test
    fun `total tidak pernah negatif meski potongan lebih besar dari upah`() {
        val tasks = listOf(task("t1", "COMPLETED"))
        val assignments = listOf(assignment("a1", "t1"))
        val summary = PayrollCalculator.calculate(
            employee(rate = 50_000L, deduction = 500_000L), tasks, assignments
        )
        assertEquals(0L, summary.totalWageRupiah)
        assertEquals(50_000L, summary.baseWageRupiah)
    }

    @Test
    fun `bonus ditambahkan dan potongan dikurangkan dengan benar`() {
        val tasks = listOf(task("t1", "COMPLETED"), task("t2", "COMPLETED"))
        val assignments = listOf(assignment("a1", "t1"), assignment("a2", "t2"))
        val summary = PayrollCalculator.calculate(
            employee(rate = 50_000L, bonus = 25_000L, deduction = 10_000L), tasks, assignments
        )
        assertEquals(100_000L, summary.baseWageRupiah)
        assertEquals(25_000L, summary.bonusRupiah)
        assertEquals(10_000L, summary.deductionRupiah)
        assertEquals(115_000L, summary.totalWageRupiah)
    }

    @Test
    fun `maskIdNumber menyembunyikan semua kecuali 4 digit terakhir`() {
        assertEquals("**************1234", PayrollCalculator.maskIdNumber("327501010203901234"))
        assertEquals("****", PayrollCalculator.maskIdNumber("1234"))
        assertEquals("*", PayrollCalculator.maskIdNumber("5"))
        assertEquals("-", PayrollCalculator.maskIdNumber("  "))
    }
}
