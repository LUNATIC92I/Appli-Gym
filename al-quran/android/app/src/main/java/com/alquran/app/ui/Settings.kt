package com.alquran.app.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.alquran.app.BuildConfig
import com.alquran.app.R
import com.alquran.app.reminders.Reminders
import com.alquran.data.AudioStore
import com.alquran.data.ContentRepository
import com.alquran.data.Downloads
import com.alquran.data.Settings
import com.alquran.data.SettingsRepository
import com.alquran.data.ThemeMode
import com.alquran.data.Transfer
import com.alquran.data.TransferState
import com.alquran.data.UserRepository
import com.alquran.data.user.Favorite
import com.alquran.design.ArabicText
import com.alquran.design.LocalArabicUi
import com.alquran.design.Palette
import com.alquran.design.PaperCard
import com.alquran.design.PatternBanner
import com.alquran.design.SectionTitle
import com.alquran.design.Star
import com.alquran.domain.Integrity
import com.alquran.domain.Method
import com.alquran.domain.Prayer
import com.alquran.domain.Reciters
import com.alquran.domain.Source
import com.alquran.domain.Spacing
import com.alquran.domain.Streak
import com.alquran.domain.Surah
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repo: SettingsRepository, private val user: UserRepository, private val reminders: Reminders) : ViewModel() {
    val message = MutableStateFlow<Int?>(null); private val lock = Mutex()
    /** Tout changement touchant aux horaires replace les rappels. */
    fun set(f: Settings.() -> Settings) { viewModelScope.launch { lock.withLock { val a = repo.get(); repo.update(f); val b = repo.get(); if (plan(a) != plan(b)) reminders.replan() } } }
    private fun plan(s: Settings) = listOf(s.place, s.method, s.hanafi, s.offsets, s.prayerAlerts, s.preMinutes, s.readingAt, s.morningAt, s.eveningAt)
    fun language(tag: String) { set { copy(language = tag) }; AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }
    fun export(c: Context, u: Uri) = io(R.string.export_ok, R.string.export_failed) { c.contentResolver.openOutputStream(u, "wt")!!.use { it.write(user.export().toByteArray()) } }
    fun import(c: Context, u: Uri) = io(R.string.import_ok, R.string.import_failed) {
        val b = c.contentResolver.openInputStream(u)!!.use { i -> i.readNBytesCompat(50 * 1024 * 1024) }
        user.import(b.decodeToString()); reminders.replan()
        repo.get().language.takeIf { it.isNotEmpty() }?.let { withContext(Dispatchers.Main) { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(it)) } }
    }
    fun erase() = io(R.string.erase_ok, R.string.erase_failed) { user.eraseAll(); reminders.replan() }
    private fun io(ok: Int, ko: Int, f: suspend () -> Unit) { viewModelScope.launch { message.value = try { withContext(Dispatchers.IO) { f() }; ok } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { ko } } }
}
/** Lit au plus [max] octets : un fichier anormalement gros est refusé. */
internal fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray { val o = java.io.ByteArrayOutputStream(); val b = ByteArray(16384); while (true) { val n = read(b); if (n < 0) break; o.write(b, 0, n); require(o.size() <= max) { "Fichier trop volumineux" } }; return o.toByteArray() }

