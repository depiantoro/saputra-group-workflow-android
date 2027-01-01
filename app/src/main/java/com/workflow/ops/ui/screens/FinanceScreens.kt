package com.workflow.ops.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.workflow.ops.WorkflowApplication
import com.workflow.ops.core.common.PayrollCalculator
import com.workflow.ops.core.common.UserRole
import com.workflow.ops.core.database.EmployeeEntity
import com.workflow.ops.core.database.WorkflowDatabase
import com.workflow.ops.core.designsystem.WorkflowSpacing
import com.workflow.ops.core.security.ActiveSession
import com.workflow.ops.core.sync.SupabaseApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId

private const val FINANCE_URL = "https://efkatkefvdbykbuszxon.supabase.co/functions/v1/finance"

private data class FinanceTransaction(
    val id: String,
    val type: String,
    val category: String,
    val amount: Long,
    val description: String,
    val occurredAt: String
)

private data class EmployeeBankAccount(
    val employeeId: String,
    val employeeName: String,
    val bankName: String,
    val accountNumber: String,
    val accountHolder: String
)

private suspend fun financeRequest(
    context: Context,
    method: String,
    query: String? = null,
    body: JSONObject? = null
): JSONObject = withContext(Dispatchers.IO) {
    val (token, _) = SupabaseApi.refresh(context)
        ?: throw IOException("Sesi login berakhir. Silakan masuk kembali.")
    val querySuffix = query?.let { "?$it" }.orEmpty()
    val connection = URL(FINANCE_URL + querySuffix).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = method
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("Authorization", "Bearer $token")
        if (body != null) {
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val response = JSONObject(stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        if (status !in 200..299) {
            throw IOException(response.optString("error").ifBlank { "Permintaan gagal ($status)." })
        }
        response
    } finally {
        connection.disconnect()
    }
}

private fun JSONArray.toTransactions(): List<FinanceTransaction> =
    List(length()) { index ->
        val item = getJSONObject(index)
        FinanceTransaction(
            id = item.optString("id"),
            type = item.optString("transaction_type"),
            category = item.optString("category"),
            amount = item.optLong("amount_rupiah"),
            description = item.optString("description"),
            occurredAt = item.optString("occurred_at")
        )
    }

private fun JSONArray.toBankAccounts(): List<EmployeeBankAccount> =
    List(length()) { index ->
        val item = getJSONObject(index)
        EmployeeBankAccount(
            employeeId = item.optString("employee_id"),
            employeeName = item.optString("employee_name"),
            bankName = item.optString("bank_name"),
            accountNumber = item.optString("account_number"),
            accountHolder = item.optString("account_holder")
        )
    }

@Composable
fun FinanceScreen(session: ActiveSession, onBack: () -> Unit) {
    if (session.role != UserRole.OWNER && session.role != UserRole.ADMIN) {
        Text(
            "Fitur keuangan hanya tersedia untuk Owner/Admin.",
            modifier = Modifier.padding(WorkflowSpacing.lg)
        )
        return
    }

    val context = LocalContext.current.applicationContext
    val app = context as WorkflowApplication
    val employees by app.database.teamDao()
        .observeEmployees(WorkflowDatabase.DEMO_ORG_ID)
        .collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var transactions by remember { mutableStateOf<List<FinanceTransaction>>(emptyList()) }
    var accounts by remember { mutableStateOf<List<EmployeeBankAccount>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var showTransactionDialog by remember { mutableStateOf(false) }
    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var visibleAccountIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    LaunchedEffect(reload) {
        loading = true
        error = null
        try {
            val transactionResponse = financeRequest(context, "GET", "resource=transactions")
            val accountResponse = financeRequest(context, "GET", "resource=accounts")
            transactions = transactionResponse.getJSONArray("data").toTransactions()
            accounts = accountResponse.getJSONArray("data").toBankAccounts()
        } catch (exception: Exception) {
            error = exception.message ?: "Data keuangan gagal dimuat."
        } finally {
            loading = false
        }
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.md)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Kembali")
                }
                Text("Keuangan & Upah", style = MaterialTheme.typography.headlineSmall)
            }
            Text(
                "Data ini hanya dapat diakses Owner/Admin.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Kas") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Rekening upah") }
                )
            }

            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }

            if (loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
            } else if (selectedTab == 0) {
                val incomeTotal = transactions.filter { it.type == "INCOME" }.sumOf { it.amount }
                val expenseTotal = transactions.filter { it.type == "EXPENSE" }.sumOf { it.amount }
                Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                    SummaryCard("Pemasukan", incomeTotal, Modifier.weight(1f))
                    SummaryCard("Pengeluaran", expenseTotal, Modifier.weight(1f))
                }
                Button(
                    onClick = { showTransactionDialog = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text(" Catat pemasukan / pengeluaran")
                }
                if (transactions.isEmpty()) {
                    Text("Belum ada catatan transaksi.")
                } else {
                    transactions.forEach { transaction ->
                        TransactionCard(transaction)
                    }
                }
            } else {
                Button(
                    onClick = { reload++ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.AccountBalance, contentDescription = null)
                    Text(" Muat ulang rekening")
                }
                if (employees.isEmpty()) {
                    Text("Data karyawan belum tersedia di perangkat ini.")
                } else {
                    val accountByEmployee = accounts.associateBy { it.employeeId }
                    employees.forEach { employee ->
                        val account = accountByEmployee[employee.id]
                        EmployeeBankCard(
                            employee = employee,
                            account = account,
                            accountVisible = employee.id in visibleAccountIds,
                            onToggleVisibility = {
                                visibleAccountIds = if (employee.id in visibleAccountIds) {
                                    visibleAccountIds - employee.id
                                } else {
                                    visibleAccountIds + employee.id
                                }
                            },
                            onEdit = { editingEmployee = employee }
                        )
                    }
                }
            }
        }
    }

    if (showTransactionDialog) {
        TransactionDialog(
            saving = saving,
            onDismiss = { if (!saving) showTransactionDialog = false },
            onSave = { type, category, amount, description, occurredAt ->
                scope.launch {
                    saving = true
                    error = null
                    try {
                        financeRequest(
                            context = context,
                            method = "POST",
                            body = JSONObject()
                                .put("action", "create_transaction")
                                .put("transaction_type", type)
                                .put("category", category)
                                .put("amount_rupiah", amount)
                                .put("description", description)
                                .put("occurred_at", occurredAt)
                        )
                        showTransactionDialog = false
                        reload++
                    } catch (exception: Exception) {
                        error = exception.message ?: "Transaksi gagal disimpan."
                    } finally {
                        saving = false
                    }
                }
            }
        )
    }

    editingEmployee?.let { employee ->
        BankAccountDialog(
            employee = employee,
            existingAccount = accounts.firstOrNull { it.employeeId == employee.id },
            saving = saving,
            onDismiss = { if (!saving) editingEmployee = null },
            onSave = { bankName, accountNumber, accountHolder ->
                scope.launch {
                    saving = true
                    error = null
                    try {
                        financeRequest(
                            context = context,
                            method = "POST",
                            body = JSONObject()
                                .put("action", "upsert_bank_account")
                                .put("employee_id", employee.id)
                                .put("employee_name", employee.fullName)
                                .put("bank_name", bankName)
                                .put("account_number", accountNumber)
                                .put("account_holder", accountHolder)
                        )
                        editingEmployee = null
                        reload++
                    } catch (exception: Exception) {
                        error = exception.message ?: "Rekening gagal disimpan."
                    } finally {
                        saving = false
                    }
                }
            }
        )
    }
}

