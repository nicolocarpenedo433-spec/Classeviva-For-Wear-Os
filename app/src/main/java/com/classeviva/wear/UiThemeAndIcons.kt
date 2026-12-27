package com.classeviva.wear

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

object WearPalette {
    val BgBlack = Color(0xFF000000)
    val SurfaceCard = Color(0xFF14141C)
    val SurfaceElevated = Color(0xFF1F1F2A)
    val BorderSubtle = Color(0xFF2B2B3A)
    val AccentRed = Color(0xFFE53935)
    val AccentRedSoft = Color(0xFF3A1519)
    val AccentRedText = Color(0xFFFF8A80)
    val GoodGreen = Color(0xFF34D399)
    val GoodGreenBg = Color(0xFF0D2A20)
    val BadCoral = Color(0xFFFB7185)
    val BadCoralBg = Color(0xFF34141C)
    val InfoBlue = Color(0xFF60A5FA)
    val InfoBlueBg = Color(0xFF0F243D)
    val WarnAmber = Color(0xFFFBBF24)
    val WarnAmberBg = Color(0xFF2F220A)
    val Purple = Color(0xFFC084FC)
    val PurpleBg = Color(0xFF261738)
    val TextPrimary = Color(0xFFF4F4F8)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
}

@Composable
fun WearScreen(content: ScalingLazyListScope.() -> Unit) {
    val listState = rememberScalingLazyListState(initialCenterItemIndex = 0)
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Nero AMOLED puro senza Vignette per scorrimento fluido a 60Hz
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
            contentPadding = PaddingValues(top = 34.dp, start = 14.dp, end = 14.dp, bottom = 54.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Composable
fun AverageRing(
    average: Double?,
    size: Dp = 78.dp,
    strokeWidth: Dp = 7.dp,
    onClick: (() -> Unit)? = null
) {
    val color = gradeColor(average, null)
    val targetFraction = ((average ?: 0.0) / 10.0).coerceIn(0.0, 1.0).toFloat()
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "avgRing"
    )

    val mod = if (onClick != null) {
        Modifier.size(size).clip(CircleShape).clickable(onClick = onClick)
    } else {
        Modifier.size(size)
    }

    Box(modifier = mod, contentAlignment = Alignment.Center) {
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
            fontSize = if (size >= 72.dp) 19.sp else 16.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun GradeSparkline(
    values: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val minV = minOf(4.0, values.minOrNull() ?: 4.0)
        val maxV = maxOf(10.0, values.maxOrNull() ?: 10.0)
        val range = (maxV - minV).coerceAtLeast(1.0)
        val w = size.width
        val h = size.height
        val pad = 6f

        // Linea di riferimento del 6
        val y6 = h - pad - ((6.0 - minV) / range).toFloat() * (h - 2 * pad)
        drawLine(
            color = WearPalette.BorderSubtle,
            start = Offset(0f, y6),
            end = Offset(w, y6),
            strokeWidth = 2f
        )

        if (values.size == 1) {
            val y = h - pad - ((values[0] - minV) / range).toFloat() * (h - 2 * pad)
            drawCircle(color = lineColor, radius = 5f, center = Offset(w / 2f, y))
            return@Canvas
        }

        val stepX = (w - 2 * pad) / (values.size - 1)
        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = pad + idx * stepX
            val y = h - pad - ((v - minV) / range).toFloat() * (h - 2 * pad)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
        values.forEachIndexed { idx, v ->
            val x = pad + idx * stepX
            val y = h - pad - ((v - minV) / range).toFloat() * (h - 2 * pad)
            drawCircle(color = lineColor, radius = 4.5f, center = Offset(x, y))
        }
    }
}

@Composable
fun PillButton(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    borderColor: Color? = null,
    heightDp: Int = 42,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape((heightDp / 2).dp)
    val baseMod = Modifier
        .fillMaxWidth()
        .height(heightDp.dp)
        .clip(shape)
        .background(backgroundColor)
    val finalMod = if (borderColor != null) baseMod.border(1.dp, borderColor, shape) else baseMod
    Box(
        modifier = finalMod.clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun CircleActionButton(
    bgColor: Color,
    borderColor: Color? = null,
    sizeDp: Int = 40,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val baseMod = Modifier
        .size(sizeDp.dp)
        .clip(CircleShape)
        .background(bgColor)
    val finalMod = if (borderColor != null) baseMod.border(1.dp, borderColor, CircleShape) else baseMod
    Box(
        modifier = finalMod.clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

@Composable
fun TabPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    selectedColor: Color = WearPalette.AccentRed,
    onClick: () -> Unit
) {
    val activeText = if (selectedColor == WearPalette.WarnAmber) Color.Black else Color.White
    Box(
        modifier = modifier
            .height(27.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) selectedColor else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) activeText else WearPalette.TextSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun EmptyCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WearPalette.SurfaceCard)
            .padding(vertical = 16.dp, horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = WearPalette.TextSecondary,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

// Icone vettoriali leggere via Canvas (zero asset extra da scaricare)
@Composable
fun IconChart(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height; val bw = w * 0.2f; val r = CornerRadius(bw / 2f, bw / 2f)
        drawRoundRect(color, Offset(w * 0.1f, h * 0.55f), Size(bw, h * 0.35f), r)
        drawRoundRect(color, Offset(w * 0.4f, h * 0.2f), Size(bw, h * 0.7f), r)
        drawRoundRect(color, Offset(w * 0.7f, h * 0.38f), Size(bw, h * 0.52f), r)
    }
}

@Composable
fun IconCalendar(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height; val s = Stroke(w * 0.11f, cap = StrokeCap.Round)
        drawRoundRect(color, Offset(w * 0.12f, h * 0.22f), Size(w * 0.76f, h * 0.66f), CornerRadius(w * 0.14f, w * 0.14f), style = s)
        drawLine(color, Offset(w * 0.12f, h * 0.44f), Offset(w * 0.88f, h * 0.44f), w * 0.1f)
        drawLine(color, Offset(w * 0.32f, h * 0.1f), Offset(w * 0.32f, h * 0.28f), w * 0.11f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.68f, h * 0.1f), Offset(w * 0.68f, h * 0.28f), w * 0.11f, StrokeCap.Round)
    }
}

@Composable
fun IconBook(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height; val s = Stroke(w * 0.11f, cap = StrokeCap.Round)
        drawRoundRect(color, Offset(w * 0.18f, h * 0.12f), Size(w * 0.64f, h * 0.76f), CornerRadius(w * 0.12f, w * 0.12f), style = s)
        drawLine(color, Offset(w * 0.34f, h * 0.36f), Offset(w * 0.66f, h * 0.36f), w * 0.09f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.34f, h * 0.56f), Offset(w * 0.58f, h * 0.56f), w * 0.09f, StrokeCap.Round)
    }
}

@Composable
fun IconClock(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height; val s = Stroke(w * 0.11f, cap = StrokeCap.Round)
        drawCircle(color, radius = w * 0.38f, center = Offset(w * 0.5f, h * 0.5f), style = s)
        drawLine(color, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.5f, h * 0.28f), w * 0.1f, StrokeCap.Round)
        drawLine(color, Offset(w * 0.5f, h * 0.5f), Offset(w * 0.67f, h * 0.58f), w * 0.1f, StrokeCap.Round)
    }
}

