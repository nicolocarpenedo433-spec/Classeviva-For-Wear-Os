package com.wearstudent.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Palette Rain Forest (unici colori dell'app, + bianco per il testo)
val VerdeScuro = Color(0xFF394931)
val Verde = Color(0xFF546A50)
val VerdeMedio = Color(0xFF7E8A6D)
val VerdeChiaro = Color(0xFF9EB891)
val VerdePallido = Color(0xFFADB6AB)
val VerdeSalvia = Color(0xFFABB6A9)

/** Sfondo sfumato tipo iOS, verdi Rain Forest. */
@Composable
fun SfondoApp(content: @Composable BoxScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(VerdeScuro, Verde, VerdeMedio))
        ), content = content
    )
}

/**
 * Card "Liquid Glass": vetro traslucido, bordo luminoso sottile,
 * riflesso diagonale, angoli molto arrotondati (stile iOS).
 * Nota: il vero blur dello sfondo su Android richiede RenderEffect (API 31+)
 * applicato al contenuto sotto; qui lo simuliamo con trasparenza + gradiente,
 * così funziona uguale su Galaxy A56 e schermi grandi.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(28.dp)
    var m = modifier.clip(shape)
        .background(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.10f))
            )
        )
        .border(1.dp, Color.White.copy(alpha = 0.45f), shape)
    if (onClick != null) m = m.clickable { onClick() }
    Column(m.padding(18.dp), content = content)
}

/** Pulsante vetro a tutta larghezza, uno sopra l'altro. */
@Composable
fun GlassButton(testo: String, primario: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.fillMaxWidth().height(56.dp).clip(shape)
            .background(
                if (primario) Brush.horizontalGradient(listOf(VerdeChiaro, VerdePallido))
                else Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.12f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.5f), shape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            testo, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            color = if (primario) VerdeScuro else Color.White
        )
    }
}

@Composable
fun Titolo(testo: String) =
    Text(testo, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color.White)

@Composable
fun Sottotitolo(testo: String) =
    Text(testo, fontSize = 15.sp, color = Color.White.copy(alpha = 0.85f))
