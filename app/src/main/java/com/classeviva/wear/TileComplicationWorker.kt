package com.classeviva.wear

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.wear.protolayout.ActionBuilders
import androidx.wear.protolayout.ColorBuilders.argb
import androidx.wear.protolayout.DimensionBuilders.dp
import androidx.wear.protolayout.DimensionBuilders.expand
import androidx.wear.protolayout.LayoutElementBuilders
import androidx.wear.protolayout.ModifiersBuilders
import androidx.wear.protolayout.ResourceBuilders
import androidx.wear.protolayout.TimelineBuilders
import androidx.wear.protolayout.material.Colors
import androidx.wear.protolayout.material.Text
import androidx.wear.protolayout.material.Typography
import androidx.wear.protolayout.material.layouts.PrimaryLayout
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import androidx.work.*
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private val tileColors = Colors(
    /* primary */ 0xFF9EB891.toInt(), /* onPrimary */ 0xFF10160F.toInt(),
    /* surface */ 0xFF394931.toInt(), /* onSurface */ 0xFFFFFFFF.toInt()
)

/** Tile "Oggi a scuola": prossima lezione + prossima verifica, dati da Notion via JSON. */
class SchoolTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest):
        ListenableFuture<TileBuilders.Tile> {
        val data = SchoolRepository.cached(this)
        val st = SchoolLogic.lessonStatus(data)
        val test = SchoolLogic.upcomingTests(data).firstOrNull()

        val mainText = st?.lezione?.materia ?: "Niente lezioni"
        val subText = if (st != null) "${st.etichetta} · Aula ${st.lezione.aula}" else ""
        val testText = if (test != null)
            "Verifica ${test.materia}: ${SchoolLogic.urgencyLabel(test.data).lowercase()}" else ""

        val layout = PrimaryLayout.Builder(requestParams.deviceConfiguration)
            .setContent(
                LayoutElementBuilders.Column.Builder()
                    .addContent(Text.Builder(this, mainText)
                        .setTypography(Typography.TYPOGRAPHY_TITLE2)
                        .setColor(argb(tileColors.onSurface)).build())
                    .addContent(Text.Builder(this, subText)
                        .setTypography(Typography.TYPOGRAPHY_BODY2)
                        .setColor(argb(tileColors.primary)).build())
                    .addContent(Text.Builder(this, testText)
                        .setTypography(Typography.TYPOGRAPHY_CAPTION1)
                        .setColor(argb(tileColors.onSurface)).build())
                    .build()
            )
            .build()

        val tile = TileBuilders.Tile.Builder()
            .setResourcesVersion("1")
            .setFreshnessIntervalMillis(TimeUnit.MINUTES.toMillis(15))
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout))
            .build()
        return Futures.immediateFuture(tile)
    }

    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest):
        ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(
            ResourceBuilders.Resources.Builder().setVersion("1").build()
        )
}

/** Complicazione quadrante: prossima lezione (o verifica se non ci sono lezioni vicine). */
class NextLessonComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        build(type, "Matematica", "10:00 · B_17")

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val data = SchoolRepository.cached(this)
        val st = SchoolLogic.lessonStatus(data)
        val test = SchoolLogic.upcomingTests(data).firstOrNull()
        return when {
            st != null -> build(request.complicationType,
                st.lezione.materia.take(12), "${st.breve} · ${st.lezione.aula}")
            test != null -> build(request.complicationType,
                test.materia.take(12),
                "Verifica ${SchoolLogic.urgencyLabel(test.data).lowercase()}")
            else -> build(request.complicationType, "Libero", "Niente scuola")
        }
    }

    private fun build(type: ComplicationType, title: String, text: String): ComplicationData? =
        when (type) {
            ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
                PlainComplicationText.Builder(title).build(),
                PlainComplicationText.Builder("$title $text").build()
            ).setTitle(PlainComplicationText.Builder(text).build()).build()
            ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
                PlainComplicationText.Builder("$title · $text").build(),
                PlainComplicationText.Builder("$title $text").build()
            ).build()
            else -> null
        }
}

