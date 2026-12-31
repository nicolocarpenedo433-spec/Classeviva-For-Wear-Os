package com.classeviva.wear

import android.content.Context
import com.google.gson.Gson
import okhttp3.OkHttpClient
import okhttp3.Request
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Collegamento Notion -> JSON -> app (nessun token dentro l'APK).
 *
 * Muse legge lo Student OS su Notion (Verifiche, Task, Orario, Bigliettini),
 * genera `school-data.json` e lo pubblica all'URL qui sotto. L'app lo scarica
 * da sola (all'avvio e ogni 3 ore via WorkManager), lo salva in cache e lo
 * mostra su orologio, Tile e complicazione. Senza rete usa la cache; alla
 * prima installazione usa i dati di fallback incorporati.
 *
 * Per cambiare sorgente basta modificare DATA_URL e ricompilare, oppure
 * ospitare il JSON in un altro posto pubblico (repo GitHub, gist raw, ecc.).
 */
object SchoolConfig {
    const val DATA_URL =
        "https://raw.githubusercontent.com/nicolocarpenedo433-spec/Classeviva-For-Wear-Os/main/school-data.json"
}

data class Lezione(val inizio: String, val fine: String, val materia: String, val aula: String = "B_17")
data class Verifica(val materia: String, val data: String, val ora: String = "", val argomento: String = "")
data class TaskItem(val titolo: String, val scadenza: String = "", val materia: String = "")
data class Bigliettino(val titolo: String, val materia: String = "", val righe: List<String> = emptyList())
data class VotoMateria(val materia: String, val media: Double = 0.0, val voti: Int = 0,
                       val votoPerSei: Double? = null, val periodo: String = "")
data class Flashcard(val domanda: String, val risposta: String, val materia: String = "")

data class SchoolData(
    val aggiornato_il: String = "",
    val orario: Map<String, List<Lezione>> = emptyMap(), // chiavi: lun mar mer gio ven
    val verifiche: List<Verifica> = emptyList(),
    val task: List<TaskItem> = emptyList(),
    val bigliettini: List<Bigliettino> = emptyList(),
    val voti: List<VotoMateria> = emptyList(),
    val flashcard: List<Flashcard> = emptyList()
)

object SchoolRepository {
    private const val PREFS = "school_data"
    private const val KEY_JSON = "json"
    private const val KEY_TS = "ts"
    private val gson = Gson()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()

    fun cached(context: Context): SchoolData {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JSON, null)
        return try {
            if (json.isNullOrBlank()) fallback() else gson.fromJson(json, SchoolData::class.java) ?: fallback()
        } catch (e: Exception) { fallback() }
    }

    /** Scarica il JSON aggiornato da Notion (via Muse). Ritorna true se aggiornato. */
    fun refresh(context: Context): Boolean {
        return try {
            val req = Request.Builder().url(SchoolConfig.DATA_URL)
                .header("Cache-Control", "no-cache").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val body = resp.body?.string() ?: return false
                val parsed = gson.fromJson(body, SchoolData::class.java) ?: return false
                if (parsed.orario.isEmpty() && parsed.verifiche.isEmpty()) return false
                val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                // Batteria/IO: riscrivi la cache solo se i dati sono cambiati davvero.
                if (prefs.getString(KEY_JSON, null) != body) {
                    prefs.edit().putString(KEY_JSON, body)
                        .putLong(KEY_TS, System.currentTimeMillis()).apply()
                }
                true
            }
        } catch (e: Exception) { false }
    }

    fun fallback(): SchoolData = SchoolData(
        aggiornato_il = "fallback",
        orario = mapOf(
            "lun" to listOf(
                Lezione("08:10", "09:00", "Scienze Motorie", "Pal1"),
                Lezione("09:00", "10:00", "Scienze Motorie", "Pal1"),
                Lezione("10:00", "11:00", "Matematica"),
                Lezione("11:00", "12:00", "TTRG"),
                Lezione("12:00", "13:00", "Storia"),
                Lezione("13:00", "14:00", "Biologia")
            ),
            "mar" to listOf(
                Lezione("08:10", "09:00", "Italiano"), Lezione("09:00", "10:00", "Matematica"),
                Lezione("10:00", "11:00", "Inglese"), Lezione("11:00", "12:00", "Fisica"),
                Lezione("12:00", "13:00", "Italiano"), Lezione("13:00", "14:00", "STA")
            ),
            "mer" to listOf(
                Lezione("08:10", "09:00", "Fisica"), Lezione("09:00", "10:00", "TTRG"),
                Lezione("10:00", "11:00", "Inglese"), Lezione("11:00", "12:00", "Storia"),
                Lezione("12:00", "13:00", "Religione"), Lezione("13:00", "14:00", "Lab Chimica", "LaC")
            ),
            "gio" to listOf(
                Lezione("08:10", "09:00", "Biologia"), Lezione("09:00", "10:00", "Diritto"),
                Lezione("10:00", "11:00", "Lab TTRG", "Lia1"), Lezione("11:00", "12:00", "Lab Fisica", "LaF"),
                Lezione("12:00", "13:00", "STA"), Lezione("13:00", "14:00", "Matematica")
            ),
            "ven" to listOf(
                Lezione("08:10", "09:00", "Italiano"), Lezione("09:00", "10:00", "Italiano"),
                Lezione("10:00", "11:00", "Inglese"), Lezione("11:00", "12:00", "Matematica"),
                Lezione("12:00", "13:00", "Chimica"), Lezione("13:00", "14:00", "Diritto"),
                Lezione("14:10", "15:00", "STA"), Lezione("15:00", "15:50", "Geografia"),
                Lezione("15:50", "16:40", "Chimica")
            )
        ),
        verifiche = listOf(
            Verifica("Diritto", "2027-01-07", "10:00", "Governo e organi costituzionali"),
            Verifica("Lab Chimica", "2027-01-13", "13:00", "Soluzioni"),
            Verifica("Fisica", "2027-01-20", "08:00", "Lavoro, potenza, energia")
        ),
        task = emptyList(),
        bigliettini = listOf(
            Bigliettino("Lavoro e potenza", "Fisica", listOf(
                "L = F parallela x s", "P = L / t", "1 W = 1 J/s",
                "Rendimento = P utile / P spesa"
            )),
            Bigliettino("Energia", "Fisica", listOf(
                "Ec = 1/2 m v^2", "Ep = m g h", "Ee = 1/2 k x^2",
                "Em = Ec + Ep si conserva"
            )),
            Bigliettino("Diluizioni", "Chimica", listOf(
                "C1 x V1 = C2 x V2", "Moli soluto non cambiano",
                "Pipetta: menisco a livello occhi"
            )),
            Bigliettino("Governo", "Diritto", listOf(
                "Presidente del Consiglio + Ministri",
                "Fiducia del Parlamento", "Decreti legge: urgenza, 60 giorni"
            )),
            Bigliettino("Presidente e Corte", "Diritto", listOf(
                "Presidente: capo dello Stato, 7 anni",
                "Corte costituzionale: 15 giudici",
                "Controlla le leggi vs Costituzione"
            ))
        ),
        voti = listOf(
            VotoMateria("Italiano", 7.4, periodo = "1° trimestre"),
            VotoMateria("Storia", 8.5, periodo = "1° trimestre"),
            VotoMateria("Inglese", 7.5, periodo = "1° trimestre"),
            VotoMateria("Matematica", 8.5, periodo = "1° trimestre"),
            VotoMateria("Fisica", 6.5, periodo = "1° trimestre"),
            VotoMateria("Chimica", 6.0, periodo = "1° trimestre"),
            VotoMateria("Lab Chimica", 7.0, periodo = "1° trimestre"),
            VotoMateria("Biologia", 6.25, periodo = "1° trimestre"),
            VotoMateria("STA", 6.63, periodo = "1° trimestre"),
            VotoMateria("Diritto", 7.0, periodo = "1° trimestre"),
            VotoMateria("Geografia", 6.5, periodo = "1° trimestre"),
            VotoMateria("Educazione Civica", 7.1, periodo = "1° trimestre"),
            VotoMateria("TTRG", 7.33, periodo = "1° trimestre"),
            VotoMateria("TTRG Lab", 8.25, periodo = "1° trimestre"),
            VotoMateria("Scienze Motorie", 6.0, periodo = "1° trimestre")
        ),
        flashcard = listOf(
            Flashcard("Formula del lavoro?", "L = F parallela x s (joule)", "Fisica"),
            Flashcard("Potenza e rendimento?", "P = L/t; rendimento = P utile / P spesa", "Fisica"),
            Flashcard("Energia cinetica e potenziale?", "Ec=1/2 m v^2; Ep=m g h", "Fisica"),
            Flashcard("Diluizione: formula?", "C1 x V1 = C2 x V2, moli soluto costanti", "Chimica"),
            Flashcard("Chi compone il Governo?", "Presidente del Consiglio + Ministri, fiducia del Parlamento", "Diritto"),
            Flashcard("Decreto legge?", "Urgenza del Governo, va convertito entro 60 giorni", "Diritto"),
            Flashcard("Corte costituzionale?", "15 giudici, controlla le leggi rispetto alla Costituzione", "Diritto")
        )
    )
}