@Composable
private fun SummaryCard(title: String, amount: Long, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(WorkflowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                PayrollCalculator.formatRupiah(amount),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun TransactionCard(transaction: FinanceTransaction) {
    val isIncome = transaction.type == "INCOME"
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WorkflowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    transaction.category,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    (if (isIncome) "+" else "-") + PayrollCalculator.formatRupiah(transaction.amount),
                    color = if (isIncome) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            Text(
                if (isIncome) "Pemasukan • ${transaction.occurredAt.take(10)}"
                else "Pengeluaran • ${transaction.occurredAt.take(10)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (transaction.description.isNotBlank()) {
                Text(transaction.description, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun EmployeeBankCard(
    employee: EmployeeEntity,
    account: EmployeeBankAccount?,
    accountVisible: Boolean,
    onToggleVisibility: () -> Unit,
    onEdit: () -> Unit
) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WorkflowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(employee.fullName, style = MaterialTheme.typography.titleMedium)
            Text(employee.position, style = MaterialTheme.typography.bodySmall)
            if (account == null) {
                Text(
                    "Rekening belum diisi.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("${account.bankName} • ${account.accountHolder}")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (accountVisible) account.accountNumber else maskAccountNumber(account.accountNumber),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    IconButton(onClick = onToggleVisibility) {
                        Icon(
                            if (accountVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (accountVisible) "Sembunyikan nomor rekening" else "Lihat nomor rekening"
                        )
                    }
                }
            }
            OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                Text(if (account == null) "Tambah rekening" else "Ubah rekening")
            }
        }
    }
}

private fun maskAccountNumber(number: String): String {
    if (number.length <= 4) return "•".repeat(number.length)
    return "•".repeat(number.length - 4) + number.takeLast(4)
}

@Composable
private fun TransactionDialog(
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Long, String, String) -> Unit
) {
    var type by rememberSaveable { mutableStateOf("INCOME") }
    var category by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat transaksi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == "INCOME",
                        onClick = { type = "INCOME" },
                        label = { Text("Pemasukan") }
                    )
                    FilterChip(
                        selected = type == "EXPENSE",
                        onClick = { type = "EXPENSE" },
                        label = { Text("Pengeluaran") }
                    )
                }
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Kategori") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Jumlah (rupiah)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Tanggal (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Keterangan (opsional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    val amount = amountText.toLongOrNull()
                    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()
                    when {
                        category.isBlank() -> validationError = "Kategori wajib diisi."
                        amount == null || amount <= 0L -> validationError = "Masukkan jumlah rupiah yang valid."
                        date == null -> validationError = "Tanggal harus memakai format YYYY-MM-DD."
                        else -> {
                            val instant = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toString()
                            onSave(type, category.trim(), amount, description.trim(), instant)
                        }
                    }
                }
            ) { Text(if (saving) "Menyimpan..." else "Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun BankAccountDialog(
    employee: EmployeeEntity,
    existingAccount: EmployeeBankAccount?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var bankName by remember(employee.id) { mutableStateOf(existingAccount?.bankName.orEmpty()) }
    var accountNumber by remember(employee.id) { mutableStateOf(existingAccount?.accountNumber.orEmpty()) }
    var accountHolder by remember(employee.id) { mutableStateOf(existingAccount?.accountHolder.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rekening ${employee.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("Nama bank") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { accountNumber = it },
                    label = { Text("Nomor rekening") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accountHolder,
                    onValueChange = { accountHolder = it },
                    label = { Text("Nama pemilik rekening") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    when {
                        bankName.isBlank() -> validationError = "Nama bank wajib diisi."
                        accountNumber.length !in 4..40 || accountNumber.any { !it.isDigit() && it != ' ' && it != '-' } ->
                            validationError = "Nomor rekening tidak valid."
                        accountHolder.isBlank() -> validationError = "Nama pemilik rekening wajib diisi."
                        else -> onSave(bankName.trim(), accountNumber.trim(), accountHolder.trim())
                    }
                }
            ) { Text(if (saving) "Menyimpan..." else "Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
