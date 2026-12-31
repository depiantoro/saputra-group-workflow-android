package com.workflow.ops.core.security

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.workflow.ops.core.common.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(name = "workflow_session")

data class ActiveSession(
    val userId: String,
    val organizationId: String,
    val fullName: String,
    val email: String,
    val role: UserRole,
    val departmentId: String?,
    val expiresAtMillis: Long,
    val darkModeEnabled: Boolean = false,
    val mustChangePassword: Boolean = false
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean = nowMillis >= expiresAtMillis
}

class SessionManager(private val context: Context) {
    private object Keys {
        val USER_ID = stringPreferencesKey("user_id")
        val ORG_ID = stringPreferencesKey("org_id")
        val FULL_NAME = stringPreferencesKey("full_name")
        val EMAIL = stringPreferencesKey("email")
        val ROLE = stringPreferencesKey("role")
        val DEPT_ID = stringPreferencesKey("dept_id")
        val EXPIRES_AT = longPreferencesKey("expires_at")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val MUST_CHANGE_PASSWORD = booleanPreferencesKey("must_change_password")
    }

    val darkModeFlow: Flow<Boolean> = context.sessionDataStore.data.map { it[Keys.DARK_MODE] ?: false }

    val sessionFlow: Flow<ActiveSession?> = context.sessionDataStore.data.map { prefs ->
        val userId = prefs[Keys.USER_ID] ?: return@map null
        val orgId = prefs[Keys.ORG_ID] ?: return@map null
        val expiresAt = prefs[Keys.EXPIRES_AT] ?: 0L
        val session = ActiveSession(
            userId = userId,
            organizationId = orgId,
            fullName = prefs[Keys.FULL_NAME].orEmpty(),
            email = prefs[Keys.EMAIL].orEmpty(),
            role = UserRole.fromName(prefs[Keys.ROLE].orEmpty()),
            departmentId = prefs[Keys.DEPT_ID],
            expiresAtMillis = expiresAt,
            darkModeEnabled = prefs[Keys.DARK_MODE] ?: false,
            mustChangePassword = prefs[Keys.MUST_CHANGE_PASSWORD] ?: false
        )
        if (session.isExpired()) null else session
    }

    suspend fun saveSession(
        userId: String,
        organizationId: String,
        fullName: String,
        email: String,
        role: UserRole,
        departmentId: String?,
        mustChangePassword: Boolean = false,
        ttlMillis: Long = 12L * 60 * 60 * 1000 // 12 hours session expiry
    ) {
        context.sessionDataStore.edit { prefs ->
            prefs[Keys.USER_ID] = userId
            prefs[Keys.ORG_ID] = organizationId
            prefs[Keys.FULL_NAME] = fullName
            prefs[Keys.EMAIL] = email
            prefs[Keys.ROLE] = role.name
            if (departmentId != null) prefs[Keys.DEPT_ID] = departmentId else prefs.remove(Keys.DEPT_ID)
            prefs[Keys.EXPIRES_AT] = System.currentTimeMillis() + ttlMillis
            prefs[Keys.MUST_CHANGE_PASSWORD] = mustChangePassword
        }
    }

    suspend fun markPasswordChanged() {
        context.sessionDataStore.edit { it[Keys.MUST_CHANGE_PASSWORD] = false }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.sessionDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun clearSession() {
        context.sessionDataStore.edit { prefs ->
            val keepDark = prefs[Keys.DARK_MODE] ?: false
            prefs.clear()
            prefs[Keys.DARK_MODE] = keepDark
        }
    }
}
