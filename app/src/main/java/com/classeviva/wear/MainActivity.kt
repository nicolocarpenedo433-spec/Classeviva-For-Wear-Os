package com.classeviva.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import androidx.wear.compose.foundation.lazy.itemsIndexed
import androidx.wear.compose.material.CircularProgressIndicator
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import androidx.wear.compose.navigation.SwipeDismissableNavHost
import androidx.wear.compose.navigation.composable
import androidx.wear.compose.navigation.rememberSwipeDismissableNavController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
                        .background(WearPalette.BgBlack)
                ) {
                    if (!uiState.isLoggedIn) {
                        AuthNav(
                            state = uiState,
                            onLogin = { uid, pass -> vm.login(uid, pass) },
                            onSelectChoice = { vm.selectAccountChoice(it) },
                            onCancelChoices = { vm.cancelChoices() },
                            onDemo = { vm.startDemo() },
                            onSaveHeaders = { ua, key -> vm.updateHeadersConfig(ua, key) },
                            onResetHeaders = { vm.resetHeadersConfig() }
                        )
                    } else {
                        MainAppNav(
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
private fun AuthNav(
    state: UiState,
    onLogin: (String, String) -> Unit,
    onSelectChoice: (AccountChoice) -> Unit,
    onCancelChoices: () -> Unit,
    onDemo: () -> Unit,
    onSaveHeaders: (String, String) -> Unit,
    onResetHeaders: () -> Unit
) {
    if (state.pendingChoices.isNotEmpty()) {
        AccountPickerScreen(
            choices = state.pendingChoices,
            isLoading = state.isLoading,
            onSelect = onSelectChoice,
            onBack = onCancelChoices
        )
        return
    }

    val navController = rememberSwipeDismissableNavController()
    SwipeDismissableNavHost(
        navController = navController,
        startDestination = "login"
    ) {
        composable("login") {
            LoginScreen(
                isLoading = state.isLoading,
                error = state.error,
                onLogin = onLogin,
                onDemo = onDemo,
                onOpenAdvanced = { navController.navigate("advanced") }
            )
        }
        composable("advanced") {
            AdvancedSettingsScreen(
                config = state.headersConfig,
                lastDiagnostic = state.lastDiagnostic,
                onSave = { ua, key ->
                    onSaveHeaders(ua, key)
                    navController.popBackStack()
                },
                onReset = onResetHeaders
            )
        }
    }
}

@Composable
private fun LoginScreen(
    isLoading: Boolean,
    error: String?,
    onLogin: (String, String) -> Unit,
    onDemo: () -> Unit,
    onOpenAdvanced: () -> Unit
) {
    var uid by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }

    WearScreen {
        item(key = "brand") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(WearPalette.AccentRed),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "C",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "ClasseViva",
                        color = WearPalette.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "2.0",
                        color = WearPalette.AccentRedText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(WearPalette.AccentRedSoft)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
        item(key = "uid_field") {
            PillInput(
                value = uid,
                onValueChange = { uid = it },
                placeholder = "Codice o email",
                isPassword = false
            )
        }
        item(key = "pass_field") {
            PillInput(
                value = pass,
                onValueChange = { pass = it },
                placeholder = "Password",
                isPassword = !showPassword,
                trailing = {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .clickable { showPassword = !showPassword },
                        contentAlignment = Alignment.Center
                    ) {
                        IconEye(
                            visible = showPassword,
                            color = WearPalette.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            )
        }
        if (!error.isNullOrBlank()) {
            item(key = "error_box") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF281014))
                        .border(1.dp, Color(0xFF6B2129), RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = error,
                        color = WearPalette.AccentRedText,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item(key = "login_btn") {
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(21.dp))
                        .background(WearPalette.AccentRedSoft),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        indicatorColor = WearPalette.AccentRedText,
                        strokeWidth = 2.5.dp
                    )
                }
            } else {
                PillButton(
                    text = "Accedi",
                    backgroundColor = WearPalette.AccentRed,
                    contentColor = Color.White,
                    onClick = { onLogin(uid, pass) }
                )
            }
        }
        item(key = "demo_btn") {
            PillButton(
                text = "Prova Demo",
                backgroundColor = WearPalette.SurfaceCard,
                contentColor = WearPalette.TextPrimary,
                borderColor = WearPalette.BorderSubtle,
                heightDp = 38,
                onClick = onDemo
            )
        }
        item(key = "adv_btn") {
            Text(
                text = "Avanzate / Diagnostica",
                color = WearPalette.TextSecondary,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenAdvanced() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun AccountPickerScreen(
    choices: List<AccountChoice>,
    isLoading: Boolean,
    onSelect: (AccountChoice) -> Unit,
    onBack: () -> Unit
) {
    WearScreen {
        item(key = "picker_title") {
            Text(
                text = "Scegli profilo",
                color = WearPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (isLoading) {
            item(key = "picker_loading") {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    indicatorColor = WearPalette.AccentRedText
                )
            }
        } else {
            itemsIndexed(
                items = choices,
                key = { idx, it -> "choice_${idx}_${it.ident.orEmpty()}" }
            ) { _, choice ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(WearPalette.SurfaceCard)
                        .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(18.dp))
                        .clickable { onSelect(choice) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column {
                        Text(
                            text = choice.name?.takeIf { it.isNotBlank() } ?: choice.ident ?: "Profilo",
                            color = WearPalette.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val sub = listOfNotNull(choice.ident, choice.school).joinToString(" • ")
                        if (sub.isNotBlank()) {
                            Text(
                                text = sub,
                                color = WearPalette.TextSecondary,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        item(key = "picker_cancel") {
            PillButton(
                text = "Indietro",
                backgroundColor = WearPalette.SurfaceElevated,
                contentColor = WearPalette.TextSecondary,
                heightDp = 36,
                onClick = onBack
            )
        }
    }
}

@Composable
private fun AdvancedSettingsScreen(
    config: ApiHeadersConfig,
    lastDiagnostic: String,
    onSave: (String, String) -> Unit,
    onReset: () -> Unit
) {
    var ua by rememberSaveable { mutableStateOf(config.userAgent) }
    var apiKey by rememberSaveable { mutableStateOf(config.devApiKey) }

    WearScreen {
        item(key = "adv_title") {
            Text(
                text = "Avanzate",
                color = WearPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
        item(key = "diag_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WearPalette.SurfaceCard)
                    .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = "Ultima risposta server",
                    color = WearPalette.InfoBlue,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = lastDiagnostic,
                    color = WearPalette.TextSecondary,
                    fontSize = 9.sp,
                    lineHeight = 12.sp
                )
            }
        }
        item(key = "ua_label") {
            Text(
                text = "User-Agent",
                color = WearPalette.TextSecondary,
                fontSize = 10.sp,
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp)
            )
        }
        item(key = "ua_input") {
            PillInput(value = ua, onValueChange = { ua = it }, placeholder = "User-Agent", isPassword = false)
        }
        item(key = "key_label") {
            Text(
                text = "Z-Dev-Apikey",
                color = WearPalette.TextSecondary,
                fontSize = 10.sp,
                modifier = Modifier.fillMaxWidth().padding(start = 6.dp)
            )
        }
        item(key = "key_input") {
            PillInput(value = apiKey, onValueChange = { apiKey = it }, placeholder = "API Key", isPassword = false)
        }
        item(key = "adv_save") {
            PillButton(
                text = "Salva",
                backgroundColor = WearPalette.AccentRed,
                contentColor = Color.White,
                heightDp = 38,
                onClick = { onSave(ua, apiKey) }
            )
        }
        item(key = "adv_reset") {
            PillButton(
                text = "Ripristina predefiniti",
                backgroundColor = WearPalette.SurfaceCard,
                contentColor = WearPalette.TextSecondary,
                borderColor = WearPalette.BorderSubtle,
                heightDp = 36,
                onClick = {
                    ua = ClasseVivaApi.DEFAULT_USER_AGENT
                    apiKey = ClasseVivaApi.DEFAULT_DEV_API_KEY
                    onReset()
                }
            )
        }
    }
}

@Composable
private fun MainAppNav(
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
    val latestGrade = state.grades.firstOrNull { !it.canceled }
    val updatedText = if (state.updatedAtMs > 0L) {
        SimpleDateFormat("HH:mm", Locale.forLanguageTag("it-IT")).format(Date(state.updatedAtMs))
    } else {
        null
    }

    WearScreen {
        item(key = "hero_avg") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AverageRing(average = state.overallAverage, size = 76.dp, strokeWidth = 7.dp)
                Spacer(Modifier.height(5.dp))
                Text(
                    text = state.fullName.ifBlank { "ClasseViva" },
                    color = WearPalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    state.isDemo -> "Modalità Demo"
                    state.isLoading -> "Aggiornamento..."
                    updatedText != null -> "Media • agg. $updatedText"
                    else -> "Media generale"
                }
                Text(
                    text = subtitle,
                    color = if (state.isDemo) WearPalette.AccentRedText else WearPalette.TextMuted,
                    fontSize = 9.sp
                )
            }
        }
        if (!state.error.isNullOrBlank()) {
            item(key = "home_err") {
                Text(
                    text = state.error,
                    color = WearPalette.AccentRedText,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF281014))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }
        item(key = "nav_grades") {
            NavCard(
                title = "Voti",
                subtitle = "${state.grades.size} totali",
                iconBg = WearPalette.GoodGreenBg,
                icon = { IconChart(WearPalette.GoodGreen) },
                trailing = {
                    if (latestGrade != null) {
                        val c = gradeColor(latestGrade.decimalValue, latestGrade.color)
                        val bg = gradeBgColor(latestGrade.decimalValue, latestGrade.color)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = latestGrade.displayValue ?: latestGrade.decimalValue?.toString() ?: "?",
                                color = c,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        IconChevron(WearPalette.TextMuted)
                    }
                },
                onClick = onOpenGrades
            )
        }
        item(key = "nav_agenda") {
            NavCard(
                title = "Agenda",
                subtitle = "${state.agenda.size} nei pross. 14 gg",
                iconBg = WearPalette.InfoBlueBg,
                icon = { IconCalendar(WearPalette.InfoBlue) },
                trailing = { IconChevron(WearPalette.TextMuted) },
                onClick = onOpenAgenda
            )
        }
        item(key = "nav_lessons") {
            NavCard(
                title = "Lezioni",
                subtitle = "${state.lessons.size} oggi",
                iconBg = WearPalette.WarnAmberBg,
                icon = { IconBook(WearPalette.WarnAmber) },
                trailing = { IconChevron(WearPalette.TextMuted) },
                onClick = onOpenLessons
            )
        }
        item(key = "quick_actions") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                CircleActionButton(
                    bgColor = WearPalette.AccentRed,
                    onClick = onRefresh
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            indicatorColor = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconRefresh(Color.White)
                    }
                }
                CircleActionButton(
                    bgColor = WearPalette.SurfaceElevated,
                    borderColor = WearPalette.BorderSubtle,
                    onClick = onLogout
                ) {
                    IconLogout(WearPalette.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun GradesScreen(state: UiState) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Materie, 1 = Ultimi
    var expandedGradeKey by rememberSaveable { mutableStateOf<String?>(null) }

    WearScreen {
        item(key = "grades_header") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = state.overallAverage?.let { formatAvg(it) } ?: "--",
                    color = gradeColor(state.overallAverage, null),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${state.grades.size} voti registrati",
                    color = WearPalette.TextSecondary,
                    fontSize = 10.sp
                )
            }
        }
        item(key = "grades_tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(WearPalette.SurfaceCard)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabPill(
                    label = "Materie",
                    selected = selectedTab == 0,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 0 }
                )
                TabPill(
                    label = "Ultimi",
                    selected = selectedTab == 1,
                    modifier = Modifier.weight(1f),
                    onClick = { selectedTab = 1 }
                )
            }
        }
        if (selectedTab == 0) {
            if (state.subjectAverages.isEmpty()) {
                item(key = "no_subj") {
                    EmptyCard("Nessuna media disponibile")
                }
            } else {
                itemsIndexed(
                    items = state.subjectAverages,
                    key = { idx, it -> "subj_${idx}_${it.subject}" }
                ) { _, sa ->
                    val color = gradeColor(sa.average, null)
                    val fillFraction = (sa.average / 10.0).coerceIn(0.0, 1.0).toFloat()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(WearPalette.SurfaceCard)
                            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sa.subject,
                                color = WearPalette.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = formatAvg(sa.average),
                                color = color,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(WearPalette.SurfaceElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fillFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(color)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (sa.count == 1) "1 voto" else "${sa.count} voti",
                            color = WearPalette.TextMuted,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        } else {
            if (state.grades.isEmpty()) {
                item(key = "no_grades") {
                    EmptyCard("Nessun voto trovato")
                }
            } else {
                itemsIndexed(
                    items = state.grades.take(30),
                    key = { idx, g -> "g_${idx}_${g.evtId ?: g.hashCode()}" }
                ) { idx, g ->
                    val color = gradeColor(g.decimalValue, g.color)
                    val bg = gradeBgColor(g.decimalValue, g.color)
                    val rowKey = "g_${idx}_${g.evtId ?: g.hashCode()}"
                    val isExpanded = expandedGradeKey == rowKey
                    val hasNote = !g.notesForFamily.isNullOrBlank()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(WearPalette.SurfaceCard)
                            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(16.dp))
                            .clickable(enabled = hasNote) {
                                expandedGradeKey = if (isExpanded) null else rowKey
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(bg),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = g.displayValue ?: g.decimalValue?.toString() ?: "?",
                                    color = color,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = g.subjectDesc.orEmpty(),
                                    color = WearPalette.TextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = listOfNotNull(
                                    formatShortDate(g.evtDate).takeIf { it.isNotBlank() },
                                    g.componentDesc
                                ).joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Text(
                                        text = meta,
                                        color = WearPalette.TextSecondary,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        }
                        if (hasNote) {
                            AnimatedVisibility(visible = isExpanded) {
                                Text(
                                    text = g.notesForFamily.orEmpty(),
                                    color = WearPalette.TextSecondary,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            if (!isExpanded) {
                                Text(
                                    text = g.notesForFamily.orEmpty(),
                                    color = WearPalette.TextMuted,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp)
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
    WearScreen {
        item(key = "agenda_header") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Agenda",
                    color = WearPalette.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Prossimi 14 giorni",
                    color = WearPalette.TextSecondary,
                    fontSize = 9.sp
                )
            }
        }
        if (state.agenda.isEmpty()) {
            item(key = "no_agenda") {
                EmptyCard("Nessun impegno in agenda")
            }
        } else {
            itemsIndexed(
                items = state.agenda,
                key = { idx, item -> "ag_${idx}_${item.evtId ?: item.hashCode()}" }
            ) { _, item ->
                val isTest = isLikelyTest(item)
                val accent = if (isTest) WearPalette.WarnAmber else WearPalette.InfoBlue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(16.dp))
                        .background(WearPalette.SurfaceCard)
                        .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(16.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(accent)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        val dateLabel = formatAgendaDate(item.evtDatetimeBegin)
                        val header = listOfNotNull(
                            dateLabel.takeIf { it.isNotBlank() },
                            item.subjectDesc?.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                        Text(
                            text = header.ifBlank { if (isTest) "Verifica" else "Evento" },
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = item.notes?.trim().orEmpty().ifBlank { "Nessuna descrizione" },
                            color = WearPalette.TextPrimary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                        if (!item.authorName.isNullOrBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.authorName,
                                color = WearPalette.TextMuted,
                                fontSize = 9.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonsScreen(state: UiState) {
    WearScreen {
        item(key = "lessons_header") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Lezioni",
                    color = WearPalette.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = formatAgendaDate(java.time.LocalDate.now().toString()),
                    color = WearPalette.TextSecondary,
                    fontSize = 9.sp
                )
            }
        }
        if (state.lessons.isEmpty()) {
            item(key = "no_lessons") {
                EmptyCard("Nessuna lezione oggi")
            }
        } else {
            itemsIndexed(
                items = state.lessons,
                key = { idx, lesson -> "ls_${idx}_${lesson.evtId ?: lesson.hashCode()}" }
            ) { _, lesson ->
                val startH = lesson.evtHPos
                val dur = lesson.evtDuration ?: 1
                val hourBadge = when {
                    startH == null -> "•"
                    dur > 1 -> "${startH}ª-${startH + dur - 1}ª"
                    else -> "${startH}ª"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(WearPalette.SurfaceCard)
                        .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(WearPalette.GoodGreenBg)
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = hourBadge,
                            color = WearPalette.GoodGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = lesson.subjectDesc ?: "Materia",
                            color = WearPalette.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!lesson.lessonArg.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = lesson.lessonArg.trim(),
                                color = WearPalette.TextSecondary,
                                fontSize = 10.sp,
                                lineHeight = 13.sp
                            )
                        }
                        if (!lesson.lessonType.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = lesson.lessonType,
                                color = WearPalette.TextMuted,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NavCard(
    title: String,
    subtitle: String,
    iconBg: Color,
    icon: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WearPalette.SurfaceCard)
            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = WearPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                text = subtitle,
                color = WearPalette.TextSecondary,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(6.dp))
        trailing()
    }
}

@Composable
private fun PillInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isPassword: Boolean,
    trailing: (@Composable () -> Unit)? = null
) {
    var focused by rememberSaveable { mutableStateOf(false) }
    val borderColor = if (focused) WearPalette.AccentRed else WearPalette.BorderSubtle

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(WearPalette.SurfaceCard)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(start = 12.dp, end = if (trailing != null) 4.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = WearPalette.TextPrimary, fontSize = 12.sp),
            cursorBrush = SolidColor(WearPalette.AccentRedText),
            visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Email,
                imeAction = ImeAction.Done
            ),
            decorationBox = { inner ->
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            color = WearPalette.TextMuted,
                            fontSize = 12.sp
                        )
                    }
                    inner()
                }
            },
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { focused = it.isFocused }
        )
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
private fun PillButton(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    borderColor: Color? = null,
    heightDp: Int = 42,
    onClick: () -> Unit
) {
    val baseMod = Modifier
        .fillMaxWidth()
        .height(heightDp.dp)
        .clip(RoundedCornerShape((heightDp / 2).dp))
        .background(backgroundColor)
    val finalMod = if (borderColor != null) {
        baseMod.border(1.dp, borderColor, RoundedCornerShape((heightDp / 2).dp))
    } else {
        baseMod
    }
    Box(
        modifier = finalMod.clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun CircleActionButton(
    bgColor: Color,
    borderColor: Color? = null,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val baseMod = Modifier
        .size(42.dp)
        .clip(CircleShape)
        .background(bgColor)
    val finalMod = if (borderColor != null) {
        baseMod.border(1.dp, borderColor, CircleShape)
    } else {
        baseMod
    }
    Box(
        modifier = finalMod.clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

@Composable
private fun TabPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) WearPalette.AccentRed else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else WearPalette.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}

@Composable
private fun EmptyCard(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WearPalette.SurfaceCard)
            .padding(vertical = 18.dp, horizontal = 12.dp),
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
