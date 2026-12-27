package com.classeviva.wear

import android.content.Context
import com.google.gson.Gson

data class StoredSession(
    val uid: String,
    val pass: String,
    val ident: String?,
    val token: String,
    val studentId: String,
    val fullName: String,
    val isManualToken: Boolean = false
)

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("cvv_wear_v3_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    fun saveSession(uid: String, pass: String, selectedIdent: String?, res: LoginResponse) {
        val finalIdent = res.ident.orEmpty().ifBlank { selectedIdent.orEmpty() }
        val id = ClasseVivaApi.extractStudentId(finalIdent)
        val name = listOfNotNull(res.firstName, res.lastName)
            .joinToString(" ")
            .trim()
            .ifBlank { "Studente" }
        prefs.edit()
            .putString("uid", uid.trim())
            .putString("pass", pass)
            .putString("ident", selectedIdent)
            .putString("token", res.token.orEmpty())
            .putString("studentId", id)
            .putString("fullName", name)
            .putBoolean("manual_token", false)
            .apply()
    }

    fun saveManualTokenSession(token: String, studentId: String, displayName: String) {
        prefs.edit()
            .putString("uid", "")
            .putString("pass", "")
            .putString("ident", null)
            .putString("token", token.trim())
            .putString("studentId", studentId.filter { it.isDigit() })
            .putString("fullName", displayName.trim().ifBlank { "Studente" })
            .putBoolean("manual_token", true)
            .apply()
    }

    fun updateToken(token: String) {
        prefs.edit().putString("token", token).apply()
    }

    fun loadSession(): StoredSession? {
        val token = prefs.getString("token", null) ?: return null
        val studentId = prefs.getString("studentId", null) ?: return null
        if (token.isBlank() || studentId.isBlank()) return null
        val uid = prefs.getString("uid", "").orEmpty()
        val pass = prefs.getString("pass", "").orEmpty()
        val ident = prefs.getString("ident", null)
        val fullName = prefs.getString("fullName", "Studente") ?: "Studente"
        val isManual = prefs.getBoolean("manual_token", false)
        return StoredSession(uid, pass, ident, token, studentId, fullName, isManual)
    }

    fun saveCache(data: CachedDashboard) {
        runCatching {
            prefs.edit().putString("dashboard_cache", gson.toJson(data)).apply()
        }
    }

    fun loadCache(): CachedDashboard? = runCatching {
        val raw = prefs.getString("dashboard_cache", null) ?: return null
        gson.fromJson(raw, CachedDashboard::class.java)
    }.getOrNull()

    fun saveKnownGradeKeys(keys: Set<String>) {
        prefs.edit().putStringSet("known_grade_keys", keys.toSet()).apply()
    }

    fun loadKnownGradeKeys(): Set<String> =
        prefs.getStringSet("known_grade_keys", emptySet())?.toSet().orEmpty()

    fun saveUnreadGradeKeys(keys: Set<String>) {
        prefs.edit().putStringSet("unread_grade_keys", keys.toSet()).apply()
    }

    fun loadUnreadGradeKeys(): Set<String> =
        prefs.getStringSet("unread_grade_keys", emptySet())?.toSet().orEmpty()

    fun saveKnownTestKeys(keys: Set<String>) {
        prefs.edit().putStringSet("known_test_keys", keys.toSet()).apply()
    }

    fun loadKnownTestKeys(): Set<String> =
        prefs.getStringSet("known_test_keys", emptySet())?.toSet().orEmpty()

    fun saveNotifSettings(settings: NotificationSettings) {
        prefs.edit()
            .putBoolean("notif_grades", settings.gradesEnabled)
            .putBoolean("notif_tests", settings.testsEnabled)
            .putInt("notif_interval_min", settings.intervalMinutes.coerceAtLeast(15))
            .apply()
    }

    fun loadNotifSettings(): NotificationSettings = NotificationSettings(
        gradesEnabled = prefs.getBoolean("notif_grades", true),
        testsEnabled = prefs.getBoolean("notif_tests", true),
        intervalMinutes = prefs.getInt("notif_interval_min", 30).coerceAtLeast(15)
    )

    fun saveLastBgCheckMs(ms: Long) {
        prefs.edit().putLong("last_bg_check_ms", ms).apply()
    }

    fun loadLastBgCheckMs(): Long = prefs.getLong("last_bg_check_ms", 0L)

    fun saveHeadersConfig(config: ApiHeadersConfig) {
        prefs.edit()
            .putString("custom_ua", config.userAgent.trim())
            .putString("custom_apikey", config.devApiKey.trim())
            .apply()
    }

    fun loadHeadersConfig(): ApiHeadersConfig {
        val ua = prefs.getString("custom_ua", null).orEmpty()
            .ifBlank { ClasseVivaApi.DEFAULT_USER_AGENT }
        val key = prefs.getString("custom_apikey", null).orEmpty()
            .ifBlank { ClasseVivaApi.DEFAULT_DEV_API_KEY }
        return ApiHeadersConfig(userAgent = ua, devApiKey = key)
    }

    fun saveLastDiagnostic(text: String) {
        prefs.edit().putString("last_diag", text).apply()
    }

    fun loadLastDiagnostic(): String =
        prefs.getString("last_diag", "Nessun tentativo ancora").orEmpty()

    fun clearSession() {
        prefs.edit()
            .remove("uid")
            .remove("pass")
            .remove("ident")
            .remove("token")
            .remove("studentId")
            .remove("fullName")
            .remove("manual_token")
            .remove("dashboard_cache")
            .remove("known_grade_keys")
            .remove("unread_grade_keys")
            .remove("known_test_keys")
            .remove("last_bg_check_ms")
            .apply()
    }
}
