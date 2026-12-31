package com.wearstudent.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class Schermata(val label: String) {
    HOME("Home"), PDF("PDF per il watch"), BIGLIETTINI("Bigliettini"),
    TASK("Task"), VERIFICHE("Verifiche"), VOTI("Voti"),
    ORARIO("Orario"), POMODORO("Pomodoro")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { App() }
    }
}

@Composable
fun App() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var schermata by remember { mutableStateOf(Schermata.HOME) }
    var dati by remember { mutableStateOf<JSONObject?>(Sync.cache(context)) }
    var statoSync by remember { mutableStateOf("Dati da Notion") }
    var bigliettini by remember { mutableStateOf(ArchivioLocale.carica(context)) }

    LaunchedEffect(Unit) {
        val nuovi = withContext(Dispatchers.IO) { Sync.scarica(context) }
        if (nuovi != null) { dati = nuovi; statoSync = "Aggiornato da Notion" }
        else statoSync = "Offline: uso la copia salvata"
    }

    SfondoApp {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Titolo("Wear Student")
            Sottotitolo("\"Wear Student\" l'app per chi \"studia\" davvero · $statoSync")

            if (schermata != Schermata.HOME) {
                GlassButton("← Indietro") { schermata = Schermata.HOME }
            }

            when (schermata) {
                Schermata.HOME -> Schermata.entries.drop(1).forEach { s ->
                    GlassButton(s.label) { schermata = s }
                }
                Schermata.PDF -> SchermataPdf { nuovo ->
                    bigliettini = bigliettini + nuovo
                    ArchivioLocale.salva(context, bigliettini)
                    schermata = Schermata.BIGLIETTINI
                }
                Schermata.BIGLIETTINI -> SchermataBigliettini(bigliettini) { aggiornata ->
                    bigliettini = aggiornata
                    ArchivioLocale.salva(context, bigliettini)
                }
                Schermata.TASK -> ElencoJson(dati, "task", "Nessuna task") {
                    "${it.optString("titolo")} · ${it.optString("scadenza")}"
                }
                Schermata.VERIFICHE -> ElencoJson(dati, "verifiche", "Nessuna verifica") {
                    "${it.optString("materia")} · ${it.optString("data")}"
                }
                Schermata.VOTI -> ElencoJson(dati, "voti", "Nessuna media") {
                    "${it.optString("materia")}: ${it.optDouble("media")}"
                }
                Schermata.ORARIO -> SchermataOrario(dati)
                Schermata.POMODORO -> SchermataPomodoro()
            }

            GlassButton("Aggiorna dati da Notion") {
                scope.launch {
                    val nuovi = withContext(Dispatchers.IO) { Sync.scarica(context) }
                    if (nuovi != null) { dati = nuovi; statoSync = "Aggiornato da Notion" }
                }
            }
        }
    }
}

/** Carica un PDF tuo, estrae il testo e lo adatta in schermate per il watch. */
@Composable
fun SchermataPdf(onSalva: (Bigliettino) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var titolo by remember { mutableStateOf("") }
    var materia by remember { mutableStateOf("") }
    var schermate by remember { mutableStateOf<List<String>>(emptyList()) }
    var messaggio by remember { mutableStateOf("Scegli un PDF: il testo viene diviso in schermate corte per l'orologio.") }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) scope.launch {
            messaggio = "Leggo il PDF…"
            try {
                val testo = withContext(Dispatchers.IO) { PdfTools.estraiTesto(context, uri) }
                schermate = PdfTools.schermateWatch(testo)
                messaggio = if (schermate.isEmpty())
                    "Nessun testo trovato: forse è un PDF scansionato (immagine)."
                else "${schermate.size} schermate pronte per il watch."
            } catch (e: Exception) {
                messaggio = "Non riesco a leggere questo PDF."
            }
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Text("PDF per il watch", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Sottotitolo(messaggio)
    }
    GlassButton("Carica PDF", primario = true) { picker.launch(arrayOf("application/pdf")) }
    OutlinedTextField(titolo, { titolo = it }, label = { Text("Titolo") },
        modifier = Modifier.fillMaxWidth())
    OutlinedTextField(materia, { materia = it }, label = { Text("Materia") },
        modifier = Modifier.fillMaxWidth())
    schermate.take(5).forEachIndexed { i, s ->
        GlassCard(Modifier.fillMaxWidth()) {
            Sottotitolo("Schermata ${i + 1} sul watch")
            Text(s, color = Color.White, fontSize = 16.sp)
        }
    }
    if (schermate.isNotEmpty()) {
        GlassButton("Salva come bigliettino per il watch", primario = true) {
            onSalva(Bigliettino(titolo.ifBlank { "Dal PDF" }, materia, schermate))
        }
    }
}

