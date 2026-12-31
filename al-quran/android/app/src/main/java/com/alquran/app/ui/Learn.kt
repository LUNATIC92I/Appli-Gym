package com.alquran.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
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
import com.alquran.data.ContentRepository
import com.alquran.data.SettingsRepository
import com.alquran.data.UserRepository
import com.alquran.data.user.Memo
import com.alquran.data.user.QuizResult
import com.alquran.design.ArabicText
import com.alquran.design.PaperCard
import com.alquran.design.QuranText
import com.alquran.design.drawnQuran
import com.alquran.design.ReadingText
import com.alquran.design.SectionTitle
import com.alquran.design.StarNumber
import com.alquran.domain.BeginnerProgram
import com.alquran.domain.Lesson
import com.alquran.domain.Masking
import com.alquran.domain.Question
import com.alquran.domain.QuizFactory
import com.alquran.domain.QuizKind
import com.alquran.domain.QuranWords
import com.alquran.domain.Recall
import com.alquran.domain.Reciters
import com.alquran.domain.Spacing
import com.alquran.domain.Surah
import com.alquran.domain.Verse
import com.alquran.domain.VocabWord
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SurahProgress(val surah: Surah, val known: Int, val solid: Int)
data class LearnState(val due: Int, val total: Int, val solid: Int, val bySurah: List<SurahProgress>, val lessons: Int, val vocabKnown: Int, val vocabDue: Int, val quizzes: List<QuizResult>, val surahs: List<Surah>, val nextLesson: Lesson?)

@HiltViewModel
class LearnViewModel @Inject constructor(private val content: ContentRepository, private val user: UserRepository) : ViewModel() {
    val state = combine(user.dao.memos(), user.dao.lessonsDone(), user.dao.vocabStates(), user.dao.quizResults(5)) { m, l, v, q ->
        val s = content.surahs(); val today = user.today(); val done = l.map { it.lesson }.toSet()
        LearnState(m.count { it.dueDay <= today }, m.size, m.count { it.intervalDays >= Spacing.LEARNED_DAYS },
            m.groupBy { x -> s.last { it.firstAyah <= x.ayah } }.map { (k, x) -> SurahProgress(k, x.size, x.count { it.intervalDays >= Spacing.LEARNED_DAYS }) }.sortedBy { it.surah.id },
            done.size, v.count { it.step > 0 }, v.count { it.dueDay <= today }, q, s, BeginnerProgram.lessons.firstOrNull { it.id !in done })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val lessons = user.dao.lessonsDone().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@Composable private fun lessonTitle(l: Lesson, s: Surah) = if (l.to == 0) s.label() else t(if (l.from == l.to) R.string.surah_verse else R.string.surah_verses, *(if (l.from == l.to) arrayOf(s.label(), l.from) else arrayOf(s.label(), l.from, l.to)))

@Composable
fun LearnScreen(go: (Any) -> Unit, vm: LearnViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); var pick by remember { mutableStateOf(false) }
    Page(t(R.string.learn)) { p ->
        val s = state; if (s == null) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p, gap = 12.dp) {
            item {
                PaperCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer, border = false, padding = 20.dp) {
                    if (s.due > 0) { Text(t(R.string.review_today), style = MaterialTheme.typography.titleLarge); Text(t(R.string.review_due_count, s.due)); Gap(12.dp); Button({ go(ReviewRoute) }) { Text(t(R.string.start_review)) } }
                    else { val l = s.nextLesson; Text(t(if (s.total == 0) R.string.memo_start else R.string.review_nothing), style = MaterialTheme.typography.titleLarge); Text(t(R.string.memo_start_text)); Gap(12.dp); Button({ if (l != null) go(MemorizeRoute(l.surah, l.from, l.to, l.id)) else pick = true }) { Text(if (l != null) t(R.string.next_lesson, lessonTitle(l, s.surahs[l.surah - 1])) else t(R.string.choose_surah)) } }
                }
            }
            item {
                NavRow(t(R.string.guide), t(R.string.guide_text), R.drawable.ic_auto_stories, { go(GuideRoute) }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(t(R.string.program), t(R.string.program_progress, s.lessons, BeginnerProgram.lessons.size), R.drawable.ic_school, { go(ProgramRoute) }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(t(R.string.memorize_surah), t(R.string.memorize_text), R.drawable.ic_headphones, { pick = true }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(t(R.string.quiz), t(R.string.quiz_text), R.drawable.ic_quiz, { go(QuizRoute) }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(t(R.string.vocab), t(R.string.vocab_progress, s.vocabKnown, s.vocabDue), R.drawable.ic_translate, { go(VocabRoute) })
            }
            item { SectionTitle(t(R.string.my_memorization)); if (s.bySurah.isEmpty()) Meta(t(R.string.no_memo), Modifier.padding(top = 6.dp)) else Meta(t(R.string.memo_summary, s.total, s.solid, Spacing.LEARNED_DAYS), Modifier.padding(top = 6.dp)) }
            items(s.bySurah, key = { it.surah.id }) { x ->
                PaperCard(Modifier.fillMaxWidth(), onClick = { go(MemorizeRoute(x.surah.id)) }) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(x.surah.label(), style = MaterialTheme.typography.titleMedium); Meta(t(R.string.done_of, x.known, x.surah.ayahCount)) }
                    Gap(8.dp); LinearProgressIndicator({ x.known / x.surah.ayahCount.toFloat() }, Modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {})
                }
            }
            if (s.quizzes.isNotEmpty()) { item { SectionTitle(t(R.string.last_quizzes)) }; items(s.quizzes, key = { "q${it.id}" }) { q -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Meta(shortDate(q.at)); Text(t(R.string.done_of, q.correct, q.total)) } } }
        }
        if (pick) SurahSheet(s.surahs, { pick = false }) { go(MemorizeRoute(it.id)) }
    }
}

