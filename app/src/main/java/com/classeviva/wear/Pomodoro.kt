package com.classeviva.wear

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.wear.compose.material.*
import kotlinx.coroutines.delay

/**
 * Pomodoro 25 studio / 5 pausa, pausa lunga 15 dopo 4 cicli.
 * Lo stato vive in SharedPreferences con timestamp di fine: continua a
 * schermo spento. Un foreground service leggero tiene sveglia la CPU solo
 * durante una fase attiva e vibra a fine fase.
 */
object PomodoroState {
    private const val PREFS = "pomodoro"

    /** Preset: 25/5 classico, 50/10 lungo, personalizzato (studio scelto, pausa = studio/5). */
    data class Preset(val nome: String, val studioMin: Int, val pausaMin: Int) {
        val pausaLungaMin get() = pausaMin * 3
    }
    val PRESETS = listOf(Preset("25/5", 25, 5), Preset("50/10", 50, 10))

    data class State(val fase: String, val fineEpoch: Long, val rimanentiSec: Int,
                     val ciclo: Int, val attivo: Boolean,
                     val studioMin: Int = 25, val pausaMin: Int = 5, val materia: String = "")

    fun load(c: Context): State {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val studio = p.getInt("studioMin", 25)
        return State(
            p.getString("fase", "Studio") ?: "Studio",
            p.getLong("fine", 0L),
            p.getInt("rimanenti", studio * 60),
            p.getInt("ciclo", 1),
            p.getBoolean("attivo", false),
            studio,
            p.getInt("pausaMin", 5),
            p.getString("materia", "") ?: ""
        )
    }

    fun save(c: Context, s: State) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("fase", s.fase).putLong("fine", s.fineEpoch)
            .putInt("rimanenti", s.rimanentiSec).putInt("ciclo", s.ciclo)
            .putBoolean("attivo", s.attivo)
            .putInt("studioMin", s.studioMin).putInt("pausaMin", s.pausaMin).putString("materia", s.materia).apply()
    }

    fun durataSec(s: State, fase: String = s.fase): Int = when (fase) {
        "Pausa" -> s.pausaMin * 60
        "Pausa lunga" -> s.pausaMin * 3 * 60
        else -> s.studioMin * 60
    }

    fun prossima(s: State): State = when (s.fase) {
        "Studio" -> if (s.ciclo >= 4)
            s.copy(fase = "Pausa lunga", fineEpoch = 0, ciclo = 1, attivo = false,
                rimanentiSec = s.pausaMin * 3 * 60)
        else s.copy(fase = "Pausa", fineEpoch = 0, attivo = false,
            rimanentiSec = s.pausaMin * 60)
        "Pausa" -> s.copy(fase = "Studio", fineEpoch = 0, ciclo = s.ciclo + 1,
            attivo = false, rimanentiSec = s.studioMin * 60)
        else -> s.copy(fase = "Studio", fineEpoch = 0, ciclo = 1,
            attivo = false, rimanentiSec = s.studioMin * 60)
    }

    fun reset(s: State, studioMin: Int = s.studioMin, pausaMin: Int = s.pausaMin): State =
        State("Studio", 0, studioMin * 60, 1, false, studioMin, pausaMin, s.materia)
}

class PomodoroService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile private var running = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.createNotificationChannel(
            NotificationChannel("pomodoro", "Pomodoro", NotificationManager.IMPORTANCE_LOW)
        )
        val n = NotificationCompat.Builder(this, "pomodoro")
            .setSmallIcon(R.drawable.ic_cvv_notif)
            .setContentTitle("Pomodoro in corso")
            .setOngoing(true).build()
        startForeground(200, n)

        // Wake lock solo per la fase attiva (+1 min di margine), niente sprechi.
        val iniziale = PomodoroState.load(this)
        val restaMs = (iniziale.fineEpoch - System.currentTimeMillis()).coerceAtLeast(0)
        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "studentos:pomodoro")
        wakeLock?.acquire(restaMs + 60_000L)

        Thread {
            while (running) {
                val s = PomodoroState.load(this)
                if (!s.attivo) break
                val resta = s.fineEpoch - System.currentTimeMillis()
                if (resta <= 0) {
                    if (s.fase == "Studio")
                        StudyStats.recordPomodoro(this, s.studioMin, s.materia)
                    vibra(this)
                    PomodoroState.save(this, PomodoroState.prossima(s))
                    break
                }
                // Dormi fino a fine fase (controllo al massimo ogni 30 s se l'utente mette in pausa).
                Thread.sleep(minOf(resta, 30_000L))
            }
            try { wakeLock?.release() } catch (e: Exception) {}
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }.start()
        return START_STICKY
    }

    override fun onDestroy() {
        running = false
        try { wakeLock?.release() } catch (e: Exception) {}
        super.onDestroy()
    }

    companion object {
        fun vibra(c: Context) {
            val v = c.getSystemService(Vibrator::class.java) ?: return
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300, 150, 500), -1))
        }
        fun start(c: Context) {
            val i = Intent(c, PomodoroService::class.java)
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
        }
        fun stop(c: Context) = c.stopService(Intent(c, PomodoroService::class.java))
    }
}

