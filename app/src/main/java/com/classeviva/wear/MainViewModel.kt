package com.classeviva.wear

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Immutable
data class UiState(
    val isLoggedIn: Boolean = false,
    val isDemo: Boolean = false,
    val isLoading: Boolean = false,
    val fullName: String = "",
    val error: String? = null,
    val pendingChoices: List<AccountChoice> = emptyList(),
    val grades: List<GradeItem> = emptyList(),
    val subjectAverages: List<SubjectAverage> = emptyList(),
    val overallAverage: Double? = null,
    val agenda: List<AgendaItem> = emptyList(),
    val lessons: List<LessonItem> = emptyList(),
    val updatedAtMs: Long = 0L,
    val headersConfig: ApiHeadersConfig = ApiHeadersConfig(),
    val lastDiagnostic: String = "Nessun tentativo ancora"
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application)
    private val ymdFmt = DateTimeFormatter.ofPattern("yyyyMMdd")

    private var pendingUid: String = ""
    private var pendingPass: String = ""

    private val _state = MutableStateFlow(
        UiState(
            headersConfig = store.loadHeadersConfig(),
            lastDiagnostic = store.loadLastDiagnostic()
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        val saved = store.loadSession()
        if (saved != null) {
            val cached = store.loadCache()
            val cachedGrades = cached?.grades.orEmpty()
            _state.update {
                it.copy(
                    isLoggedIn = true,
                    fullName = saved.fullName,
                    grades = cachedGrades,
                    subjectAverages = computeSubjectAverages(cachedGrades),
                    overallAverage = computeWeightedAverage(cachedGrades),
                    agenda = cached?.agenda.orEmpty(),
                    lessons = cached?.lessons.orEmpty(),
                    updatedAtMs = cached?.updatedAtEpochMs ?: 0L
                )
            }
            refreshAll()
        }
    }

    fun updateHeadersConfig(userAgent: String, devApiKey: String) {
        val cfg = ApiHeadersConfig(
            userAgent = userAgent.trim().ifBlank { ClasseVivaApi.DEFAULT_USER_AGENT },
            devApiKey = devApiKey.trim().ifBlank { ClasseVivaApi.DEFAULT_DEV_API_KEY }
        )
        store.saveHeadersConfig(cfg)
        _state.update { it.copy(headersConfig = cfg) }
    }

    fun resetHeadersConfig() {
        val cfg = ApiHeadersConfig()
        store.saveHeadersConfig(cfg)
        _state.update { it.copy(headersConfig = cfg) }
    }

    fun login(uid: String, pass: String, ident: String? = null) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank() || pass.isBlank()) {
            _state.update { it.copy(error = "Inserisci codice utente e password") }
            return
        }
        pendingUid = cleanUid
        pendingPass = pass

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val cfg = store.loadHeadersConfig()
            val result = ClasseVivaApi.login(
                uid = cleanUid,
                pass = pass,
                ident = ident,
                customHeaders = cfg,
                onDiagnostic = { diag ->
                    store.saveLastDiagnostic(diag)
                    _state.update { it.copy(lastDiagnostic = diag) }
                }
            )
            result.onSuccess { res ->
                store.saveSession(cleanUid, pass, ident, res)
                val name = listOfNotNull(res.firstName, res.lastName).joinToString(" ").trim()
                _state.update {
                    it.copy(
                        isLoggedIn = true,
                        isDemo = false,
                        pendingChoices = emptyList(),
                        fullName = name.ifBlank { "Studente" },
                        error = null
                    )
                }
                refreshAll()
            }.onFailure { err ->
                if (err is ChoicesRequiredException) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            pendingChoices = err.choices,
                            error = null
                        )
                    }
                } else {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = err.message ?: "Login fallito"
                        )
                    }
                }
            }
        }
    }

    fun selectAccountChoice(choice: AccountChoice) {
        val targetUid = choice.uid?.takeIf { it.isNotBlank() } ?: pendingUid
        login(targetUid, pendingPass, ident = choice.ident)
    }

    fun cancelChoices() {
        _state.update { it.copy(pendingChoices = emptyList(), error = null) }
    }

    fun startDemo() {
        val today = LocalDate.now()
        val demoGrades = listOf(
            GradeItem(1, "INFORMATICA", today.minusDays(2).toString(), 8.5, "8½", "Verifica pratica su condizioni e cicli", "green", false, 1, "Trimestre", "Pratico", 1.0),
            GradeItem(2, "MATEMATICA", today.minusDays(5).toString(), 7.0, "7", "Sistemi lineari e disequazioni fratte", "green", false, 1, "Trimestre", "Scritto", 1.0),
            GradeItem(3, "FISICA", today.minusDays(9).toString(), 5.5, "5½", "Moto parabolico — recuperare formule", "red", false, 1, "Trimestre", "Orale", 1.0),
            GradeItem(4, "CHIMICA", today.minusDays(12).toString(), 7.5, "7½", "Configurazione elettronica e orbitali", "green", false, 1, "Trimestre", "Orale", 1.0),
            GradeItem(5, "STORIA", today.minusDays(16).toString(), 8.0, "8", "Età repubblicana romana", "green", false, 1, "Trimestre", "Orale", 1.0),
            GradeItem(6, "INFORMATICA", today.minusDays(22).toString(), 9.0, "9", "Laboratorio Arduino e sensori", "green", false, 1, "Trimestre", "Pratico", 1.0),
            GradeItem(7, "INGLESE", today.minusDays(25).toString(), 7.25, "7+", "Reading comprehension Unit 3", "green", false, 1, "Trimestre", "Scritto", 1.0)
        )
        val demoAgenda = listOf(
            AgendaItem(10, "AGHW", today.toString() + "T08:00:00+01:00", null, true, "Esercizi pag. 142 n. 5-9", "Prof. Verdi", "MATEMATICA"),
            AgendaItem(11, "AGNT", today.plusDays(1).toString() + "T09:00:00+01:00", null, false, "Verifica scritta moto circolare", "Prof. Bianchi", "FISICA"),
            AgendaItem(12, "AGNT", today.plusDays(4).toString() + "T08:00:00+01:00", null, false, "Ripassare legami chimici cap. 4", "Prof. Rossi", "CHIMICA")
        )
        val demoLessons = listOf(
            LessonItem(20, today.toString(), 1, 1, "MATEMATICA", "Lezione", "Correzione esercizi disequazioni", "Prof. Verdi"),
            LessonItem(21, today.toString(), 2, 2, "INFORMATICA", "Laboratorio", "Variabili, input/output e condizioni", "Prof. Neri"),
            LessonItem(22, today.toString(), 4, 1, "INGLESE", "Lezione", "Listening & Speaking B1", "Prof.ssa Galli"),
            LessonItem(23, today.toString(), 5, 1, "FISICA", "Lezione", "Accelerazione centripeta", "Prof. Bianchi")
        )
        _state.update {
            it.copy(
                isLoggedIn = true,
                isDemo = true,
                isLoading = false,
                pendingChoices = emptyList(),
                fullName = "Account Demo",
                error = null,
                grades = demoGrades,
                subjectAverages = computeSubjectAverages(demoGrades),
                overallAverage = computeWeightedAverage(demoGrades),
                agenda = demoAgenda,
                lessons = demoLessons,
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    fun refreshAll() {
        if (_state.value.isDemo) {
            startDemo()
            return
        }
        val session = store.loadSession() ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val cfg = store.loadHeadersConfig()
                var token = session.token
                suspend fun <T> withAutoReauth(block: suspend (String) -> Result<T>): Result<T> {
                    val first = block(token)
                    if (first.exceptionOrNull() is UnauthorizedException) {
                        val reLogin = ClasseVivaApi.login(
                            uid = session.uid,
                            pass = session.pass,
                            ident = session.ident,
                            customHeaders = cfg
                        ).getOrElse {
                            return Result.failure(it)
                        }
                        token = reLogin.token.orEmpty()
                        store.updateToken(token)
                        return block(token)
                    }
                    return first
                }

                val today = LocalDate.now()
                val begin = today.format(ymdFmt)
                val end = today.plusDays(14).format(ymdFmt)

                val gradesRes = withAutoReauth { t -> ClasseVivaApi.getGrades(t, session.studentId, cfg) }
                val agendaRes = withAutoReauth { t -> ClasseVivaApi.getAgenda(t, session.studentId, begin, end, cfg) }
                val lessonsRes = withAutoReauth { t -> ClasseVivaApi.getLessons(t, session.studentId, begin, cfg) }

                val firstError = listOf(gradesRes, agendaRes, lessonsRes)
                    .firstNotNullOfOrNull { it.exceptionOrNull()?.message }

                val current = _state.value
                val grades = gradesRes.getOrElse { current.grades }
                val agenda = agendaRes.getOrElse { current.agenda }
                val lessons = lessonsRes.getOrElse { current.lessons }
                val nowMs = if (firstError == null) System.currentTimeMillis() else current.updatedAtMs

                if (gradesRes.isSuccess || agendaRes.isSuccess || lessonsRes.isSuccess) {
                    store.saveCache(CachedDashboard(grades, agenda, lessons, nowMs))
                }

                _state.update {
                    it.copy(
                        isLoading = false,
                        error = firstError,
                        grades = grades,
                        subjectAverages = computeSubjectAverages(grades),
                        overallAverage = computeWeightedAverage(grades),
                        agenda = agenda,
                        lessons = lessons,
                        updatedAtMs = nowMs
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(isLoading = false, error = e.message ?: "Errore di connessione")
                }
            }
        }
    }

    fun logout() {
        store.clearSession()
        _state.value = UiState(
            headersConfig = store.loadHeadersConfig(),
            lastDiagnostic = store.loadLastDiagnostic()
        )
    }

    private fun computeWeightedAverage(list: List<GradeItem>): Double? {
        val valid = list.filter {
            !it.canceled && it.decimalValue != null && (it.weightFactor ?: 1.0) > 0.0
        }
        if (valid.isEmpty()) return null
        val weightedSum = valid.sumOf { (it.decimalValue ?: 0.0) * (it.weightFactor ?: 1.0) }
        val totalWeight = valid.sumOf { it.weightFactor ?: 1.0 }
        return if (totalWeight > 0.0) weightedSum / totalWeight else null
    }

    private fun computeSubjectAverages(list: List<GradeItem>): List<SubjectAverage> {
        return list.filter { !it.canceled && !it.subjectDesc.isNullOrBlank() }
            .groupBy { it.subjectDesc.orEmpty().trim() }
            .mapNotNull { (subject, items) ->
                val avg = computeWeightedAverage(items) ?: return@mapNotNull null
                val count = items.count { it.decimalValue != null && (it.weightFactor ?: 1.0) > 0.0 }
                SubjectAverage(subject, avg, count)
            }
            .sortedByDescending { it.average }
    }
}