/** Aggiornamento automatico ogni 3 ore: scarica JSON da Notion, aggiorna Tile, avvisa verifiche domani. */
class SyncWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        SchoolRepository.refresh(applicationContext)
        try { TileService.getUpdater(applicationContext).requestUpdate(SchoolTileService::class.java)
            TileService.getUpdater(applicationContext).requestUpdate(TestsTileService::class.java) }
        catch (e: Exception) { /* tile non aggiunta */ }
        notifyTomorrowTests(applicationContext)
        notifyFirstLessonTomorrow(applicationContext)
        return Result.success()
    }

    private fun notifyTomorrowTests(context: Context) {
        val tomorrow = LocalDate.now().plusDays(1)
        val tests = SchoolRepository.cached(context).verifiche.filter {
            try { LocalDate.parse(it.data) == tomorrow } catch (e: Exception) { false }
        }
        if (tests.isEmpty()) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel("verifiche", "Verifiche", NotificationManager.IMPORTANCE_DEFAULT)
        )
        tests.forEachIndexed { i, v ->
            // Anti-spam: una sola notifica per verifica, anche se il sync gira ogni 3 ore.
            if (LocalPrefs.alreadyNotified(context, "verifica|${v.materia}|${v.data}")) return@forEachIndexed
            val n = NotificationCompat.Builder(context, "verifiche")
                .setSmallIcon(R.drawable.ic_cvv_notif)
                .setContentTitle("Domani: ${v.materia}")
                .setContentText("${v.ora} ${v.argomento}".trim())
                .setAutoCancel(true).build()
            try { nm.notify(100 + i, n) } catch (e: SecurityException) { }
        }
    }

    /** La sera (18-21) avvisa la prima lezione di domani, una volta sola. */
    private fun notifyFirstLessonTomorrow(context: Context) {
        val now = java.time.LocalDateTime.now()
        if (now.hour !in 18..21) return
        val tomorrow = now.toLocalDate().plusDays(1)
        val first = SchoolLogic.todayLessons(SchoolRepository.cached(context), tomorrow)
            .firstOrNull() ?: return
        if (LocalPrefs.alreadyNotified(context, "prima-lezione|$tomorrow")) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel("verifiche", "Verifiche", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val n = NotificationCompat.Builder(context, "verifiche")
            .setSmallIcon(R.drawable.ic_cvv_notif)
            .setContentTitle("Domani prima lezione: ${first.materia}")
            .setContentText("${first.inizio} · Aula ${first.aula}")
            .setAutoCancel(true).build()
        try { nm.notify(150, n) } catch (e: SecurityException) { }
    }

    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<SyncWorker>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "school-sync", ExistingPeriodicWorkPolicy.KEEP, req
            )
        }
    }
}

/** Tile "Verifiche": prossime 3 verifiche con giorni mancanti. */
class TestsTileService : TileService() {
    override fun onTileRequest(requestParams: RequestBuilders.TileRequest):
        ListenableFuture<TileBuilders.Tile> {
        val data = SchoolRepository.cached(this)
        val tests = SchoolLogic.upcomingTests(data).take(3)
        val col = LayoutElementBuilders.Column.Builder()
            .addContent(Text.Builder(this, "Verifiche")
                .setTypography(Typography.TYPOGRAPHY_TITLE2)
                .setColor(argb(tileColors.primary)).build())
        if (tests.isEmpty()) col.addContent(Text.Builder(this, "Nessuna in arrivo")
            .setTypography(Typography.TYPOGRAPHY_BODY2)
            .setColor(argb(tileColors.onSurface)).build())
        tests.forEach { v ->
            col.addContent(Text.Builder(this,
                "${v.materia} · ${SchoolLogic.urgencyLabel(v.data).lowercase()}")
                .setTypography(Typography.TYPOGRAPHY_BODY2)
                .setColor(argb(tileColors.onSurface)).build())
        }
        val layout = PrimaryLayout.Builder(requestParams.deviceConfiguration)
            .setContent(col.build()).build()
        return Futures.immediateFuture(TileBuilders.Tile.Builder()
            .setResourcesVersion("1")
            .setFreshnessIntervalMillis(TimeUnit.MINUTES.toMillis(60))
            .setTileTimeline(TimelineBuilders.Timeline.fromLayoutElement(layout)).build())
    }
    override fun onTileResourcesRequest(requestParams: RequestBuilders.ResourcesRequest):
        ListenableFuture<ResourceBuilders.Resources> =
        Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion("1").build())
}

private fun complicationBuild(type: ComplicationType, title: String, text: String): ComplicationData? =
    when (type) {
        ComplicationType.SHORT_TEXT -> ShortTextComplicationData.Builder(
            PlainComplicationText.Builder(title).build(),
            PlainComplicationText.Builder("$title $text").build()
        ).setTitle(PlainComplicationText.Builder(text).build()).build()
        ComplicationType.LONG_TEXT -> LongTextComplicationData.Builder(
            PlainComplicationText.Builder("$title · $text").build(),
            PlainComplicationText.Builder("$title $text").build()).build()
        else -> null
    }

/** Complicazione: prossima verifica. */
class NextTestComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        complicationBuild(type, "Fisica", "tra 5 giorni")
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val test = SchoolLogic.upcomingTests(SchoolRepository.cached(this)).firstOrNull()
        return if (test != null) complicationBuild(request.complicationType,
            test.materia.take(12), SchoolLogic.urgencyLabel(test.data).lowercase())
        else complicationBuild(request.complicationType, "Libero", "niente verifiche")
    }
}

/** Complicazione: task aperte. */
class OpenTasksComplicationService : SuspendingComplicationDataSourceService() {
    override fun getPreviewData(type: ComplicationType): ComplicationData? =
        complicationBuild(type, "3 task", "aperte")
    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val data = SchoolRepository.cached(this)
        val done = LocalPrefs.doneTasks(this)
        val aperte = data.task.count { LocalPrefs.taskKey(it) !in done }
        return complicationBuild(request.complicationType, "$aperte task", "aperte")
    }
}
