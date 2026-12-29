package com.hbh.academy.feature

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hbh.academy.R
import com.hbh.academy.common.*
import com.hbh.academy.speech.*
import com.hbh.data.ContentRepository
import com.hbh.data.LearningRepository
import com.hbh.data.PreferencesRepository
import com.hbh.design.*
import com.hbh.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

enum class SessionKind { LESSON, WEAKNESS, LISTENING, READING, EXAM }

data class Answered(val exercise: Exercise, val given: String, val verdict: Verdict)

data class SessionState(
    val loading: Boolean = true, val title: String = "", val exercises: List<Exercise> = emptyList(), val index: Int = 0,
    val answered: List<Answered> = emptyList(), val feedback: Answered? = null, val finished: Boolean = false, val exam: Boolean = false,
    val secondsLeft: Int? = null, val accent: String? = null, val level: String = "",
) {
    val current get() = exercises.getOrNull(index)
    val score get() = if (exercises.isEmpty()) 0.0 else answered.count { it.verdict == Verdict.CORRECT }.toDouble() / exercises.size
}

@HiltViewModel
class SessionViewModel @Inject constructor(
    handle: SavedStateHandle, private val content: ContentRepository, private val learning: LearningRepository,
    private val prefs: PreferencesRepository, private val store: LearnerStore, val speaker: Speaker, val listener: Listener, private val clock: Clock,
) : ViewModel() {
    private val kind = SessionKind.valueOf(handle.get<String>("kind")!!)
    private val ref = handle.get<String>("ref")!!
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state
    private var shownAt = clock.millis()
    private val startedAt = clock.millis()
    private var topics = emptyMap<String, String>()

    init {
        viewModelScope.launch {
            val lessons = content.lessons()
            topics = lessons.flatMap { l -> l.exercises.map { it.id to l.id } }.toMap()
            var exam = false
            var seconds: Int? = null
            var accent: String? = null
            var level = ""
            val (title, list) = when (kind) {
                SessionKind.LESSON -> lessons.first { it.id == ref }.let { it.title to it.exercises }
                // Le point faible porte l'identifiant de la leçon où les erreurs se répètent.
                SessionKind.WEAKNESS -> lessons.first { it.id == ref }.let { l ->
                    val missed = store.state.filterNotNull().first().events.filter { it.type == EventType.EXERCISE && (it.score ?: 1.0) < 1 }.map { it.ref }.toSet()
                    l.title to l.exercises.sortedByDescending { it.id in missed }.take(5)
                }
                SessionKind.LISTENING -> content.listening().first { it.id == ref }.let { u -> accent = u.accent; u.title to u.exercises.map { it.copy(passage = null, audio = u.turns.joinToString(" ") { t -> t.text }) } }
                SessionKind.READING -> content.reading().first { it.id == ref }.let { u -> u.title to u.exercises.map { it.copy(passage = u.text) } }
                SessionKind.EXAM -> {
                    exam = true
                    val (s, l, n) = ref.split("-")
                    val style = ExamStyle.valueOf(s)
                    level = l
                    val ex = ExamBuilder.build(style, Cefr.valueOf(l), lessons, content.listening(), content.reading(), n.toInt())
                    seconds = ex.size * style.secondsPerItem
                    l to ex
                }
            }
            _state.value = SessionState(false, title, list, exam = exam, secondsLeft = seconds, accent = accent, level = level)
            shownAt = clock.millis()
            if (seconds != null) {
                // L'échéance est absolue : le temps continue de s'écouler si l'application passe en arrière-plan.
                val end = clock.millis() + seconds * 1000L
                while (!_state.value.finished) {
                    kotlinx.coroutines.delay(500)
                    val left = ((end - clock.millis()) / 1000).toInt().coerceAtLeast(0)
                    _state.update { it.copy(secondsLeft = left) }
                    if (left == 0) { finish(); break }
                }
            }
        }
    }

    fun submit(answer: String) {
        val s = _state.value
        val x = s.current ?: return
        if (s.feedback != null || s.finished) return
        val verdict = if (x.kind == ExerciseKind.SPEAK) { if (SpeechAnalysis.compare(x.answers.first(), answer, null).recognition >= 0.8) Verdict.CORRECT else Verdict.WRONG } else Grading.grade(x, answer)
        settle(Answered(x, answer, verdict), measured = true)
    }

    /** Exercice oral passé (micro absent ou lieu inadapté) : il est retiré du calcul au lieu d'être compté faux. */
    fun skip() {
        val x = _state.value.current ?: return
        listener.reset()
        _state.update { it.copy(exercises = it.exercises - x, feedback = null) }
        if (_state.value.index >= _state.value.exercises.size) finish() else shownAt = clock.millis()
    }

    private fun settle(a: Answered, measured: Boolean) {
        val x = a.exercise
        val spent = clock.millis() - shownAt
        viewModelScope.launch { if (measured) learning.record(EventType.EXERCISE, x.id, x.skill, if (a.verdict == Verdict.CORRECT) 1.0 else 0.0, spent, topics[x.id]) }
        _state.update { it.copy(answered = it.answered + a, feedback = a) }
        if (_state.value.exam) next()
    }

    fun next() {
        speaker.stop(); listener.reset()
        val s = _state.value
        if (s.index + 1 >= s.exercises.size) finish() else { shownAt = clock.millis(); _state.update { it.copy(index = it.index + 1, feedback = null) } }
    }

    private fun finish() {
        if (_state.value.finished) return
        _state.update { it.copy(finished = true, feedback = null) }
        val s = _state.value
        viewModelScope.launch {
            when (kind) {
                SessionKind.LESSON -> learning.record(EventType.LESSON, ref, null, s.score)
                SessionKind.LISTENING -> learning.record(EventType.LISTENING, ref, null, s.score)
                SessionKind.READING -> learning.record(EventType.READING, ref, null, s.score)
                SessionKind.EXAM -> learning.record(EventType.EXAM, s.level, null, s.score, topic = ref.substringBefore("-"))
                SessionKind.WEAKNESS -> Unit
            }
        }
    }

    fun listen() { viewModelScope.launch { speaker.stop(); listener.start(prefs.profile.first().accent) } }
    fun say(text: String) = speaker.say(text, _state.value.accent)
    override fun onCleared() { speaker.stop(); listener.reset() }
}

