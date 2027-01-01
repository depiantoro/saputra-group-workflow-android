package com.workflow.ops.core.sync

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class CloudUser(
    val id: String,
    val fullName: String,
    val role: String,
    val departmentId: String?,
    val employeeId: String?,
    val mustChangePassword: Boolean
)

data class ActivatedCloudAccount(val userId: String, val temporaryPassword: String)

/** Klien Supabase (Auth + REST). Publishable key aman ditanam; akses dibatasi RLS. */
object SupabaseApi {
    private const val BASE = "https://efkatkefvdbykbuszxon.supabase.co"
    private const val KEY = "sb_publishable_GB7Kk3UUMLyzz09mlSuNOw_iXUaUcf5"

    // Token disimpan terenkripsi (AES256). Migrasi otomatis dari prefs lama yang polos.
    private fun prefs(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        val secure = EncryptedSharedPreferences.create(
            context, "cloud_auth_secure", masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        val legacy = context.getSharedPreferences("cloud_auth", Context.MODE_PRIVATE)
        if (legacy.contains("access")) {
            secure.edit()
                .putString("access", legacy.getString("access", null))
                .putString("refresh", legacy.getString("refresh", null))
                .putString("uid", legacy.getString("uid", null))
                .apply()
            legacy.edit().clear().apply()
        }
        return secure
    }

    private fun http(method: String, path: String, token: String?, body: String? = null, prefer: String? = null): String {
        val conn = URL(BASE + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("apikey", KEY)
            if (token != null) conn.setRequestProperty("Authorization", "Bearer $token")
            if (prefer != null) conn.setRequestProperty("Prefer", prefer)
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = try {
                    JSONObject(text).optString("error").ifBlank {
                        JSONObject(text).optString("message")
                    }
                } catch (_: Exception) {
                    text
                }
                throw IllegalStateException(message.ifBlank { "Permintaan gagal (HTTP $code)." })
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun saveTokens(context: Context, json: JSONObject) {
        prefs(context).edit()
            .putString("access", json.getString("access_token"))
            .putString("refresh", json.getString("refresh_token"))
            .putString("uid", json.getJSONObject("user").getString("id"))
            .apply()
    }

    private fun profile(token: String, uid: String): CloudUser {
        val rows = JSONArray(
            http("GET", "/rest/v1/profiles?select=id,full_name,role,department_id,is_active&id=eq.$uid", token)
        )
        check(rows.length() == 1) { "Profil akun tidak ditemukan." }
        val p = rows.getJSONObject(0)
        check(p.getBoolean("is_active")) { "Akun belum diaktifkan. Hubungi Owner." }
        val dept = if (p.isNull("department_id")) null else p.getString("department_id")

        val employeeId = try {
            val optionalRows = JSONArray(
                http("GET", "/rest/v1/profiles?select=employee_id&id=eq.$uid", token)
            )
            if (optionalRows.length() == 1) {
                val employee = optionalRows.getJSONObject(0)
                if (employee.isNull("employee_id")) null else employee.getString("employee_id")
            } else null
        } catch (_: IllegalStateException) {
            null
        }
        val mustChangePassword = try {
            val optionalRows = JSONArray(
                http("GET", "/rest/v1/profiles?select=must_change_password&id=eq.$uid", token)
            )
            optionalRows.length() == 1 &&
                optionalRows.getJSONObject(0).optBoolean("must_change_password", false)
        } catch (_: IllegalStateException) {
            false
        }
        return CloudUser(
            uid,
            p.optString("full_name"),
            p.getString("role"),
            dept,
            employeeId,
            mustChangePassword
        )
    }

    suspend fun signIn(context: Context, email: String, password: String): CloudUser = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email).put("password", password).toString()
        val json = try {
            JSONObject(http("POST", "/auth/v1/token?grant_type=password", null, body))
        } catch (e: IllegalStateException) {
            throw IllegalArgumentException("Email atau kata sandi tidak sesuai.")
        } catch (e: java.io.IOException) {
            throw IllegalStateException("Tidak bisa terhubung. Login memerlukan internet.")
        }
        val uid = json.getJSONObject("user").getString("id")
        val user = try {
            profile(json.getString("access_token"), uid)
        } catch (e: IllegalStateException) {
            val message = e.message.orEmpty()
            if (message.contains("HTTP 400") ||
                message.contains("42703") ||
                message.contains("does not exist")
            ) {
                throw IllegalStateException("Konfigurasi akun server belum diperbarui. Hubungi administrator.")
            }
            throw e
        }
        saveTokens(context, json)
        user
    }

    fun signOut(context: Context) = prefs(context).edit().clear().apply()

    fun userId(context: Context): String? = prefs(context).getString("uid", null)

    suspend fun activateEmployeeAccount(
        context: Context,
        employeeId: String,
        fullName: String,
        email: String,
        role: String,
        departmentId: String?
    ): ActivatedCloudAccount = withContext(Dispatchers.IO) {
        val token = prefs(context).getString("access", null)
            ?: throw IllegalStateException("Sesi login tidak ditemukan. Silakan masuk kembali.")
        val body = JSONObject()
            .put("employee_id", employeeId)
            .put("full_name", fullName)
            .put("email", email)
            .put("role", role)
            .put("department_id", departmentId ?: JSONObject.NULL)
            .toString()
        val response = JSONObject(
            http("POST", "/functions/v1/create-user", token, body)
        )
        ActivatedCloudAccount(
            userId = response.getString("user_id"),
            temporaryPassword = response.getString("temporary_password")
        )
    }

    suspend fun changePassword(context: Context, newPassword: String): Unit = withContext(Dispatchers.IO) {
        val token = prefs(context).getString("access", null)
            ?: throw IllegalStateException("Sesi login tidak ditemukan. Silakan masuk kembali.")
        val body = JSONObject().put("new_password", newPassword).toString()
        http("POST", "/functions/v1/change-password", token, body)
        Unit
    }

    /** Perbarui token lalu ambil profil. Dipanggil dari SyncWorker (thread IO). */
    fun refresh(context: Context): Pair<String, CloudUser>? {
        val old = prefs(context).getString("refresh", null) ?: return null
        val body = JSONObject().put("refresh_token", old).toString()
        val json = JSONObject(http("POST", "/auth/v1/token?grant_type=refresh_token", null, body))
        saveTokens(context, json)
        val token = json.getString("access_token")
        return token to profile(token, json.getJSONObject("user").getString("id"))
    }

    fun pushReport(token: String, report: JSONObject) {
        http("POST", "/rest/v1/reports?on_conflict=id", token, report.toString(), "resolution=ignore-duplicates,return=minimal")
    }

    /** Kirim hasil pemeriksaan. False bila server tidak mengubah baris apa pun. */
    fun reviewReport(token: String, id: String, status: String, note: String?): Boolean {
        val body = JSONObject().put("status", status).put("revision_note", note ?: JSONObject.NULL)
        val result = http("PATCH", "/rest/v1/reports?id=eq.$id", token, body.toString(), "return=representation")
        return JSONArray(result).length() > 0
    }

    /** Kirim perbaikan laporan oleh pembuatnya. False bila tidak ada baris yang berubah. */
    fun resubmitReport(token: String, id: String, fields: JSONObject): Boolean {
        val result = http("PATCH", "/rest/v1/reports?id=eq.$id", token, fields.toString(), "return=representation")
        return JSONArray(result).length() > 0
    }

    fun fetchReports(token: String): JSONArray {
        val order = URLEncoder.encode("created_at.desc", "UTF-8")
        return JSONArray(http("GET", "/rest/v1/reports?select=*&order=$order&limit=200", token))
    }

    fun pushProductionRecord(token: String, record: JSONObject): JSONObject {
        val body = JSONObject()
            .put("action", "create")
            .put("record", record)
            .toString()
        return JSONObject(http("POST", "/functions/v1/production", token, body))
    }

    fun fetchProductionRecords(token: String): JSONArray {
        val response = JSONObject(http("GET", "/functions/v1/production", token))
        return response.getJSONArray("data")
    }

    fun pushFinanceTransaction(token: String, transaction: JSONObject): JSONObject {
        val body = JSONObject()
            .put("action", "create_transaction")
            .put("id", transaction.getString("id"))
            .put("transaction_type", transaction.getString("transaction_type"))
            .put("category", transaction.getString("category"))
            .put("amount_rupiah", transaction.getLong("amount_rupiah"))
            .put("description", transaction.getString("description"))
            .put("occurred_at", transaction.getString("occurred_at"))
            .toString()
        return JSONObject(http("POST", "/functions/v1/finance", token, body))
    }

    fun fetchFinanceTransactions(token: String): JSONArray {
        val all = JSONArray()
        var offset = 0
        while (true) {
            val response = JSONObject(
                http(
                    "GET",
                    "/functions/v1/finance?resource=transactions&offset=$offset",
                    token
                )
            )
            val page = response.getJSONArray("data")
            for (index in 0 until page.length()) all.put(page.getJSONObject(index))
            if (page.length() < 500) return all
            offset += page.length()
            if (offset >= 10_000) {
                throw IllegalStateException("Data keuangan melebihi 10.000 transaksi.")
            }
        }
    }
}
