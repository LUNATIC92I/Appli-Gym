package com.hbh.academy.feature

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.hbh.academy.R
import com.hbh.academy.Route
import com.hbh.academy.ReminderWorker
import com.hbh.academy.common.*
import com.hbh.academy.speech.Recorder
import com.hbh.data.*
import com.hbh.design.*
import com.hbh.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.Clock
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context, private val prefs: PreferencesRepository, private val account: AccountRepository, private val sync: SyncRepository,
    private val ai: AiRepository, private val dao: ProductionDao, private val recorder: Recorder, private val clock: Clock,
) : ViewModel() {
    val settings = prefs.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())
    val session = account.session.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val certificates = dao.certificates().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _result = MutableStateFlow<Outcome<Unit>?>(null)
    val result: StateFlow<Outcome<Unit>?> = _result
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    fun settings(f: (Settings) -> Settings) = viewModelScope.launch { prefs.edit(f); val s = prefs.settings.first(); ReminderWorker.schedule(context, s.reminders, s.reminderHour) }
    fun profile(f: (LearnerProfile) -> LearnerProfile) = viewModelScope.launch { prefs.saveProfile(f(prefs.profile.first()).copy(updatedAt = clock.millis())) }

    private fun run(then: () -> Unit = {}, block: suspend () -> Outcome<Unit>) {
        if (_busy.value) return
        _busy.value = true; _result.value = null
        viewModelScope.launch { val o = block(); _busy.value = false; _result.value = o; if (o is Outcome.Ok) then() }
    }

    fun login(email: String, password: String, then: () -> Unit) = run(then) { account.login(email, password).also { if (it is Outcome.Ok) sync.sync() } }
    fun register(name: String, email: String, password: String, then: () -> Unit) = run(then) { account.register(name, email, password).also { if (it is Outcome.Ok) sync.sync() } }
    fun forgot(email: String, then: () -> Unit) = run(then) { account.forgot(email) }
    fun reset(token: String, password: String, then: () -> Unit) = run(then) { account.reset(token, password) }
    fun syncNow() = run { sync.sync() }
    fun logout() = viewModelScope.launch { account.logout() }
    fun deleteAccount(password: String, then: () -> Unit) = run({ recorder.erase(); then() }) { account.deleteAccount(password) }
    fun eraseDevice(then: () -> Unit) = viewModelScope.launch { account.eraseDevice(); recorder.erase(); ReminderWorker.schedule(context, false, 0); then() }

    /** Le serveur recalcule les conditions à partir de l'activité synchronisée avant de délivrer un numéro. */
    fun certificate(path: CertificatePath, holder: String) = run {
        when (val s = sync.sync()) { is Outcome.Failed -> s; is Outcome.Ok -> when (val o = ai.requestCertificate(Api.CertificateRequest(path.name, holder))) { is Outcome.Failed -> o; is Outcome.Ok -> { store(listOf(o.value)); Outcome.Ok(Unit) } } }
    }

    fun refreshCertificates() = viewModelScope.launch { (ai.certificates() as? Outcome.Ok)?.let { store(it.value) } }
    private suspend fun store(l: List<Api.Certificate>) = dao.putCertificates(l.map { CertificateRow(it.number, it.path, it.title, it.level, it.holder, it.issuedAt, it.verifyUrl) })

    fun export(l: Learner): Intent {
        val csv = buildString {
            appendLine("HBH English Academy;${date(l.now)}"); appendLine("Nom;${l.profile.name.replace(';', ' ')}"); appendLine("Niveau estimé;${l.profile.level}"); appendLine("Leçons réussies;${l.passed.size}"); appendLine("Mots retenus;${l.retained}"); appendLine()
            appendLine("Compétence;Maîtrise;Mesures;Minutes"); l.mastery.values.forEach { appendLine("${it.skill};${it.mastery?.let { m -> (m * 100).toInt() } ?: ""};${it.measured};${it.minutes}") }; appendLine()
            appendLine("Date;Type;Référence;Compétence;Score;Minutes"); l.events.forEach { e -> appendLine("${java.time.Instant.ofEpochMilli(e.at)};${e.type};${e.ref};${e.skill ?: ""};${e.score?.let { (it * 100).toInt() } ?: ""};${e.durationMs / 60000}") }
        }
        val f = File(File(context.cacheDir, "exports").apply { mkdirs() }, "hbh-progression.csv").apply { writeText("\uFEFF$csv") }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        return Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)
    }
}

