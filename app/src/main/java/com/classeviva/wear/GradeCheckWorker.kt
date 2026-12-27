package com.classeviva.wear

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

class GradeCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val store = SessionStore(applicationContext)
        val settings = store.loadNotifSettings()
        if (!settings.gradesEnabled && !settings.testsEnabled) {
            return Result.success()
        }

        val session = store.loadSession() ?: return Result.success()
        val headers = store.loadHeadersConfig()
        var token = session.token

        suspend fun <T> withAutoReauth(block: suspend (String) -> kotlin.Result<T>): kotlin.Result<T> {
            val first = block(token)
            if (first.exceptionOrNull() is UnauthorizedException && !session.isManualToken && session.uid.isNotBlank()) {
                val reLogin = ClasseVivaApi.login(
                    uid = session.uid,
                    pass = session.pass,
                    ident = session.ident,
                    customHeaders = headers
                ).getOrElse { return kotlin.Result.failure(it) }
                token = reLogin.token.orEmpty()
                store.updateToken(token)
                return block(token)
            }
            return first
        }

        var hadNetworkFailure = false
        val oldCache = store.loadCache() ?: CachedDashboard()
        var updatedGrades = oldCache.grades
        var updatedAgenda = oldCache.agenda

        if (settings.gradesEnabled) {
            val gradesRes = withAutoReauth { t -> ClasseVivaApi.getGrades(t, session.studentId, headers) }
            if (gradesRes.isSuccess) {
                val freshGrades = gradesRes.getOrDefault(emptyList())
                updatedGrades = freshGrades
                val activeGrades = freshGrades.filter { !it.canceled }
                val knownKeys = store.loadKnownGradeKeys()
                val currentKeys = activeGrades.map { it.uniqueKey() }.toSet()

                if (knownKeys.isEmpty()) {
                    // Prima sincronizzazione: memorizza i voti esistenti senza inviare raffica di notifiche
                    store.saveKnownGradeKeys(currentKeys)
                } else {
                    val newGrades = activeGrades.filter { it.uniqueKey() !in knownKeys }
                    if (newGrades.isNotEmpty()) {
                        val unread = store.loadUnreadGradeKeys().toMutableSet()
                        unread.addAll(newGrades.map { it.uniqueKey() })
                        store.saveUnreadGradeKeys(unread)
                        store.saveKnownGradeKeys(knownKeys + currentKeys)
                        val avg = computeWeightedAverage(activeGrades)
                        NotificationHelper.notifyNewGrades(applicationContext, newGrades, avg)
                    } else {
                        store.saveKnownGradeKeys(knownKeys + currentKeys)
                    }
                }
            } else {
                hadNetworkFailure = true
            }
        }

        if (settings.testsEnabled) {
            val today = LocalDate.now()
            val fmt = DateTimeFormatter.ofPattern("yyyyMMdd")
            val begin = today.format(fmt)
            val end = today.plusDays(3).format(fmt)
            val agendaRes = withAutoReauth { t -> ClasseVivaApi.getAgenda(t, session.studentId, begin, end, headers) }
            if (agendaRes.isSuccess) {
                val freshAgenda = agendaRes.getOrDefault(emptyList())
                val testsSoon = freshAgenda.filter { isLikelyTest(it) }
                val knownTests = store.loadKnownTestKeys()
                val currentTestKeys = testsSoon.map { it.uniqueKey() }.toSet()

                if (knownTests.isEmpty()) {
                    store.saveKnownTestKeys(currentTestKeys)
                } else {
                    val newTests = testsSoon.filter { it.uniqueKey() !in knownTests }
                    if (newTests.isNotEmpty()) {
                        store.saveKnownTestKeys(knownTests + currentTestKeys)
                        NotificationHelper.notifyUpcomingTests(applicationContext, newTests)
                    }
                }
                if (updatedAgenda.isEmpty()) {
                    updatedAgenda = freshAgenda
                }
            }
        }

        val now = System.currentTimeMillis()
        store.saveLastBgCheckMs(now)
        store.saveCache(
            oldCache.copy(
                grades = updatedGrades,
                agenda = updatedAgenda,
                updatedAtEpochMs = if (!hadNetworkFailure) now else oldCache.updatedAtEpochMs
            )
        )

        return if (hadNetworkFailure) Result.retry() else Result.success()
    }
}

object WorkScheduler {
    private const val UNIQUE_PERIODIC_NAME = "cvv_grade_poll_periodic"
    private const val UNIQUE_IMMEDIATE_NAME = "cvv_grade_poll_now"

    fun syncSchedule(context: Context, settings: NotificationSettings) {
        val wm = WorkManager.getInstance(context)
        if (!settings.gradesEnabled && !settings.testsEnabled) {
            wm.cancelUniqueWork(UNIQUE_PERIODIC_NAME)
            return
        }
        val minutes = settings.intervalMinutes.coerceAtLeast(15).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<GradeCheckWorker>(minutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()

        wm.enqueueUniquePeriodicWork(
            UNIQUE_PERIODIC_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun runNow(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<GradeCheckWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_IMMEDIATE_NAME,
            androidx.work.ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork(UNIQUE_PERIODIC_NAME)
        wm.cancelUniqueWork(UNIQUE_IMMEDIATE_NAME)
    }
}