@Composable
fun SessionScreen(onBack: () -> Unit, vm: SessionViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var leaving by remember { mutableStateOf(false) }
    val leave = { if (s.finished || s.answered.isEmpty()) onBack() else leaving = true }
    androidx.activity.compose.BackHandler(onBack = leave)
    if (leaving) AlertDialog({ leaving = false }, { TextButton(onBack) { Text(t(R.string.leave)) } }, dismissButton = { TextButton({ leaving = false }) { Text(t(R.string.stay)) } }, title = { Text(t(R.string.leave_title)) }, text = { Text(t(R.string.leave_body)) })
    Screen(if (s.exam) "${t(R.string.exams)}, ${s.title}" else s.title, leave, actions = { s.secondsLeft?.takeIf { !s.finished }?.let { Text("%d:%02d".format(it / 60, it % 60), Modifier.padding(end = 16.dp), style = MaterialTheme.typography.titleMedium) } }) {
        when {
            s.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            s.finished -> SessionResult(s, onBack)
            else -> s.current?.let { x ->
                Meter(t(R.string.question_n, s.index + 1, s.exercises.size), (s.index + 0.0) / s.exercises.size, "")
                key(x.id) { ExerciseView(x, s.feedback, vm::submit, vm::say, { vm.speaker.stop() }, vm.listener, vm::listen, vm::skip) }
                s.feedback?.let { FeedbackView(it); PrimaryButton(t(R.string.next), vm::next) }
            }
        }
    }
}