object SchoolLogic {
    private val dayKeys = mapOf(
        DayOfWeek.MONDAY to "lun", DayOfWeek.TUESDAY to "mar", DayOfWeek.WEDNESDAY to "mer",
        DayOfWeek.THURSDAY to "gio", DayOfWeek.FRIDAY to "ven"
    )
    val dayNames = mapOf(
        "lun" to "Lunedì", "mar" to "Martedì", "mer" to "Mercoledì",
        "gio" to "Giovedì", "ven" to "Venerdì"
    )

    fun todayLessons(data: SchoolData, date: LocalDate = LocalDate.now()): List<Lezione> =
        dayKeys[date.dayOfWeek]?.let { data.orario[it] } ?: emptyList()

    fun nextLesson(data: SchoolData, now: LocalDateTime = LocalDateTime.now()): Pair<String, Lezione>? {
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            val lessons = todayLessons(data, date)
            for (l in lessons) {
                val start = LocalDateTime.of(date, LocalTime.parse(l.inizio))
                val end = LocalDateTime.of(date, LocalTime.parse(l.fine))
                if (now.isBefore(end)) {
                    val whenLabel = when {
                        offset == 0 && !now.isBefore(start) -> "Ora"
                        offset == 0 -> "Oggi ${l.inizio}"
                        offset == 1 -> "Domani ${l.inizio}"
                        else -> "${dayNames[dayKeys[date.dayOfWeek]]} ${l.inizio}"
                    }
                    return whenLabel to l
                }
            }
        }
        return null
    }

    fun upcomingTests(data: SchoolData, today: LocalDate = LocalDate.now()): List<Verifica> =
        data.verifiche.filter {
            try { !LocalDate.parse(it.data).isBefore(today) } catch (e: Exception) { false }
        }.sortedBy { it.data }

    fun fmtDate(iso: String): String = try {
        LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMM"))
    } catch (e: Exception) { iso }

    /** Stato della prossima lezione con conto alla rovescia, per UI/Tile/complicazione. */
    data class LessonStatus(
        val lezione: Lezione,
        val etichetta: String,      // es. "In corso · finisce tra 23 min"
        val breve: String,          // es. "tra 23 min" / "ora"
        val inCorso: Boolean,
        val minuti: Long,           // minuti alla fine se in corso, all'inizio altrimenti
        val giorno: String          // "Oggi" / "Domani" / nome giorno
    )

    fun lessonStatus(data: SchoolData, now: LocalDateTime = LocalDateTime.now()): LessonStatus? {
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            val lessons = todayLessons(data, date)
            for ((index, l) in lessons.withIndex()) {
                val start = LocalDateTime.of(date, LocalTime.parse(l.inizio))
                val end = LocalDateTime.of(date, LocalTime.parse(l.fine))
                if (!now.isBefore(end)) continue
                val giorno = when (offset) {
                    0 -> "Oggi"; 1 -> "Domani"
                    else -> dayNames[dayKeys[date.dayOfWeek]] ?: ""
                }
                if (!now.isBefore(start)) {
                    val min = java.time.Duration.between(now, end).toMinutes().coerceAtLeast(0)
                    return LessonStatus(l, "In corso · finisce tra $min min",
                        "finisce tra $min min", true, min, giorno)
                }
                val min = java.time.Duration.between(now, start).toMinutes().coerceAtLeast(0)
                // Buco tra due lezioni dello stesso giorno (es. venerdì 14:00-14:10): è una pausa.
                val prevEnd = lessons.getOrNull(index - 1)?.let {
                    LocalDateTime.of(date, LocalTime.parse(it.fine))
                }
                val inPausa = offset == 0 && prevEnd != null && !now.isBefore(prevEnd)
                val quando = when {
                    min < 60 -> "tra $min min"
                    min < 24 * 60 -> "tra ${min / 60} h ${min % 60} min"
                    else -> "$giorno ${l.inizio}"
                }
                val etichetta = when {
                    inPausa -> "Pausa · riprende $quando"
                    offset == 0 -> "Inizia $quando"
                    else -> "$giorno ${l.inizio} · $quando"
                }
                return LessonStatus(l, etichetta, quando, false, min, giorno)
            }
        }
        return null
    }

    fun daysUntil(iso: String, today: LocalDate = LocalDate.now()): Long? = try {
        java.time.temporal.ChronoUnit.DAYS.between(today, LocalDate.parse(iso))
    } catch (e: Exception) { null }

    fun urgencyLabel(iso: String, today: LocalDate = LocalDate.now()): String =
        when (val d = daysUntil(iso, today)) {
            null -> ""
            0L -> "Oggi!"; 1L -> "Domani"; else -> "Tra $d giorni"
        }

    /** Task ordinate per scadenza (senza scadenza in fondo). */
    fun sortedTasks(data: SchoolData): List<TaskItem> =
        data.task.sortedWith(compareBy({ it.scadenza.isBlank() }, { it.scadenza }))
}

