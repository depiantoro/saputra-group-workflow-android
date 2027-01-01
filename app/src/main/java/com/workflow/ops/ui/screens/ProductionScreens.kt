package com.workflow.ops.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.workflow.ops.core.common.PayrollCalculator
import com.workflow.ops.core.common.ProductionRecordValidation
import com.workflow.ops.core.database.ProductionRecordEntity
import com.workflow.ops.core.designsystem.WorkflowSpacing
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ProductionScreen(
    records: List<ProductionRecordEntity>,
    onBack: () -> Unit,
    onSave: suspend (
        productName: String,
        shift: String,
        productionDate: String,
        targetQuantity: Long?,
        outputQuantity: Long?,
        rejectQuantity: Long?,
        materialUsage: String,
        productionCostRupiah: Long?,
        notes: String
    ) -> Result<ProductionRecordEntity>
) {
    var showEntry by remember { mutableStateOf(false) }
    val today = LocalDate.now().toString()
    val todayRecords = remember(records, today) { records.filter { it.productionDate == today } }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = WorkflowSpacing.lg)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Kembali")
                }
                Text("Produksi per Shift", style = MaterialTheme.typography.headlineSmall)
            }
            Text(
                "Input dapat disimpan offline. Catatan tersinkron saat perangkat kembali online.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(WorkflowSpacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)) {
                ProductionSummaryCard(
                    "Hasil hari ini",
                    todayRecords.sumOf { it.outputQuantity }.toString(),
                    Modifier.weight(1f)
                )
                ProductionSummaryCard(
                    "Reject hari ini",
                    todayRecords.sumOf { it.rejectQuantity }.toString(),
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(WorkflowSpacing.sm))
            ProductionSummaryCard(
                "Biaya produksi hari ini",
                PayrollCalculator.formatRupiah(todayRecords.sumOf { it.productionCostRupiah }),
                Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(WorkflowSpacing.md))
            Button(onClick = { showEntry = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Text(" Catat hasil shift")
            }

            if (records.isEmpty()) {
                Text(
                    "Belum ada catatan produksi.",
                    modifier = Modifier.padding(vertical = WorkflowSpacing.lg),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
                ) {
                    items(records, key = { it.id }) { record ->
                        ProductionRecordCard(record)
                    }
                    item { Spacer(Modifier.height(WorkflowSpacing.lg)) }
                }
            }
        }
    }

    if (showEntry) {
        ProductionRecordDialog(
            onDismiss = { showEntry = false },
            onSave = onSave,
            onSaved = { showEntry = false }
        )
    }
}

@Composable
private fun ProductionSummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(WorkflowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun ProductionRecordCard(record: ProductionRecordEntity) {
    Card {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WorkflowSpacing.md),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(record.productName, style = MaterialTheme.typography.titleMedium)
            Text(
                "${record.productionDate} • Shift ${record.shift} • ${record.createdByName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Target ${record.targetQuantity} • Hasil ${record.outputQuantity} • Reject ${record.rejectQuantity}",
                style = MaterialTheme.typography.bodyMedium
            )
            if (record.materialUsage.isNotBlank()) Text("Bahan: ${record.materialUsage}")
            Text("Biaya produksi: ${PayrollCalculator.formatRupiah(record.productionCostRupiah)}")
            if (record.notes.isNotBlank()) Text(record.notes, style = MaterialTheme.typography.bodySmall)
            Text(
                when (record.syncStatus) {
                    "SYNCED" -> "Tersinkron"
                    "PENDING" -> "Menunggu sinkronisasi"
                    else -> "Perlu tinjauan sinkronisasi"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProductionRecordDialog(
    onDismiss: () -> Unit,
    onSave: suspend (
        String, String, String, Long?, Long?, Long?, String, Long?, String
    ) -> Result<ProductionRecordEntity>,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var productName by rememberSaveable { mutableStateOf("") }
    var shift by rememberSaveable { mutableStateOf(ProductionRecordValidation.shifts.first()) }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var target by rememberSaveable { mutableStateOf("") }
    var output by rememberSaveable { mutableStateOf("") }
    var reject by rememberSaveable { mutableStateOf("0") }
    var materialUsage by rememberSaveable { mutableStateOf("") }
    var cost by rememberSaveable { mutableStateOf("0") }
    var notes by rememberSaveable { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    fun submit() {
        val targetValue = target.toLongOrNull()
        val outputValue = output.toLongOrNull()
        val rejectValue = reject.toLongOrNull()
        val costValue = cost.toLongOrNull()
        validationError = ProductionRecordValidation.error(
            productName,
            shift,
            date,
            targetValue,
            outputValue,
            rejectValue,
            materialUsage,
            costValue,
            notes
        )
        if (validationError != null) return

        scope.launch {
            saving = true
            onSave(
                productName,
                shift,
                date,
                targetValue,
                outputValue,
                rejectValue,
                materialUsage,
                costValue,
                notes
            ).onSuccess {
                onSaved()
            }.onFailure {
                validationError = it.message ?: "Catatan produksi gagal disimpan."
            }
            saving = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Catat hasil produksi") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
            ) {
                OutlinedTextField(
                    value = productName,
                    onValueChange = { productName = it },
                    label = { Text("Nama produk *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ProductionRecordValidation.shifts.forEach { option ->
                        FilterChip(
                            selected = shift == option,
                            onClick = { shift = option },
                            label = { Text(option) }
                        )
                    }
                }
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Tanggal (YYYY-MM-DD) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ProductionNumberField("Target *", target, { target = it })
                ProductionNumberField("Hasil baik *", output, { output = it })
                ProductionNumberField("Jumlah reject", reject, { reject = it })
                OutlinedTextField(
                    value = materialUsage,
                    onValueChange = { materialUsage = it },
                    label = { Text("Pemakaian bahan") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                ProductionNumberField("Biaya produksi (Rp)", cost, { cost = it })
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                validationError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = !saving, onClick = ::submit) {
                Text(if (saving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun ProductionNumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.filter(Char::isDigit)) },
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
