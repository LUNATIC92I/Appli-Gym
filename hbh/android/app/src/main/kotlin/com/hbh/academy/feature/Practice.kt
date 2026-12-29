package com.hbh.academy.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hbh.academy.R
import com.hbh.academy.Route
import com.hbh.academy.common.*
import com.hbh.academy.speech.Speaker
import com.hbh.academy.speech.SpeakerState
import com.hbh.data.ContentRepository
import com.hbh.data.LearningRepository
import com.hbh.design.*
import com.hbh.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.hbh.design.R as D

data class Library(
    val listening: List<ListeningUnit>, val reading: List<ReadingUnit>, val grammar: List<GrammarTopic>,
    val scenarios: List<Scenario>, val interviews: List<InterviewQuestion>, val templates: List<DocumentTemplate>,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(content: ContentRepository, val speaker: Speaker, private val learning: LearningRepository) : ViewModel() {
    val library: StateFlow<Library?> = flow { emit(Library(content.listening(), content.reading(), content.grammar(), content.scenarios(), content.interviews(), content.templates())) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun saveWord(id: String) = viewModelScope.launch { learning.setSaved(id, "Favoris", true) }
    override fun onCleared() = speaker.stop()
}

@Composable
fun PracticeScreen(l: Learner, go: (String) -> Unit) = Screen(t(R.string.tab_practice), null) {
    NavRow(t(R.string.vocabulary), t(R.string.vocabulary_sub, l.words.size), { go(Route.WORDS) }, D.drawable.ic_words, if (l.dueCount > 0) t(R.string.n_due, l.dueCount) else null)
    NavRow(t(R.string.grammar), t(R.string.grammar_sub), { go(Route.GRAMMAR) }, D.drawable.ic_grammar)
    NavRow(t(R.string.sk_listening), t(R.string.listening_sub), { go(Route.LISTENING) }, D.drawable.ic_listen)
    NavRow(t(R.string.pronunciation), t(R.string.pronunciation_sub), { go(Route.PRONUNCIATION) }, D.drawable.ic_mic)
    NavRow(t(R.string.sk_reading), t(R.string.reading_sub), { go(Route.READING) }, D.drawable.ic_read)
    NavRow(t(R.string.sk_writing), t(R.string.writing_sub), { go(Route.WRITING) }, D.drawable.ic_write)
    NavRow(t(R.string.exams), t(R.string.exams_sub), { go(Route.EXAMS) }, D.drawable.ic_exam)
    if (l.weaknesses.isNotEmpty()) {
        SectionTitle(t(R.string.recurring_errors))
        l.weaknesses.take(5).forEach { w -> l.lessons.firstOrNull { it.id == w.topic }?.let { x -> NavRow(x.titleFr, t(R.string.why_mistakes, w.errors, w.attempts), { go(Route.session(SessionKind.WEAKNESS, x.id)) }, D.drawable.ic_practice) } }
    }
}

@Composable
fun GrammarScreen(lib: Library, l: Learner, go: (String) -> Unit, onBack: () -> Unit, say: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    // Chaque règle renvoie vers la leçon qui la travaille.
    val lessonOf = mapOf(
        "Present simple" to "a1-11", "Present continuous" to "a2-11", "Present perfect" to "b1-06", "Present perfect continuous" to "b1-06", "Past simple" to "a2-12", "Past continuous" to "b1-07",
        "Future simple" to "a2-08", "Future perfect" to "b2-03", "Modal verbs" to "a2-10", "Conditionals" to "b1-08", "Passive voice" to "b1-09", "Reported speech" to "b2-10", "Relative clauses" to "b2-04",
        "Articles" to "a1-07", "Question formation" to "a1-10", "Conjunctions" to "b1-05", "Complex sentences" to "b2-04", "Determiners" to "a1-08", "Subject verb agreement" to "a1-11", "Gerunds and infinitives" to "c2-04",
    )
    Screen(t(R.string.grammar), onBack) {
        lib.grammar.forEach { g ->
            HbhCard({ open = if (open == g.title) null else g.title }) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Tag(g.level.name); Text(g.title, style = MaterialTheme.typography.titleSmall) }
                if (open == g.title) {
                    Text(g.use); Text(t(R.string.form_is, g.form), style = MaterialTheme.typography.bodyMedium); Bilingual(g.example, "", say); Text(t(R.string.common_error, g.pitfall), color = MaterialTheme.colorScheme.error)
                    lessonOf[g.title]?.let { id -> SecondaryButton(t(R.string.practise_rule), { go(Route.lesson(id)) }) }
                }
            }
        }
    }
}

@Composable
fun ListeningListScreen(lib: Library, l: Learner, go: (String) -> Unit, onBack: () -> Unit) = Screen(t(R.string.sk_listening), onBack) {
    Muted(t(R.string.tts_note))
    lib.listening.sortedBy { kotlin.math.abs(it.level.ordinal - l.profile.level.ordinal) }.forEach { u -> NavRow(u.title, "${u.context}, ${u.accent}", { go(Route.listening(u.id)) }, D.drawable.ic_listen, u.level.name) }
}