@Composable
fun SurahSheet(surahs: List<Surah>, close: () -> Unit, onPick: (Surah) -> Unit) = Sheet(close) { Text(t(R.string.choose_surah), style = MaterialTheme.typography.titleLarge); surahs.asReversed().forEach { s -> SurahRow(s, { close(); onPick(s) }) } }

@Composable
fun ProgramScreen(go: (Any) -> Unit, back: () -> Unit, vm: LearnViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val done by vm.lessons.collectAsStateWithLifecycle(); val ids = done.map { it.lesson }.toSet()
    Page(t(R.string.program), back) { p ->
        val s = state; if (s == null) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p, gap = 0.dp) {
            item { Text(t(R.string.program_intro)); Gap(12.dp) }
            itemsIndexed(BeginnerProgram.lessons, key = { _, l -> l.id }) { i, l ->
                val x = s.surahs[l.surah - 1]
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { StarNumber("${i + 1}"); Box(Modifier.weight(1f)) { NavRow(lessonTitle(l, x), if (l.to == 0) t(R.string.verses_count, x.ayahCount) else null, onClick = { go(MemorizeRoute(l.surah, l.from, l.to, l.id)) }, trailing = if (l.id in ids) ({ Ic(R.drawable.ic_check, t(R.string.done), tint = MaterialTheme.colorScheme.primary) }) else null) } }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

data class MemorizeState(val surah: Surah, val parts: List<List<Verse>>, val part: Int, val known: Set<Int>)

@HiltViewModel
class MemorizeViewModel @Inject constructor(saved: SavedStateHandle, private val content: ContentRepository, private val user: UserRepository, private val settings: SettingsRepository, val audio: AudioController) : ViewModel() {
    private val r = saved.toRoute<MemorizeRoute>(); private val part = MutableStateFlow(-1)
    private val base = flow { val s = content.surah(r.surah); val to = if (r.to == 0) s.ayahCount else r.to; emit(s to split(content.verses(s.firstAyah + r.from - 1, s.firstAyah + to - 1, settings.get().translation))) }
    val state = combine(base, user.dao.memos(), part) { (s, parts), m, p -> val known = m.map { it.ayah }.toSet(); MemorizeState(s, parts, if (p >= 0) p else parts.indexOfFirst { x -> x.any { it.ayah.id !in known } }.coerceAtLeast(0), known) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun select(i: Int) { part.value = i }
    fun listen(v: List<Verse>, repeat: Int) { val s = state.value ?: return; viewModelScope.launch { val p = settings.get(); audio.play(s.surah, Reciters.of(p.reciter), v.first().ayah.number, v.last().ayah.number, repeat, true, p.speed) } }
    fun learned() {
        val s = state.value ?: return
        viewModelScope.launch {
            val ids = s.parts[s.part].map { it.ayah.id }; user.memorize(ids); audio.stop()
            if (r.lesson.isNotEmpty() && s.parts.flatten().all { it.ayah.id in s.known || it.ayah.id in ids }) user.lessonDone(r.lesson)
            part.value = if (s.part + 1 < s.parts.size) s.part + 1 else s.part
        }
    }
    companion object {
        /** Passages courts : cinq versets au plus, et environ 60 mots, pour rester mémorisables en une séance. */
        fun split(v: List<Verse>): List<List<Verse>> { val out = mutableListOf<MutableList<Verse>>(); var words = 0; v.forEach { x -> val n = QuranWords.of(x.ayah.body).size; if (out.isEmpty() || out.last().size == 5 || words + n > 60) { out += mutableListOf<Verse>(); words = 0 }; out.last() += x; words += n }; return out }
    }
}

@Composable
fun MemorizeScreen(back: () -> Unit, vm: MemorizeViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val audio by vm.audio.state.collectAsStateWithLifecycle(); val st = state; val s = LocalSettings.current
    var level by remember { mutableStateOf(0) }; var repeat by remember { mutableStateOf(3) }
    Page(st?.surah?.label() ?: "", back) { p ->
        if (st == null) { Loading(Modifier.padding(p)); return@Page }
        val part = st.parts[st.part]; val known = part.all { it.ayah.id in st.known }
        ListPage(p) {
            if (st.parts.size > 1) item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { st.parts.forEachIndexed { i, x -> FilterChip(i == st.part, { vm.select(i); level = 0 }, { Text(if (x.size == 1) com.alquran.design.num(x[0].ayah.number) else t(R.string.range, x.first().ayah.number, x.last().ayah.number)) }, leadingIcon = if (x.all { it.ayah.id in st.known }) ({ Ic(R.drawable.ic_check, size = 16.dp) }) else null) } } }
            item {
                PaperCard(Modifier.fillMaxWidth()) {
                    Text(t(R.string.step_listen), style = MaterialTheme.typography.titleMedium); Meta(t(R.string.step_listen_text)); Choices(listOf(1, 3, 5, 10), repeat, { t(R.string.times_n, it) }) { repeat = it }
                    Button({ if (audio.playing) vm.audio.pause() else vm.listen(part, repeat) }) { Ic(if (audio.playing) R.drawable.ic_pause else R.drawable.ic_play_arrow, size = 20.dp); Text(t(if (audio.playing) R.string.pause else R.string.listen_passage), Modifier.padding(start = 8.dp)) }
                }
            }
            item {
                PaperCard(Modifier.fillMaxWidth()) {
                    Text(t(R.string.step_mask), style = MaterialTheme.typography.titleMedium); Meta(t(R.string.step_mask_text))
                    Slider(level.toFloat(), { level = it.toInt() }, valueRange = 0f..4f, steps = 3, modifier = Modifier.testTag("mask")); Meta(t(when (level) { 0 -> R.string.mask_0; 1 -> R.string.mask_1; 2 -> R.string.mask_2; 3 -> R.string.mask_3; else -> R.string.mask_4 }))
                }
            }
            items(part, key = { it.ayah.id }) { v ->
                Column { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { StarNumber("${v.ayah.number}", size = 32.dp); IcButton(R.drawable.ic_repeat, t(R.string.repeat_verse), { vm.listen(listOf(v), 1) }, size = 20.dp) }
                    MaskedVerse(v, level, s.arabicSize, audio.surah?.id == v.ayah.surah && audio.ayah == v.ayah.number)
                    if (s.showTranslation && level == 0) ReadingText(v.translation.replace(ContentRepository.NOTE, ""), size = 16, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(Modifier.padding(top = 10.dp), color = MaterialTheme.colorScheme.outlineVariant) }
            }
            item { Meta(t(R.string.step_done_text)); Gap(8.dp); Button({ vm.learned(); level = 0 }, Modifier.fillMaxWidth(), enabled = !known) { Text(t(if (known) R.string.in_revision else R.string.memorized_button)) } }
        }
    }
}

/** Les mots masqués gardent leur place et leur texte : seule la couleur change. Toucher un mot le révèle. */
@Composable
private fun MaskedVerse(v: Verse, level: Int, size: Int, playing: Boolean) {
    val words = remember(v) { QuranWords.of(v.ayah.body) }; val hidden = remember(v, level) { Masking.hidden(words.size, level, v.ayah.id) }; var shown by remember(v, level) { mutableStateOf(setOf<Int>()) }
    val mask = MaterialTheme.colorScheme.outlineVariant; val label = t(R.string.hidden_word)
    QuranText(buildAnnotatedString {
        words.forEachIndexed { i, w -> if (i > 0) append(" "); if (i in hidden && i !in shown) withLink(LinkAnnotation.Clickable(label, androidx.compose.ui.text.TextLinkStyles(SpanStyle(color = mask, textDecoration = androidx.compose.ui.text.style.TextDecoration.None))) { shown = shown + i }) { withStyle(SpanStyle(color = mask, background = mask)) { append(drawnQuran(w)) } } else append(drawnQuran(w)) }
    }, size, Modifier.fillMaxWidth(), if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
}

data class ReviewItem(val memo: Memo, val verse: Verse, val previous: Verse?, val surah: Surah)
data class ReviewUi(val items: List<ReviewItem>?, val index: Int = 0, val revealed: Boolean = false, val forgotten: Int = 0)

@HiltViewModel
class ReviewViewModel @Inject constructor(private val content: ContentRepository, private val user: UserRepository, private val settings: SettingsRepository, private val audio: AudioController) : ViewModel() {
    val state = MutableStateFlow(ReviewUi(null))
    init {
        viewModelScope.launch {
            val due = user.dao.due(user.today()).take(30); val s = content.surahs(); val v = content.verses(due.flatMap { listOf(it.ayah - 1, it.ayah) }.filter { it > 0 }, settings.get().translation).associateBy { it.ayah.id }
            state.value = ReviewUi(due.map { m -> val x = v.getValue(m.ayah); ReviewItem(m, x, v[m.ayah - 1]?.takeIf { it.ayah.surah == x.ayah.surah }, s[x.ayah.surah - 1]) })
        }
    }
    fun reveal() = state.update { it.copy(revealed = true) }
    fun rate(r: Recall) { val s = state.value; val x = s.items!![s.index]; viewModelScope.launch { user.review(x.memo, r) }; state.value = s.copy(index = s.index + 1, revealed = false, forgotten = s.forgotten + if (r == Recall.FORGOT) 1 else 0) }
    fun listen(x: ReviewItem) { viewModelScope.launch { val p = settings.get(); audio.play(x.surah, Reciters.of(p.reciter), x.verse.ayah.number, x.verse.ayah.number, speed = p.speed) } }
}

@Composable
fun ReviewScreen(go: (Any) -> Unit, back: () -> Unit, vm: ReviewViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle(); val size = LocalSettings.current.arabicSize
    Page(t(R.string.review), back) { p ->
        val l = s.items; if (l == null) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p, gap = 16.dp) {
            if (s.index >= l.size) { item { Empty(if (l.isEmpty()) t(R.string.review_nothing_text) else t(R.string.review_finished, l.size, s.forgotten), t(R.string.back_to_learn)) { go(LearnRoute) } }; return@ListPage }
            val x = l[s.index]
            item { LinearProgressIndicator({ s.index / l.size.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {}); Gap(6.dp); Meta(t(R.string.done_of, s.index + 1, l.size)) }
            item { Text(t(R.string.surah_verse, x.surah.label(), x.verse.ayah.number), style = MaterialTheme.typography.headlineSmall); if (x.previous != null) { Meta(t(R.string.previous_verse)); QuranText(x.previous.ayah.body, size - 4, Modifier.fillMaxWidth(), MaterialTheme.colorScheme.onSurfaceVariant) } else Meta(t(R.string.surah_start)) }
            item { Text(t(R.string.recite_prompt), style = MaterialTheme.typography.titleMedium) }
            if (!s.revealed) item { Button(vm::reveal, Modifier.fillMaxWidth()) { Text(t(R.string.reveal)) } }
            else {
                item { PaperCard(Modifier.fillMaxWidth()) { QuranText(x.verse.ayah.body, size, Modifier.fillMaxWidth()); ReadingText(x.verse.translation.replace(ContentRepository.NOTE, ""), size = 16, color = MaterialTheme.colorScheme.onSurfaceVariant); IcButton(R.drawable.ic_play_arrow, t(R.string.listen), { vm.listen(x) }) } }
                item { Text(t(R.string.how_recall), style = MaterialTheme.typography.titleMedium); Gap(8.dp); RecallButtons(vm::rate) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecallButtons(onRate: (Recall) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    listOf(Recall.FORGOT to R.string.recall_forgot, Recall.HARD to R.string.recall_hard, Recall.GOOD to R.string.recall_good, Recall.EASY to R.string.recall_easy).forEach { (r, l) -> OutlinedButton({ onRate(r) }) { Text(t(l)) } }
}

enum class QuizScope { JUZ30, JUZ29, MEMORIZED, SURAH }
data class QuizUi(val scope: QuizScope = QuizScope.JUZ30, val surah: Surah? = null, val kinds: Set<QuizKind> = QuizKind.entries.toSet(), val questions: List<Question>? = null, val index: Int = 0, val chosen: Int? = null, val correct: Int = 0, val busy: Boolean = false, val error: Boolean = false, val surahs: List<Surah> = emptyList()) { val finished get() = questions != null && index >= questions.size }

@HiltViewModel
class QuizViewModel @Inject constructor(private val content: ContentRepository, private val user: UserRepository, private val settings: SettingsRepository) : ViewModel() {
    val state = MutableStateFlow(QuizUi())
    init { viewModelScope.launch { val s = content.surahs(); state.update { it.copy(surahs = s) } } }
    fun set(f: QuizUi.() -> QuizUi) = state.update { it.f().copy(error = false) }
    fun start() {
        val c = state.value; state.update { it.copy(busy = true, error = false) }
        viewModelScope.launch {
            val all = content.verses(1, 6236, settings.get().translation); val memo = user.dao.memos().first().map { it.ayah }.toSet()
            val scope = all.filter { v -> when (c.scope) { QuizScope.JUZ30 -> v.ayah.juz == 30; QuizScope.JUZ29 -> v.ayah.juz == 29; QuizScope.MEMORIZED -> v.ayah.id in memo; QuizScope.SURAH -> v.ayah.surah == (c.surah?.id ?: 1) } }
            val q = if (scope.isEmpty()) emptyList() else withContext(Dispatchers.Default) { QuizFactory(scope, content.surahs(), all = all).build(c.kinds, 10) }
            state.update { it.copy(busy = false, questions = q.takeIf { x -> x.isNotEmpty() }, error = q.isEmpty(), index = 0, chosen = null, correct = 0) }
        }
    }
    fun answer(i: Int) = state.update { s -> if (s.chosen != null) s else s.copy(chosen = i, correct = s.correct + if (s.questions!![s.index].answer == i) 1 else 0) }
    fun next() { state.update { it.copy(index = it.index + 1, chosen = null) }; val s = state.value; if (s.finished) viewModelScope.launch { user.saveQuiz(s.scope.name, s.correct, s.questions!!.size) } }
    fun restart() = state.update { it.copy(questions = null) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuizScreen(go: (Any) -> Unit, back: () -> Unit, vm: QuizViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle(); var pick by remember { mutableStateOf(false) }; val size = LocalSettings.current.arabicSize
    Page(t(R.string.quiz), back) { p ->
        ListPage(p, gap = 14.dp) {
            val q = s.questions
            if (q == null) {
                item { Text(t(R.string.quiz_scope), style = MaterialTheme.typography.titleLarge); listOf(QuizScope.JUZ30 to R.string.scope_30, QuizScope.JUZ29 to R.string.scope_29, QuizScope.MEMORIZED to R.string.scope_memo, QuizScope.SURAH to R.string.scope_surah).forEach { (x, l) -> RadioRow(t(l), if (x == QuizScope.SURAH) s.surah?.label() else null, s.scope == x) { vm.set { copy(scope = x) }; if (x == QuizScope.SURAH) pick = true } } }
                item { Text(t(R.string.quiz_kinds), style = MaterialTheme.typography.titleLarge); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { QuizKind.entries.forEach { k -> FilterChip(k in s.kinds, { vm.set { copy(kinds = if (k in kinds) kinds - k else kinds + k) } }, { Text(t(kindName(k))) }) } } }
                if (s.error) item { Meta(t(R.string.quiz_impossible), color = MaterialTheme.colorScheme.error) }
                item { Button(vm::start, Modifier.fillMaxWidth(), enabled = !s.busy && s.kinds.isNotEmpty() && (s.scope != QuizScope.SURAH || s.surah != null)) { Text(t(if (s.busy) R.string.preparing else R.string.start)) }; Gap(8.dp); Meta(t(R.string.quiz_note)) }
            } else if (s.finished) {
                item { Column(Modifier.fillMaxWidth().padding(top = 40.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) { Text(t(R.string.done_of, s.correct, q.size), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary); Text(t(R.string.quiz_result), textAlign = TextAlign.Center); Button(vm::start) { Text(t(R.string.again)) }; OutlinedButton(vm::restart) { Text(t(R.string.change_options)) } } }
            } else {
                val x = q[s.index]
                item { LinearProgressIndicator({ s.index / q.size.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {}); Gap(6.dp); Meta(t(R.string.done_of, s.index + 1, q.size)) }
                item { Text(t(kindPrompt(x.kind)), style = MaterialTheme.typography.titleLarge); Gap(8.dp); if (x.kind == QuizKind.SURAH_FACTS) { val u = s.surahs[x.surah - 1]; Text(u.label(), style = MaterialTheme.typography.headlineMedium) } else QuranText(x.prompt, size, Modifier.fillMaxWidth()) }
                itemsIndexed(x.choices) { i, c ->
                    val shown = s.chosen != null; val good = i == x.answer; val cs = MaterialTheme.colorScheme
                    Surface({ vm.answer(i) }, Modifier.fillMaxWidth().testTag("choice_$i"), enabled = !shown, shape = MaterialTheme.shapes.medium, color = if (shown && good) cs.primaryContainer else if (shown && s.chosen == i) cs.errorContainer else cs.surfaceContainerLow, border = BorderStroke(1.dp, if (shown && good) cs.primary else cs.outlineVariant)) {
                        Row(Modifier.padding(14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { Box(Modifier.weight(1f)) { if (x.kind == QuizKind.WHICH_SURAH) ArabicText(c, Modifier.fillMaxWidth(), 22) else if (x.arabicChoices) QuranText(c, 23, Modifier.fillMaxWidth()) else ReadingText(c.replace(ContentRepository.NOTE, "")) }; if (shown && good) Ic(R.drawable.ic_check, t(R.string.right_answer), tint = cs.primary) else if (shown && s.chosen == i) Ic(R.drawable.ic_close, t(R.string.wrong_answer), tint = cs.error) }
                    }
                }
                if (s.chosen != null) item { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { OutlinedButton({ go(TafsirRoute(x.ayah)) }) { Text(t(R.string.see_verse)) }; Button(vm::next) { Text(t(if (s.index + 1 == q.size) R.string.see_result else R.string.next)) } } }
            }
        }
        if (pick) SurahSheet(s.surahs, { pick = false }) { u -> vm.set { copy(surah = u) } }
    }
}
private fun kindName(k: QuizKind) = when (k) { QuizKind.NEXT_VERSE -> R.string.kind_next; QuizKind.WHICH_SURAH -> R.string.kind_surah; QuizKind.MISSING_WORD -> R.string.kind_word; QuizKind.SURAH_FACTS -> R.string.kind_facts; QuizKind.MEANING -> R.string.kind_meaning }
private fun kindPrompt(k: QuizKind) = when (k) { QuizKind.NEXT_VERSE -> R.string.ask_next; QuizKind.WHICH_SURAH -> R.string.ask_surah; QuizKind.MISSING_WORD -> R.string.ask_word; QuizKind.SURAH_FACTS -> R.string.ask_facts; QuizKind.MEANING -> R.string.ask_meaning }

data class VocabItem(val word: VocabWord, val verse: Verse, val surah: Surah)
data class VocabUi(val words: List<VocabItem> = emptyList(), val known: Set<Int> = emptySet(), val due: Set<Int> = emptySet(), val session: List<VocabItem>? = null, val index: Int = 0, val revealed: Boolean = false)

@HiltViewModel
class VocabViewModel @Inject constructor(private val content: ContentRepository, private val user: UserRepository, private val settings: SettingsRepository) : ViewModel() {
    private val local = MutableStateFlow(VocabUi())
    private val words = flow { val w = content.vocab(); val v = content.verses(w.map { it.ayah }, settings.get().translation).associateBy { it.ayah.id }; val s = content.surahs(); emit(w.map { x -> val y = v.getValue(x.ayah); VocabItem(x, y, s[y.ayah.surah - 1]) }) }
    val state = combine(words, user.dao.vocabStates(), local) { w, st, l -> l.copy(words = w, known = st.filter { it.step > 0 }.map { it.vocab }.toSet(), due = st.filter { it.dueDay <= user.today() }.map { it.vocab }.toSet()) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun start(l: List<VocabItem>) { local.value = VocabUi(session = l) }
    fun close() { local.value = VocabUi() }
    fun reveal() = local.update { it.copy(revealed = true) }
    fun rate(r: Recall) { val s = local.value; val x = s.session?.getOrNull(s.index) ?: return; viewModelScope.launch { user.reviewVocab(x.word.id, user.dao.vocabStates().first().firstOrNull { it.vocab == x.word.id }, r) }; local.value = s.copy(index = s.index + 1, revealed = false) }
}

@Composable
fun VocabScreen(go: (Any) -> Unit, back: () -> Unit, vm: VocabViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val s = state
    androidx.activity.compose.BackHandler(s?.session != null) { vm.close() }
    Page(t(R.string.vocab), { if (s?.session != null) vm.close() else back() }) { p ->
        if (s == null) { Loading(Modifier.padding(p)); return@Page }
        val run = s.session
        ListPage(p, gap = 14.dp) {
            if (run == null) {
                item { Text(t(R.string.vocab_intro)) }
                val due = s.words.filter { it.word.id in s.due }
                if (due.isNotEmpty()) item { Button({ vm.start(due) }, Modifier.fillMaxWidth()) { Text(t(R.string.vocab_review, due.size)) } }
                items(s.words.groupBy { it.word.lesson }.toList(), key = { it.first }) { (n, l) ->
                    PaperCard(Modifier.fillMaxWidth(), onClick = { vm.start(l) }) { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(t(R.string.lesson_n, n), style = MaterialTheme.typography.titleMedium); Meta(t(R.string.done_of, l.count { it.word.id in s.known }, l.size)) }; ArabicText(l.joinToString("، ") { it.word.word }, Modifier.fillMaxWidth(), 20, MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                item { Meta(t(R.string.vocab_note)) }
            } else if (s.index >= run.size) item { Empty(t(R.string.vocab_finished, run.size), t(R.string.other_lesson), vm::close) }
            else {
                val x = run[s.index]
                item { LinearProgressIndicator({ s.index / run.size.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {}); Gap(6.dp); Meta(t(R.string.done_of, s.index + 1, run.size)) }
                item { PaperCard(Modifier.fillMaxWidth(), padding = 24.dp) { QuranText(x.word.word, 48, Modifier.fillMaxWidth(), align = TextAlign.Center); if (s.revealed) { Text(x.word.french, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.primary); if (x.word.root.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.Center) { Meta(t(R.string.root)); ArabicText(" " + x.word.root, size = 16) }; Meta(t(R.string.word_count, x.word.occurrences), Modifier.align(Alignment.CenterHorizontally)) } } }
                if (!s.revealed) item { Button(vm::reveal, Modifier.fillMaxWidth()) { Text(t(R.string.reveal_meaning)) } }
                else {
                    item {
                        val hi = MaterialTheme.colorScheme.secondaryContainer
                        PaperCard(Modifier.fillMaxWidth(), onClick = { go(TafsirRoute(x.verse.ayah.id)) }) { Meta(t(R.string.example)); QuranText(buildAnnotatedString { QuranWords.of(x.verse.ayah.text).forEachIndexed { i, w -> if (i > 0) append(" "); if (i == x.word.wordIndex) withStyle(SpanStyle(background = hi)) { append(drawnQuran(w)) } else append(drawnQuran(w)) } }, 25, Modifier.fillMaxWidth()); ReadingText(x.verse.translation.replace(ContentRepository.NOTE, ""), size = 16); Meta(t(R.string.surah_verse, x.surah.label(), x.verse.ayah.number), color = MaterialTheme.colorScheme.secondary) }
                    }
                    item { Text(t(R.string.how_recall_word), style = MaterialTheme.typography.titleMedium); Gap(8.dp); RecallButtons(vm::rate) }
                }
            }
        }
    }
}
