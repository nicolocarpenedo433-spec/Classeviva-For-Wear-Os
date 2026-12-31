package com.classeviva.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background; import androidx.compose.foundation.clickable; import androidx.compose.foundation.shape.RoundedCornerShape; import androidx.compose.ui.draw.clip; import androidx.compose.ui.draw.paint; import androidx.compose.ui.layout.ContentScale; import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.material.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.LocalTime

// Palette Rain Forest: verdi su nero, contrasti alti per schermo tondo AMOLED.
val VerdeScuro = Color(0xFF394931)
val Verde = Color(0xFF546A50)
val VerdeMedio = Color(0xFF7E8A6D)
val VerdeChiaro = Color(0xFF9EB891)
val VerdePallido = Color(0xFFADB6AB)
val VerdeSalvia = Color(0xFFABB6A9); val Sfondo = Color(0xFF10160F)

data class GreenChipColors(val bg: Color, val fg: Color); fun chipColorsCompat(backgroundColor: Color = Verde, startBackgroundColor: Color? = null, endBackgroundColor: Color? = null, contentColor: Color = Color.White): GreenChipColors = GreenChipColors(startBackgroundColor ?: backgroundColor, contentColor); @Composable fun GreenChipOld(onClick: () -> Unit, modifier: Modifier = Modifier, label: @Composable () -> Unit, colors: GreenChipColors = GreenChipColors(VerdeScuro, Color.White), enabled: Boolean = true) { Box(modifier.clip(RoundedCornerShape(16.dp)).background(colors.bg).clickable(enabled = enabled) { onClick() }.padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.Center) { CompositionLocalProvider(LocalContentColor provides colors.fg) { label() } } }; @Composable fun GreenCardOld(onClick: () -> Unit, modifier: Modifier = Modifier, backgroundPainter: Painter? = null, content: @Composable ColumnScope.() -> Unit) { Column(modifier.clip(RoundedCornerShape(16.dp)).background(VerdeScuro).then(if (backgroundPainter != null) Modifier.paint(backgroundPainter, contentScale = ContentScale.FillBounds) else Modifier).clickable { onClick() }.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content) }; @Composable fun GreenChip(onClick: () -> Unit, modifier: Modifier = Modifier, label: @Composable () -> Unit, colors: GreenChipColors = GreenChipColors(VerdeScuro, Color.White), enabled: Boolean = true) { Box(modifier.clip(RoundedCornerShape(16.dp)).background(colors.bg).clickable(enabled = enabled) { onClick() }.padding(horizontal = 8.dp, vertical = 6.dp), contentAlignment = Alignment.Center) { CompositionLocalProvider(LocalContentColor provides colors.fg) { label() } } }; @Composable fun GreenCard(onClick: () -> Unit, modifier: Modifier = Modifier, backgroundPainter: Painter? = null, content: @Composable ColumnScope.() -> Unit) { Column(modifier.clip(RoundedCornerShape(16.dp)).background(VerdeScuro).then(if (backgroundPainter != null) Modifier.paint(backgroundPainter, contentScale = ContentScale.FillBounds) else Modifier).clickable { onClick() }.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content) }; enum class Schermata(val label: String) {
    HOME("Home"), OGGI("Orario"), VERIFICHE("Verifiche"), VOTI("Voti"),
    TASK("Task"), NOTE("Note"), POMODORO("Pomodoro"), STATS("Statistiche"), RICEZIONE("Ricezione")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SyncWorker.schedule(this)
        setContent { App() }
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    var data by remember { mutableStateOf(SchoolRepository.cached(context)) }
    var status by remember { mutableStateOf("Dati da Notion") }
    var schermata by remember { mutableStateOf(Schermata.HOME) }
    var doneTasks by remember { mutableStateOf(LocalPrefs.doneTasks(context)) }
    var favorites by remember { mutableStateOf(LocalPrefs.favorites(context)) }
    var filtroNote by remember { mutableStateOf("Tutte") }
    var flashMode by remember { mutableStateOf(false) }
    var flashIndex by remember { mutableIntStateOf(0) }
    var flashShown by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Orologio interno: aggiorna countdown/stato lezione ogni 30 s, senza sprechi.
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) { delay(10_000); data = SchoolRepository.cached(context); now = LocalDateTime.now() }
    }
    LaunchedEffect(Unit) {
        val ok = withContext(Dispatchers.IO) { SchoolRepository.refresh(context) }
        data = SchoolRepository.cached(context)
        status = if (ok) "Aggiornato da Notion" else "Cache (offline)"
    }

    MaterialTheme(colors = Colors(primary = VerdeChiaro, primaryVariant = Verde, secondary = VerdeMedio, secondaryVariant = VerdeSalvia, background = Sfondo, surface = VerdeScuro, error = VerdePallido, onPrimary = Sfondo, onSecondary = Color.White, onBackground = Color.White, onSurface = Color.White, onError = Sfondo)) {
        Scaffold(timeText = { TimeText() }) {
            ScalingLazyColumn(
                modifier = Modifier.fillMaxSize().background(Sfondo),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Text("Wear Student", fontSize = 17.sp, maxLines = 1, fontWeight = FontWeight.Bold,
                        color = VerdeChiaro, textAlign = TextAlign.Center)
                }
                // Navigazione: 5 pulsanti grandi, un tocco per schermata.
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                        Schermata.entries.take(4).forEach { s ->
                            val selected = s == schermata
                            GreenChip(onClick = { schermata = s }, modifier = Modifier.fillMaxWidth().height(44.dp),
                                label = { Text(s.label, fontSize = 10.sp, maxLines = 1,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                colors = chipColorsCompat(
                                    startBackgroundColor = if (selected) VerdeChiaro else VerdeScuro,
                                    contentColor = if (selected) Sfondo else Color.White))
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                        Schermata.entries.drop(4).forEach { s ->
                            val selected = s == schermata
                            GreenChip(onClick = { schermata = s }, modifier = Modifier.fillMaxWidth().height(44.dp),
                                label = { Text(s.label, fontSize = 10.sp, maxLines = 1,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                                colors = chipColorsCompat(
                                    startBackgroundColor = if (selected) VerdeChiaro else VerdeScuro,
                                    contentColor = if (selected) Sfondo else Color.White))
                        }
                    }
                }

                when (schermata) {
                    Schermata.HOME -> {
                        val st = SchoolLogic.lessonStatus(data, now)
                        val test = SchoolLogic.upcomingTests(data, now.toLocalDate()).firstOrNull()
                        val aperte = data.task.count { LocalPrefs.taskKey(it) !in doneTasks }
                        item {
                            Text(String.format("%02d:%02d", now.hour, now.minute),
                                fontSize = 28.sp, maxLines = 1, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        item {
                            GreenCard(onClick = { schermata = Schermata.OGGI },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = Verde)) {
                                Text("Prossima lezione", fontSize = 12.sp, color = VerdePallido)
                                if (st != null) {
                                    Text(st.lezione.materia, fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold, color = Color.White)
                                    Text("${st.etichetta} · Aula ${st.lezione.aula}",
                                        fontSize = 14.sp, color = VerdeChiaro)
                                } else Text("Niente lezioni in arrivo", color = Color.White)
                            }
                        }
                        item {
                            GreenCard(onClick = { schermata = Schermata.VERIFICHE },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = VerdeScuro)) {
                                Text("Prossima verifica", fontSize = 12.sp, color = VerdePallido)
                                if (test != null) {
                                    Text(test.materia, fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold, color = Color.White)
                                    Text("${SchoolLogic.fmtDate(test.data)} · " +
                                        SchoolLogic.urgencyLabel(test.data, now.toLocalDate()),
                                        fontSize = 14.sp, color = VerdeChiaro)
                                } else Text("Nessuna verifica in arrivo", color = Color.White)
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()) {
                                GreenChip(onClick = { schermata = Schermata.TASK }, modifier = Modifier.fillMaxWidth().height(44.dp),
                                    label = { Text("$aperte task", fontSize = 12.sp, maxLines = 1) },
                                    colors = chipColorsCompat(backgroundColor = VerdeMedio))
                                GreenChip(onClick = { schermata = Schermata.POMODORO }, modifier = Modifier.fillMaxWidth().height(44.dp),
                                    label = { Text("Pomo", fontSize = 12.sp, maxLines = 1) },
                                    colors = chipColorsCompat(backgroundColor = Verde))
                            }
                        }
                        item { Hint("Studio oggi: ${StudyStats.minutiOggi(context)} min · " +
                            "${StudyStats.cicliOggi(context)} cicli") }
                    }

                    Schermata.VOTI -> {
                        item { SectionTitle("Voti e medie") }
                        if (data.voti.isEmpty()) item { Hint("Nessuna media da Notion") }
                        items(data.voti.sortedBy { it.media }) { v ->
                            val bg = when {
                                v.media < 6.0 -> VerdeChiaro
                                v.media < 7.0 -> VerdeMedio
                                else -> VerdeScuro
                            }
                            val fg = if (v.media < 6.0) Sfondo else Color.White
                            GreenCard(onClick = {}, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = bg)) {
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(v.materia, fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold, color = fg,
                                        modifier = Modifier.weight(1f))
                                    Text(String.format("%.2f", v.media).replace('.', ','),
                                        fontSize = 18.sp, fontWeight = FontWeight.Bold, color = fg)
                                }
                                val sub = listOf(
                                    v.periodo,
                                    if (v.voti > 0) "${v.voti} voti" else "",
                                    v.votoPerSei?.let {
                                        "Per il 6 serve " + String.format("%.1f", it).replace('.', ',')
                                    } ?: if (v.media >= 6.0) "Sopra il 6" else ""
                                ).filter { it.isNotBlank() }.joinToString(" · ")
                                if (sub.isNotBlank()) Text(sub, fontSize = 12.sp, color = fg)
                            }
                        }
                    }

                    Schermata.STATS -> {
                        item { SectionTitle("Statistiche studio") }
                        item {
                            GreenCard(onClick = {}, modifier = Modifier.fillMaxWidth(),
                                backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = VerdeScuro)) {
                                Text("Oggi: ${StudyStats.minutiOggi(context)} min · " +
                                    "${StudyStats.cicliOggi(context)} cicli Pomodoro",
                                    fontSize = 16.sp, color = Color.White)
                                Text("Ultimi 7 giorni: ${StudyStats.minutiSettimana(context)} min",
                                    fontSize = 15.sp, color = VerdeChiaro)
                                Text("Task fatte: ${doneTasks.size}",
                                    fontSize = 15.sp, color = VerdeChiaro)
                            }
                        }
                        val materieStats = data.voti.map { it.materia }.distinct()
                            .map { it to StudyStats.minutiMateria(context, it) }
                            .filter { it.second > 0 }.sortedByDescending { it.second }
                        if (materieStats.isEmpty())
                            item { Hint("Fai un Pomodoro per iniziare") }
                        items(materieStats) { (m, min) ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(m, fontSize = 15.sp, color = Color.White)
                                Text("$min min", fontSize = 15.sp, color = VerdeChiaro)
                            }
                        }
                    }

                    Schermata.OGGI -> {
                        val st = SchoolLogic.lessonStatus(data, now)
                        item { SectionTitle("Prossima lezione") }
                        item {
                            GreenCard(onClick = {}, modifier = Modifier.fillMaxWidth(),
                                backgroundPainter = CardDefaults.cardBackgroundPainter(
                                    startBackgroundColor = if (st?.inCorso == true) Verde else VerdeScuro)) {
                                if (st != null) {
                                    Text(st.lezione.materia, fontSize = 19.sp,
                                        fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(st.etichetta, fontSize = 15.sp, color = VerdeChiaro)
                                    Text("${st.lezione.inizio}-${st.lezione.fine} · Aula ${st.lezione.aula}",
                                        fontSize = 13.sp, color = Color.White)
                                } else Text("Nessuna lezione in arrivo", color = Color.White, fontSize = 15.sp)
                            }
                        }
                        item { SectionTitle("Oggi a scuola") }
                        val today = SchoolLogic.todayLessons(data, now.toLocalDate())
                        if (today.isEmpty()) item { Hint("Oggi niente scuola") }
                        items(today) { l ->
                            val start = LocalTime.parse(l.inizio)
                            val end = LocalTime.parse(l.fine)
                            val t = now.toLocalTime()
                            val inCorso = !t.isBefore(start) && t.isBefore(end)
                            val passata = !t.isBefore(end)
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(l.inizio, fontSize = 14.sp,
                                    color = if (passata) VerdeMedio else VerdeChiaro,
                                    fontWeight = if (inCorso) FontWeight.Bold else FontWeight.Normal)
                                Text((if (inCorso) "▶ " else "") + l.materia, fontSize = 15.sp,
                                    color = if (passata) VerdePallido else Color.White,
                                    fontWeight = if (inCorso) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.weight(1f).padding(horizontal = 6.dp))
                                Text(l.aula, fontSize = 12.sp, color = VerdePallido)
                            }
                        }
                        item { SectionTitle("Orario settimana") }
                        listOf("lun","mar","mer","gio","ven").forEach { giorno ->
                            item {
                                Text(SchoolLogic.dayNames[giorno] ?: giorno, fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold, color = VerdeChiaro,
                                    modifier = Modifier.padding(top = 8.dp))
                            }
                            items(data.orario[giorno] ?: emptyList()) { l ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(l.inizio, fontSize = 13.sp, color = VerdePallido)
                                    Text(l.materia, fontSize = 14.sp, color = Color.White,
                                        modifier = Modifier.weight(1f).padding(horizontal = 6.dp))
                                    Text(l.aula, fontSize = 11.sp, color = VerdePallido)
                                }
                            }
                        }
                    }

                    Schermata.VERIFICHE -> {
                        item { SectionTitle("Verifiche") }
                        val tests = SchoolLogic.upcomingTests(data, now.toLocalDate())
                        if (tests.isEmpty()) item { Hint("Nessuna verifica in arrivo") }
                        items(tests) { v ->
                            val giorni = SchoolLogic.daysUntil(v.data, now.toLocalDate()) ?: 99
                            // Urgenza in tonalità verdi: chiaro = imminente, scuro = lontana.
                            val bg = when {
                                giorni <= 1 -> VerdeChiaro
                                giorni <= 3 -> Verde
                                giorni <= 7 -> VerdeMedio
                                else -> VerdeScuro
                            }
                            val fg = if (giorni <= 1) Sfondo else Color.White
                            GreenCard(onClick = {}, modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = bg)) {
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text(v.materia, fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold, color = fg,
                                        modifier = Modifier.weight(1f))
                                    Text(SchoolLogic.urgencyLabel(v.data, now.toLocalDate()),
                                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
                                }
                                Text("${SchoolLogic.fmtDate(v.data)} ${v.ora}".trim(),
                                    fontSize = 14.sp, color = fg)
                                if (v.argomento.isNotBlank())
                                    Text(v.argomento, fontSize = 13.sp, color = fg)
                            }
                        }
                    }

                    Schermata.TASK -> {
                        val tasks = SchoolLogic.sortedTasks(data)
                        val aperte = tasks.filter { LocalPrefs.taskKey(it) !in doneTasks }
                        val fatte = tasks.filter { LocalPrefs.taskKey(it) in doneTasks }
                        item { SectionTitle("Task e compiti (${aperte.size} aperte)") }
                        item { Hint("Tocca una task per spuntarla") }
                        if (tasks.isEmpty()) item { Hint("Nessuna task da Notion") }
                        items(aperte) { t ->
                            GreenCard(onClick = { doneTasks = LocalPrefs.toggleTask(context, t) },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = VerdeScuro)) {
                                Text("○ ${t.titolo}", fontSize = 15.sp, color = Color.White)
                                val sub = listOf(t.materia,
                                    if (t.scadenza.isNotBlank())
                                        "${SchoolLogic.fmtDate(t.scadenza)} · ${SchoolLogic.urgencyLabel(t.scadenza, now.toLocalDate())}"
                                    else "")
                                    .filter { it.isNotBlank() }.joinToString(" · ")
                                if (sub.isNotBlank()) Text(sub, fontSize = 12.sp, color = VerdeChiaro)
                            }
                        }
                        if (fatte.isNotEmpty()) {
                            item { SectionTitle("Fatte") }
                            items(fatte) { t ->
                                GreenCard(onClick = { doneTasks = LocalPrefs.toggleTask(context, t) },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = Verde)) {
                                    Text("✓ ${t.titolo}", fontSize = 14.sp, color = VerdePallido,
                                        textDecoration = TextDecoration.LineThrough)
                                }
                            }
                        }
                    }

                    Schermata.NOTE -> {
                        item { SectionTitle("Bigliettini") }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                GreenChip(onClick = { flashMode = false },
                                    label = { Text("Schede", fontSize = 14.sp) },
                                    colors = chipColorsCompat(
                                        startBackgroundColor = if (!flashMode) VerdeChiaro else VerdeScuro,
                                        contentColor = if (!flashMode) Sfondo else Color.White))
                                GreenChip(onClick = { flashMode = true; flashShown = false },
                                    label = { Text("Ripasso", fontSize = 14.sp) },
                                    colors = chipColorsCompat(
                                        startBackgroundColor = if (flashMode) VerdeChiaro else VerdeScuro,
                                        contentColor = if (flashMode) Sfondo else Color.White))
                            }
                        }
                        if (flashMode) {
                            val cards = data.flashcard
                            if (cards.isEmpty()) item { Hint("Nessuna flashcard da Notion") }
                            else {
                                val idx = flashIndex % cards.size
                                val card = cards[idx]
                                item { Hint("${card.materia} · ${idx + 1}/${cards.size}") }
                                item {
                                    GreenCard(onClick = { flashShown = !flashShown },
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        backgroundPainter = CardDefaults.cardBackgroundPainter(
                                            startBackgroundColor = if (flashShown) VerdeChiaro else Verde)) {
                                        Text(if (flashShown) card.risposta else card.domanda,
                                            fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                            color = if (flashShown) Sfondo else Color.White,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
                                        Hint(if (flashShown) "Tocca per la domanda"
                                             else "Tocca per la risposta")
                                    }
                                }
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        GreenChip(onClick = {
                                            flashIndex = (idx - 1 + cards.size) % cards.size
                                            flashShown = false
                                        }, label = { Text("← Prima", fontSize = 14.sp) },
                                            colors = chipColorsCompat(backgroundColor = VerdeScuro))
                                        GreenChip(onClick = {
                                            flashIndex = (idx + 1) % cards.size
                                            flashShown = false
                                        }, label = { Text("Dopo →", fontSize = 14.sp) },
                                            colors = chipColorsCompat(backgroundColor = VerdeMedio))
                                    }
                                }
                            }
                        }
                        if (!flashMode) {

                        val materie = listOf("Tutte", "★") +
                            data.bigliettini.map { it.materia }.filter { it.isNotBlank() }.distinct()
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(vertical = 4.dp)) {
                                materie.take(5).forEach { m ->
                                    val selected = m == filtroNote
                                    GreenChip(onClick = { filtroNote = m },
                                        label = { Text(m, fontSize = 12.sp) },
                                        colors = chipColorsCompat(
                                            startBackgroundColor = if (selected) VerdeChiaro else VerdeScuro,
                                            contentColor = if (selected) Sfondo else Color.White))
                                }
                            }
                        }
                        val note = data.bigliettini.filter { b ->
                            when (filtroNote) {
                                "Tutte" -> true
                                "★" -> LocalPrefs.noteKey(b) in favorites
                                else -> b.materia == filtroNote
                            }
                        }.sortedByDescending { LocalPrefs.noteKey(it) in favorites }
                        if (note.isEmpty()) item { Hint("Nessun bigliettino qui") }
                        items(note) { b ->
                            val fav = LocalPrefs.noteKey(b) in favorites
                            var espansa by remember(b.titolo) { mutableStateOf(true) }
                            GreenCard(onClick = { espansa = !espansa },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = Verde)) {
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        if (b.materia.isNotBlank())
                                            Text(b.materia.uppercase(), fontSize = 11.sp, color = VerdePallido)
                                        Text(b.titolo, fontSize = 17.sp,
                                            fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                    GreenChip(onClick = { favorites = LocalPrefs.toggleFavorite(context, b) },
                                        label = { Text(if (fav) "★" else "☆", fontSize = 16.sp) },
                                        colors = chipColorsCompat(
                                            startBackgroundColor = if (fav) VerdeChiaro else VerdeScuro,
                                            contentColor = if (fav) Sfondo else Color.White))
                                }
                                if (espansa) {
                                    Spacer(Modifier.height(4.dp))
                                    b.righe.forEach { riga ->
                                        Text("• $riga", fontSize = 15.sp, color = Color.White,
                                            modifier = Modifier.padding(vertical = 2.dp))
                                    }
                                } else Hint("Tocca per aprire")
                            }
                        }
                        }
                    }

                    Schermata.RICEZIONE -> {
    val prefs = context.getSharedPreferences("school_data", 0)
    val fmt = java.text.SimpleDateFormat("dd/MM HH:mm:ss", java.util.Locale.ITALIAN)
    val last = prefs.getLong("last_received_ts", 0L)
    val ping = prefs.getLong("last_ping_ts", 0L)
    item { SectionTitle("Ricezione ⌚") }
    item { GreenCard(onClick = {}, modifier = Modifier.fillMaxWidth()) { Column {
        Text("Ultimo invio ricevuto", color = Color(0xFF9EB891), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Text(if (last == 0L) "Mai" else fmt.format(java.util.Date(last)), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text("Ultimo ping: " + if (ping == 0L) "mai" else fmt.format(java.util.Date(ping)), color = Color(0xFFADB6AB), fontSize = 12.sp)
        Text("Dimensione: " + prefs.getInt("last_bytes", 0) + " byte", color = Color(0xFFADB6AB), fontSize = 12.sp)
        Text("Origine: " + (prefs.getString("last_source", "-") ?: "-"), color = Color(0xFFADB6AB), fontSize = 12.sp)
        Text("Dati aggiornati: " + data.aggiornato_il, color = Color(0xFFADB6AB), fontSize = 12.sp)
        Text("Task: " + data.task.size + " · Bigliettini: " + data.bigliettini.size, color = Color(0xFFADB6AB), fontSize = 12.sp)
        Text("App: " + context.packageName, color = Color(0xFFADB6AB), fontSize = 11.sp)
    } } }
    item { Text("Dal telefono: Stato watch → Ping, poi Invia dati. Qui deve comparire l'ora.", color = Color(0xFFADB6AB), fontSize = 12.sp, textAlign = TextAlign.Center) }
}
            Schermata.POMODORO -> {
                        item { SectionTitle("Pomodoro") }
                        item {
                            val materiePomo = (data.voti.map { it.materia } +
                                SchoolLogic.upcomingTests(data, now.toLocalDate()).map { it.materia })
                                .distinct().take(6)
                            PomodoroCard(materiePomo)
                        }
                        item { Hint("Oggi: ${StudyStats.minutiOggi(context)} min · " +
                            "${StudyStats.cicliOggi(context)} cicli") }
                    }
                }

                item {
                    Spacer(Modifier.height(10.dp))
                    GreenChip(onClick = {
                        scope.launch {
                            status = "Aggiorno..."
                            val ok = withContext(Dispatchers.IO) { SchoolRepository.refresh(context) }
                            data = SchoolRepository.cached(context)
                            now = LocalDateTime.now()
                            status = if (ok) "Aggiornato da Notion" else "Niente rete: uso cache"
                        }
                    }, label = { Text("Aggiorna ora", fontSize = 14.sp) },
                        colors = chipColorsCompat(backgroundColor = VerdeMedio))
                }
                item {
                    Text(status, fontSize = 11.sp, color = VerdePallido,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }
                if (data.aggiornato_il.isNotBlank()) item {
                    Text("Dati Notion: ${data.aggiornato_il}", fontSize = 10.sp, color = VerdeMedio,
                        textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
fun SectionTitle(t: String) {
    Text(t, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = VerdeChiaro,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp), textAlign = TextAlign.Center)
}

@Composable
fun Hint(t: String) {
    Text(t, fontSize = 13.sp, color = VerdeSalvia, textAlign = TextAlign.Center)
}
