package com.classeviva.wear

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object NotificationHelper {
    const val CHANNEL_GRADES = "cvv_grades_channel"
    const val CHANNEL_AGENDA = "cvv_agenda_channel"
    const val EXTRA_OPEN_ROUTE = "open_route"

    private const val NOTIF_ID_GRADES = 1001
    private const val NOTIF_ID_TESTS = 1002
    private const val NOTIF_ID_TEST_PREVIEW = 1099

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val gradesChannel = NotificationChannel(
            CHANNEL_GRADES,
            "Nuovi voti",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Avvisa appena viene pubblicato un nuovo voto su ClasseViva"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 180, 90, 240)
            setShowBadge(true)
        }

        val agendaChannel = NotificationChannel(
            CHANNEL_AGENDA,
            "Promemoria verifiche",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avvisa per nuove verifiche e interrogazioni previste a breve"
            enableVibration(true)
        }

        manager.createNotificationChannel(gradesChannel)
        manager.createNotificationChannel(agendaChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun notifyNewGrades(
        context: Context,
        newGrades: List<GradeItem>,
        overallAverage: Double?
    ) {
        if (newGrades.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = PendingIntent.getActivity(
            context,
            201,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_ROUTE, "grades")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val avgLine = overallAverage?.let { " • Media: ${formatAvg(it)}" }.orEmpty()

        val notification = if (newGrades.size == 1) {
            val g = newGrades.first()
            val valueStr = g.displayValue ?: g.decimalValue?.toString() ?: "?"
            val subj = g.subjectDesc?.ifBlank { "Materia" } ?: "Materia"
            val meta = listOfNotNull(
                g.componentDesc?.takeIf { it.isNotBlank() },
                formatShortDate(g.evtDate).takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            val shortText = "$valueStr${if (meta.isNotBlank()) " ($meta)" else ""}$avgLine"
            val longText = buildString {
                append(shortText)
                if (!g.notesForFamily.isNullOrBlank()) {
                    append("\n").append(g.notesForFamily.trim())
                }
            }
            val accent = if ((g.decimalValue ?: 6.0) < 6.0) 0xFFFB7185.toInt() else 0xFF34D399.toInt()

            NotificationCompat.Builder(context, CHANNEL_GRADES)
                .setSmallIcon(R.drawable.ic_cvv_notif)
                .setColor(accent)
                .setContentTitle("Nuovo voto: $subj")
                .setContentText(shortText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(longText))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()
        } else {
            val summaryLines = newGrades.take(5).joinToString("\n") { g ->
                val valStr = g.displayValue ?: g.decimalValue?.toString() ?: "?"
                "• ${g.subjectDesc.orEmpty()}: $valStr"
            }
            val extra = if (newGrades.size > 5) "\n+${newGrades.size - 5} altri voti" else ""
            val body = "$summaryLines$extra${if (avgLine.isNotBlank()) "\n$avgLine" else ""}"

            NotificationCompat.Builder(context, CHANNEL_GRADES)
                .setSmallIcon(R.drawable.ic_cvv_notif)
                .setColor(0xFFE53935.toInt())
                .setContentTitle("${newGrades.size} nuovi voti su ClasseViva")
                .setContentText(newGrades.take(2).joinToString(", ") { "${it.subjectDesc.orEmpty()} ${it.displayValue ?: ""}".trim() })
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(openIntent)
                .build()
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_GRADES, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun notifyUpcomingTests(context: Context, tests: List<AgendaItem>) {
        if (tests.isEmpty() || !hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = PendingIntent.getActivity(
            context,
            202,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_ROUTE, "agenda")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val first = tests.first()
        val title = if (tests.size == 1) {
            "Verifica ${formatAgendaDate(first.evtDatetimeBegin)}"
        } else {
            "${tests.size} verifiche in arrivo"
        }
        val text = tests.take(3).joinToString("\n") { item ->
            val subj = item.subjectDesc?.takeIf { it.isNotBlank() }?.let { "$it: " }.orEmpty()
            "• $subj${item.notes?.trim().orEmpty().take(60)}"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_AGENDA)
            .setSmallIcon(R.drawable.ic_cvv_notif)
            .setColor(0xFFFBBF24.toInt())
            .setContentTitle(title)
            .setContentText(first.notes?.trim().orEmpty().ifBlank { first.subjectDesc.orEmpty() })
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_TESTS, notification)
        }
    }

    @SuppressLint("MissingPermission")
    fun sendTestNotification(context: Context) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = PendingIntent.getActivity(
            context,
            203,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_OPEN_ROUTE, "grades")
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_GRADES)
            .setSmallIcon(R.drawable.ic_cvv_notif)
            .setColor(0xFF34D399.toInt())
            .setContentTitle("Nuovo voto: INFORMATICA")
            .setContentText("8½ (Pratico) • Notifica di test")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "8½ (Pratico) • Notifica di test\nLe notifiche voti sono attive sul tuo smartwatch. Tocca per aprire i voti."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_TEST_PREVIEW, notification)
        }
    }
}
