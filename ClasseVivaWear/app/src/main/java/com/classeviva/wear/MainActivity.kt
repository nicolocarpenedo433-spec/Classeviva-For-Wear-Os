package com.classeviva.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.rotary.onRotaryScrollEvent
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListScope
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.Card
import androidx.wear.compose.material.CardDefaults
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import kotlinx.coroutines.launch
import java.util.Locale

private val CvvRed = Color(0xFFD32F2F)
private val CvvRedSoft = Color(0xFFEF5350)
private val CvvGreen = Color(0xFF4CAF50)
private val CvvBlue = Color(0xFF42A5F5)
private val CardBg = Color(0xFF1C1C22)
private val SurfaceBg = Color(0xFF121216)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val vm: MainViewModel = viewModel()
                val uiState by vm.state.collectAsState()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    if (!uiState.isLoggedIn) {
                        LoginScreen(
                            isLoading = uiState.isLoading,
                            error = uiState.error,
                            onLogin = { uid, pass -> vm.login(uid, pass) },
                            onDemo = { vm.startDemo() }
                        )
                    } else {
                        WearAppNav(
                            state = uiState,
                            onRefresh = { vm.refreshAll() },
                            onLogout = { vm.logout() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WearScrollContainer(content: ScalingLazyListScope.() -> Unit) {
    val listState = rememberScalingLazyListState()
    val focusRequester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Scaffold(
        timeText = { TimeText() },
        vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onRotaryScrollEvent { event ->
                    scope.launch { listState.scrollBy(event.verticalScrollPixels) }
                    true
                }
                .focusRequester(focusRequester)
                .focusable(),
            contentPadding = PaddingValues(top = 28.dp, start = 12.dp, end = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Composable
private fun LoginScreen(
    isLoading: Boolean,
    error: String?,
    onLogin: (String, String) -> Unit,
    onDemo: () -> Unit
) {
    var uid by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }

    WearScrollContainer {
        item {
            Text(
                text = "ClasseViva",
                color = CvvRedSoft,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            WatchInputField(
                value = uid,
                onValueChange = { uid = it },
                placeholder = "Codice o email",
                isPassword = false
            )
        }
        item {
            WatchInputField(
                value = pass,
                onValueChange = { pass = it },
                placeholder = "Password",
                isPassword = true
            )
        }
        if (!error.isNullOrBlank()) {
            item {
                Text(
                    text = error,
                    color = CvvRedSoft,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
        item {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    indicatorColor = CvvRedSoft
                )
            } else {
                Chip(
                    onClick = { onLogin(uid, pass) },
                    label = { Text("Accedi", fontWeight = FontWeight.SemiBold) },
                    colors = ChipDefaults.chipColors(
                        backgroundColor = CvvRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        item {
            Chip(
                onClick = onDemo,
                label = { Text("Modalità Demo", fontSize = 12.sp) },
                colors = ChipDefaults.chipColors(
                    backgroundColor = CardBg,
                    contentColor = Color.LightGray
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun WatchInputField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
        cursorBrush = SolidColor(CvvRedSoft),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Email,
            imeAction = ImeAction.Done
        ),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceBg)
                    .border(1.dp, Color(0xFF33333D), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                if (value.isEmpty()) {
                    Text(text = placeholder, color = Color.Gray, fontSize = 12.sp)
                }
                innerTextField()
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun WearAppNav(
    state: UiState,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    val navController = rememberSwipeDismissableNavController()
    SwipeDismissableNavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            HomeScreen(
                state = state,
                onOpenGrades = { navController.navigate("grades") },
                onOpenAgenda = { navController.navigate("agenda") },
                onOpenLessons = { navController.navigate("lessons") },
                onRefresh = onRefresh,
                onLogout = onLogout
            )
        }
        composable("grades") { GradesScreen(state) }
        composable("agenda") { AgendaScreen(state) }
        composable("lessons") { LessonsScreen(state) }
    }
}

@Composable
private fun HomeScreen(
    state: UiState,
    onOpenGrades: () -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenLessons: () -> Unit,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    val avgText = state.overallAverage?.let { formatAvg(it) } ?: "--"
    val avgColor = gradeColor(state.overallAverage, null)

    WearScrollContainer {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.fullName.ifBlank { "ClasseViva" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (state.isDemo) {
                    Text(text = "DEMO", fontSize = 9.sp, color = CvvRedSoft)
                }
            }
        }
        if (state.isLoading) {
            item {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    indicatorColor = CvvRedSoft,
                    strokeWidth = 2.dp
                )
            }
        }
        if (!state.error.isNullOrBlank()) {
            item {
                Text(
                    text = state.error,
                    fontSize = 10.sp,
                    color = CvvRedSoft,
                    textAlign = TextAlign.Center
                )
            }
        }
        item {
            Chip(
                onClick = onOpenGrades,
                label = { Text("Voti", fontWeight = FontWeight.SemiBold) },
                secondaryLabel = {
                    Text("Media: $avgText • ${state.grades.size} voti", color = avgColor)
                },
                colors = ChipDefaults.chipColors(
                    backgroundColor = CardBg,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Chip(
                onClick = onOpenAgenda,
                label = { Text("Agenda / Compiti", fontWeight = FontWeight.SemiBold) },
                secondaryLabel = {
                    Text("${state.agenda.size} nei pross. 14 gg", color = Color.LightGray)
                },
                colors = ChipDefaults.chipColors(
                    backgroundColor = CardBg,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Chip(
                onClick = onOpenLessons,
                label = { Text("Lezioni di oggi", fontWeight = FontWeight.SemiBold) },
                secondaryLabel = {
                    Text("${state.lessons.size} lezioni", color = Color.LightGray)
                },
                colors = ChipDefaults.chipColors(
                    backgroundColor = CardBg,
                    contentColor = Color.White
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Spacer(Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRefresh,
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = CvvRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(width = 72.dp, height = 36.dp)
                ) {
                    Text("Agg.", fontSize = 11.sp)
                }
                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(
                        backgroundColor = Color(0xFF33333D),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(width = 72.dp, height = 36.dp)
                ) {
                    Text("Esci", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun GradesScreen(state: UiState) {
    WearScrollContainer {
        item {
            Text(
                text = "Media: ${state.overallAverage?.let { formatAvg(it) } ?: "--"}",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = gradeColor(state.overallAverage, null)
            )
        }
        if (state.subjectAverages.isNotEmpty()) {
            item {
                Text("Per materia", fontSize = 11.sp, color = Color.Gray)
            }
            items(state.subjectAverages) { sa ->
                Card(
                    onClick = {},
                    backgroundPainter = CardDefaults.cardBackgroundPainter(CardBg, SurfaceBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sa.subject,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${sa.count} voti",
                                fontSize = 9.sp,
                                color = Color.Gray
                            )
                        }
                        Text(
                            text = formatAvg(sa.average),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = gradeColor(sa.average, null)
                        )
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Text("Ultimi voti", fontSize = 11.sp, color = Color.Gray)
        }
        if (state.grades.isEmpty()) {
            item { Text("Nessun voto trovato", fontSize = 12.sp, color = Color.LightGray) }
        } else {
            items(state.grades.take(25)) { g ->
                val color = gradeColor(g.decimalValue, g.color)
                Card(
                    onClick = {},
                    backgroundPainter = CardDefaults.cardBackgroundPainter(CardBg, SurfaceBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color.copy(alpha = 0.2f))
                                .border(1.5.dp, color, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = g.displayValue ?: g.decimalValue?.toString() ?: "?",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = color
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = g.subjectDesc.orEmpty(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = listOfNotNull(
                                g.evtDate?.take(10),
                                g.componentDesc
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(text = meta, fontSize = 9.sp, color = Color.Gray)
                            }
                            if (!g.notesForFamily.isNullOrBlank()) {
                                Text(
                                    text = g.notesForFamily,
                                    fontSize = 10.sp,
                                    color = Color.LightGray,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgendaScreen(state: UiState) {
    WearScrollContainer {
        item {
            Text(
                text = "Agenda (14 gg)",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = CvvRedSoft
            )
        }
        if (state.agenda.isEmpty()) {
            item { Text("Nessun impegno in agenda", fontSize = 12.sp, color = Color.LightGray) }
        } else {
            items(state.agenda) { item ->
                Card(
                    onClick = {},
                    backgroundPainter = CardDefaults.cardBackgroundPainter(CardBg, SurfaceBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        val header = listOfNotNull(
                            item.evtDatetimeBegin?.take(10),
                            item.subjectDesc?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(
                            text = header.ifBlank { item.authorName ?: "Evento" },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CvvBlue
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.notes?.trim().orEmpty().ifBlank { "Nessuna descrizione" },
                            fontSize = 11.sp,
                            color = Color.White
                        )
                        if (!item.authorName.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(text = item.authorName, fontSize = 9.sp, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonsScreen(state: UiState) {
    WearScrollContainer {
        item {
            Text(
                text = "Lezioni di oggi",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = CvvRedSoft
            )
        }
        if (state.lessons.isEmpty()) {
            item {
                Text(
                    text = "Nessuna lezione registrata oggi",
                    fontSize = 12.sp,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            items(state.lessons) { lesson ->
                Card(
                    onClick = {},
                    backgroundPainter = CardDefaults.cardBackgroundPainter(CardBg, SurfaceBg),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        val hourLabel = lesson.evtHPos?.let { "${it}ª ora • " }.orEmpty()
                        Text(
                            text = hourLabel + (lesson.subjectDesc ?: "Materia"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CvvGreen
                        )
                        if (!lesson.lessonArg.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = lesson.lessonArg.trim(),
                                fontSize = 11.sp,
                                color = Color.White
                            )
                        }
                        if (!lesson.lessonType.isNullOrBlank()) {
                            Text(
                                text = lesson.lessonType,
                                fontSize = 9.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatAvg(value: Double): String = String.format(Locale.ITALIAN, "%.2f", value)

private fun gradeColor(value: Double?, apiColor: String?): Color = when {
    apiColor.equals("red", ignoreCase = true) -> CvvRedSoft
    apiColor.equals("blue", ignoreCase = true) -> CvvBlue
    apiColor.equals("green", ignoreCase = true) -> CvvGreen
    value == null -> Color.LightGray
    value < 6.0 -> CvvRedSoft
    else -> CvvGreen
}
