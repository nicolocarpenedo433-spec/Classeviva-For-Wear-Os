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
    val isLessonsLoading: Boolean = false,
    val fullName: String = "",
    val error: String? = null,
    val pendingChoices: List<AccountChoice> = emptyList(),
    val grades: List<GradeItem> = emptyList(),
    val unreadGradeKeys: Set<String> = emptySet(),
    val subjectAverages: List<SubjectAverage> = emptyList(),
    val overallAverage: Double? = null,
    val availablePeriods: List<Int> = emptyList(),
    val agenda: List<AgendaItem> = emptyList(),
    val lessons: List<LessonItem> = emptyList(),
    val lessonsDate: LocalDate = LocalDate.now(),
    val absences: List<AbsenceItem> = emptyList(),
    val notes: List<NoteItem> = emptyList(),
    val notices: List<NoticeItem> = emptyList(),
    val updatedAtMs: Long = 0L,
    val lastBgCheckMs: Long = 0L,
    val headersConfig: ApiHeadersConfig = ApiHeadersConfig(),
    val notifSettings: NotificationSettings = NotificationSettings(),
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
            notifSettings = store.loadNotifSettings(),
            lastDiagnostic = store.loadLastDiagnostic(),
            lastBgCheckMs = store.loadLastBgCheckMs(),
            unreadGradeKeys = store.loadUnreadGradeKeys()
        )
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        NotificationHelper.ensureChannels(application)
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
                    availablePeriods = extractPeriods(cachedGrades),
                    agenda = cached?.agenda.orEmpty(),
                    lessons = cached?.lessons.orEmpty(),
                    absences = cached?.absences.orEmpty(),
                    notes = cached?.notes.orEmpty(),
                    notices = cached?.notices.orEmpty(),
                    updatedAtMs = cached?.updatedAtEpochMs ?: 0L
                )
            }
            WorkScheduler.syncSchedule(application, store.loadNotifSettings())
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

    fun updateNotifSettings(settings: NotificationSettings) {
        val clean = settings.copy(intervalMinutes = settings.intervalMinutes.coerceAtLeast(15))
        store.saveNotifSettings(clean)
        _state.update { it.copy(notifSettings = clean) }
        if (!_state.value.isDemo && _state.value.isLoggedIn) {
            WorkScheduler.syncSchedule(getApplication(), clean)
        }
    }

    fun markGradesAsRead() {
        if (_state.value.unreadGradeKeys.isEmpty()) return
        store.saveUnreadGradeKeys(emptySet())
        _state.update { it.copy(unreadGradeKeys = emptySet()) }
    }

    fun sendTestNotification() {
        NotificationHelper.sendTestNotification(getApplication())
    }

    fun triggerBackgroundCheckNow() {
        if (_state.value.isDemo) {
            NotificationHelper.sendTestNotification(getApplication())
            return
        }
        WorkScheduler.runNow(getApplication())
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
                WorkScheduler.syncSchedule(getApplication(), store.loadNotifSettings())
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

    fun loginWithManualToken(token: String, studentId: String) {
        val cleanToken = token.trim()
        val cleanId = studentId.filter { it.isDigit() }
        if (cleanToken.isBlank() || cleanId.isBlank()) {
            _state.update { it.copy(error = "Inserisci sia il token che l'ID numerico studente") }
            return
        }
        store.saveManualTokenSession(cleanToken, cleanId, "Studente #$cleanId")
        _state.update {
            it.copy(
                isLoggedIn = true,
                isDemo = false,
                fullName = "Studente #$cleanId",
                error = null
            )
        }
        WorkScheduler.syncSchedule(getApplication(), store.loadNotifSettings())
        refreshAll()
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
            GradeItem(1, "INFORMATICA", today.minusDays(1).toString(), 8.5, "8½", "Verifica pratica su condizioni e cicli", "green", false, 1, "1° Periodo", "Pratico", 1.0),
            GradeItem(2, "INFORMATICA", today.minusDays(14).toString(), 7.5, "7½", "Introduzione alle variabili", "green", false, 1, "1° Periodo", "Scritto", 1.0),
            GradeItem(3, "INFORMATICA", today.minusDays(28).toString(), 9.0, "9", "Laboratorio circuiti e sensori", "green", false, 1, "1° Periodo", "Pratico", 1.0),
            GradeItem(4, "MATEMATICA", today.minusDays(4).toString(), 7.0, "7", "Sistemi lineari e disequazioni fratte", "green", false, 1, "1° Periodo", "Scritto", 1.0),
            GradeItem(5, "MATEMATICA", today.minusDays(21).toString(), 6.5, "6½", "Scomposizione polinomi", "green", false, 1, "1° Periodo", "Orale", 1.0),
            GradeItem(6, "FISICA", today.minusDays(8).toString(), 5.5, "5½", "Moto parabolico — rivedere formule inverse", "red", false, 1, "1° Periodo", "Orale", 1.0),
            GradeItem(7, "FISICA", today.minusDays(24).toString(), 6.25, "6+", "Vettori e forze", "green", false, 1, "1° Periodo", "Scritto", 1.0),
            GradeItem(8, "CHIMICA", today.minusDays(11).toString(), 7.5, "7½", "Configurazione elettronica e orbitali", "green", false, 1, "1° Periodo", "Orale", 1.0),
            GradeItem(9, "STORIA", today.minusDays(15).toString(), 8.0, "8", "Età repubblicana romana", "green", false, 1, "1° Periodo", "Orale", 1.0),
            GradeItem(10, "INGLESE", today.minusDays(19).toString(), 7.25, "7+", "Reading comprehension Unit 3", "green", false, 1, "1° Periodo", "Scritto", 1.0),
            GradeItem(11, "ITALIANO", today.minusDays(32).toString(), 6.0, "6", "Analisi del testo poetico", "green", false, 1, "1° Periodo", "Scritto", 1.0)
        )
        val demoAgenda = listOf(
            AgendaItem(101, "AGHW", today.toString() + "T08:00:00+01:00", null, true, "Esercizi pag. 142 n. 5-9", "Prof. Verdi", "MATEMATICA"),
            AgendaItem(102, "AGNT", today.plusDays(1).toString() + "T09:00:00+01:00", null, false, "Verifica scritta moto circolare uniforme", "Prof. Bianchi", "FISICA"),
            AgendaItem(103, "AGNT", today.plusDays(4).toString() + "T08:00:00+01:00", null, false, "Interrogazione legami chimici cap. 4", "Prof. Rossi", "CHIMICA"),
            AgendaItem(104, "AGHW", today.plusDays(6).toString() + "T08:00:00+01:00", null, true, "Study grammar summary Unit 4", "Prof.ssa Galli", "INGLESE")
        )
        val demoLessons = listOf(
            LessonItem(201, today.toString(), 1, 1, "MATEMATICA", "Lezione", "Correzione esercizi disequazioni", "Prof. Verdi"),
            LessonItem(202, today.toString(), 2, 2, "INFORMATICA", "Laboratorio", "Variabili, input/output e condizioni", "Prof. Neri"),
            LessonItem(203, today.toString(), 4, 1, "INGLESE", "Lezione", "Listening & Speaking B1", "Prof.ssa Galli"),
            LessonItem(204, today.toString(), 5, 1, "FISICA", "Lezione", "Accelerazione centripeta", "Prof. Bianchi")
        )
        val demoAbsences = listOf(
            AbsenceItem(301, "ABA0", today.minusDays(18).toString(), null, 1.0, true, "A", "Motivi di salute"),
            AbsenceItem(302, "ABR0", today.minusDays(6).toString(), 2, 1.0, false, null, null),
            AbsenceItem(303, "ABU0", today.minusDays(30).toString(), 5, 1.0, true, "B", "Visita medica")
        )
        val demoNotes = listOf(
            NoteItem(401, "Annotazione", "Ottima partecipazione durante l'esercitazione in laboratorio.", today.minusDays(5).toString(), "Prof. Neri", true),
            NoteItem(402, "Richiamo", "Ricordarsi il quaderno di fisica per gli esercizi.", today.minusDays(16).toString(), "Prof. Bianchi", false)
        )
        val demoNotices = listOf(
            NoticeItem(501, "Orario ricevimento genitori", "Circolare", today.minusDays(2).toString(), today.minusDays(2).toString(), false),
            NoticeItem(502, "Assemblea d'istituto del mese", "Studenti", today.minusDays(7).toString(), today.minusDays(7).toString(), true),
            NoticeItem(503, "Avviso laboratorio informatica", "Didattica", today.minusDays(12).toString(), today.minusDays(12).toString(), true)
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
                unreadGradeKeys = setOf(demoGrades.first().uniqueKey()),
                subjectAverages = computeSubjectAverages(demoGrades),
                overallAverage = computeWeightedAverage(demoGrades),
                availablePeriods = extractPeriods(demoGrades),
                agenda = demoAgenda,
                lessons = demoLessons,
                lessonsDate = today,
                absences = demoAbsences,
                notes = demoNotes,
                notices = demoNotices,
                updatedAtMs = System.currentTimeMillis()
            )
        }
    }

    fun changeLessonsDate(offsetDays: Long) {
        val nextDate = _state.value.lessonsDate.plusDays(offsetDays)
        _state.update { it.copy(lessonsDate = nextDate) }
        if (_state.value.isDemo) {
            val demo = listOf(
                LessonItem(210, nextDate.toString(), 1, 1, "STORIA", "Lezione", "Ripasso capitolo precedente", "Prof. Ferri"),
                LessonItem(211, nextDate.toString(), 2, 2, "CHIMICA", "Laboratorio", "Osservazioni e scheda pratica", "Prof. Rossi"),
                LessonItem(212, nextDate.toString(), 4, 1, "ITALIANO", "Lezione", "Commento testo narrativo", "Prof.ssa Conti")
            )
            _state.update { it.copy(lessons = demo, isLessonsLoading = false) }
            return
        }
        val session = store.loadSession() ?: return
        viewModelScope.launch {
            _state.update { it.copy(isLessonsLoading = true) }
            val cfg = store.loadHeadersConfig()
            val res = ClasseVivaApi.getLessons(session.token, session.studentId, nextDate.format(ymdFmt), cfg)
            _state.update {
                it.copy(
                    isLessonsLoading = false,
                    lessons = res.getOrDefault(emptyList())
                )
            }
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
                    if (first.exceptionOrNull() is UnauthorizedException && !session.isManualToken && session.uid.isNotBlank()) {
                        val reLogin = ClasseVivaApi.login(
                            uid = session.uid,
                            pass = session.pass,
                            ident = session.ident,
                            customHeaders = cfg
                        ).getOrElse { return Result.failure(it) }
                        token = reLogin.token.orEmpty()
                        store.updateToken(token)
                        return block(token)
                    }
                    return first
                }

                val today = LocalDate.now()
                val begin = today.format(ymdFmt)
                val end = today.plusDays(21).format(ymdFmt)
                val lessonDay = _state.value.lessonsDate.format(ymdFmt)

                val gradesRes = withAutoReauth { t -> ClasseVivaApi.getGrades(t, session.studentId, cfg) }
                val agendaRes = withAutoReauth { t -> ClasseVivaApi.getAgenda(t, session.studentId, begin, end, cfg) }
                val lessonsRes = withAutoReauth { t -> ClasseVivaApi.getLessons(t, session.studentId, lessonDay, cfg) }
                val absencesRes = withAutoReauth { t -> ClasseVivaApi.getAbsences(t, session.studentId, cfg) }
                val notesRes = withAutoReauth { t -> ClasseVivaApi.getNotes(t, session.studentId, cfg) }
                val noticesRes = withAutoReauth { t -> ClasseVivaApi.getNoticeboard(t, session.studentId, cfg) }

                val current = _state.value
                val grades = gradesRes.getOrElse { current.grades }
                val agenda = agendaRes.getOrElse { current.agenda }
                val lessons = lessonsRes.getOrElse { current.lessons }
                val absences = absencesRes.getOrElse { current.absences }
                val notes = notesRes.getOrElse { current.notes }
                val notices = noticesRes.getOrElse { current.notices }

                // Se ci sono voti mai visti dopo la prima sync, segna e notifica subito
                if (gradesRes.isSuccess) {
                    val activeGrades = grades.filter { !it.canceled }
                    val knownKeys = store.loadKnownGradeKeys()
                    val currentKeys = activeGrades.map { it.uniqueKey() }.toSet()
                    if (knownKeys.isEmpty()) {
                        store.saveKnownGradeKeys(currentKeys)
                    } else {
                        val freshNew = activeGrades.filter { it.uniqueKey() !in knownKeys }
                        if (freshNew.isNotEmpty()) {
                            val unread = store.loadUnreadGradeKeys().toMutableSet()
                            unread.addAll(freshNew.map { it.uniqueKey() })
                            store.saveUnreadGradeKeys(unread)
                            store.saveKnownGradeKeys(knownKeys + currentKeys)
                            if (store.loadNotifSettings().gradesEnabled) {
                                NotificationHelper.notifyNewGrades(
                                    getApplication(),
                                    freshNew,
                                    computeWeightedAverage(activeGrades)
                                )
                            }
                        } else {
                            store.saveKnownGradeKeys(knownKeys + currentKeys)
                        }
                    }
                }

                val criticalError = listOf(gradesRes, agendaRes, lessonsRes)
                    .firstNotNullOfOrNull { it.exceptionOrNull()?.message }
                val nowMs = if (criticalError == null) System.currentTimeMillis() else current.updatedAtMs

                store.saveCache(CachedDashboard(grades, agenda, lessons, absences, notes, notices, nowMs))

                _state.update {
                    it.copy(
                        isLoading = false,
                        error = criticalError,
                        grades = grades,
                        unreadGradeKeys = store.loadUnreadGradeKeys(),
                        subjectAverages = computeSubjectAverages(grades),
                        overallAverage = computeWeightedAverage(grades),
                        availablePeriods = extractPeriods(grades),
                        agenda = agenda,
                        lessons = lessons,
                        absences = absences,
                        notes = notes,
                        notices = notices,
                        updatedAtMs = nowMs,
                        lastBgCheckMs = store.loadLastBgCheckMs()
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
        WorkScheduler.cancelAll(getApplication())
        store.clearSession()
        _state.value = UiState(
            headersConfig = store.loadHeadersConfig(),
            notifSettings = store.loadNotifSettings(),
            lastDiagnostic = store.loadLastDiagnostic()
        )
    }

    private fun extractPeriods(list: List<GradeItem>): List<Int> =
        list.mapNotNull { it.periodPos }.distinct().sorted()
}
