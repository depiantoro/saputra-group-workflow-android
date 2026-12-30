package com.workflow.ops.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.workflow.ops.core.designsystem.WorkflowSpacing
import com.workflow.ops.core.sync.SupabaseApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val SUMMARY_URL =
    "https://efkatkefvdbykbuszxon.supabase.co/functions/v1/ringkas-laporan"

private suspend fun requestSummary(context: Context): String = withContext(Dispatchers.IO) {
    try {
        val (token, _) = SupabaseApi.refresh(context)
            ?: return@withContext "Silakan keluar lalu masuk lagi."
        val conn = URL(SUMMARY_URL).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("apikey", SupabaseApi.publishableKey)
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.doOutput = true
            conn.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrElse { JSONObject() }
            if (code in 200..299) {
                json.optString("summary")
                    .ifBlank { "Ringkasan belum tersedia." }
            } else {
                json.optString("error")
                    .ifBlank { "Gagal membuat ringkasan (HTTP $code)." }
            }
        } finally {
            conn.disconnect()
        }
    } catch (_: Exception) {
        "Gagal terhubung. Periksa internet lalu coba lagi."
    }
}

@Composable
fun AiSummaryCard() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var loading by rememberSaveable { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf("") }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(WorkflowSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(WorkflowSpacing.sm)
        ) {
            Text("Analisa AI (7 hari terakhir)", style = MaterialTheme.typography.titleMedium)
            if (result.isNotBlank()) {
                Text(result, style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                enabled = !loading,
                onClick = {
                    loading = true
                    scope.launch {
                        result = requestSummary(context)
                        loading = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (loading) "Memproses..." else "Ringkas & Analisa")
            }
        }
    }
}