@Composable
fun IconBell(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.7f)
            lineTo(w * 0.28f, h * 0.42f)
            cubicTo(w * 0.28f, h * 0.2f, w * 0.72f, h * 0.2f, w * 0.72f, h * 0.42f)
            lineTo(w * 0.78f, h * 0.7f)
            close()
        }
        drawPath(path, color, style = Stroke(w * 0.1f, cap = StrokeCap.Round))
        drawLine(color, Offset(w * 0.16f, h * 0.7f), Offset(w * 0.84f, h * 0.7f), w * 0.1f, StrokeCap.Round)
        drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.5f, h * 0.84f))
    }
}

@Composable
fun IconRefresh(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawArc(color, -55f, 290f, false, Offset(w * 0.16f, h * 0.16f), Size(w * 0.68f, h * 0.68f), style = Stroke(w * 0.13f, cap = StrokeCap.Round))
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
fun IconSettings(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawCircle(color, radius = w * 0.19f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(w * 0.12f))
        drawCircle(color, radius = w * 0.37f, center = Offset(w * 0.5f, h * 0.5f), style = Stroke(w * 0.08f))
    }
}

@Composable
fun IconEye(visible: Boolean, color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        val path = Path().apply {
            moveTo(w * 0.08f, h * 0.5f)
            cubicTo(w * 0.28f, h * 0.16f, w * 0.72f, h * 0.16f, w * 0.92f, h * 0.5f)
            cubicTo(w * 0.72f, h * 0.84f, w * 0.28f, h * 0.84f, w * 0.08f, h * 0.5f)
        }
        drawPath(path, color, style = Stroke(w * 0.1f, cap = StrokeCap.Round))
        drawCircle(color, radius = w * 0.13f, center = Offset(w * 0.5f, h * 0.5f))
        if (!visible) {
            drawLine(color, Offset(w * 0.18f, h * 0.82f), Offset(w * 0.82f, h * 0.18f), w * 0.11f, StrokeCap.Round)
        }
    }
}