@Composable
fun SwitchRow(title: String, on: Boolean, subtitle: String? = null, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = set).padding(vertical = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleMedium); if (subtitle != null) Meta(subtitle) }; Switch(on, null)
}
@Composable
fun RadioRow(title: String, subtitle: String?, on: Boolean, pick: () -> Unit) = Row(Modifier.fillMaxWidth().selectable(on, role = Role.RadioButton, onClick = pick).padding(vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    RadioButton(on, null); Column(Modifier.weight(1f)) { Text(title); if (!subtitle.isNullOrEmpty()) Meta(subtitle) }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choices(options: List<T>, current: T, label: @Composable (T) -> String, pick: (T) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { options.forEach { o -> FilterChip(o == current, { pick(o) }, { Text(com.alquran.design.num(label(o))) }) } }
@Composable
fun TranslationChoice(s: Settings, pick: (String) -> Unit) { Text(t(R.string.translation), style = MaterialTheme.typography.titleMedium); RadioRow(t(R.string.tr_rashid), t(R.string.tr_rashid_by), s.translation == "rashid") { pick("rashid") }; RadioRow(t(R.string.tr_montada), t(R.string.tr_montada_by), s.translation == "montada") { pick("montada") } }

@Composable
fun OnboardingScreen(vm: SettingsViewModel = hiltViewModel()) {
    val s = LocalSettings.current; var name by rememberSaveable { mutableStateOf("") }; val ar = LocalArabicUi.current
    LightStatusIcons()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            PatternBanner(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(top = 72.dp, bottom = 36.dp, start = 24.dp, end = 24.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    Star(56.dp, Palette.GoldNight); Text("AL-QURAN", style = MaterialTheme.typography.displaySmall, color = Palette.Ivory); Text(t(R.string.tagline), color = Palette.Ivory.copy(alpha = .85f), textAlign = TextAlign.Center)
                }
            }
            Column(Modifier.widthIn(max = 560.dp).padding(24.dp), Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { FilterChip(!ar, { vm.language("fr") }, { Text("Français") }); FilterChip(ar, { vm.language("ar") }, { Text("العربية") }) }
                OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), label = { Text(t(R.string.first_name)) }, singleLine = true, shape = MaterialTheme.shapes.medium)
                Text(t(R.string.daily_goal), style = MaterialTheme.typography.titleMedium); Choices(listOf(5, 10, 20, 50, 100), s.goalVerses, { t(R.string.verses_count, it) }) { v -> vm.set { copy(goalVerses = v) } }
                Text(t(R.string.onboarding_privacy), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button({ vm.set { copy(onboarded = true, name = name.trim(), showTranslation = !ar) } }, Modifier.fillMaxWidth().testTag("start")) { Text(t(R.string.begin)) }
            }
        }
    }
}

@Composable
private fun offsetLabel(v: Int) = if (v > 0) "+$v" else "$v"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderRow(title: String, minute: Int?, default: Int, set: (Int?) -> Unit) {
    var edit by remember { mutableStateOf(false) }; val gate = rememberNotificationGate(); val time = "%02d:%02d".format(java.util.Locale.ROOT, (minute ?: default) / 60, (minute ?: default) % 60)
    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { SwitchRow(title, minute != null) { on -> if (on) gate { set(default) } else set(null) } }; if (minute != null) TextButton({ edit = true }) { Text(com.alquran.design.num(time)) } }
    if (edit) { val st = rememberTimePickerState((minute ?: default) / 60, (minute ?: default) % 60, true); AlertDialog({ edit = false }, title = { Text(title) }, text = { TimePicker(st) }, confirmButton = { TextButton({ set(st.hour * 60 + st.minute); edit = false }) { Text(t(R.string.ok)) } }, dismissButton = { TextButton({ edit = false }) { Text(t(R.string.cancel)) } }) }
}