/** Bigliettini creati da te: aggiungi, leggi, elimina, esporta per il watch. */
@Composable
fun SchermataBigliettini(lista: List<Bigliettino>, onAggiorna: (List<Bigliettino>) -> Unit) {
    var titolo by remember { mutableStateOf("") }
    var materia by remember { mutableStateOf("") }
    var testo by remember { mutableStateOf("") }
    var esportato by remember { mutableStateOf("") }

    if (lista.isEmpty()) GlassCard(Modifier.fillMaxWidth()) {
        Sottotitolo("Nessun bigliettino. Creane uno tu qui sotto o da un PDF.")
    }
    lista.forEach { b ->
        GlassCard(Modifier.fillMaxWidth()) {
            Text(b.titolo, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
            if (b.materia.isNotBlank()) Sottotitolo(b.materia)
            b.righe.forEach { Text(it, color = Color.White) }
        }
        GlassButton("Elimina \"${b.titolo}\"") { onAggiorna(lista - b) }
    }
    OutlinedTextField(titolo, { titolo = it }, label = { Text("Titolo bigliettino") },
        modifier = Modifier.fillMaxWidth())
    OutlinedTextField(materia, { materia = it }, label = { Text("Materia") },
        modifier = Modifier.fillMaxWidth())
    OutlinedTextField(testo, { testo = it }, label = { Text("Testo (una riga per schermata)") },
        modifier = Modifier.fillMaxWidth(), minLines = 3)
    GlassButton("Aggiungi bigliettino", primario = true) {
        if (titolo.isNotBlank() && testo.isNotBlank()) {
            onAggiorna(lista + Bigliettino(titolo, materia,
                testo.lines().map { it.trim() }.filter { it.isNotEmpty() }))
            titolo = ""; materia = ""; testo = ""
        }
    }
    GlassButton("Esporta JSON per il watch") { esportato = ArchivioLocale.esportaJson(lista) }
    if (esportato.isNotEmpty()) GlassCard(Modifier.fillMaxWidth()) {
        Sottotitolo("Da unire in school-data.json (lo fa Muse da Notion/GitHub):")
        Text(esportato, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
fun ElencoJson(dati: JSONObject?, chiave: String, vuoto: String, riga: (JSONObject) -> String) {
    val arr = dati?.optJSONArray(chiave)
    if (arr == null || arr.length() == 0) {
        GlassCard(Modifier.fillMaxWidth()) { Sottotitolo(vuoto) }
        return
    }
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        GlassCard(Modifier.fillMaxWidth()) { Text(riga(o), color = Color.White, fontSize = 17.sp) }
    }
}

@Composable
fun SchermataOrario(dati: JSONObject?) {
    val orario = dati?.optJSONObject("orario")
    if (orario == null) {
        GlassCard(Modifier.fillMaxWidth()) { Sottotitolo("Orario non ancora sincronizzato.") }
        return
    }
    val giorni = listOf("lun" to "Lunedì", "mar" to "Martedì", "mer" to "Mercoledì",
        "gio" to "Giovedì", "ven" to "Venerdì")
    giorni.forEach { (chiave, nome) ->
        val lezioni = orario.optJSONArray(chiave) ?: return@forEach
        GlassCard(Modifier.fillMaxWidth()) {
            Text(nome, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Color.White)
            for (i in 0 until lezioni.length()) {
                val l = lezioni.optJSONObject(i) ?: continue
                Text("${l.optString("inizio")} ${l.optString("materia")} · ${l.optString("aula")}",
                    color = Color.White)
            }
        }
    }
}

@Composable
fun SchermataPomodoro() {
    var minutiStudio by remember { mutableIntStateOf(25) }
    var secondiRimasti by remember { mutableIntStateOf(25 * 60) }
    var inCorso by remember { mutableStateOf(false) }
    var inPausa by remember { mutableStateOf(false) }

    LaunchedEffect(inCorso) {
        while (inCorso && secondiRimasti > 0) { delay(1000); secondiRimasti-- }
        if (inCorso && secondiRimasti == 0) {
            inPausa = !inPausa
            secondiRimasti = if (inPausa) 5 * 60 else minutiStudio * 60
        }
    }

    GlassCard(Modifier.fillMaxWidth()) {
        Text(if (inPausa) "Pausa" else "Studio", color = VerdePallido, fontSize = 16.sp)
        Text("%02d:%02d".format(secondiRimasti / 60, secondiRimasti % 60),
            fontSize = 56.sp, fontWeight = FontWeight.Bold, color = Color.White)
    }
    GlassButton(if (inCorso) "Pausa timer" else "Avvia", primario = true) { inCorso = !inCorso }
    GlassButton("25 / 5") { minutiStudio = 25; secondiRimasti = 25 * 60; inPausa = false; inCorso = false }
    GlassButton("50 / 10") { minutiStudio = 50; secondiRimasti = 50 * 60; inPausa = false; inCorso = false }
    GlassButton("Reset") { secondiRimasti = minutiStudio * 60; inPausa = false; inCorso = false }
}
