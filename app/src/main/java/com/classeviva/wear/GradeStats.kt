package com.classeviva.wear

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val IT_LOCALE: Locale = Locale.forLanguageTag("it-IT")
private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("d MMM", IT_LOCALE)
private val AGENDA_DATE_FMT = DateTimeFormatter.ofPattern("EEE d MMM", IT_LOCALE)

fun computeWeightedAverage(list: List<GradeItem>): Double? {
    val valid = list.filter {
        !it.canceled && it.decimalValue != null && (it.weightFactor ?: 1.0) > 0.0
    }
    if (valid.isEmpty()) return null
    val weightedSum = valid.sumOf { (it.decimalValue ?: 0.0) * (it.weightFactor ?: 1.0) }
    val totalWeight = valid.sumOf { it.weightFactor ?: 1.0 }
    return if (totalWeight > 0.0) weightedSum / totalWeight else null
}

fun computeSubjectAverages(list: List<GradeItem>): List<SubjectAverage> {
    return list.filter { !it.canceled && !it.subjectDesc.isNullOrBlank() }
        .groupBy { it.subjectDesc.orEmpty().trim() }
        .mapNotNull { (subject, items) ->
            val valid = items.filter { it.decimalValue != null && (it.weightFactor ?: 1.0) > 0.0 }
                .sortedBy { it.evtDate.orEmpty() }
            if (valid.isEmpty()) return@mapNotNull null
            val avg = computeWeightedAverage(valid) ?: return@mapNotNull null
            val trend = if (valid.size >= 2) {
                val prevAvg = computeWeightedAverage(valid.dropLast(1)) ?: avg
                val diff = avg - prevAvg
                when {
                    diff > 0.05 -> 1
                    diff < -0.05 -> -1
                    else -> 0
                }
            } else 0
            SubjectAverage(subject, avg, valid.size, trend)
        }
        .sortedByDescending { it.average }
}

/**
 * Calcola il voto necessario (peso 1.0) per raggiungere la media obiettivo nella materia.
 * Restituisce null se non ci sono ancora voti.
 */
fun neededGradeForTarget(grades: List<GradeItem>, target: Double): Double? {
    val valid = grades.filter { !it.canceled && it.decimalValue != null && (it.weightFactor ?: 1.0) > 0.0 }
    if (valid.isEmpty()) return target
    val wSum = valid.sumOf { (it.decimalValue ?: 0.0) * (it.weightFactor ?: 1.0) }
    val wTotal = valid.sumOf { it.weightFactor ?: 1.0 }
    return target * (wTotal + 1.0) - wSum
}

fun formatAvg(value: Double): String = String.format(IT_LOCALE, "%.2f", value)

fun formatShortDate(rawDate: String?): String {
    val iso = rawDate?.take(10) ?: return ""
    return runCatching { LocalDate.parse(iso).format(SHORT_DATE_FMT) }.getOrDefault(iso)
}

fun formatAgendaDate(rawDate: String?): String {
    val iso = rawDate?.take(10) ?: return ""
    return runCatching {
        val d = LocalDate.parse(iso)
        val today = LocalDate.now()
        when (d) {
            today -> "Oggi"
            today.plusDays(1) -> "Domani"
            today.minusDays(1) -> "Ieri"
            else -> d.format(AGENDA_DATE_FMT).replaceFirstChar { it.titlecase(IT_LOCALE) }
        }
    }.getOrDefault(iso)
}

fun isLikelyTest(item: AgendaItem): Boolean {
    val n = item.notes.orEmpty().lowercase(IT_LOCALE)
    val keywords = listOf("verifica", "test", "interrogaz", "compito in classe", "esame", "prova scritta", "prova pratica")
    return keywords.any { it in n }
}

fun isAbsenceInPeriod(dateStr: String?): Boolean = !dateStr.isNullOrBlank()

fun absenceLabel(code: String?): String = when (code?.uppercase(Locale.ROOT)) {
    "ABA0" -> "Assenza"
    "ABR0", "ABR1" -> "Ritardo"
    "ABU0" -> "Uscita anticipata"
    else -> code ?: "Evento"
}
