package com.wearstudent.phone

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Sincronizzazione concettuale:
 * Notion Student OS -> Muse aggiorna school-data.json su GitHub
 * -> app telefono e app watch scaricano lo stesso file.
 * Nessun token Notion/GitHub dentro l'app: solo lettura pubblica del JSON.
 * PDF e bigliettini caricati dall'utente restano sul telefono e vengono
 * esportati in un JSON da unire a school-data.json (vedi README).
 */
object Sync {
    const val DATA_URL =
        "https://raw.githubusercontent.com/nicolocarpenedo433-spec/Wear-Student/main/school-data.json"

    fun scarica(context: Context): JSONObject? = try {
        val conn = URL(DATA_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000; conn.readTimeout = 8000
        val testo = conn.inputStream.bufferedReader().readText()
        File(context.filesDir, "school-data.json").writeText(testo) // cache offline
        JSONObject(testo)
    } catch (e: Exception) {
        cache(context)
    }

    fun cache(context: Context): JSONObject? = try {
        JSONObject(File(context.filesDir, "school-data.json").readText())
    } catch (e: Exception) { null }
}

/** Bigliettini creati SOLO dall'utente (o da PDF suoi). Nessun contenuto inventato. */
data class Bigliettino(val titolo: String, val materia: String, val righe: List<String>)

object ArchivioLocale {
    private fun file(c: Context) = File(c.filesDir, "bigliettini.json")

    fun carica(c: Context): List<Bigliettino> = try {
        val arr = JSONArray(file(c).readText())
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val r = o.optJSONArray("righe") ?: JSONArray()
            Bigliettino(o.optString("titolo"), o.optString("materia"),
                List(r.length()) { r.optString(it) })
        }
    } catch (e: Exception) { emptyList() }

    fun salva(c: Context, lista: List<Bigliettino>) {
        val arr = JSONArray()
        lista.forEach { b ->
            arr.put(JSONObject().put("titolo", b.titolo).put("materia", b.materia)
                .put("righe", JSONArray(b.righe)))
        }
        file(c).writeText(arr.toString())
    }

    /** JSON pronto da unire in school-data.json sotto "bigliettini". */
    fun esportaJson(lista: List<Bigliettino>): String {
        val arr = JSONArray()
        lista.forEach { b ->
            arr.put(JSONObject().put("titolo", b.titolo).put("materia", b.materia)
                .put("righe", JSONArray(b.righe)))
        }
        return JSONObject().put("bigliettini", arr).toString(2)
    }
}

object PdfTools {
    /** Estrae il testo dal PDF scelto dall'utente. */
    fun estraiTesto(context: Context, uri: Uri): String {
        PDFBoxResourceLoader.init(context)
        context.contentResolver.openInputStream(uri).use { input ->
            PDDocument.load(input).use { doc ->
                return PDFTextStripper().getText(doc)
            }
        }
    }

    /**
     * Adatta il testo allo schermo tondo del watch:
     * schermate corte (~180 caratteri, frasi intere), caratteri grandi,
     * una schermata per volta, niente zoom.
     */
    fun schermateWatch(testo: String, maxCaratteri: Int = 180): List<String> {
        val pulito = testo.replace(Regex("\\s+"), " ").trim()
        if (pulito.isEmpty()) return emptyList()
        val frasi = pulito.split(Regex("(?<=[.!?;:])\\s+"))
        val schermate = mutableListOf<String>()
        var corrente = StringBuilder()
        for (frase in frasi) {
            if (corrente.length + frase.length + 1 > maxCaratteri && corrente.isNotEmpty()) {
                schermate.add(corrente.toString().trim()); corrente = StringBuilder()
            }
            // Frase lunghissima: spezzala a parole
            var resto = frase
            while (resto.length > maxCaratteri) {
                val taglio = resto.lastIndexOf(' ', maxCaratteri).coerceAtLeast(1)
                schermate.add(resto.substring(0, taglio).trim())
                resto = resto.substring(taglio).trim()
            }
            if (corrente.isNotEmpty()) corrente.append(' ')
            corrente.append(resto)
        }
        if (corrente.isNotBlank()) schermate.add(corrente.toString().trim())
        return schermate
    }
}