@Composable
fun ProfileScreen(l: Learner, go: (String) -> Unit, onBack: () -> Unit, onErased: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val session by vm.session.collectAsStateWithLifecycle()
    val result by vm.result.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var erase by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var notifDenied by remember { mutableStateOf(false) }
    val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) vm.settings { it.copy(reminders = true) } else notifDenied = true }
    if (erase) AlertDialog({ erase = false }, { TextButton({ erase = false; vm.eraseDevice(onErased) }) { Text(t(R.string.erase)) } }, dismissButton = { TextButton({ erase = false }) { Text(t(R.string.cancel)) } }, title = { Text(t(R.string.erase_title)) }, text = { Text(t(R.string.erase_body)) })
    if (delete) { var pw by remember { mutableStateOf("") }; AlertDialog({ delete = false }, { TextButton({ delete = false; vm.deleteAccount(pw, onErased) }, enabled = pw.isNotBlank()) { Text(t(R.string.delete_account)) } }, dismissButton = { TextButton({ delete = false }) { Text(t(R.string.cancel)) } }, title = { Text(t(R.string.delete_account)) }, text = { Column { Text(t(R.string.delete_body)); Field(pw, { pw = it }, t(R.string.password), password = true) } }) }
    Screen(t(R.string.profile), onBack) {
        HbhCard { Text(l.profile.name.ifBlank { t(R.string.no_name) }, style = MaterialTheme.typography.headlineSmall); Muted(listOf(l.profile.occupation, levelName(l.profile.level)).filter { it.isNotBlank() }.joinToString("   ")); if (l.profile.objectives.isNotEmpty()) Text(l.profile.objectives.joinToString(", "), style = MaterialTheme.typography.bodyMedium) }
        l.profile.placement?.let { p -> NavRow(t(R.string.placement_again), t(R.string.taken_on, date(p.takenAt)), { go(Route.PLACEMENT) }) } ?: NavRow(t(R.string.placement), t(R.string.placement_prompt), { go(Route.PLACEMENT) })
        SectionTitle(t(R.string.account))
        if (session == null) NavRow(t(R.string.sign_in), t(R.string.sign_in_sub), { go(Route.ACCOUNT) }, com.hbh.design.R.drawable.ic_cloud)
        else HbhCard {
            Text(t(if (session!!.plan == "premium") R.string.plan_premium else R.string.plan_free)); Muted(if (s.lastSync == 0L) t(R.string.never_synced) else t(R.string.synced_on, date(s.lastSync)))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryButton(t(R.string.sync_now), vm::syncNow, enabled = !busy); SecondaryButton(t(R.string.sign_out), vm::logout) }
            Toggle(t(R.string.auto_sync), s.autoSync) { v -> vm.settings { it.copy(autoSync = v) } }
        }
        (result as? Outcome.Failed)?.let { FailureNotice(it) }
        SectionTitle(t(R.string.settings))
        ChoiceGroup(t(R.string.time_per_day), DailyPlanner.DURATIONS.map { "$it min" }, listOf("${l.profile.minutesPerDay} min")) { v -> vm.profile { it.copy(minutesPerDay = v.first().substringBefore(" ").toInt()) } }
        ChoiceGroup(t(R.string.new_words), listOf("5", "10", "15", "20"), listOf("${l.profile.newWordsPerDay}")) { v -> vm.profile { it.copy(newWordsPerDay = v.first().toInt()) } }
        val accents = listOf(t(R.string.accent_gb) to "GB", t(R.string.accent_us) to "US")
        ChoiceGroup(t(R.string.accent), accents.map { it.first }, accents.filter { it.second == l.profile.accent }.map { it.first }) { v -> vm.profile { it.copy(accent = accents.first { a -> a.first == v.first() }.second) } }
        SectionTitle(t(R.string.voice_speed)); Slider(s.speechRate, { v -> vm.settings { it.copy(speechRate = v) } }, valueRange = 0.6f..1.2f, steps = 5)
        val themes = listOf(t(R.string.theme_system) to ThemeChoice.SYSTEM, t(R.string.theme_light) to ThemeChoice.LIGHT, t(R.string.theme_dark) to ThemeChoice.DARK)
        ChoiceGroup(t(R.string.theme), themes.map { it.first }, themes.filter { it.second == s.theme }.map { it.first }) { v -> vm.settings { it.copy(theme = themes.first { x -> x.first == v.first() }.second) } }
        val lang = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
        ChoiceGroup(t(R.string.app_language), listOf("Français", "English"), listOf(if (lang == "en") "English" else "Français")) { v -> AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(if (v.first() == "English") "en" else "fr")) }
        Toggle(t(R.string.daily_reminder), s.reminders) { v -> notifDenied = false; if (v && Build.VERSION.SDK_INT >= 33) notif.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.settings { it.copy(reminders = v) } }
        if (s.reminders) ChoiceGroup(t(R.string.reminder_hour), listOf("7", "12", "19", "21"), listOf("${s.reminderHour}")) { v -> vm.settings { it.copy(reminderHour = v.first().toInt()) } }
        if (notifDenied) Notice(t(R.string.notif_denied), t(R.string.notif_denied_body), Tone.WARNING)
        SectionTitle(t(R.string.my_data)); Muted(t(R.string.my_data_body))
        SecondaryButton(t(R.string.export), { context.startActivity(vm.export(l)) }, Modifier.fillMaxWidth())
        SecondaryButton(t(R.string.erase), { erase = true }, Modifier.fillMaxWidth())
        if (session != null) TextButton({ delete = true }) { Text(t(R.string.delete_account), color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f)); Switch(on, onChange) }

