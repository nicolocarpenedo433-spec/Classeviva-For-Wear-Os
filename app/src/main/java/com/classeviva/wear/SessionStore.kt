package com.classeviva.wear

import android.content.Context
import com.google.gson.Gson

data class StoredSession(
    val uid: String,
    val pass: String,
    val ident: String?,
    val token: String,
    val studentId: String,
    val fullName: String
)

class SessionStore(context: Context) {
    // Nota: per maggiore sicurezza su dispositivi condivisi migrare a EncryptedSharedPreferences.
    private val prefs = context.getSharedPreferences("cvv_wear_prefs", Context.MODE_PRIVATE)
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
            .apply()
    }

    fun updateToken(token: String) {
        prefs.edit().putString("token", token).apply()
    }

    fun loadSession(): StoredSession? {
        val uid = prefs.getString("uid", null) ?: return null
        val pass = prefs.getString("pass", null) ?: return null
        val token = prefs.getString("token", null) ?: return null
        val studentId = prefs.getString("studentId", null) ?: return null
        val ident = prefs.getString("ident", null)
        val fullName = prefs.getString("fullName", "Studente") ?: "Studente"
        return StoredSession(uid, pass, ident, token, studentId, fullName)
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

    fun loadLastDiagnostic(): String = prefs.getString("last_diag", "Nessun tentativo ancora").orEmpty()

    fun clearSession() {
        prefs.edit()
            .remove("uid")
            .remove("pass")
            .remove("ident")
            .remove("token")
            .remove("studentId")
            .remove("fullName")
            .remove("dashboard_cache")
            .apply()
    }
}