@Composable
fun PomodoroCard(materie: List<String> = emptyList()) {
    val context = LocalContext.current
    var state by remember { mutableStateOf(PomodoroState.load(context)) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.attivo) {
        while (state.attivo) {
            delay(1000)
            tick++
            val s = PomodoroState.load(context)
            if (!s.attivo) state = s
        }
    }

    val rimanenti = if (state.attivo)
        maxOf(0, ((state.fineEpoch - System.currentTimeMillis()) / 1000).toInt())
    else state.rimanentiSec
    val mm = rimanenti / 60; val ss = rimanenti % 60
    val totale = PomodoroState.durataSec(state).coerceAtLeast(1)
    val progresso = 1f - (rimanenti.toFloat() / totale).coerceIn(0f, 1f)

    fun applica(s: PomodoroState.State) {
        PomodoroState.save(context, s); state = s
        if (s.attivo) PomodoroService.start(context) else PomodoroService.stop(context)
    }

    Card(onClick = {}, modifier = Modifier.fillMaxWidth(),
        backgroundPainter = CardDefaults.cardBackgroundPainter(startBackgroundColor = VerdeScuro)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("${state.fase} · ciclo ${state.ciclo}/4", fontSize = 13.sp, color = VerdeChiaro)
            if (state.materia.isNotBlank())
                Text("Studio: ${state.materia}", fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, color = Color.White)
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = progresso,
                    modifier = Modifier.size(118.dp),
                    indicatorColor = VerdeChiaro, trackColor = Verde,
                    strokeWidth = 6.dp
                )
                Text(String.format("%02d:%02d", mm, ss), fontSize = 32.sp,
                    fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip(onClick = {
                    if (state.attivo) applica(state.copy(attivo = false,
                        rimanentiSec = rimanenti, fineEpoch = 0))
                    else applica(state.copy(attivo = true,
                        fineEpoch = System.currentTimeMillis() + rimanenti * 1000L))
                }, label = { Text(if (state.attivo) "Pausa" else "Avvia", fontSize = 15.sp) },
                    colors = ChipDefaults.chipColors(backgroundColor = Verde))
                Chip(onClick = { applica(PomodoroState.reset(state)) },
                    label = { Text("Reset", fontSize = 15.sp) },
                    colors = ChipDefaults.chipColors(backgroundColor = VerdeMedio))
            }
            if (!state.attivo && materie.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Cosa studi?", fontSize = 12.sp, color = VerdePallido)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    materie.take(3).forEach { m ->
                        val sel = state.materia == m
                        Chip(onClick = { applica(state.copy(materia = if (sel) "" else m)) },
                            label = { Text(m, fontSize = 12.sp) },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = if (sel) VerdeChiaro else Verde,
                                contentColor = if (sel) Sfondo else Color.White))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    materie.drop(3).take(3).forEach { m ->
                        val sel = state.materia == m
                        Chip(onClick = { applica(state.copy(materia = if (sel) "" else m)) },
                            label = { Text(m, fontSize = 12.sp) },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = if (sel) VerdeChiaro else Verde,
                                contentColor = if (sel) Sfondo else Color.White))
                    }
                }
            }
            if (!state.attivo) {
                Spacer(Modifier.height(8.dp))
                Text("Preset", fontSize = 12.sp, color = VerdePallido)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PomodoroState.PRESETS.forEach { preset ->
                        val selected = state.studioMin == preset.studioMin &&
                            state.pausaMin == preset.pausaMin
                        Chip(onClick = {
                            applica(PomodoroState.reset(state, preset.studioMin, preset.pausaMin))
                        }, label = { Text(preset.nome, fontSize = 14.sp) },
                            colors = ChipDefaults.chipColors(
                                backgroundColor = if (selected) VerdeChiaro else Verde,
                                contentColor = if (selected) Sfondo else Color.White))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Personalizzato: studio ${state.studioMin} min", fontSize = 12.sp,
                    color = VerdePallido)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Chip(onClick = {
                        val m = (state.studioMin - 5).coerceAtLeast(10)
                        applica(PomodoroState.reset(state, m, (m / 5).coerceAtLeast(2)))
                    }, label = { Text("-5", fontSize = 15.sp) },
                        colors = ChipDefaults.chipColors(backgroundColor = Verde))
                    Chip(onClick = {
                        val m = (state.studioMin + 5).coerceAtMost(90)
                        applica(PomodoroState.reset(state, m, (m / 5).coerceAtLeast(2)))
                    }, label = { Text("+5", fontSize = 15.sp) },
                        colors = ChipDefaults.chipColors(backgroundColor = Verde))
                }
            }
        }
    }
}