@Composable
fun AccountScreen(onDone: () -> Unit, onBack: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val result by vm.result.collectAsStateWithLifecycle()
    val mail = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+").matches(email.trim())
    Screen(t(when (mode) { 0 -> R.string.sign_in; 1 -> R.string.create_account; else -> R.string.reset_password }), onBack) {
        if (mode == 1) Field(name, { name = it }, t(R.string.full_name))
        if (mode != 3) Field(email, { email = it }, t(R.string.email), email = true)
        if (mode == 3) { Notice(t(R.string.code_sent), t(R.string.code_sent_body), Tone.INFO); Field(code, { code = it }, t(R.string.reset_code)) }
        if (mode != 2) Field(password, { password = it }, t(if (mode == 3) R.string.new_password else R.string.password), password = true)
        if (mode == 1 || mode == 3) Muted(t(R.string.password_rule))
        val strong = password.length >= 10
        PrimaryButton(
            t(when (mode) { 0 -> R.string.sign_in; 1 -> R.string.create_account; 2 -> R.string.send_code; else -> R.string.save_password }),
            { when (mode) { 0 -> vm.login(email, password, onDone); 1 -> vm.register(name, email, password, onDone); 2 -> vm.forgot(email) { mode = 3 }; else -> vm.reset(code, password) { mode = 0; password = "" } } },
            enabled = !busy && when (mode) { 0 -> mail && password.isNotEmpty(); 1 -> mail && strong && name.isNotBlank(); 2 -> mail; else -> strong && code.isNotBlank() },
        )
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        (result as? Outcome.Failed)?.let { if (mode == 0 && it.reason == Reason.SIGNED_OUT) Notice(t(R.string.bad_login), null, Tone.WARNING) else FailureNotice(it) }
        TextButton({ mode = if (mode == 1) 0 else 1 }) { Text(t(if (mode == 1) R.string.have_account else R.string.create_account)) }
        if (mode == 0) TextButton({ mode = 2 }) { Text(t(R.string.forgot)) }
    }
}

@Composable
fun CertificatesScreen(l: Learner, onBack: () -> Unit, vm: ProfileViewModel = hiltViewModel()) {
    val list by vm.certificates.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val result by vm.result.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refreshCertificates() }
    Screen(t(R.string.certificates), onBack) {
        Notice(t(R.string.cert_note_title), t(R.string.cert_note), Tone.INFO)
        list.forEach { CertificateCard(it) }
        (result as? Outcome.Failed)?.let { FailureNotice(it) }
        CertificatePath.entries.filter { p -> list.none { it.path == p.name } }.forEach { p ->
            val req = remember(l) { Achievements.requirements(p, l.events, l.lessons, l.retainedByDomain) }
            HbhCard {
                Text(p.title, style = MaterialTheme.typography.titleMedium)
                req.forEach { r -> Meter(t(when (r.kind) { RequirementKind.LESSONS -> R.string.req_lessons; RequirementKind.EXAM -> R.string.req_exam; RequirementKind.SIMULATIONS -> R.string.req_sims; RequirementKind.WORDS -> R.string.req_words }, r.arg), r.current.toDouble() / r.target, "${r.current.coerceAtMost(r.target)} / ${r.target}") }
                if (req.all { it.met }) PrimaryButton(t(R.string.get_certificate), { vm.certificate(p, l.profile.name) }, enabled = !busy && l.profile.name.isNotBlank())
            }
        }
    }
}

@Composable
fun CertificateCard(c: CertificateRow) = Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = Brand.Navy, contentColor = Color.White) {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Image(painterResource(com.hbh.design.R.drawable.monogram), null, Modifier.size(56.dp))
        Text("HBH English Academy", style = MaterialTheme.typography.labelMedium, color = Brand.Sky); Text(c.title, style = MaterialTheme.typography.headlineSmall); Text(c.holder, style = MaterialTheme.typography.titleLarge)
        Text(t(R.string.cert_line, c.level, date(c.issuedAt)), style = MaterialTheme.typography.bodyMedium); Text(t(R.string.cert_number, c.number), style = MaterialTheme.typography.bodySmall, color = Brand.Silver)
        val qr = remember(c.verifyUrl) { qr(c.verifyUrl) }
        Image(qr.asImageBitmap(), t(R.string.cert_qr), Modifier.size(132.dp).background(Color.White).padding(6.dp))
        Text(t(R.string.cert_internal), style = MaterialTheme.typography.bodySmall, color = Brand.Silver)
    }
}

private fun qr(text: String): android.graphics.Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 264, 264)
    val px = IntArray(m.width * m.height) { if (m[it % m.width, it / m.width]) 0xFF0B1F3A.toInt() else 0xFFFFFFFF.toInt() }
    return android.graphics.Bitmap.createBitmap(px, m.width, m.height, android.graphics.Bitmap.Config.ARGB_8888)
}