/**
 * Stato locale sul watch (non tocca il sync Notion): task spuntate e
 * bigliettini preferiti restano sul dispositivo, chiave = titolo+scadenza/materia.
 */
object LocalPrefs {
    private const val PREFS = "local_state"

    private fun set(c: Context, key: String): MutableSet<String> =
        HashSet(c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(key, emptySet()) ?: emptySet())

    private fun save(c: Context, key: String, values: Set<String>) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet(key, values).apply()
    }

    fun taskKey(t: TaskItem) = "${t.titolo}|${t.scadenza}|${t.materia}"
    fun doneTasks(c: Context): Set<String> = set(c, "task_done")
    fun toggleTask(c: Context, t: TaskItem): Set<String> {
        val s = set(c, "task_done"); val k = taskKey(t)
        if (!s.add(k)) s.remove(k)
        save(c, "task_done", s); return s
    }

    fun noteKey(b: Bigliettino) = "${b.titolo}|${b.materia}"
    fun favorites(c: Context): Set<String> = set(c, "note_fav")
    fun toggleFavorite(c: Context, b: Bigliettino): Set<String> {
        val s = set(c, "note_fav"); val k = noteKey(b)
        if (!s.add(k)) s.remove(k)
        save(c, "note_fav", s); return s
    }

    /** Anti-spam notifiche: una sola notifica per chiave (verifica/prima lezione). */
    fun alreadyNotified(c: Context, key: String): Boolean {
        val s = set(c, "notified")
        if (key in s) return true
        s.add(key)
        // Tieni solo le ultime chiavi per non crescere all'infinito.
        save(c, "notified", s.toList().takeLast(60).toSet())
        return false
    }
}

/** Statistiche studio locali: minuti Pomodoro per giorno e cicli completati. */
object StudyStats {
    private const val PREFS = "study_stats"
    fun recordPomodoro(c: Context, minuti: Int, materia: String) {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val oggi = LocalDate.now().toString()
        val e = p.edit()
        e.putInt("min|$oggi", p.getInt("min|$oggi", 0) + minuti)
        e.putInt("cicli|$oggi", p.getInt("cicli|$oggi", 0) + 1)
        if (materia.isNotBlank())
            e.putInt("mat|$materia", p.getInt("mat|$materia", 0) + minuti)
        e.apply()
    }
    fun minutiOggi(c: Context): Int =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt("min|${LocalDate.now()}", 0)
    fun cicliOggi(c: Context): Int =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt("cicli|${LocalDate.now()}", 0)
    fun minutiSettimana(c: Context): Int {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return (0..6).sumOf { p.getInt("min|${LocalDate.now().minusDays(it.toLong())}", 0) }
    }
    fun minutiMateria(c: Context, materia: String): Int =
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("mat|$materia", 0)
}
