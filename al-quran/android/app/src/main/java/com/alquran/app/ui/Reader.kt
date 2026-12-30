package com.alquran.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.alquran.app.R
import com.alquran.app.audio.AudioController
import com.alquran.app.audio.AudioState
import com.alquran.data.AudioStore
import com.alquran.data.ContentRepository
import com.alquran.data.Downloads
import com.alquran.data.Settings
import com.alquran.data.SettingsRepository
import com.alquran.data.TransferState
import com.alquran.data.UserRepository
import com.alquran.design.ArabicText
import com.alquran.design.Palette
import com.alquran.design.PatternBanner
import com.alquran.design.QuranText
import com.alquran.design.ReadingText
import com.alquran.design.StarNumber
import com.alquran.domain.Reciter
import com.alquran.domain.Reciters
import com.alquran.domain.Surah
import com.alquran.domain.Verse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReaderState(val surah: Surah, val verses: List<Verse>, val target: Int, val translation: String)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class ReaderViewModel @Inject constructor(saved: SavedStateHandle, private val content: ContentRepository, private val user: UserRepository, private val settings: SettingsRepository, val audio: AudioController, private val store: AudioStore, private val downloads: Downloads) : ViewModel() {
    private val at = MutableStateFlow(saved.toRoute<ReaderRoute>().let { it.surah to it.ayah })
    val state = combine(at, settings.flow.map { it.translation }.distinctUntilChanged()) { (s, a), tr -> content.surah(s).let { ReaderState(it, content.verses(it.firstAyah, it.lastAyah, tr), a, tr) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val bookmarks = user.dao.bookmarks().map { l -> l.map { it.ayah }.toSet() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val favorites = user.dao.favorites().map { l -> l.map { it.type to it.ref }.toSet() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val memorized = user.dao.memos().map { l -> l.map { it.ayah }.toSet() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    /** Vrai lorsque tous les versets de la sourate sont présents sur l'appareil pour le récitateur choisi. */
    val download = combine(at, settings.flow.map { it.reciter }.distinctUntilChanged()) { a, r -> a.first to r }.flatMapLatest { (s, r) -> downloads.audioState(r, s).map { it to store.isComplete(Reciters.of(r), content.surah(s)) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun open(surah: Int, ayah: Int = 1) { at.value = surah to ayah }
    fun read(ids: List<Int>) { val s = at.value.first; viewModelScope.launch { user.recordReading(s, ids) } }
    fun play(from: Int, to: Int? = null, repeat: Int? = null, loop: Boolean? = null) { viewModelScope.launch { val s = settings.get(); val surah = content.surah(at.value.first); audio.play(surah, Reciters.of(s.reciter), from, to ?: surah.ayahCount, repeat ?: s.verseRepeat, loop ?: s.loop, s.speed) } }
    fun toggleBookmark(ayah: Int) { viewModelScope.launch { if (ayah in bookmarks.first()) user.dao.removeBookmark(ayah) else user.bookmark(ayah) } }
    fun toggleFavorite(type: String, ref: Int) { viewModelScope.launch { user.toggleFavorite(type, ref.toString()) } }
    fun toggleMemo(ayah: Int) { viewModelScope.launch { if (ayah in memorized.first()) user.dao.removeMemo(ayah, ayah) else user.memorize(listOf(ayah)) } }
    fun downloadSurah() { viewModelScope.launch { downloads.audio(settings.get().reciter, at.value.first) } }
}

/** Blocs de lecture continue : un bloc par page du Mushaf. */
private fun pages(v: List<Verse>) = v.groupBy { it.ayah.page }.values.toList()

@Composable
fun ReaderScreen(go: (Any) -> Unit, back: () -> Unit, vm: ReaderViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val audio by vm.audio.state.collectAsStateWithLifecycle()
    val marks by vm.bookmarks.collectAsStateWithLifecycle(); val favs by vm.favorites.collectAsStateWithLifecycle(); val s = LocalSettings.current
    var sheet by remember { mutableStateOf(false) }; var jump by remember { mutableStateOf(false) }; var selected by remember { mutableStateOf<Verse?>(null) }
    val st = state
    Page(st?.surah?.label() ?: "", back, actions = {
        IcButton(R.drawable.ic_search, t(R.string.go_to_verse), { jump = true }); IcButton(R.drawable.ic_tune, t(R.string.reading_settings), { sheet = true })
    }) { p ->
        if (st == null) { Loading(Modifier.padding(p)); return@Page }
        val flow = !s.showTranslation && !s.showTranslit; val blocks = remember(st.verses) { pages(st.verses) }
        fun indexOf(n: Int) = if (n <= 1) 0 else if (flow) 1 + blocks.indexOfFirst { b -> b.any { it.ayah.number == n } } else n
        val list = rememberLazyListState()
        LaunchedEffect(st.surah.id, st.target) { list.scrollToItem(indexOf(st.target)) }
        val playing = if (audio.surah?.id == st.surah.id) audio.ayah else -1
        LaunchedEffect(playing, flow) { if (playing > 0) { val i = indexOf(playing); if (list.layoutInfo.visibleItemsInfo.none { it.index == i && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }) list.animateScrollToItem(i) } }
        // Un verset est compté comme lu lorsque sa fin est restée visible quelques secondes.
        LaunchedEffect(st.surah.id, flow) {
            snapshotFlow { list.layoutInfo.run { visibleItemsInfo.filter { it.offset + it.size <= viewportEndOffset && it.index >= 1 }.map { it.index } } }.distinctUntilChanged().collectLatest { shown ->
                delay(if (flow) 6000 else 2500)
                val ids = if (flow) shown.flatMap { i -> blocks.getOrNull(i - 1)?.map { it.ayah.id }.orEmpty() } else shown.mapNotNull { st.verses.getOrNull(it - 1)?.ayah?.id }
                vm.read(ids)
            }
        }
        ListPage(p, list, gap = 0.dp) {
            item(key = "head") { SurahHeader(st, ("surah" to st.surah.id.toString()) in favs, vm) }
            if (flow) items(blocks, key = { "p${it.first().ayah.page}" }) { b -> PageBlock(b, s.arabicSize, playing, marks) { selected = it } }
            else items(st.verses, key = { it.ayah.id }) { v -> VerseItem(v, s, v.ayah.number == playing, v.ayah.id in marks) { selected = v } }
            item(key = "foot") {
                Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), Arrangement.spacedBy(12.dp)) {
                    if (st.surah.id > 1) OutlinedButton({ vm.open(st.surah.id - 1) }, Modifier.weight(1f)) { Text(t(R.string.previous_surah)) }
                    if (st.surah.id < 114) OutlinedButton({ vm.open(st.surah.id + 1) }, Modifier.weight(1f)) { Text(t(R.string.next_surah)) }
                }
            }
        }
        selected?.let { v -> VerseSheet(v, st, vm, v.ayah.id in marks, ("ayah" to v.ayah.id.toString()) in favs, go) { selected = null } }
        if (sheet) ReadingSheet(vm) { sheet = false }
        if (jump) NumberDialog(t(R.string.go_to_verse), t(R.string.verse_between, st.surah.ayahCount), 1..st.surah.ayahCount, { jump = false }) { vm.open(st.surah.id, it) }
    }
}

@Composable
private fun SurahHeader(st: ReaderState, fav: Boolean, vm: ReaderViewModel) {
    val s = st.surah; val dl by vm.download.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        PatternBanner(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ArabicText("سورة ${s.nameAr}", size = 28, bold = true, color = Palette.Ivory)
                Text(if (com.alquran.design.LocalArabicUi.current) t(R.string.surah_number, s.id) else s.nameFr, color = Palette.GoldNight, style = MaterialTheme.typography.titleMedium)
                Text(commas(t(R.string.verses_count, s.ayahCount), placeLabel(s), t(R.string.juz_n, s.juz)), color = Palette.Ivory.copy(alpha = .8f), style = MaterialTheme.typography.bodySmall)
                Row(Modifier.padding(top = 6.dp)) {
                    IcButton(R.drawable.ic_play_arrow_fill, t(R.string.listen_surah), { vm.play(1) }, tint = Palette.Ivory, size = 28.dp)
                    IcButton(if (fav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite, t(if (fav) R.string.remove_favorite else R.string.add_favorite), { vm.toggleFavorite("surah", s.id) }, tint = Palette.Ivory)
                    val (tr, complete) = dl ?: (null to false)
                    when {
                        complete -> IcButton(R.drawable.ic_check, t(R.string.available_offline), {}, tint = Palette.GoldNight, enabled = false)
                        tr?.state == TransferState.RUNNING || tr?.state == TransferState.WAITING -> Text(if (tr.total > 0) com.alquran.design.num("${tr.done}/${tr.total}") else t(R.string.waiting), Modifier.align(Alignment.CenterVertically).padding(horizontal = 12.dp), color = Palette.GoldNight, style = MaterialTheme.typography.labelMedium)
                        else -> IcButton(R.drawable.ic_download, t(R.string.download_surah), vm::downloadSurah, tint = Palette.Ivory)
                    }
                }
            }
        }
        st.verses.firstOrNull()?.ayah?.basmala?.let { QuranText(it, LocalSettings.current.arabicSize, Modifier.padding(top = 14.dp), align = TextAlign.Center) }
    }
}

@Composable
private fun VerseItem(v: Verse, s: Settings, playing: Boolean, marked: Boolean, onClick: () -> Unit) {
    var note by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(if (playing) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .6f) else Color.Transparent).clickable(onClickLabel = t(R.string.verse_actions), onClick = onClick).padding(horizontal = 8.dp, vertical = 12.dp).testTag("verse_${v.ayah.number}")) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            StarNumber(v.ayah.number.toString(), size = 34.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (v.ayah.sajda > 0) Meta(t(R.string.sajda), color = MaterialTheme.colorScheme.secondary)
                if (marked) Ic(R.drawable.ic_bookmark_fill, t(R.string.bookmarked), Modifier.padding(start = 8.dp), MaterialTheme.colorScheme.secondary, 20.dp)
            }
        }
        QuranText(v.ayah.body, s.arabicSize, Modifier.fillMaxWidth())
        if (s.showTranslit) { Gap(4.dp); ReadingText(v.ayah.translit, size = 16, color = MaterialTheme.colorScheme.onSurfaceVariant, italic = true) }
        if (s.showTranslation) {
            Gap(6.dp); ReadingText(v.translation, notes = true)
            if (v.notes.isNotBlank()) {
                TextButton({ note = !note }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(t(if (note) R.string.hide_notes else R.string.show_notes)) }
                if (note) ReadingText(v.notes, size = 15, color = MaterialTheme.colorScheme.onSurfaceVariant, notes = true)
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun PageBlock(b: List<Verse>, size: Int, playing: Int, marks: Set<Int>, onVerse: (Verse) -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface; val hi = MaterialTheme.colorScheme.primaryContainer; val gold = MaterialTheme.colorScheme.secondary
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        QuranText(buildAnnotatedString {
            b.forEach { v ->
                withLink(LinkAnnotation.Clickable("v${v.ayah.number}", androidx.compose.ui.text.TextLinkStyles(SpanStyle(color = ink, textDecoration = androidx.compose.ui.text.style.TextDecoration.None))) { onVerse(v) }) {
                    withStyle(SpanStyle(background = if (v.ayah.number == playing) hi else Color.Unspecified)) { append(com.alquran.design.drawnQuran(v.ayah.body)) }
                    withStyle(SpanStyle(color = gold)) { append(" \u06DD" + ContentRepository.arabicDigits(v.ayah.number) + " ") }
                }
            }
        }, size, Modifier.fillMaxWidth(), align = TextAlign.Justify)
        Meta(t(R.string.page_n, b.first().ayah.page), Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp), gold)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(onClose: () -> Unit, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) =
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(true), containerColor = MaterialTheme.colorScheme.surfaceContainerLow) { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(), content = content) }

@Composable
private fun VerseSheet(v: Verse, st: ReaderState, vm: ReaderViewModel, marked: Boolean, fav: Boolean, go: (Any) -> Unit, close: () -> Unit) {
    val c = LocalContext.current; val memos by vm.memorized.collectAsStateWithLifecycle(); val n = v.ayah.number; val inMemo = v.ayah.id in memos
    @Composable fun act(icon: Int, label: String, f: () -> Unit) = NavRow(label, icon = icon, onClick = { close(); f() }, trailing = {})
    Sheet(close) {
        Text(t(R.string.surah_verse, st.surah.label(), n), style = MaterialTheme.typography.titleLarge); Gap(6.dp)
        act(R.drawable.ic_play_arrow, t(R.string.listen_from_here)) { vm.play(n) }
        act(R.drawable.ic_repeat, t(R.string.repeat_verse)) { vm.play(n, n, 1, true) }
        act(R.drawable.ic_auto_stories, t(R.string.tafsir_and_context)) { go(TafsirRoute(v.ayah.id)) }
        act(if (marked) R.drawable.ic_bookmark_fill else R.drawable.ic_bookmark, t(if (marked) R.string.remove_bookmark else R.string.add_bookmark)) { vm.toggleBookmark(v.ayah.id) }
        act(if (fav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite, t(if (fav) R.string.remove_favorite else R.string.add_favorite)) { vm.toggleFavorite("ayah", v.ayah.id) }
        act(R.drawable.ic_school, t(if (inMemo) R.string.memo_remove else R.string.memo_add)) { vm.toggleMemo(v.ayah.id) }
        val text = shareVerse(c, v, st.surah, st.translation)
        act(R.drawable.ic_content_copy, t(R.string.copy)) { c.copy(text) }
        act(R.drawable.ic_share, t(R.string.share)) { c.share(text) }
    }
}

@Composable
fun NumberDialog(title: String, hint: String, range: IntRange, close: () -> Unit, ok: (Int) -> Unit) {
    var v by remember { mutableStateOf("") }; val n = v.toIntOrNull()?.takeIf { it in range }
    fun submit() { n?.let { ok(it); close() } }
    FieldSheet(title, close, n != null, ::submit) { OutlinedTextField(v, { v = it.filter(Char::isDigit).take(5) }, Modifier.fillMaxWidth(), label = { Text(hint) }, singleLine = true, isError = v.isNotEmpty() && n == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = androidx.compose.ui.text.input.ImeAction.Done), keyboardActions = androidx.compose.foundation.text.KeyboardActions { submit() }) }
}
/** Saisie courte, avec annulation et validation. */
@Composable
fun FieldSheet(title: String, close: () -> Unit, valid: Boolean, ok: () -> Unit, field: @Composable () -> Unit) = Sheet(close) {
    Text(title, style = MaterialTheme.typography.titleLarge); Gap(12.dp); field(); Gap(12.dp)
    Row(Modifier.fillMaxWidth(), Arrangement.End) { TextButton(close) { Text(t(R.string.cancel)) }; TextButton(ok, enabled = valid) { Text(t(R.string.ok)) } }
}

/** Affichage et écoute. Chaque réglage est appliqué immédiatement et conservé. */
@Composable
private fun ReadingSheet(vm: ReaderViewModel, close: () -> Unit) {
    val sv = hiltViewModel<SettingsViewModel>(); val s = LocalSettings.current
    Sheet(close) {
        Text(t(R.string.display), style = MaterialTheme.typography.titleLarge); Gap(4.dp)
        SwitchRow(t(R.string.show_translation), s.showTranslation) { sv.set { copy(showTranslation = it) } }
        SwitchRow(t(R.string.show_translit), s.showTranslit) { sv.set { copy(showTranslit = it) } }
        if (!s.showTranslation && !s.showTranslit) Meta(t(R.string.continuous_note))
        Gap(8.dp); Text(t(R.string.arabic_size, s.arabicSize), style = MaterialTheme.typography.titleMedium)
        Slider(s.arabicSize.toFloat(), { v -> sv.set { copy(arabicSize = v.toInt()) } }, valueRange = 22f..48f)
        TranslationChoice(s) { sv.set { copy(translation = it) } }
        Gap(16.dp); HorizontalDivider(); Gap(16.dp)
        Text(t(R.string.audio), style = MaterialTheme.typography.titleLarge); Gap(4.dp)
        AudioSettings(vm.audio, sv, s)
    }
}

@Composable
fun AudioSettings(audio: AudioController, sv: SettingsViewModel, s: Settings) {
    Text(t(R.string.speed), style = MaterialTheme.typography.titleMedium)
    Choices(listOf(.5f, .75f, 1f, 1.25f, 1.5f), s.speed, { if (it == it.toInt().toFloat()) "${it.toInt()}x" else "${it}x" }) { v -> sv.set { copy(speed = v) }; audio.setSpeed(v) }
    Text(t(R.string.repeat_each), style = MaterialTheme.typography.titleMedium)
    Choices(listOf(1, 2, 3, 5, 10), s.verseRepeat, { "$it" }) { v -> sv.set { copy(verseRepeat = v) }; audio.reload(repeat = v) }
    SwitchRow(t(R.string.loop_passage), s.loop) { v -> sv.set { copy(loop = v) }; audio.setLoop(v) }
    Text(t(R.string.reciter), style = MaterialTheme.typography.titleMedium); Gap(4.dp)
    ReciterChoice(s.reciter) { r -> sv.set { copy(reciter = r.id) }; audio.reload(reciter = r) }
}

@Composable
fun ReciterChoice(current: String, onPick: (Reciter) -> Unit) = Reciters.all.forEach { r ->
    RadioRow(loc(r.nameFr, r.nameAr), loc(r.styleFr, r.styleAr), r.id == current) { onPick(r) }
}

/** Barre de lecture, visible partout tant qu'un passage est chargé. */
@Composable
fun AudioBar(audio: AudioController, reading: Boolean, aboveTabs: Boolean, open: (Int, Int) -> Unit) {
    val a: AudioState by audio.state.collectAsStateWithLifecycle(); val s = a.surah ?: return
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh).then(if (aboveTabs) Modifier else Modifier.navigationBarsPadding()).testTag("audio_bar")) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(enabled = !reading) { open(s.id, a.ayah) }) {
                Text(if (a.ayah == 0) s.label() else t(R.string.surah_verse, s.label(), a.ayah), style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Meta(if (a.failed) t(R.string.audio_failed) else if (a.loading) t(R.string.audio_loading) else loc(a.reciter.nameFr, a.reciter.nameAr) + if (a.repeat > 1) t(R.string.rep_of, a.rep + 1, a.repeat) else "", color = if (a.failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IcButton(R.drawable.ic_skip_previous, t(R.string.previous_verse), audio::previous, enabled = a.ayah > a.from)
            Box { IcButton(if (a.playing) R.drawable.ic_pause_fill else R.drawable.ic_play_arrow_fill, t(if (a.failed) R.string.retry else if (a.playing) R.string.pause else R.string.play), audio::toggle, tint = MaterialTheme.colorScheme.primary, size = 30.dp) }
            IcButton(R.drawable.ic_skip_next, t(R.string.next_verse), audio::next, enabled = a.ayah < a.to)
            IcButton(R.drawable.ic_close, t(R.string.stop), audio::stop)
        }
    }
}