@Composable
fun SettingsScreen(go: (Any) -> Unit, back: () -> Unit, vm: SettingsViewModel = hiltViewModel(), place: PlaceViewModel = hiltViewModel()) {
    val s = LocalSettings.current; val c = LocalContext.current; val msg by vm.message.collectAsStateWithLifecycle(); var erase by remember { mutableStateOf(false) }; var incoming by remember { mutableStateOf<Uri?>(null) }; var method by remember { mutableStateOf(false) }; var reciter by remember { mutableStateOf(false) }
    val out = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let { u -> vm.export(c, u) } }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { incoming = it }
    Page(t(R.string.settings), back) { p ->
        ListPage(p, gap = 10.dp) {
            item { SectionTitle(t(R.string.language)); Choices(listOf("fr", "ar"), if (LocalArabicUi.current) "ar" else "fr", { if (it == "fr") "Français" else "العربية" }, vm::language) }
            item { SectionTitle(t(R.string.appearance)); Choices(ThemeMode.entries, s.theme, { t(when (it) { ThemeMode.SYSTEM -> R.string.theme_system; ThemeMode.LIGHT -> R.string.theme_light; ThemeMode.DARK -> R.string.theme_dark }) }) { v -> vm.set { copy(theme = v) } } }
            item { SectionTitle(t(R.string.reading)); Text(t(R.string.arabic_size, s.arabicSize)); Slider(s.arabicSize.toFloat(), { v -> vm.set { copy(arabicSize = v.toInt()) } }, valueRange = 22f..48f); SwitchRow(t(R.string.show_translation), s.showTranslation) { vm.set { copy(showTranslation = it) } }; SwitchRow(t(R.string.show_translit), s.showTranslit) { vm.set { copy(showTranslit = it) } }; TranslationChoice(s) { vm.set { copy(translation = it) } } }
            item { NavRow(t(R.string.reciter), Reciters.of(s.reciter).let { loc(it.nameFr + ", " + it.styleFr, it.nameAr + "، " + it.styleAr) }, R.drawable.ic_headphones, { reciter = true }); NavRow(t(R.string.downloads), t(R.string.downloads_text), R.drawable.ic_download, { go(DownloadsRoute) }) }
            item { SectionTitle(t(R.string.goals)); Text(t(R.string.daily_goal)); Choices(listOf(5, 10, 20, 50, 100), s.goalVerses, { "$it" }) { v -> vm.set { copy(goalVerses = v) } }; Text(t(R.string.daily_dhikr_goal)); Choices(listOf(33, 100, 300, 500), s.goalDhikr, { "$it" }) { v -> vm.set { copy(goalDhikr = v) } }; SwitchRow(t(R.string.vibration), s.vibrate) { vm.set { copy(vibrate = it) } } }
            item {
                SectionTitle(t(R.string.reminders)); Meta(t(R.string.reminders_text))
                ReminderRow(t(R.string.remind_reading), s.readingAt, 20 * 60) { v -> vm.set { copy(readingAt = v) } }; ReminderRow(t(R.string.remind_morning), s.morningAt, 7 * 60) { v -> vm.set { copy(morningAt = v) } }; ReminderRow(t(R.string.remind_evening), s.eveningAt, 18 * 60) { v -> vm.set { copy(eveningAt = v) } }
                NavRow(t(R.string.remind_prayers), if (s.prayerAlerts.isEmpty()) t(R.string.none) else s.prayerAlerts.sorted().map { t(prayerName(it)) }.joinToString(), R.drawable.ic_mosque, { go(PrayersRoute) })
                if ((s.readingAt ?: s.morningAt ?: s.eveningAt) != null && !place.reminders.exactAllowed()) ExactAlarmCard()
            }
            item {
                SectionTitle(t(R.string.prayer_calc)); NavRow(t(R.string.method), loc(s.method.labelFr, s.method.labelAr), onClick = { method = true }); SwitchRow(t(R.string.hanafi), s.hanafi, t(R.string.hanafi_text)) { vm.set { copy(hanafi = it) } }
                Text(t(R.string.offsets), style = MaterialTheme.typography.titleMedium); Meta(t(R.string.offsets_text))
                Prayer.entries.forEach { pr -> val v = s.offsets[pr] ?: 0; Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(t(prayerName(pr)), Modifier.weight(1f)); IcButton(R.drawable.ic_remove, t(R.string.minus_minute), { vm.set { copy(offsets = offsets + (pr to ((offsets[pr] ?: 0) - 1).coerceAtLeast(-30))) } }); Text(offsetLabel(v)); IcButton(R.drawable.ic_add, t(R.string.plus_minute), { vm.set { copy(offsets = offsets + (pr to ((offsets[pr] ?: 0) + 1).coerceAtMost(30))) } }) } }
            }
            item { SectionTitle(t(R.string.guide)); Text(t(R.string.school_title), style = MaterialTheme.typography.titleMedium); Meta(t(R.string.school_text)); SchoolChoice(s.school) { v -> vm.set { copy(school = v) } } }
            item {
                SectionTitle(t(R.string.my_data)); Meta(t(R.string.data_text)); Gap(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { OutlinedButton({ out.launch("al-quran-${LocalDate.now()}.json") }) { Text(t(R.string.export)) }; OutlinedButton({ open.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) { Text(t(R.string.import_)) } }
                msg?.let { Text(t(it), Modifier.padding(top = 6.dp).testTag("message"), color = MaterialTheme.colorScheme.secondary) }
                TextButton({ erase = true }) { Text(t(R.string.erase), color = MaterialTheme.colorScheme.error) }
            }
            item { NavRow(t(R.string.sources), t(R.string.sources_text), R.drawable.ic_verified, { go(SourcesRoute) }); Meta(t(R.string.version_line, BuildConfig.VERSION_NAME)) }
        }
        if (method) Sheet({ method = false }) { Text(t(R.string.method), style = MaterialTheme.typography.titleLarge); Method.entries.forEach { m -> RadioRow(loc(m.labelFr, m.labelAr), null, m == s.method) { vm.set { copy(method = m) }; method = false } } }
        if (reciter) Sheet({ reciter = false }) { Text(t(R.string.reciter), style = MaterialTheme.typography.titleLarge); ReciterChoice(s.reciter) { r -> vm.set { copy(reciter = r.id) }; reciter = false } }
        if (erase) Confirm(t(R.string.erase), t(R.string.erase_confirm), { erase = false }, vm::erase)
        incoming?.let { u -> Confirm(t(R.string.import_), t(R.string.import_confirm), { incoming = null }) { vm.import(c, u) } }
    }
}

