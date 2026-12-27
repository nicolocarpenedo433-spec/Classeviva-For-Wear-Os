package com.classeviva.wear

import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class UnauthorizedException(message: String) : Exception(message)

class ChoicesRequiredException(
    val choices: List<AccountChoice>,
    message: String
) : Exception(message)

data class ApiHeadersConfig(
    val userAgent: String = ClasseVivaApi.DEFAULT_USER_AGENT,
    val devApiKey: String = ClasseVivaApi.DEFAULT_DEV_API_KEY
)

object ClasseVivaApi {
    private const val BASE_URL = "https://web.spaggiari.eu/rest/"
    const val DEFAULT_USER_AGENT = "zorro/1.0"
    const val FALLBACK_USER_AGENT = "CVVS/std/4.1.7 Android/10"
    const val DEFAULT_DEV_API_KEY = "+zorro+"

    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    // serializeNulls() assicura che "ident": null venga realmente inviato nel payload JSON
    private val gson = GsonBuilder().serializeNulls().create()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun extractStudentId(ident: String): String = ident.filter { it.isDigit() }

    private fun baseBuilder(
        path: String,
        headers: ApiHeadersConfig,
        token: String? = null
    ): Request.Builder {
        val builder = Request.Builder()
            .url(BASE_URL + path)
            .header("User-Agent", headers.userAgent.ifBlank { DEFAULT_USER_AGENT })
            .header("Z-Dev-Apikey", headers.devApiKey.ifBlank { DEFAULT_DEV_API_KEY })
            .header("Accept", "application/json")
        if (!token.isNullOrBlank()) {
            builder.header("Z-Auth-Token", token)
        }
        return builder
    }

    suspend fun login(
        uid: String,
        pass: String,
        ident: String? = null,
        customHeaders: ApiHeadersConfig = ApiHeadersConfig(),
        onDiagnostic: (String) -> Unit = {}
    ): Result<LoginResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUid = uid.trim()
            val payload = gson.toJson(LoginRequest(ident = ident, pass = pass, uid = cleanUid))

            val attempts = mutableListOf(customHeaders)
            val isDefault = customHeaders.userAgent == DEFAULT_USER_AGENT &&
                customHeaders.devApiKey == DEFAULT_DEV_API_KEY
            if (isDefault) {
                attempts.add(ApiHeadersConfig(userAgent = FALLBACK_USER_AGENT, devApiKey = DEFAULT_DEV_API_KEY))
            }

            var lastCode = -1
            var lastBody = ""
            var lastErr = "Impossibile accedere a ClasseViva"

            for ((idx, cfg) in attempts.withIndex()) {
                val req = baseBuilder("v1/auth/login", cfg)
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()

                client.newCall(req).execute().use { res ->
                    lastCode = res.code
                    lastBody = res.body?.string().orEmpty()
                    val snippet = summarizeBody(lastBody)
                    onDiagnostic("HTTP ${res.code} • UA=${cfg.userAgent}\n$snippet")

                    if (res.isSuccessful) {
                        val parsed = gson.fromJson(lastBody, LoginResponse::class.java)
                        if (parsed.token.isNullOrBlank() && !parsed.choices.isNullOrEmpty()) {
                            throw ChoicesRequiredException(
                                choices = parsed.choices,
                                message = "Seleziona il profilo studente"
                            )
                        }
                        if (parsed.token.isNullOrBlank() || parsed.ident.isNullOrBlank()) {
                            throw Exception(
                                parsed.message ?: parsed.error ?: "Risposta login senza token"
                            )
                        }
                        return@runCatching parsed
                    }

                    lastErr = buildLoginErrorMessage(res.code, lastBody, cleanUid)
                    // Ritenta con l'header alternativo solo su 403
                    if (res.code != 403 || idx == attempts.lastIndex) {
                        throw Exception(lastErr)
                    }
                }
            }
            throw Exception(lastErr.ifBlank { "Errore HTTP $lastCode: ${summarizeBody(lastBody)}" })
        }
    }

    suspend fun getGrades(
        token: String,
        studentId: String,
        headers: ApiHeadersConfig = ApiHeadersConfig()
    ): Result<List<GradeItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseBuilder("v1/students/$studentId/grades", headers, token).get().build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                checkAuth(res.code, body)
                gson.fromJson(body, GradesResponse::class.java).grades
                    .sortedByDescending { it.evtDate.orEmpty() }
            }
        }
    }

    suspend fun getAgenda(
        token: String,
        studentId: String,
        beginYmd: String,
        endYmd: String,
        headers: ApiHeadersConfig = ApiHeadersConfig()
    ): Result<List<AgendaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseBuilder("v1/students/$studentId/agenda/all/$beginYmd/$endYmd", headers, token)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                checkAuth(res.code, body)
                gson.fromJson(body, AgendaResponse::class.java).agenda
                    .sortedBy { it.evtDatetimeBegin.orEmpty() }
            }
        }
    }

    suspend fun getLessons(
        token: String,
        studentId: String,
        dayYmd: String,
        headers: ApiHeadersConfig = ApiHeadersConfig()
    ): Result<List<LessonItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseBuilder("v1/students/$studentId/lessons/$dayYmd", headers, token)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                checkAuth(res.code, body)
                gson.fromJson(body, LessonsResponse::class.java).lessons
                    .sortedBy { it.evtHPos ?: 99 }
            }
        }
    }

    private fun checkAuth(code: Int, body: String) {
        if (code == 401 || code == 403) {
            throw UnauthorizedException("Sessione scaduta (HTTP $code)")
        }
        if (code !in 200..299) {
            val detail = summarizeBody(body)
            throw Exception("Errore HTTP $code${if (detail.isNotBlank()) ": $detail" else ""}")
        }
    }

    private fun buildLoginErrorMessage(code: Int, body: String, uid: String): String {
        val detail = summarizeBody(body)
        val isGCode = uid.startsWith("G", ignoreCase = true)
        return when (code) {
            403 -> buildString {
                append("HTTP 403 Forbidden")
                if (detail.isNotBlank()) append(": ").append(detail)
                append(". ")
                if (isGCode) {
                    append("Se è un codice genitore (G...) o la scuola impone SPID/CIE, prova il codice studente (S...) oppure verifica in Avanzate.")
                } else {
                    append("Il server rifiuta la chiave API/User-Agent o il login senza SPID/CIE. Vedi dettagli in Avanzate.")
                }
            }
            422, 401 -> buildString {
                append("Credenziali non valide (HTTP $code)")
                if (detail.isNotBlank()) append(": ").append(detail)
            }
            else -> buildString {
                append("Errore server (HTTP $code)")
                if (detail.isNotBlank()) append(": ").append(detail)
            }
        }
    }

    private fun summarizeBody(body: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("{")) {
            runCatching {
                val obj = JsonParser.parseString(trimmed).asJsonObject
                val keys = listOf("error", "message", "msg", "description", "error_description", "detail")
                for (k in keys) {
                    if (obj.has(k) && !obj.get(k).isJsonNull) {
                        val v = obj.get(k).asString.trim()
                        if (v.isNotBlank()) return v.take(110)
                    }
                }
            }
        }
        if (trimmed.contains("<html", ignoreCase = true) || trimmed.contains("<!doctype", ignoreCase = true)) {
            val text = trimmed
                .replace(Regex("<script[^>]*>[\s\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<style[^>]*>[\s\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\s+"), " ")
                .trim()
            return if (text.isNotBlank()) "Blocco HTML/WAF: ${text.take(80)}" else "Blocco HTML/WAF"
        }
        return trimmed.replace(Regex("\s+"), " ").take(110)
    }
}
