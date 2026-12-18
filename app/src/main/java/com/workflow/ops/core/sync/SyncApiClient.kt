package com.workflow.ops.core.sync

import com.workflow.ops.core.database.SyncQueueEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class RemoteSyncResult(
    val idempotencyKey: String,
    val status: String,
    val message: String
)

/**
 * Lightweight stdlib HTTP client for FastAPI POST /sync/batch (zero extra APK dependencies).
 * Configured via baseUrl + bearerToken once the backend is deployed.
 */
object SyncApiClient {
    fun pushBatch(
        baseUrl: String,
        bearerToken: String,
        items: List<SyncQueueEntity>,
        timeoutMs: Int = 15_000
    ): Result<List<RemoteSyncResult>> = runCatching {
        val endpoint = URL("${baseUrl.trimEnd('/')}/sync/batch")
        val body = JSONObject().apply {
            put("items", JSONArray().apply {
                items.forEach { item ->
                    put(JSONObject().apply {
                        put("entity_type", item.entityType)
                        put("entity_id", item.entityId)
                        put("operation", item.operation)
                        put("payload_version", item.payloadVersion)
                        put("idempotency_key", item.idempotencyKey)
                        put("payload", JSONObject())
                    })
                }
            })
        }

        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = timeoutMs
            readTimeout = timeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Authorization", "Bearer $bearerToken")
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: $text")
            }
            val parsed = JSONObject(text)
            val arr = parsed.optJSONArray("results") ?: JSONArray()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        RemoteSyncResult(
                            idempotencyKey = obj.optString("idempotency_key"),
                            status = obj.optString("status"),
                            message = obj.optString("message")
                        )
                    )
                }
            }
        } finally {
            conn.disconnect()
        }
    }
}
