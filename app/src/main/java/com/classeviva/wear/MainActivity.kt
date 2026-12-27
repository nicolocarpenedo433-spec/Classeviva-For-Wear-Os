package com.classeviva.wear

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import androidx.compose.ui.platform.LocalContext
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
import java.net.URLEncoder
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date

class MainActivity : ComponentActivity() {
    private val openRouteState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        openRouteState.value = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_ROUTE)
        setContent {
            MaterialTheme {
                val vm: MainViewModel = viewModel()
                val uiState by vm.state.collectAsState()
                val pendingRoute by openRouteState

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(WearPalette.BgBlack)
                ) {
                    if (!uiState.isLoggedIn) {
                        AuthNav(
                            state = uiState,
                            onLogin = { uid, pass -> vm.login(uid, pass) },
                            onManualTokenLogin = { tok, sid -> vm.loginWithManualToken(tok, sid) },
                            onSelectChoice = { vm.selectAccountChoice(it) },
                            onCancelChoices = { vm.cancelChoices() },
                            onDemo = { vm.startDemo() },
                            onSaveHeaders = { ua, key -> vm.updateHeadersConfig(ua, key) },
                            onResetHeaders = { vm.resetHeadersConfig() }
                        )
                    } else {
                        MainAppNav(
                            state = uiState,
                            pendingRoute = pendingRoute,
                            onRouteConsumed = { openRouteState.value = null },
                            onRefresh = { vm.refreshAll() },
                            onChangeLessonDay = { vm.changeLessonsDate(it) },
                            onMarkGradesRead = { vm.markGradesAsRead() },
                            onUpdateNotifSettings = { vm.updateNotifSettings(it) },
                            onSendTestNotif = { vm.sendTestNotification() },
                            onCheckBgNow = { vm.triggerBackgroundCheckNow() },
                            onSaveHeaders = { ua, key -> vm.updateHeadersConfig(ua, key) },
                            onResetHeaders = { vm.resetHeadersConfig() },
                            onLogout = { vm.logout() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openRouteState.value = intent.getStringExtra(NotificationHelper.EXTRA_OPEN_ROUTE)
    }
}

// ===========================================================================
// AUTH FLOW
// ===========================================================================

@Composable
private fun AuthNav(
    state: UiState,
    onLogin: (String, String) -> Unit,
    onManualTokenLogin: (String, String) -> Unit,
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
    SwipeDismissableNavHost(navController = navController, startDestination = "login") {
        composable("login") {
            LoginScreen(
                isLoading = state.isLoading,
                error = state.error,
                onLogin = onLogin,
                onDemo = onDemo,
                onOpenAdvanced = { navController.navigate("advanced") },
                onOpenManualToken = { navController.navigate("manual_token") }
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
        composable("manual_token") {
            ManualTokenScreen(
                error = state.error,
                onConfirm = onManualTokenLogin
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
    onOpenAdvanced: () -> Unit,
    onOpenManualToken: () -> Unit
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
                    Text("C", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("ClasseViva", color = WearPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "3.0",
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
                placeholder = "Codice o email (es. S...)",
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
                        IconEye(visible = showPassword, color = WearPalette.TextSecondary)
                    }
                }
            )
        }
        if (uid.trim().startsWith("G", ignoreCase = true)) {
            item(key = "g_hint") {
                Text(
                    text = "I codici G... sono account genitore: se dà 403 prova il codice studente (S...).",
                    color = WearPalette.WarnAmber,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(WearPalette.WarnAmberBg)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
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
                        fontSize = 9.5.sp,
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
                PillButton("Accedi", WearPalette.AccentRed, Color.White) {
                    onLogin(uid, pass)
                }
            }
        }
        item(key = "demo_btn") {
            PillButton(
                text = "Prova Modalità Demo",
                backgroundColor = WearPalette.SurfaceCard,
                contentColor = WearPalette.TextPrimary,
                borderColor = WearPalette.BorderSubtle,
                heightDp = 38,
                onClick = onDemo
            )
        }
        item(key = "manual_tok_btn") {
            PillButton(
                text = "Accesso con Token",
                backgroundColor = WearPalette.SurfaceCard,
                contentColor = WearPalette.InfoBlue,
                borderColor = WearPalette.BorderSubtle,
                heightDp = 36,
                onClick = onOpenManualToken
            )
        }
        item(key = "adv_btn") {
            Text(
                text = "Avanzate / Diagnostica",
                color = WearPalette.TextSecondary,
                fontSize = 10.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenAdvanced)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ManualTokenScreen(
    error: String?,
    onConfirm: (String, String) -> Unit
) {
    var token by rememberSaveable { mutableStateOf("") }
    var studentId by rememberSaveable { mutableStateOf("") }

    WearScreen {
        item(key = "mt_title") {
            Text("Login con Token", color = WearPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        item(key = "mt_info") {
            Text(
                text = "Utile se la scuola blocca il login classico (SPID/CIE). Inserisci Z-Auth-Token e ID numerico studente.",
                color = WearPalette.TextSecondary,
                fontSize = 9.sp,
                textAlign = TextAlign.Center
            )
        }
        item(key = "mt_tok") {
            PillInput(token, { token = it }, "Z-Auth-Token", isPassword = false)
        }
        item(key = "mt_id") {
            PillInput(studentId, { studentId = it }, "ID studente (solo cifre)", isPassword = false)
        }
        if (!error.isNullOrBlank()) {
            item(key = "mt_err") {
                Text(error, color = WearPalette.AccentRedText, fontSize = 9.sp, textAlign = TextAlign.Center)
            }
        }
        item(key = "mt_save") {
            PillButton("Entra", WearPalette.AccentRed, Color.White, heightDp = 38) {
                onConfirm(token, studentId)
            }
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
            Text("Scegli profilo", color = WearPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (isLoading) {
            item(key = "picker_loading") {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), indicatorColor = WearPalette.AccentRedText)
            }
        } else {
            itemsIndexed(
                items = choices,
                key = { idx, it -> "choice_${idx}_${it.ident.orEmpty()}" }
            ) { _, choice ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(WearPalette.SurfaceCard)
                        .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(18.dp))
                        .clickable { onSelect(choice) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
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
                        Text(sub, color = WearPalette.TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        item(key = "picker_cancel") {
            PillButton("Indietro", WearPalette.SurfaceElevated, WearPalette.TextSecondary, heightDp = 36, onClick = onBack)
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
            Text("Avanzate", color = WearPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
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
                Text("Ultima risposta server", color = WearPalette.InfoBlue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(3.dp))
                Text(lastDiagnostic, color = WearPalette.TextSecondary, fontSize = 9.sp, lineHeight = 12.sp)
            }
        }
        item(key = "ua_lbl") {
            Text("User-Agent", color = WearPalette.TextSecondary, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(start = 6.dp))
        }
        item(key = "ua_in") { PillInput(ua, { ua = it }, "User-Agent", isPassword = false) }
        item(key = "key_lbl") {
            Text("Z-Dev-Apikey", color = WearPalette.TextSecondary, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(start = 6.dp))
        }
        item(key = "key_in") { PillInput(apiKey, { apiKey = it }, "API Key", isPassword = false) }
        item(key = "adv_save") {
            PillButton("Salva", WearPalette.AccentRed, Color.White, heightDp = 38) { onSave(ua, apiKey) }
        }
        item(key = "adv_reset") {
            PillButton("Ripristina predefiniti", WearPalette.SurfaceCard, WearPalette.TextSecondary, WearPalette.BorderSubtle, 36) {
                ua = ClasseVivaApi.DEFAULT_USER_AGENT
                apiKey = ClasseVivaApi.DEFAULT_DEV_API_KEY
                onReset()
            }
        }
    }
}

// ===========================================================================
// MAIN APP NAVIGATION
// ===========================================================================

@Composable
private fun MainAppNav(
    state: UiState,
    pendingRoute: String?,
    onRouteConsumed: () -> Unit,
    onRefresh: () -> Unit,
    onChangeLessonDay: (Long) -> Unit,
    onMarkGradesRead: () -> Unit,
    onUpdateNotifSettings: (NotificationSettings) -> Unit,
    onSendTestNotif: () -> Unit,
    onCheckBgNow: () -> Unit,
    onSaveHeaders: (String, String) -> Unit,
    onResetHeaders: () -> Unit,
    onLogout: () -> Unit
) {
    val navController = rememberSwipeDismissableNavController()

    LaunchedEffect(pendingRoute) {
        if (!pendingRoute.isNullOrBlank()) {
            navController.navigate(pendingRoute) {
                launchSingleTop = true
                popUpTo("home")
            }
            onRouteConsumed()
        }
    }

    SwipeDismissableNavHost(navController = navController, startDestination = "home") {
        composable("home") {
            HomeScreen(
                state = state,
                onOpenGrades = { navController.navigate("grades") },
                onOpenAgenda = { navController.navigate("agenda") },
                onOpenLessons = { navController.navigate("lessons") },
                onOpenAbsences = { navController.navigate("absences") },
                onOpenNotes = { navController.navigate("notes") },
                onOpenCalc = { navController.navigate("calculator") },
                onOpenSettings = { navController.navigate("settings") },
                onRefresh = onRefresh
            )
        }
        composable("grades") {
            LaunchedEffect(Unit) { onMarkGradesRead() }
            GradesScreen(
                state = state,
                onOpenSubject = { subj ->
                    val encoded = URLEncoder.encode(subj, "UTF-8")
                    navController.navigate("subject/$encoded")
                }
            )
        }
        composable("subject/{name}") { backStackEntry ->
            val raw = backStackEntry.arguments?.getString("name").orEmpty()
            val subjectName = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            SubjectDetailScreen(subjectName = subjectName, allGrades = state.grades)
        }
        composable("agenda") { AgendaScreen(state) }
        composable("lessons") {
            LessonsScreen(state = state, onChangeDay = onChangeLessonDay)
        }
        composable("absences") { AbsencesScreen(state) }
        composable("notes") { NotesAndNoticesScreen(state) }
        composable("calculator") { CalculatorScreen(state) }
        composable("settings") {
            SettingsScreen(
                state = state,
                onUpdateSettings = onUpdateNotifSettings,
                onSendTestNotif = onSendTestNotif,
                onCheckBgNow = onCheckBgNow,
                onOpenAdvanced = { navController.navigate("advanced_inapp") },
                onLogout = onLogout
            )
        }
        composable("advanced_inapp") {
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

// ===========================================================================
// HOME
// ===========================================================================

@Composable
private fun HomeScreen(
    state: UiState,
    onOpenGrades: () -> Unit,
    onOpenAgenda: () -> Unit,
    onOpenLessons: () -> Unit,
    onOpenAbsences: () -> Unit,
    onOpenNotes: () -> Unit,
    onOpenCalc: () -> Unit,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit
) {
    val latestGrade = state.grades.firstOrNull { !it.canceled }
    val testsSoon = state.agenda.count { isLikelyTest(it) }
    val unjustifiedCount = state.absences.count { !it.isJustified }
    val unreadCount = state.unreadGradeKeys.size
    val updatedText = if (state.updatedAtMs > 0L) {
        SimpleDateFormat("HH:mm", IT_LOCALE).format(Date(state.updatedAtMs))
    } else null

    WearScreen {
        item(key = "hero_avg") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AverageRing(
                    average = state.overallAverage,
                    size = 78.dp,
                    strokeWidth = 7.dp,
                    onClick = onOpenGrades
                )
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
                    state.isDemo -> "MODALITÀ DEMO"
                    state.isLoading -> "Aggiornamento..."
                    updatedText != null -> "agg. $updatedText"
                    else -> "Media generale"
                }
                Text(
                    text = subtitle,
                    color = if (state.isDemo) WearPalette.AccentRedText else WearPalette.TextMuted,
                    fontSize = 9.sp
                )
            }
        }
        if (unreadCount > 0 || testsSoon > 0) {
            item(key = "status_pills") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (unreadCount > 0) {
                        StatusChip(
                            text = if (unreadCount == 1) "1 nuovo" else "$unreadCount nuovi",
                            color = WearPalette.GoodGreen,
                            bg = WearPalette.GoodGreenBg,
                            onClick = onOpenGrades
                        )
                    }
                    if (testsSoon > 0) {
                        StatusChip(
                            text = if (testsSoon == 1) "1 verifica" else "$testsSoon verifiche",
                            color = WearPalette.WarnAmber,
                            bg = WearPalette.WarnAmberBg,
                            onClick = onOpenAgenda
                        )
                    }
                }
            }
        }
        if (!state.error.isNullOrBlank()) {
            item(key = "home_err") {
                Text(
                    text = state.error,
                    color = WearPalette.AccentRedText,
                    fontSize = 9.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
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
                    } else IconChevron(WearPalette.TextMuted)
                },
                onClick = onOpenGrades
            )
        }
        item(key = "nav_agenda") {
            NavCard(
                title = "Agenda",
                subtitle = "${state.agenda.size} nei pross. 21 gg",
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
        item(key = "nav_absences") {
            NavCard(
                title = "Assenze",
                subtitle = if (unjustifiedCount > 0) "$unjustifiedCount da giustificare" else "${state.absences.size} eventi",
                iconBg = if (unjustifiedCount > 0) WearPalette.BadCoralBg else WearPalette.SurfaceElevated,
                icon = { IconClock(if (unjustifiedCount > 0) WearPalette.BadCoral else WearPalette.TextSecondary) },
                trailing = { IconChevron(WearPalette.TextMuted) },
                onClick = onOpenAbsences
            )
        }
        item(key = "nav_notes") {
            NavCard(
                title = "Note e Bacheca",
                subtitle = "${state.notes.size} note • ${state.notices.size} avvisi",
                iconBg = WearPalette.PurpleBg,
                icon = { IconBell(WearPalette.Purple) },
                trailing = { IconChevron(WearPalette.TextMuted) },
                onClick = onOpenNotes
            )
        }
        item(key = "nav_calc") {
            NavCard(
                title = "Che voto mi serve?",
                subtitle = "Calcolatore obiettivo",
                iconBg = WearPalette.InfoBlueBg,
                icon = { IconCalc(WearPalette.InfoBlue) },
                trailing = { IconChevron(WearPalette.TextMuted) },
                onClick = onOpenCalc
            )
        }
        item(key = "quick_row") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                CircleActionButton(bgColor = WearPalette.AccentRed, sizeDp = 42, onClick = onRefresh) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            indicatorColor = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else IconRefresh(Color.White)
                }
                CircleActionButton(
                    bgColor = WearPalette.SurfaceElevated,
                    borderColor = WearPalette.BorderSubtle,
                    sizeDp = 42,
                    onClick = onOpenSettings
                ) {
                    IconSettings(WearPalette.TextPrimary)
                }
            }
        }
    }
}

// ===========================================================================
// GRADES & SUBJECT DETAIL
// ===========================================================================

@Composable
private fun GradesScreen(
    state: UiState,
    onOpenSubject: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 Materie, 1 Ultimi
    var selectedPeriod by rememberSaveable { mutableIntStateOf(0) } // 0 Tutto, else periodPos
    var expandedGradeKey by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredGrades = if (selectedPeriod == 0) {
        state.grades
    } else {
        state.grades.filter { it.periodPos == selectedPeriod }
    }
    val periodAvg = computeWeightedAverage(filteredGrades)
    val periodSubjects = computeSubjectAverages(filteredGrades)

    WearScreen {
        item(key = "g_head") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = periodAvg?.let { formatAvg(it) } ?: "--",
                    color = gradeColor(periodAvg, null),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text("${filteredGrades.size} voti", color = WearPalette.TextSecondary, fontSize = 10.sp)
            }
        }
        if (state.availablePeriods.size > 1) {
            item(key = "g_periods") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                ) {
                    TabPill("Tutto", selectedPeriod == 0, Modifier.weight(1f), WearPalette.SurfaceElevated) {
                        selectedPeriod = 0
                    }
                    state.availablePeriods.take(2).forEach { p ->
                        TabPill("${p}°P", selectedPeriod == p, Modifier.weight(1f), WearPalette.SurfaceElevated) {
                            selectedPeriod = p
                        }
                    }
                }
            }
        }
        item(key = "g_tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(WearPalette.SurfaceCard)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TabPill("Materie", selectedTab == 0, Modifier.weight(1f)) { selectedTab = 0 }
                TabPill("Ultimi", selectedTab == 1, Modifier.weight(1f)) { selectedTab = 1 }
            }
        }
        if (selectedTab == 0) {
            if (periodSubjects.isEmpty()) {
                item(key = "no_subj") { EmptyCard("Nessuna media disponibile") }
            } else {
                itemsIndexed(
                    items = periodSubjects,
                    key = { idx, sa -> "subj_${idx}_${sa.subject}" }
                ) { _, sa ->
                    val color = gradeColor(sa.average, null)
                    val fraction = (sa.average / 10.0).coerceIn(0.0, 1.0).toFloat()
                    val trendGlyph = when (sa.trend) { 1 -> " ↑"; -1 -> " ↓"; else -> "" }
                    val trendColor = when (sa.trend) { 1 -> WearPalette.GoodGreen; -1 -> WearPalette.BadCoral; else -> WearPalette.TextMuted }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(WearPalette.SurfaceCard)
                            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(16.dp))
                            .clickable { onOpenSubject(sa.subject) }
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
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(formatAvg(sa.average), color = color, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                if (trendGlyph.isNotEmpty()) {
                                    Text(trendGlyph, color = trendColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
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
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(color)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (sa.count == 1) "1 voto • tocca per grafico" else "${sa.count} voti • tocca per grafico",
                            color = WearPalette.TextMuted,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        } else {
            if (filteredGrades.isEmpty()) {
                item(key = "no_grades") { EmptyCard("Nessun voto trovato") }
            } else {
                itemsIndexed(
                    items = filteredGrades.take(35),
                    key = { idx, g -> "gr_${idx}_${g.uniqueKey()}" }
                ) { idx, g ->
                    val color = gradeColor(g.decimalValue, g.color)
                    val bg = gradeBgColor(g.decimalValue, g.color)
                    val rowKey = "gr_${idx}_${g.uniqueKey()}"
                    val isExpanded = expandedGradeKey == rowKey
                    val hasNote = !g.notesForFamily.isNullOrBlank()

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(WearPalette.SurfaceCard)
                            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(16.dp))
                            .clickable(enabled = hasNote) { expandedGradeKey = if (isExpanded) null else rowKey }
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
                                    Text(meta, color = WearPalette.TextSecondary, fontSize = 9.sp)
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
private fun SubjectDetailScreen(subjectName: String, allGrades: List<GradeItem>) {
    val subjectGrades = allGrades.filter {
        !it.canceled && it.subjectDesc.orEmpty().trim().equals(subjectName.trim(), ignoreCase = true)
    }.sortedByDescending { it.evtDate.orEmpty() }
    val avg = computeWeightedAverage(subjectGrades)
    val chartValues = subjectGrades.filter { it.decimalValue != null }.sortedBy { it.evtDate.orEmpty() }.mapNotNull { it.decimalValue }
    val needSix = neededGradeForTarget(subjectGrades, 6.0)
    val needSeven = neededGradeForTarget(subjectGrades, 7.0)

    WearScreen {
        item(key = "sd_head") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                AverageRing(average = avg, size = 68.dp, strokeWidth = 6.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subjectName,
                    color = WearPalette.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (chartValues.isNotEmpty()) {
            item(key = "sd_chart") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(WearPalette.SurfaceCard)
                        .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(16.dp))
                        .padding(10.dp)
                ) {
                    Text("Andamento", color = WearPalette.TextSecondary, fontSize = 9.sp)
                    Spacer(Modifier.height(4.dp))
                    GradeSparkline(
                        values = chartValues,
                        lineColor = gradeColor(avg, null),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    )
                }
            }
        }
        item(key = "sd_targets") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniTargetBox("Per 6", needSix, Modifier.weight(1f))
                MiniTargetBox("Per 7", needSeven, Modifier.weight(1f))
            }
        }
        itemsIndexed(
            items = subjectGrades,
            key = { idx, g -> "sdg_${idx}_${g.uniqueKey()}" }
        ) { _, g ->
            val color = gradeColor(g.decimalValue, g.color)
            val bg = gradeBgColor(g.decimalValue, g.color)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(15.dp))
                    .background(WearPalette.SurfaceCard)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(bg),
                    contentAlignment = Alignment.Center
                ) {
                    Text(g.displayValue ?: "?", color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = listOfNotNull(formatShortDate(g.evtDate), g.componentDesc).joinToString(" • "),
                        color = WearPalette.TextPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (!g.notesForFamily.isNullOrBlank()) {
                        Text(g.notesForFamily, color = WearPalette.TextSecondary, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniTargetBox(label: String, needed: Double?, modifier: Modifier = Modifier) {
    val display = when {
        needed == null -> "--"
        needed <= 0.0 -> "Già ok"
        needed > 10.0 -> "> 10"
        else -> formatAvg(needed)
    }
    val color = when {
        needed == null -> WearPalette.TextMuted
        needed <= 6.0 -> WearPalette.GoodGreen
        needed <= 8.5 -> WearPalette.WarnAmber
        else -> WearPalette.BadCoral
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(WearPalette.SurfaceCard)
            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(14.dp))
            .padding(vertical = 7.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = WearPalette.TextMuted, fontSize = 9.sp)
        Text(display, color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

// ===========================================================================
// AGENDA, LESSONS, ABSENCES, NOTES/NOTICES, CALCULATOR, SETTINGS
// ===========================================================================

@Composable
private fun AgendaScreen(state: UiState) {
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0 Tutto, 1 Verifiche, 2 Compiti
    val filtered = when (filter) {
        1 -> state.agenda.filter { isLikelyTest(it) }
        2 -> state.agenda.filter { !isLikelyTest(it) }
        else -> state.agenda
    }

    WearScreen {
        item(key = "ag_head") {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Agenda", color = WearPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Prossimi 21 giorni", color = WearPalette.TextSecondary, fontSize = 9.sp)
            }
        }
        item(key = "ag_filter") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WearPalette.SurfaceCard)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                TabPill("Tutto", filter == 0, Modifier.weight(1f)) { filter = 0 }
                TabPill("Verifiche", filter == 1, Modifier.weight(1f), WearPalette.WarnAmber) { filter = 1 }
                TabPill("Compiti", filter == 2, Modifier.weight(1f), WearPalette.InfoBlue) { filter = 2 }
            }
        }
        if (filtered.isEmpty()) {
            item(key = "no_ag") { EmptyCard("Nessun impegno qui") }
        } else {
            itemsIndexed(
                items = filtered,
                key = { idx, item -> "ag_${idx}_${item.uniqueKey()}" }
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
                    Box(modifier = Modifier.width(4.dp).fillMaxHeight().background(accent))
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 9.dp)) {
                        val header = listOfNotNull(
                            formatAgendaDate(item.evtDatetimeBegin).takeIf { it.isNotBlank() },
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
                            Text(item.authorName, color = WearPalette.TextMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonsScreen(state: UiState, onChangeDay: (Long) -> Unit) {
    WearScreen {
        item(key = "ls_head") {
            Text("Lezioni", color = WearPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        item(key = "ls_nav") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(WearPalette.SurfaceCard)
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(WearPalette.SurfaceElevated)
                        .clickable { onChangeDay(-1L) },
                    contentAlignment = Alignment.Center
                ) { Text("‹", color = WearPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) }

                Text(
                    text = formatAgendaDate(state.lessonsDate.toString()),
                    color = WearPalette.TextPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(WearPalette.SurfaceElevated)
                        .clickable { onChangeDay(1L) },
                    contentAlignment = Alignment.Center
                ) { Text("›", color = WearPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            }
        }
        if (state.isLessonsLoading) {
            item(key = "ls_load") {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), indicatorColor = WearPalette.AccentRedText, strokeWidth = 2.dp)
            }
        } else if (state.lessons.isEmpty()) {
            item(key = "ls_empty") { EmptyCard("Nessuna lezione in questa data") }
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
                        Text(hourBadge, color = WearPalette.GoodGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                            Text(lesson.lessonArg.trim(), color = WearPalette.TextSecondary, fontSize = 10.sp, lineHeight = 13.sp)
                        }
                        if (!lesson.lessonType.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(lesson.lessonType, color = WearPalette.TextMuted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AbsencesScreen(state: UiState) {
    val absCount = state.absences.count { it.evtCode?.startsWith("ABA", true) == true }
    val lateCount = state.absences.count { it.evtCode?.startsWith("ABR", true) == true }
    val earlyCount = state.absences.count { it.evtCode?.startsWith("ABU", true) == true }

    WearScreen {
        item(key = "ab_head") {
            Text("Assenze", color = WearPalette.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        item(key = "ab_stats") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                StatTile("Ass.", absCount.toString(), WearPalette.BadCoral, Modifier.weight(1f))
                StatTile("Rit.", lateCount.toString(), WearPalette.WarnAmber, Modifier.weight(1f))
                StatTile("Usc.", earlyCount.toString(), WearPalette.InfoBlue, Modifier.weight(1f))
            }
        }
        if (state.absences.isEmpty()) {
            item(key = "ab_empty") { EmptyCard("Nessuna assenza registrata") }
        } else {
            itemsIndexed(
                items = state.absences.take(30),
                key = { idx, item -> "ab_${idx}_${item.evtId ?: item.hashCode()}" }
            ) { _, item ->
                val justColor = if (item.isJustified) WearPalette.GoodGreen else WearPalette.WarnAmber
                val justText = if (item.isJustified) "Giustificata" else "Da giustificare"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(15.dp))
                        .background(WearPalette.SurfaceCard)
                        .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(15.dp))
                        .padding(horizontal = 11.dp, vertical = 9.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(absenceLabel(item.evtCode), color = WearPalette.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text(formatShortDate(item.evtDate), color = WearPalette.TextSecondary, fontSize = 10.sp)
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(justText, color = justColor, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    if (!item.justifReasonDesc.isNullOrBlank()) {
                        Text(item.justifReasonDesc, color = WearPalette.TextMuted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesAndNoticesScreen(state: UiState) {
    var tab by rememberSaveable { mutableIntStateOf(0) } // 0 Note, 1 Bacheca

    WearScreen {
        item(key = "nn_head") {
            Text("Note e Bacheca", color = WearPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        item(key = "nn_tabs") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(WearPalette.SurfaceCard)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                TabPill("Note (${state.notes.size})", tab == 0, Modifier.weight(1f), WearPalette.Purple) { tab = 0 }
                TabPill("Bacheca (${state.notices.size})", tab == 1, Modifier.weight(1f), WearPalette.InfoBlue) { tab = 1 }
            }
        }
        if (tab == 0) {
            if (state.notes.isEmpty()) {
                item(key = "no_notes") { EmptyCard("Nessuna nota disciplinare o annotazione") }
            } else {
                itemsIndexed(
                    items = state.notes,
                    key = { idx, n -> "nt_${idx}_${n.evtId ?: n.hashCode()}" }
                ) { _, n ->
                    val badgeColor = when (n.category) {
                        "Nota", "Sanzione" -> WearPalette.BadCoral
                        "Richiamo" -> WearPalette.WarnAmber
                        else -> WearPalette.Purple
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(WearPalette.SurfaceCard)
                            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(15.dp))
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(n.category, color = badgeColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(formatShortDate(n.evtDate), color = WearPalette.TextMuted, fontSize = 9.sp)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(n.evtText.orEmpty().ifBlank { "Nessun testo" }, color = WearPalette.TextPrimary, fontSize = 10.5.sp, lineHeight = 13.5.sp)
                        if (!n.authorName.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(n.authorName, color = WearPalette.TextMuted, fontSize = 9.sp)
                        }
                    }
                }
            }
        } else {
            if (state.notices.isEmpty()) {
                item(key = "no_notices") { EmptyCard("Nessuna circolare in bacheca") }
            } else {
                itemsIndexed(
                    items = state.notices.take(25),
                    key = { idx, b -> "nb_${idx}_${b.cntId ?: b.hashCode()}" }
                ) { _, b ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(15.dp))
                            .background(WearPalette.SurfaceCard)
                            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(15.dp))
                            .padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(b.cntCategory ?: "Avviso", color = WearPalette.InfoBlue, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            Text(formatShortDate(b.pubDT ?: b.cntValidFrom), color = WearPalette.TextMuted, fontSize = 9.sp)
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(b.cntTitle ?: "Comunicazione", color = WearPalette.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        if (!b.readStatus) {
                            Spacer(Modifier.height(2.dp))
                            Text("• Non letta", color = WearPalette.WarnAmber, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculatorScreen(state: UiState) {
    val subjects = state.subjectAverages.map { it.subject }
    var selectedIdx by rememberSaveable { mutableIntStateOf(0) }
    var target by rememberSaveable { mutableDoubleStateOf(6.0) }

    val safeIdx = if (subjects.isNotEmpty()) selectedIdx.coerceIn(0, subjects.lastIndex) else 0
    val selectedSubject = subjects.getOrNull(safeIdx)
    val gradesForSubject = if (selectedSubject != null) {
        state.grades.filter { !it.canceled && it.subjectDesc.orEmpty().trim() == selectedSubject }
    } else emptyList()
    val currentAvg = computeWeightedAverage(gradesForSubject)
    val needed = neededGradeForTarget(gradesForSubject, target)

    WearScreen {
        item(key = "calc_head") {
            Text("Che voto mi serve?", color = WearPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        if (subjects.isEmpty()) {
            item(key = "calc_empty") { EmptyCard("Servono almeno dei voti caricati") }
        } else {
            item(key = "calc_subj") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(WearPalette.SurfaceCard)
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(WearPalette.SurfaceElevated)
                            .clickable { selectedIdx = if (safeIdx > 0) safeIdx - 1 else subjects.lastIndex },
                        contentAlignment = Alignment.Center
                    ) { Text("‹", color = Color.White, fontSize = 15.sp) }

                    Text(
                        text = selectedSubject.orEmpty(),
                        color = WearPalette.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                    )

                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(WearPalette.SurfaceElevated)
                            .clickable { selectedIdx = (safeIdx + 1) % subjects.size },
                        contentAlignment = Alignment.Center
                    ) { Text("›", color = Color.White, fontSize = 15.sp) }
                }
            }
            item(key = "calc_target") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(6.0, 6.5, 7.0, 8.0).forEach { t ->
                        val lbl = if (t % 1.0 == 0.0) t.toInt().toString() else t.toString()
                        TabPill(lbl, target == t, Modifier.weight(1f)) { target = t }
                    }
                }
            }
            item(key = "calc_result") {
                val resText = when {
                    needed == null -> "--"
                    needed <= 0.0 -> "Ok!"
                    needed > 10.0 -> "> 10"
                    else -> formatAvg(needed)
                }
                val resColor = when {
                    needed == null -> WearPalette.TextMuted
                    needed <= 6.0 -> WearPalette.GoodGreen
                    needed <= 8.5 -> WearPalette.WarnAmber
                    else -> WearPalette.BadCoral
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(WearPalette.SurfaceCard)
                        .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Media attuale: ${currentAvg?.let { formatAvg(it) } ?: "--"}",
                        color = WearPalette.TextSecondary,
                        fontSize = 10.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(resText, color = resColor, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "Prossimo voto (peso 1) per ${if (target % 1.0 == 0.0) target.toInt() else target}",
                        color = WearPalette.TextMuted,
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    state: UiState,
    onUpdateSettings: (NotificationSettings) -> Unit,
    onSendTestNotif: () -> Unit,
    onCheckBgNow: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val settings = state.notifSettings
    var hasPerm by rememberSaveable { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPerm = granted
        if (granted) {
            onUpdateSettings(settings.copy(gradesEnabled = true))
        }
    }

    val lastBgText = if (state.lastBgCheckMs > 0L) {
        SimpleDateFormat("d MMM HH:mm", IT_LOCALE).format(Date(state.lastBgCheckMs))
    } else "Mai eseguito"

    WearScreen {
        item(key = "set_head") {
            Text("Notifiche & Opzioni", color = WearPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (!hasPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item(key = "set_perm") {
                PillButton("Consenti notifiche", WearPalette.GoodGreen, Color.Black, heightDp = 38) {
                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        item(key = "set_grades_toggle") {
            ToggleCard(
                title = "Notifiche voti",
                subtitle = if (settings.gradesEnabled) "Attive • ogni ${settings.intervalMinutes} min" else "Disattivate",
                checked = settings.gradesEnabled,
                onToggle = {
                    val next = !settings.gradesEnabled
                    if (next && !hasPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onUpdateSettings(settings.copy(gradesEnabled = next))
                    }
                }
            )
        }
        item(key = "set_tests_toggle") {
            ToggleCard(
                title = "Avviso verifiche",
                subtitle = if (settings.testsEnabled) "Attivo (pross. 3 gg)" else "Disattivato",
                checked = settings.testsEnabled,
                onToggle = { onUpdateSettings(settings.copy(testsEnabled = !settings.testsEnabled)) }
            )
        }
        item(key = "set_interval") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Frequenza controllo", color = WearPalette.TextSecondary, fontSize = 9.5.sp, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h").forEach { (mins, lbl) ->
                        TabPill(lbl, settings.intervalMinutes == mins, Modifier.weight(1f)) {
                            onUpdateSettings(settings.copy(intervalMinutes = mins))
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Ultimo controllo: $lastBgText", color = WearPalette.TextMuted, fontSize = 9.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        }
        item(key = "set_test_btn") {
            PillButton("Invia notifica di test", WearPalette.InfoBlueBg, WearPalette.InfoBlue, WearPalette.InfoBlue.copy(alpha = 0.4f), 38) {
                if (!hasPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    onSendTestNotif()
                }
            }
        }
        item(key = "set_check_now") {
            PillButton("Controlla ora in background", WearPalette.SurfaceCard, WearPalette.TextPrimary, WearPalette.BorderSubtle, 36) {
                onCheckBgNow()
            }
        }
        item(key = "set_adv") {
            PillButton("Avanzate / Diagnostica", WearPalette.SurfaceCard, WearPalette.TextSecondary, WearPalette.BorderSubtle, 36, onClick = onOpenAdvanced)
        }
        item(key = "set_logout") {
            PillButton("Esci dall'account", WearPalette.BadCoralBg, WearPalette.BadCoral, WearPalette.BadCoral.copy(alpha = 0.4f), 38, onClick = onLogout)
        }
    }
}

// ===========================================================================
// REUSABLE COMPONENTS
// ===========================================================================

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
        ) { icon() }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = WearPalette.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = WearPalette.TextSecondary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(6.dp))
        trailing()
    }
}

@Composable
private fun StatusChip(text: String, color: Color, bg: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(text, color = color, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StatTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(WearPalette.SurfaceCard)
            .border(1.dp, WearPalette.BorderSubtle, RoundedCornerShape(13.dp))
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = WearPalette.TextMuted, fontSize = 9.sp)
    }
}

@Composable
private fun ToggleCard(title: String, subtitle: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WearPalette.SurfaceCard)
            .border(1.dp, if (checked) WearPalette.GoodGreen.copy(alpha = 0.45f) else WearPalette.BorderSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 11.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = WearPalette.TextPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = WearPalette.TextSecondary, fontSize = 9.sp)
        }
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (checked) WearPalette.GoodGreen else WearPalette.SurfaceElevated)
                .padding(2.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Color.White))
        }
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
                        Text(placeholder, color = WearPalette.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    inner()
                }
            },
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { focused = it.isFocused }
        )
        if (trailing != null) trailing()
    }
}
