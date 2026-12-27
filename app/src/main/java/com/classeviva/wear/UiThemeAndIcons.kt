package com.classeviva.wear

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object WearPalette {
    val BgBlack = Color(0xFF000000)
    val SurfaceCard = Color(0xFF15151C)
    val SurfaceElevated = Color(0xFF1F1F29)
    val BorderSubtle = Color(0xFF2A2A37)
    val AccentRed = Color(0xFFE53935)
    val AccentRedSoft = Color(0xFF38161A)
    val AccentRedText = Color(0xFFFF8A80)
    val GoodGreen = Color(0xFF34D399)
    val GoodGreenBg = Color(0xFF0E2A20)
    val BadCoral = Color(0xFFFB7185)
    val BadCoralBg = Color(0xFF33141B)
    val InfoBlue = Color(0xFF60A5FA)
    val InfoBlueBg = Color(0xFF10243C)
    val WarnAmber = Color(0xFFFBBF24)
    val WarnAmberBg = Color(0xFF2E220B)
    val TextPrimary = Color(0xFFF4F4F7)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
}

@Composable
fun WearScreen(content: ScalingLazyListScope.() -> Unit) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    // Senza Vignette per ridurre il costo GPU sui frame di scorrimento e mantenere il nero AMOLED puro
    Scaffold(
        timeText = { TimeText() },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(WearPalette.BgBlack)
                .rotaryScrollable(
                    behavior = RotaryScrollableDefaults.behavior(scrollableState = listState),
                    focusRequester = focusRequester
                ),
            autoCentering = null,
            contentPadding = PaddingValues(top = 34.dp, start = 14.dp, end = 14.dp, bottom = 52.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Composable
fun AverageRing(
    average: Double?,
    size: Dp = 74.dp,
    strokeWidth: Dp = 7.dp
) {
    val color = gradeColor(average, null)
    val targetFraction = ((average ?: 0.0) / 10.0).coerceIn(0.0, 1.0).toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "avgRing"
    )

    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = WearPalette.SurfaceElevated,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (average != null) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedFraction,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = average?.let { formatAvg(it) } ?: "--",
            color = if (average != null) color else WearPalette.TextMuted,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun IconChart(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val bw = w * 0.2f
        val r = CornerRadius(bw / 2f, bw / 2f)
        drawRoundRect(color, Offset(w * 0.1f, h * 0.55f), Size(bw, h * 0.35f), r)
        drawRoundRect(color, Offset(w * 0.4f, h * 0.2f), Size(bw, h * 0.7f), r)
        drawRoundRect(color, Offset(w * 0.7f, h * 0.38f), Size(bw, h * 0.52f), r)
    }
}

@Composable
fun IconCalendar(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.12f, h * 0.22f),
            size = Size(w * 0.76f, h * 0.66f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            style = s
        )
        drawLine(color, Offset(w * 0.12f, h * 0.44f), Offset(w * 0.88f, h * 0.44f), strokeWidth = w * 0.1f)
        drawLine(color, Offset(w * 0.32f, h * 0.1f), Offset(w * 0.32f, h * 0.28f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.68f, h * 0.1f), Offset(w * 0.68f, h * 0.28f), strokeWidth = w * 0.11f, cap = StrokeCap.Round)
    }
}

@Composable
fun IconBook(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.11f, cap = StrokeCap.Round)
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.12f),
            size = Size(w * 0.64f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
            style = s
        )
        drawLine(color, Offset(w * 0.34f, h * 0.36f), Offset(w * 0.66f, h * 0.36f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.56f), Offset(w * 0.58f, h * 0.56f), strokeWidth = w * 0.09f, cap = StrokeCap.Round)
    }
}

