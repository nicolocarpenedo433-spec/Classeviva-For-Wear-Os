package com.classeviva.wear

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class UiState(
    val isLoggedIn: Boolean = false,
    val isDemo: Boolean = false,
    val isLoading: Boolean = false,
    val fullName: String = "",
    val error: String? = null,
    val grades: List<GradeItem> = emptyList(),
    val subjectAverages: List<SubjectAverage> = emptyList(),
    val overallAverage: Double? = null,
    val agenda: List<AgendaItem> = emptyList(),
    val lessons: List<LessonItem> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val store = SessionStore(application)
    private val ymdFmt = DateTimeFormatter.ofPattern("yyyyMMdd")

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        val saved = store.load()
        if (saved != null) {
            _state.update { it.copy(isLoggedIn = true, fullName = saved.fullName) }
            refreshAll()
        }
    }

    fun login(uid: String, pass: String) {
        if (uid.isBlank() || pass.isBlank()) {
            _state.update { it.copy(error = "Inserisci utente e password") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val result = ClasseVivaApi.login(uid, pass)
            result.onSuccess { res ->
                store.save(uid, pass, res)
                val name = listOfNotNull(res.firstName, res.lastName).joinToString(" ").trim()
                _state.update {
                    it.copy(
                        isLoggedIn = true,
                        isDemo = false,
                        fullName = name.ifBlank { "Studente" },
                        error = null
                    )
                }
                refreshAll()
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = err.message ?: "Login fallito"
                    )
                }
            }
        }
    }

    fun startDemo() {
        val demoGrades = listOf(
            GradeItem(1, "INFORMATICA", "2026-12-18", 8.5, "8½", "Verifica su circuiti e segnali", "green", false, 1, "Trimestre", "Scritto", 1.0),
            GradeItem(2, "MATEMATICA", "2026-12-15", 7.0, "7", "Sistemi e disequazioni", "green", false, 1, "Trimestre", "Scritto", 1.0),
            GradeItem(3, "FISICA", "2026-12-11", 5.5, "5½", "Moto parabolico - orale", "red", false, 1, "Trimestre", "Orale", 1.0),
            GradeItem(4, "CHIMICA", "2026-12-09", 7.5, "7½", "Configurazione elettronica", "green", false, 1, "Trimestre", "Orale", 1.0),
            GradeItem(5, "STORIA", "2026-12-04", 8.0, "8", "Età repubblicana romana", "green", false, 1, "Trimestre", "Orale", 1.0),
            GradeItem(6, "INFORMATICA", "2026-11-28", 9.0, "9", "Laboratorio Arduino", "green", false, 1, "Trimestre", "Pratico", 1.0)
        )
        val demoAgenda = listOf(
            AgendaItem(10, "AGNT", "2027-01-08T08:00:00+01:00", null, false, "Ripassare legami chimici cap. 4", "Prof. Rossi", "CHIMICA"),
            AgendaItem(11, "AGNT", "2027-01-11T09:00:00+01:00", null, false, "Verifica scritta moto circolare", "Prof. Bianchi", "FISICA"),
            AgendaItem(12, "AGHW", "2027-01-12T08:00:00+01:00", null, true, "Esercizi pag. 142 n. 5-9", "Prof. Verdi", "MATEMATICA")
        )
        val demoLessons = listOf(
            LessonItem(20, "2026-12-25", 1, 1, "MATEMATICA", "Lezione", "Correzione esercizi disequazioni", "Prof. Verdi"),
            LessonItem(21, "2026-12-25", 2, 2, "INFORMATICA", "Laboratorio", "Variabili, input/output e condizioni", "Prof. Neri"),
            LessonItem(22, "2026-12-25", 4, 1, "INGLESE", "Lezione", "Reading comprehension", "Prof.ssa Galli")
        )
        _state.update {
            it.copy(
                isLoggedIn = true,
                isDemo = true,
                isLoading = false,
                fullName = "Account Demo",
                error = null,
                grades = demoGrades,
                subjectAverages = computeSubjectAverages(demoGrades),
                overallAverage = computeWeightedAverage(demoGrades),
                agenda = demoAgenda,
                lessons = demoLessons
            )
        }
    }

    fun refreshAll() {
        if (_state.value.isDemo) {
            startDemo()
            return
        }
        val session = store.load() ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                var token = session.token
                suspend fun <T> withAutoReauth(block: suspend (String) -> Result<T>): Result<T> {
                    val first = block(token)
                    if (first.exceptionOrNull() is UnauthorizedException) {
                        val reLogin = ClasseVivaApi.login(session.uid, session.pass).getOrElse {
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

                val gradesRes = withAutoReauth { t -> ClasseVivaApi.getGrades(t, session.studentId) }
                val agendaRes = withAutoReauth { t -> ClasseVivaApi.getAgenda(t, session.studentId, begin, end) }
                val lessonsRes = withAutoReauth { t -> ClasseVivaApi.getLessons(t, session.studentId, begin) }

                val firstError = listOf(gradesRes, agendaRes, lessonsRes)
                    .firstNotNullOfOrNull { it.exceptionOrNull()?.message }

                val grades = gradesRes.getOrDefault(emptyList())
                _state.update {
                    it.copy(
                        isLoading = false,
                        error = firstError,
                        grades = grades,
                        subjectAverages = computeSubjectAverages(grades),
                        overallAverage = computeWeightedAverage(grades),
                        agenda = agendaRes.getOrDefault(emptyList()),
                        lessons = lessonsRes.getOrDefault(emptyList())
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
        store.clear()
        _state.value = UiState()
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
            .sortedBy { it.subject }
    }
}
