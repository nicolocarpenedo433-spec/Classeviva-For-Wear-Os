package com.classeviva.wear

import android.content.Context

data class StoredSession(
    val uid: String,
    val pass: String,
    val token: String,
    val studentId: String,
    val fullName: String
)

class SessionStore(context: Context) {
    // Nota: per uso personale in test va bene; per maggiore sicurezza migrare a EncryptedSharedPreferences.
    private val prefs = context.getSharedPreferences("cvv_wear_prefs", Context.MODE_PRIVATE)

    fun save(uid: String, pass: String, res: LoginResponse) {
        val id = ClasseVivaApi.extractStudentId(res.ident.orEmpty())
        val name = listOfNotNull(res.firstName, res.lastName)
            .joinToString(" ")
            .trim()
            .ifBlank { "Studente" }
        prefs.edit()
            .putString("uid", uid.trim())
            .putString("pass", pass)
            .putString("token", res.token.orEmpty())
            .putString("studentId", id)
            .putString("fullName", name)
            .apply()
    }

    fun updateToken(token: String) {
        prefs.edit().putString("token", token).apply()
    }

    fun load(): StoredSession? {
        val uid = prefs.getString("uid", null) ?: return null
        val pass = prefs.getString("pass", null) ?: return null
        val token = prefs.getString("token", null) ?: return null
        val studentId = prefs.getString("studentId", null) ?: return null
        val fullName = prefs.getString("fullName", "Studente") ?: "Studente"
        return StoredSession(uid, pass, token, studentId, fullName)
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