@Composable
fun IconChevron(color: Color, modifier: Modifier = Modifier.size(12.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height; val sw = w * 0.16f
        drawLine(color, Offset(w * 0.3f, h * 0.2f), Offset(w * 0.72f, h * 0.5f), sw, StrokeCap.Round)
        drawLine(color, Offset(w * 0.72f, h * 0.5f), Offset(w * 0.3f, h * 0.8f), sw, StrokeCap.Round)
    }
}

@Composable
fun IconCalc(color: Color, modifier: Modifier = Modifier.size(16.dp)) {
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height; val s = Stroke(w * 0.1f, cap = StrokeCap.Round)
        drawRoundRect(color, Offset(w * 0.18f, h * 0.12f), Size(w * 0.64f, h * 0.76f), CornerRadius(w * 0.12f, w * 0.12f), style = s)
        drawLine(color, Offset(w * 0.33f, h * 0.32f), Offset(w * 0.67f, h * 0.32f), w * 0.09f, StrokeCap.Round)
        drawCircle(color, w * 0.06f, Offset(w * 0.36f, h * 0.55f))
        drawCircle(color, w * 0.06f, Offset(w * 0.64f, h * 0.55f))
        drawCircle(color, w * 0.06f, Offset(w * 0.36f, h * 0.72f))
        drawCircle(color, w * 0.06f, Offset(w * 0.64f, h * 0.72f))
    }
}

fun gradeColor(value: Double?, apiColor: String?): Color = when {
    apiColor.equals("red", ignoreCase = true) -> WearPalette.BadCoral
    apiColor.equals("blue", ignoreCase = true) -> WearPalette.InfoBlue
    apiColor.equals("green", ignoreCase = true) -> WearPalette.GoodGreen
    value == null -> WearPalette.TextSecondary
    value < 5.5 -> WearPalette.BadCoral
    value < 6.0 -> WearPalette.WarnAmber
    else -> WearPalette.GoodGreen
}

fun gradeBgColor(value: Double?, apiColor: String?): Color = when {
    apiColor.equals("red", ignoreCase = true) -> WearPalette.BadCoralBg
    apiColor.equals("blue", ignoreCase = true) -> WearPalette.InfoBlueBg
    apiColor.equals("green", ignoreCase = true) -> WearPalette.GoodGreenBg
    value == null -> WearPalette.SurfaceElevated
    value < 5.5 -> WearPalette.BadCoralBg
    value < 6.0 -> WearPalette.WarnAmberBg
    else -> WearPalette.GoodGreenBg
}