@Composable
fun Confirm(title: String, text: String, close: () -> Unit, ok: () -> Unit) = AlertDialog(close, title = { Text(title) }, text = { Text(text) }, confirmButton = { TextButton({ close(); ok() }) { Text(t(R.string.confirm)) } }, dismissButton = { TextButton(close) { Text(t(R.string.cancel)) } })

data class FavoriteRow(val f: Favorite, val fr: String, val ar: String, val detail: String, val route: Any)
data class ProfileState(val streak: Int, val distinct: Int, val today: Int, val memorized: Int, val solid: Int, val dhikr: Int, val quizRate: Int?, val favorites: List<FavoriteRow>, val week: List<com.alquran.data.user.DayCount>)

@HiltViewModel
class ProfileViewModel @Inject constructor(private val content: ContentRepository, private val user: UserRepository) : ViewModel() {
    private val reading = combine(user.dao.readDays(0), user.dao.dhikrDays(0), user.dao.distinctRead()) { a, b, c -> Triple(a, b, c) }
    val state = combine(reading, user.dao.memos(), user.dao.quizResults(1000), user.dao.favorites()) { (r, d, n), m, q, f ->
        val today = user.today(); val total = q.sumOf { it.total }
        ProfileState(Streak.of((r + d).filter { it.count > 0 }.map { it.day }.toSet(), today), n, r.firstOrNull { it.day == today }?.count ?: 0, m.count { it.step > 0 }, m.count { it.intervalDays >= Spacing.LEARNED_DAYS }, d.sumOf { it.count }, if (total == 0) null else q.sumOf { it.correct } * 100 / total,
            f.mapNotNull { row(it) }, (today - 6..today).map { x -> com.alquran.data.user.DayCount(x, r.firstOrNull { it.day == x }?.count ?: 0) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    private suspend fun row(f: Favorite): FavoriteRow? = when (f.type) {
        "surah" -> content.surah(f.ref.toInt()).let { FavoriteRow(f, it.nameTr, it.nameAr, "", ReaderRoute(it.id)) }
        "ayah" -> content.verses(listOf(f.ref.toInt()), "rashid").firstOrNull()?.let { v -> val s = content.surah(v.ayah.surah); FavoriteRow(f, "${s.nameTr}, ${v.ayah.number}", "${s.nameAr}، ${v.ayah.number}", v.ayah.body, ReaderRoute(s.id, v.ayah.number)) }
        "dhikr" -> content.dhikr(listOf(f.ref.toInt())).firstOrNull()?.let { d -> d.categories.firstOrNull()?.let { FavoriteRow(f, d.titleFr, d.titleAr, d.arabic, DhikrListRoute(it, d.id)) } }
        "guide" -> content.guideSteps().firstOrNull { it.id == f.ref }?.let { s -> val m = content.guideModules().first { it.id == s.module }; FavoriteRow(f, "${m.titleFr} : ${s.titleFr}", "${m.titleAr}: ${s.titleAr}", "", GuideStepRoute(s.id)) }
        "topic" -> content.topicDetail(f.ref, "rashid")?.topic?.let { FavoriteRow(f, it.titleFr, it.titleAr, "", TopicRoute(it.id)) }
        else -> null
    }
    fun remove(f: Favorite) { viewModelScope.launch { user.dao.removeFavorite(f.type, f.ref) } }
}

@Composable
fun ProfileScreen(go: (Any) -> Unit, back: () -> Unit, vm: ProfileViewModel = hiltViewModel(), sv: SettingsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val s = LocalSettings.current; var edit by remember { mutableStateOf(false) }; var name by remember(s.name) { mutableStateOf(s.name) }
    Page(t(R.string.profile), back, actions = { IcButton(R.drawable.ic_settings, t(R.string.settings), { go(SettingsRoute) }) }) { p ->
        val st = state; if (st == null) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p, gap = 14.dp) {
            item { Row(verticalAlignment = Alignment.CenterVertically) { Text(s.name.ifBlank { t(R.string.no_name) }, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium); IcButton(R.drawable.ic_edit, t(R.string.edit_name), { edit = true }) }; Meta(t(R.string.data_local)) }
            item { PaperCard(Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth()) { Stat("${st.streak}", t(R.string.stat_streak), Modifier.weight(1f)); Stat("${st.distinct}", t(R.string.stat_distinct), Modifier.weight(1f)); Stat("${st.memorized}", t(R.string.stat_memorized), Modifier.weight(1f)) }; Gap(14.dp); Row(Modifier.fillMaxWidth()) { Stat("${st.solid}", t(R.string.stat_solid), Modifier.weight(1f)); Stat("${st.dhikr}", t(R.string.stat_dhikr_total), Modifier.weight(1f)); Stat(st.quizRate?.let { t(R.string.percent, it) } ?: "0", t(if (st.quizRate == null) R.string.stat_quiz_none else R.string.stat_quiz), Modifier.weight(1f)) } } }
            item { SectionTitle(t(R.string.week_reading)); Gap(8.dp); WeekBars(st.week, s.goalVerses); Meta(t(R.string.week_caption)) }
            item { NavRow(t(R.string.bookmarks_history), icon = R.drawable.ic_history, onClick = { go(QuranRoute) }); NavRow(t(R.string.zikr_history), icon = R.drawable.ic_restart_alt, onClick = { go(TasbihRoute()) }); NavRow(t(R.string.my_memorization), icon = R.drawable.ic_school, onClick = { go(LearnRoute) }) }
            item { SectionTitle(t(R.string.favorites)) }
            if (st.favorites.isEmpty()) item { Meta(t(R.string.no_favorite)) }
            items(st.favorites, key = { it.f.type + it.f.ref }) { x -> NavRow(loc(x.fr, x.ar), t(when (x.f.type) { "surah" -> R.string.surah; "ayah" -> R.string.verse; "dhikr" -> R.string.dua; "guide" -> R.string.guide_short; else -> R.string.teaching }), onClick = { go(x.route) }, trailing = { IcButton(R.drawable.ic_favorite_fill, t(R.string.remove_favorite), { vm.remove(x.f) }, tint = MaterialTheme.colorScheme.secondary) }); if (x.detail.isNotEmpty()) ArabicText(x.detail, Modifier.fillMaxWidth(), 19, maxLines = 1); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
        }
        if (edit) FieldSheet(t(R.string.edit_name), { edit = false }, true, { sv.set { copy(name = name.trim()) }; edit = false }) { OutlinedTextField(name, { name = it.take(40) }, Modifier.fillMaxWidth(), singleLine = true) }
    }
}

data class DownloadsState(val reciter: String, val surahs: List<Surah>, val counts: Map<Int, Int>, val transfers: Map<Int, Transfer>, val bytes: Long, val tafsirs: Int)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class DownloadsViewModel @Inject constructor(private val content: ContentRepository, private val store: AudioStore, private val downloads: Downloads, private val user: UserRepository, settings: SettingsRepository) : ViewModel() {
    private val refresh = MutableStateFlow(0)
    val state = settings.flow.map { it.reciter }.distinctUntilChanged().flatMapLatest { r -> combine(downloads.audioAll(r), user.dao.cacheSize(), refresh) { t, n, _ -> DownloadsState(r, content.surahs(), store.counts(Reciters.of(r)), t, store.totalBytes(), n) } }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun get(r: String, s: Int) = downloads.audio(r, s)
    fun cancel(r: String, s: Int) = downloads.cancelAudio(r, s)
    fun delete(r: String, s: Surah) { viewModelScope.launch(Dispatchers.IO) { store.delete(Reciters.of(r), s); refresh.value++ } }
    fun deleteAll() { viewModelScope.launch(Dispatchers.IO) { store.deleteAll(); refresh.value++ } }
    fun clearTafsir() { viewModelScope.launch { user.dao.clearTafsirCache() } }
}

@Composable
fun DownloadsScreen(back: () -> Unit, vm: DownloadsViewModel = hiltViewModel(), sv: SettingsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); var pick by remember { mutableStateOf(false) }; var all by remember { mutableStateOf(false) }
    Page(t(R.string.downloads), back) { p ->
        val s = state; if (s == null) { Loading(Modifier.padding(p)); return@Page }; val r = Reciters.of(s.reciter)
        ListPage(p, gap = 0.dp) {
            item { Text(t(R.string.downloads_intro)); NavRow(t(R.string.reciter), loc(r.nameFr + ", " + r.styleFr, r.nameAr + "، " + r.styleAr), R.drawable.ic_headphones, { pick = true }); Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Meta(t(R.string.space_used, s.bytes / 1_048_576f)); if (s.bytes > 0) TextButton({ all = true }) { Text(t(R.string.delete_all)) } } }
            if (s.tafsirs > 0) item { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Meta(t(R.string.tafsirs_kept, s.tafsirs), Modifier.weight(1f)); TextButton(vm::clearTafsir) { Text(t(R.string.clear)) } } }
            items(s.surahs, key = { it.id }) { x ->
                val n = s.counts[x.id] ?: 0; val tr = s.transfers[x.id]; val full = n >= x.ayahCount; val busy = !full && (tr?.state == TransferState.WAITING || tr?.state == TransferState.RUNNING)
                NavRow("${com.alquran.design.num(x.id)}. ${x.label()}", when { full -> t(R.string.available_offline); busy && tr!!.state == TransferState.WAITING -> t(R.string.waiting_network); busy -> t(R.string.done_of, tr!!.done, x.ayahCount); tr?.state == TransferState.FAILED -> t(R.string.download_failed); n > 0 -> t(R.string.partial, n, x.ayahCount); else -> t(R.string.verses_count, x.ayahCount) }, onClick = { if (!full && !busy) vm.get(s.reciter, x.id) },
                    trailing = { when { busy -> IcButton(R.drawable.ic_close, t(R.string.cancel), { vm.cancel(s.reciter, x.id) }); full -> IcButton(R.drawable.ic_delete, t(R.string.delete), { vm.delete(s.reciter, x) }); else -> IcButton(R.drawable.ic_download, t(R.string.download), { vm.get(s.reciter, x.id) }) } })
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
        if (pick) Sheet({ pick = false }) { ReciterChoice(s.reciter) { x -> sv.set { copy(reciter = x.id) }; pick = false } }
        if (all) Confirm(t(R.string.delete_all), t(R.string.delete_all_confirm), { all = false }, vm::deleteAll)
    }
}

@HiltViewModel
class SourcesViewModel @Inject constructor(private val content: ContentRepository) : ViewModel() {
    val sources = flow { emit(content.sources()) }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList<Source>())
    /** null : non lancé, chaîne vide : en cours. */
    val hash = MutableStateFlow<String?>(null)
    fun verify() { hash.value = ""; viewModelScope.launch { hash.value = withContext(Dispatchers.Default) { content.quranHash() } } }
}