@Composable
fun IconRefresh(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = Stroke(width = w * 0.13f, cap = StrokeCap.Round)
        drawArc(
            color = color,
            startAngle = -55f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.16f, h * 0.16f),
            size = Size(w * 0.68f, h * 0.68f),
            style = s
        )
        val arrow = Path().apply {
            moveTo(w * 0.66f, h * 0.1f)
            lineTo(w * 0.88f, h * 0.25f)
            lineTo(w * 0.62f, h * 0.34f)
            close()
        }
        drawPath(arrow, color)
    }
}

@Composable
fun IconLogout(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.12f
        drawLine(color, Offset(w * 0.2f, h * 0.16f), Offset(w * 0.2f, h * 0.84f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.2f, h * 0.16f), Offset(w * 0.48f, h * 0.16f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.2f, h * 0.84f), Offset(w * 0.48f, h * 0.84f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.42f, h * 0.5f), Offset(w * 0.84f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.68f, h * 0.32f), Offset(w * 0.86f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.68f, h * 0.68f), Offset(w * 0.86f, h * 0.5f), sw, StrokeCap.Round)
    }
}

@Composable
fun IconEye(visible: Boolean, color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.08f, h * 0.5f)
            cubicTo(w * 0.28f, h * 0.16f, w * 0.72f, h * 0.16f, w * 0.92f, h * 0.5f)
            cubicTo(w * 0.72f, h * 0.84f, w * 0.28f, h * 0.84f, w * 0.08f, h * 0.5f)
        }
        drawPath(path, color, style = Stroke(width = w * 0.1f, cap = StrokeCap.Round))
        drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.5f, h * 0.5f))
        if (!visible) {
            drawLine(color, Offset(w * 0.18f, h * 0.82f), Offset(w * 0.82f, h * 0.18f), w * 0.11f, StrokeCap.Round)
        }
    }
}

@Composable
fun IconChevron(color: Color, modifier: Modifier = Modifier.size(12.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sw = w * 0.16f
        drawLine(color, Offset(w * 0.3f, h * 0.2f), Offset(w * 0.72f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.5f), Offset(w * 0.3f, h * 0.8f), sw, StrokeCap.Round)
    }
}

private val IT_LOCALE = Locale.forLanguageTag("it-IT")
private val SHORT_DATE_FMT = DateTimeFormatter.ofPattern("d MMM", IT_LOCALE)
private val AGENDA_DATE_FMT = DateTimeFormatter.ofPattern("EEE d MMM", IT_LOCALE)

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
            else -> d.format(AGENDA_DATE_FMT).replaceFirstChar { it.titlecase(IT_LOCALE) }
        }
    }.getOrDefault(iso)
}

fun gradeColor(value: Double?, apiColor: String?): Color = when {
    apiColor.equals("red", ignoreCase = true) -> WearPalette.BadCoral
    apiColor.equals("blue", ignoreCase = true) -> WearPalette.InfoBlue
    apiColor.equals("green", ignoreCase = true) -> WearPalette.GoodGreen
    value == null -> WearPalette.TextSecondary
    value < 6.0 -> WearPalette.BadCoral
    else -> WearPalette.GoodGreen
}

fun gradeBgColor(value: Double?, apiColor: String?): Color = when {
    apiColor.equals("red", ignoreCase = true) -> WearPalette.BadCoralBg
    apiColor.equals("blue", ignoreCase = true) -> WearPalette.InfoBlueBg
    apiColor.equals("green", ignoreCase = true) -> WearPalette.GoodGreenBg
    value == null -> WearPalette.SurfaceElevated
    value < 6.0 -> WearPalette.BadCoralBg
    else -> WearPalette.GoodGreenBg
}

fun isLikelyTest(item: AgendaItem): Boolean {
    if (item.evtCode.equals("AGNT", ignoreCase = true)) {
        val n = item.notes.orEmpty().lowercase(IT_LOCALE)
        if (listOf("verifica", "test", "interrogaz", "compito in classe", "esame").any { it in n }) {
            return true
        }
    }
    val n = item.notes.orEmpty().lowercase(IT_LOCALE)
    return listOf("verifica", "interrogaz", "compito in classe").any { it in n }
}