@Composable
private fun FeedbackView(a: Answered) = Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
    val x = a.exercise
    val expected = if (a.verdict == Verdict.CORRECT || x.kind == ExerciseKind.SPEAK) "" else t(R.string.expected, x.answers.take(2).joinToString(" / ")) + "\n"
    val title = when {
        x.kind == ExerciseKind.SPEAK && a.verdict == Verdict.CORRECT -> R.string.speech_ok
        x.kind == ExerciseKind.SPEAK -> R.string.speech_partial
        a.verdict == Verdict.CORRECT -> R.string.correct
        a.verdict == Verdict.CLOSE -> R.string.close
        else -> R.string.wrong
    }
    val heard = if (x.kind == ExerciseKind.SPEAK) SpeechAnalysis.compare(x.answers.first(), a.given, null).words.filter { it.heard == null }.map { it.expected }.let { if (it.isEmpty()) "" else t(R.string.words_missed, it.joinToString(", ")) } else x.explanation
    Notice(t(title), expected + heard, if (a.verdict == Verdict.CORRECT) Tone.SUCCESS else Tone.WARNING)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExerciseView(x: Exercise, feedback: Answered?, onSubmit: (String) -> Unit, onSpeak: (String) -> Unit, onStop: () -> Unit, listener: Listener, onListen: () -> Unit, onSkip: () -> Unit) {
    val open = feedback == null
    Muted(t(when (x.kind) { ExerciseKind.MCQ -> R.string.do_mcq; ExerciseKind.LISTEN -> R.string.do_listen; ExerciseKind.GAP -> R.string.do_gap; ExerciseKind.FIX -> R.string.do_fix; ExerciseKind.TRANSLATE -> R.string.do_translate; ExerciseKind.ORDER -> R.string.do_order; ExerciseKind.SPEAK -> R.string.do_speak }))
    x.passage?.let { HbhCard { Text(it, style = MaterialTheme.typography.bodyLarge) } }
    if (x.audio != null && x.kind != ExerciseKind.SPEAK) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton(t(R.string.play_audio), { onSpeak(x.audio!!) }); SecondaryButton(t(R.string.stop), onStop)
    }
    if (x.prompt.isNotBlank() && x.kind != ExerciseKind.SPEAK) Text(x.prompt, style = MaterialTheme.typography.titleLarge)
    when (x.kind) {
        ExerciseKind.MCQ, ExerciseKind.LISTEN -> x.options.forEach { o ->
            val state = when { feedback == null -> null; o in x.answers -> true; o == feedback.given -> false; else -> null }
            val f = LocalFeedback.current
            Surface(
                Modifier.fillMaxWidth().selectable(feedback?.given == o, enabled = open, role = Role.RadioButton) { onSubmit(o) }, shape = MaterialTheme.shapes.small,
                color = when (state) { true -> f.success; false -> f.warning; null -> MaterialTheme.colorScheme.surface },
                contentColor = when (state) { true -> f.onSuccess; false -> f.onWarning; null -> MaterialTheme.colorScheme.onSurface },
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) { Text(o + when (state) { true -> "  (" + t(R.string.right_answer) + ")"; false -> "  (" + t(R.string.your_answer) + ")"; null -> "" }, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyLarge) }
        }
        ExerciseKind.GAP, ExerciseKind.FIX, ExerciseKind.TRANSLATE -> {
            var text by remember { mutableStateOf(if (x.kind == ExerciseKind.FIX) x.prompt else "") }
            Field(text, { text = it }, t(R.string.your_answer), english = true, enabled = open)
            if (open) PrimaryButton(t(R.string.check), { onSubmit(text) }, enabled = text.isNotBlank())
        }
        ExerciseKind.ORDER -> {
            val words = remember { Grading.shuffledWords(x) }
            val chosen = remember { mutableStateListOf<Int>() }
            HbhCard { Text(if (chosen.isEmpty()) "..." else chosen.joinToString(" ") { words[it] }, style = MaterialTheme.typography.titleMedium) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { words.forEachIndexed { i, w -> Choice(w, i in chosen, { if (i in chosen) chosen.remove(i) else chosen.add(i) }, open) } }
            if (open) PrimaryButton(t(R.string.check), { onSubmit(chosen.joinToString(" ") { words[it] }) }, enabled = chosen.size == words.size)
        }
        ExerciseKind.SPEAK -> {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(x.prompt, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); SpeakButton(x.prompt, onSpeak) }
            if (open) SpeakBox(listener, onListen, onSubmit)
            if (open) TextButton(onSkip) { Text(t(R.string.skip_speaking)) }
        }
    }
}