@Composable
fun SourcesScreen(back: () -> Unit, vm: SourcesViewModel = hiltViewModel()) {
    val l by vm.sources.collectAsStateWithLifecycle(); val h by vm.hash.collectAsStateWithLifecycle(); val c = LocalContext.current
    Page(t(R.string.sources), back) { p ->
        ListPage(p, gap = 14.dp) {
            item { Text(t(R.string.sources_intro)) }
            item {
                PaperCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer, border = false) {
                    Text(t(R.string.integrity), style = MaterialTheme.typography.titleLarge); Text(t(R.string.integrity_text)); Gap(10.dp)
                    Button(vm::verify, enabled = h != "") { Text(t(if (h == "") R.string.verifying else R.string.verify)) }
                    h?.takeIf { it.isNotEmpty() }?.let { x -> Gap(8.dp); val ok = x == Integrity.QURAN_SHA256; Row(Modifier.testTag("integrity"), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Ic(if (ok) R.drawable.ic_verified else R.drawable.ic_info, tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error); Text(t(if (ok) R.string.integrity_ok else R.string.integrity_ko)) }; Meta(t(R.string.fingerprint, x)) }
                }
            }
            items(l, key = { it.id }) { s ->
                PaperCard(Modifier.fillMaxWidth()) {
                    Text(loc(s.titleFr, s.titleAr), style = MaterialTheme.typography.titleMedium); if (s.author.isNotEmpty()) Text(s.author, style = MaterialTheme.typography.bodyMedium); if (s.version.isNotEmpty()) Meta(t(R.string.version_line, s.version)); Meta(t(R.string.licence_line, s.licence)); Meta(t(if (s.offline) R.string.available_offline else R.string.on_demand))
                    if (s.url.startsWith("https://")) TextButton({ runCatching { c.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(s.url))) } }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(t(R.string.open_source)) }
                }
            }
            item { Meta(t(R.string.fonts_line)) }
        }
    }
}
