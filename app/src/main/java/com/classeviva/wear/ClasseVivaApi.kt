package com.classeviva.wear

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class UnauthorizedException(message: String) : Exception(message)

object ClasseVivaApi {
    private const val BASE_URL = "https://web.spaggiari.eu/rest/"
    private const val USER_AGENT = "zorro/1.0"
    private const val DEV_API_KEY = "+zorro+"
    private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun extractStudentId(ident: String): String = ident.filter { it.isDigit() }

    private fun baseBuilder(path: String, token: String? = null): Request.Builder {
        val builder = Request.Builder()
            .url(BASE_URL + path)
            .header("User-Agent", USER_AGENT)
            .header("Z-Dev-Apikey", DEV_API_KEY)
        if (!token.isNullOrBlank()) {
            builder.header("Z-Auth-Token", token)
        }
        return builder
    }

    suspend fun login(uid: String, pass: String): Result<LoginResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = gson.toJson(LoginRequest(ident = null, pass = pass, uid = uid.trim()))
            val req = baseBuilder("v1/auth/login")
                .post(payload.toRequestBody(JSON_MEDIA))
                .build()

            client.newCall(req).execute().use { res ->
                val body = res.body?.string().orEmpty()
                if (!res.isSuccessful) {
                    val hint = if (res.code == 422 || res.code == 401 || res.code == 403) {
                        "Credenziali rifiutate (HTTP ${res.code}). Se la tua scuola richiede SPID/CIE obbligatorio, il login classico è disattivato."
                    } else {
                        "Errore server ClasseViva (HTTP ${res.code})"
                    }
                    throw Exception(hint)
                }
                val parsed = gson.fromJson(body, LoginResponse::class.java)
                if (parsed.token.isNullOrBlank() || parsed.ident.isNullOrBlank()) {
                    throw Exception(parsed.message ?: parsed.error ?: "Risposta login non valida")
                }
                parsed
            }
        }
    }

    suspend fun getGrades(token: String, studentId: String): Result<List<GradeItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = baseBuilder("v1/students/$studentId/grades", token).get().build()
                client.newCall(req).execute().use { res ->
                    checkAuth(res.code)
                    val body = res.body?.string().orEmpty()
                    gson.fromJson(body, GradesResponse::class.java).grades
                        .sortedByDescending { it.evtDate.orEmpty() }
                }
            }
        }

    suspend fun getAgenda(
        token: String,
        studentId: String,
        beginYmd: String,
        endYmd: String
    ): Result<List<AgendaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseBuilder("v1/students/$studentId/agenda/all/$beginYmd/$endYmd", token)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                checkAuth(res.code)
                val body = res.body?.string().orEmpty()
                gson.fromJson(body, AgendaResponse::class.java).agenda
                    .sortedBy { it.evtDatetimeBegin.orEmpty() }
            }
        }
    }

    suspend fun getLessons(
        token: String,
        studentId: String,
        dayYmd: String
    ): Result<List<LessonItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = baseBuilder("v1/students/$studentId/lessons/$dayYmd", token)
                .get()
                .build()
            client.newCall(req).execute().use { res ->
                checkAuth(res.code)
                val body = res.body?.string().orEmpty()
                gson.fromJson(body, LessonsResponse::class.java).lessons
                    .sortedBy { it.evtHPos ?: 99 }
            }
        }
    }

    private fun checkAuth(code: Int) {
        if (code == 401 || code == 403) {
            throw UnauthorizedException("Sessione scaduta ($code)")
        }
        if (code !in 200..299) {
            throw Exception("Errore HTTP $code")
        }
    }
}