/** Bloc micro réutilisé par les leçons, le test et la prononciation. */
@Composable
fun SpeakBox(listener: Listener, onListen: () -> Unit, onHeard: (String) -> Unit) {
    val h by listener.state.collectAsStateWithLifecycle()
    var denied by remember { mutableStateOf(false) }
    val mic = rememberMic { denied = true }
    LaunchedEffect(h) { (h as? Hearing.Heard)?.let { onHeard(it.text) } }
    when (val v = h) {
        is Hearing.Active -> { Notice(t(R.string.listening_now), v.partial, Tone.INFO); SecondaryButton(t(R.string.done_speaking), listener::stop, Modifier.fillMaxWidth()) }
        else -> PrimaryButton(t(R.string.speak_now), { denied = false; mic(onListen) })
    }
    if (denied) Notice(t(R.string.mic_denied), t(R.string.mic_denied_body), Tone.WARNING)
    (h as? Hearing.Problem)?.let { HearingNotice(it.kind) }
}

@Composable
fun HearingNotice(k: HearingProblem) = when (k) {
    HearingProblem.UNAVAILABLE -> Notice(t(R.string.stt_missing), t(R.string.stt_missing_body), Tone.WARNING)
    HearingProblem.PERMISSION -> Notice(t(R.string.mic_denied), t(R.string.mic_denied_body), Tone.WARNING)
    HearingProblem.NETWORK -> Notice(t(R.string.stt_network), t(R.string.stt_network_body), Tone.WARNING)
    HearingProblem.NOTHING_HEARD -> Notice(t(R.string.stt_nothing), t(R.string.stt_nothing_body), Tone.INFO)
    HearingProblem.BUSY, HearingProblem.OTHER -> Notice(t(R.string.stt_other), t(R.string.stt_other_body), Tone.WARNING)
}

@Composable
private fun SessionResult(s: SessionState, onBack: () -> Unit) {
    val passed = s.score >= Analytics.LESSON_PASS
    Text("${(s.score * 100).toInt()} %", style = MaterialTheme.typography.displaySmall)
    Text(t(R.string.result_line, s.answered.count { it.verdict == Verdict.CORRECT }, s.exercises.size), style = MaterialTheme.typography.bodyLarge)
    if (s.exam) Notice(t(R.string.exam_disclaimer_title), t(R.string.exam_disclaimer), Tone.INFO)
    else Notice(t(if (passed) R.string.result_pass else R.string.result_retry), t(if (passed) R.string.result_pass_body else R.string.result_retry_body), if (passed) Tone.SUCCESS else Tone.INFO)
    if (s.exam) s.answered.groupBy { it.exercise.skill }.forEach { (k, l) -> val v = l.count { it.verdict == Verdict.CORRECT }.toDouble() / l.size; Meter(skillName(k), v, percent(v)) }
    val wrong = s.answered.filter { it.verdict != Verdict.CORRECT && it.exercise.kind != ExerciseKind.SPEAK }
    if (wrong.isNotEmpty()) {
        SectionTitle(t(R.string.review_errors))
        wrong.forEach { a -> HbhCard { if (a.exercise.prompt.isNotBlank()) Text(a.exercise.prompt, style = MaterialTheme.typography.bodyMedium); if (a.given.isNotBlank()) Muted(t(R.string.you_said, a.given)); Text(a.exercise.answers.first(), style = MaterialTheme.typography.titleSmall); Muted(a.exercise.explanation) } }
    }
    PrimaryButton(t(R.string.finish), onBack)
}
