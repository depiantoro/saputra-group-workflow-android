package com.workflow.ops.core.common

import com.workflow.ops.core.database.EmployeeEntity
import com.workflow.ops.core.database.TaskAssignmentEntity
import com.workflow.ops.core.database.TaskEntity
import java.text.NumberFormat
import java.util.Locale

data class EmployeePayrollSummary(
    val employee: EmployeeEntity,
    val completedTaskCount: Int,
    val baseWageRupiah: Long,
    val bonusRupiah: Long,
    val deductionRupiah: Long,
    val totalWageRupiah: Long
)

/**
 * Per-completed-task payroll calculator (Option 2C):
 * total = max(0, (completedTasks * taskRateRupiah) + bonusRupiah - deductionRupiah)
 */
object PayrollCalculator {

    fun calculate(
        employee: EmployeeEntity,
        tasks: List<TaskEntity>,
        assignments: List<TaskAssignmentEntity>
    ): EmployeePayrollSummary {
        val completedTaskIds = tasks
            .asSequence()
            .filter { it.status == TaskStatus.COMPLETED.name }
            .map { it.id }
            .toSet()

        val completedCount = assignments
            .asSequence()
            .filter { it.employeeId == employee.id && it.taskId in completedTaskIds }
            .map { it.taskId }
            .distinct()
            .count()

        val base = completedCount * employee.taskRateRupiah.coerceAtLeast(0L)
        val bonus = employee.bonusRupiah.coerceAtLeast(0L)
        val deduction = employee.deductionRupiah.coerceAtLeast(0L)
        val total = (base + bonus - deduction).coerceAtLeast(0L)

        return EmployeePayrollSummary(
            employee = employee,
            completedTaskCount = completedCount,
            baseWageRupiah = base,
            bonusRupiah = bonus,
            deductionRupiah = deduction,
            totalWageRupiah = total
        )
    }

    fun formatRupiah(amount: Long): String {
        val nf = NumberFormat.getNumberInstance(Locale("id", "ID"))
        return "Rp ${nf.format(amount)}"
    }

    fun maskIdNumber(idNumber: String): String {
        val clean = idNumber.trim()
        if (clean.isEmpty()) return "-"
        if (clean.length <= 4) return "*".repeat(clean.length)
        return "*".repeat(clean.length - 4) + clean.takeLast(4)
    }
}