@Composable
fun ListeningScreen(u: ListeningUnit, onBack: () -> Unit, onExercises: () -> Unit, vm: LibraryViewModel = hiltViewModel()) {
    var transcript by rememberSaveable { mutableStateOf(false) }
    var rate by rememberSaveable { mutableFloatStateOf(if (u.level <= Cefr.A2) 0.8f else 1f) }
    val state by vm.speaker.state.collectAsStateWithLifecycle()
    Screen(u.title, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Tag(u.level.name, true); Tag(u.context); Tag(u.accent) }
        ChoiceGroup(t(R.string.speed), listOf("0.7x", "0.8x", "1.0x", "1.2x"), listOf("${rate}x")) { rate = it.first().dropLast(1).toFloat() }
        PrimaryButton(t(if (state == SpeakerState.SPEAKING) R.string.stop else R.string.play_audio), { if (state == SpeakerState.SPEAKING) vm.speaker.stop() else vm.speaker.play(u.turns, u.accent, rate) })
        if (state == SpeakerState.UNAVAILABLE) Notice(t(R.string.tts_missing), t(R.string.tts_missing_body), Tone.WARNING)
        SecondaryButton(t(if (transcript) R.string.hide_transcript else R.string.show_transcript), { transcript = !transcript }, Modifier.fillMaxWidth())
        if (transcript) HbhCard { u.turns.forEach { Text("${it.speaker} : ${it.text}", style = MaterialTheme.typography.bodyLarge) } }
        PrimaryButton(t(R.string.start_exercises, u.exercises.size), { vm.speaker.stop(); onExercises() })
    }
}

@Composable
fun ReadingListScreen(lib: Library, go: (String) -> Unit, onBack: () -> Unit) = Screen(t(R.string.sk_reading), onBack) {
    Muted(t(R.string.fiction_note))
    lib.reading.forEach { u -> NavRow(u.title, u.kind, { go(Route.reading(u.id)) }, D.drawable.ic_read, u.level.name) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadingScreen(u: ReadingUnit, l: Learner, onBack: () -> Unit, onExercises: () -> Unit, say: (String) -> Unit, vm: LibraryViewModel = hiltViewModel()) {
    var word by remember { mutableStateOf<WordRef?>(null) }
    var summary by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf(false) }
    Screen(u.title, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Tag(u.level.name, true); Tag(u.kind) }
        HbhCard { GlossedText(u.text, u.glossary) { word = it } }
        Muted(t(R.string.tap_word))
        word?.let { w ->
            val known = l.words.firstOrNull { it.word.equals(w.word, true) }
            HbhCard(color = MaterialTheme.colorScheme.primaryContainer, border = false) {
                Bilingual(w.word, w.fr, say)
                if (known != null) TextButton({ vm.saveWord(known.id) }) { Text(t(if (l.saved.any { it.wordId == known.id }) R.string.saved else R.string.save)) }
            }
        }
        PrimaryButton(t(R.string.start_exercises, u.exercises.size), onExercises)
        SectionTitle(t(R.string.summary_exercise)); Text(u.summaryPrompt)
        Field(summary, { summary = it }, t(R.string.your_text), 4, english = true)
        SecondaryButton(t(R.string.show_model), { model = true }, enabled = summary.isNotBlank())
        if (model) Notice(t(R.string.model_answer), u.summaryModel + "\n\n" + t(R.string.model_note), Tone.INFO)
    }
}

/** Les mots difficiles sont soulignés et s'ouvrent au toucher, avec leur traduction dans ce contexte. */
@Composable
private fun GlossedText(text: String, glossary: List<WordRef>, onWord: (WordRef) -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    val s = androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        glossary.forEach { g ->
            val i = Regex("\\b" + Regex.escape(g.word) + "\\b", RegexOption.IGNORE_CASE).find(text)?.range ?: return@forEach
            addLink(
                androidx.compose.ui.text.LinkAnnotation.Clickable(
                    g.word, androidx.compose.ui.text.TextLinkStyles(androidx.compose.ui.text.SpanStyle(color, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)),
                ) { onWord(g) },
                i.first, i.last + 1,
            )
        }
    }
    Text(s, style = MaterialTheme.typography.bodyLarge)
}

@Composable
fun ExamsScreen(l: Learner, go: (String) -> Unit, onBack: () -> Unit) {
    var level by rememberSaveable { mutableStateOf(l.profile.level) }
    val past = l.events.filter { it.type == EventType.EXAM }
    Screen(t(R.string.exams), onBack) {
        Notice(t(R.string.exam_disclaimer_title), t(R.string.exam_disclaimer), Tone.INFO)
        ChoiceGroup(t(R.string.exam_level), Cefr.entries.map { it.name }, listOf(level.name)) { level = Cefr.valueOf(it.first()) }
        ExamStyle.entries.forEach { s ->
            val (a, b) = when (s) { ExamStyle.CEFR -> R.string.exam_cefr to R.string.exam_cefr_sub; ExamStyle.ACADEMIC -> R.string.exam_academic to R.string.exam_academic_sub; ExamStyle.USE_OF_ENGLISH -> R.string.exam_use to R.string.exam_use_sub }
            NavRow(t(a), t(b), { go(Route.session(SessionKind.EXAM, "${s.name}-${level.name}-${past.size + 1}")) }, D.drawable.ic_exam)
        }
        if (past.isNotEmpty()) {
            SectionTitle(t(R.string.past_exams))
            HbhCard { past.takeLast(10).reversed().forEach { Meter("${it.ref}, ${date(it.at)}", it.score, percent(it.score)) } }
        }
    }
}

@Composable
fun TemplatesScreen(lib: Library, onBack: () -> Unit) {
    @Suppress("DEPRECATION") val clip = LocalClipboardManager.current
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    Screen(t(R.string.templates), onBack) {
        Muted(t(R.string.templates_note))
        lib.templates.forEach { m -> HbhCard({ open = if (open == m.title) null else m.title }) { Text(m.titleFr, style = MaterialTheme.typography.titleSmall); Muted(m.title); if (open == m.title) { Text(m.body); SecondaryButton(t(R.string.copy), { clip.setText(AnnotatedString(m.body)) }) } } }
    }
}

fun date(at: Long): String = java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withZone(java.time.ZoneId.systemDefault()).format(java.time.Instant.ofEpochMilli(at))
