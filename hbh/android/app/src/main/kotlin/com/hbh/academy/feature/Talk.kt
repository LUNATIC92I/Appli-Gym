package com.hbh.academy.feature

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hbh.academy.R
import com.hbh.academy.Route
import com.hbh.academy.common.*
import com.hbh.academy.speech.*
import com.hbh.data.*
import com.hbh.design.*
import com.hbh.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import com.hbh.design.R as D

@HiltViewModel
class TalkViewModel @Inject constructor(private val ai: AiRepository, dao: ProductionDao) : ViewModel() {
    private val _status = MutableStateFlow<Outcome<Api.AiStatus>?>(null)
    val status: StateFlow<Outcome<Api.AiStatus>?> = _status
    val history = dao.conversations().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun refresh() = viewModelScope.launch { _status.value = ai.status() }
}

@Composable
fun TalkScreen(lib: Library, l: Learner, go: (String) -> Unit, vm: TalkViewModel = hiltViewModel()) {
    val status by vm.status.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    Screen(t(R.string.tab_talk), null) {
        when (val s = status) {
            is Outcome.Failed -> FailureNotice(s)
            is Outcome.Ok -> if (!s.value.available) Notice(t(R.string.fail_unavailable), t(R.string.fail_unavailable_body), Tone.WARNING) else Muted(t(R.string.ai_left, s.value.remainingToday))
            null -> Unit
        }
        NavRow(t(R.string.tutor), t(R.string.tutor_sub), { go(Route.chat("tutor")) }, D.drawable.ic_talk, t(R.string.online))
        NavRow(t(R.string.interview), t(R.string.interview_sub), { go(Route.INTERVIEW) }, D.drawable.ic_person, t(R.string.offline_ok))
        NavRow(t(R.string.presentation), t(R.string.presentation_sub), { go(Route.PRESENTATION) }, D.drawable.ic_mic, t(R.string.offline_ok))
        SectionTitle(t(R.string.scenarios))
        val groups = lib.scenarios.groupBy { it.category }
        val order = if (l.profile.interests.any { "yber" in it }) listOf("Cybersécurité") + (groups.keys - "Cybersécurité") else groups.keys.toList()
        order.forEach { c -> SectionTitle(c); groups.getValue(c).forEach { s -> NavRow(s.title, s.goal, { go(Route.chat(s.id)) }, trailing = s.level.name) } }
        if (history.isNotEmpty()) { SectionTitle(t(R.string.history)); history.take(10).forEach { h -> NavRow(h.title, date(h.startedAt), { go(Route.conversation(h.id)) }) } }
    }
}

data class Line(val mine: Boolean, val text: String)

data class ChatUi(
    val scenario: Scenario? = null, val title: String = "", val lines: List<Line> = emptyList(), val busy: Boolean = false, val failure: Outcome.Failed? = null,
    val bilingual: Boolean = true, val evaluation: Api.Evaluation? = null, val evaluating: Boolean = false, val voice: Boolean = false, val pending: String? = null,
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    handle: SavedStateHandle, content: ContentRepository, private val ai: AiRepository, private val dao: ProductionDao, private val learning: LearningRepository,
    private val store: LearnerStore, private val clock: Clock, val speaker: Speaker, val listener: Listener,
) : ViewModel() {
    private val ref = handle.get<String>("id")!!
    private val id = UUID.randomUUID().toString()
    private val startedAt = clock.millis()
    private val _ui = MutableStateFlow(ChatUi())
    val ui: StateFlow<ChatUi> = _ui
    val tutor = ref == "tutor"
    private val json = Json { ignoreUnknownKeys = true }

    init {
        viewModelScope.launch {
            val s = if (tutor) null else content.scenarios().first { it.id == ref }
            _ui.update { it.copy(scenario = s, title = s?.title.orEmpty(), lines = listOfNotNull(s?.let { x -> Line(false, x.opening) })) }
        }
    }

    fun voice(on: Boolean) = _ui.update { it.copy(voice = on) }
    fun bilingual(on: Boolean) = _ui.update { it.copy(bilingual = on) }

    /** En cas d'échec réseau, le message reste affiché et peut être renvoyé : rien n'est perdu. */
    fun send(text: String) {
        val clean = text.trim().take(2000)
        if (clean.isEmpty() || _ui.value.busy) return
        _ui.update { it.copy(lines = it.lines + Line(true, clean), busy = true, failure = null, pending = clean) }
        request()
    }

    fun retry() { if (!_ui.value.busy) { _ui.update { it.copy(busy = true, failure = null) }; request() } }

    private fun request() = viewModelScope.launch {
        val l = store.state.filterNotNull().first()
        val messages = _ui.value.lines.map { Api.ChatMessage(it.mine, it.text) }
        val o = if (tutor) ai.tutor(Api.TutorRequest(_ui.value.bilingual, l.profile.level, messages, l.weaknesses.take(5).mapNotNull { w -> l.lessons.firstOrNull { it.id == w.topic }?.title }))
        else ai.reply(Api.ReplyRequest(ref, l.profile.level, l.profile.accent, messages))
        when (o) {
            is Outcome.Failed -> _ui.update { it.copy(busy = false, failure = o) }
            is Outcome.Ok -> {
                val said = _ui.value.pending
                _ui.update { it.copy(lines = it.lines + Line(false, o.value.text), busy = false, pending = null) }
                persist(said, o.value.text)
                if (_ui.value.voice) speaker.say(o.value.text)
            }
        }
    }

    private var stored = false
    private suspend fun persist(mine: String?, reply: String) {
        if (!stored) {
            dao.putConversation(ConversationRow(id, if (tutor) "tutor" else "scenario", ref, _ui.value.title.ifEmpty { "Tutor" }, startedAt))
            _ui.value.scenario?.let { dao.addMessage(MessageRow(conversationId = id, fromLearner = false, text = it.opening, at = startedAt)) }
            stored = true
        }
        mine?.let { dao.addMessage(MessageRow(conversationId = id, fromLearner = true, text = it, at = clock.millis())) }
        dao.addMessage(MessageRow(conversationId = id, fromLearner = false, text = reply, at = clock.millis()))
    }

    fun finish() {
        if (_ui.value.evaluating) return
        speaker.stop()
        _ui.update { it.copy(evaluating = true, failure = null) }
        viewModelScope.launch {
            val l = store.state.filterNotNull().first()
            when (val o = ai.evaluate(Api.ReplyRequest(ref, l.profile.level, l.profile.accent, _ui.value.lines.map { Api.ChatMessage(it.mine, it.text) }))) {
                is Outcome.Failed -> _ui.update { it.copy(evaluating = false, failure = o) }
                is Outcome.Ok -> {
                    val e = o.value
                    dao.putConversation(ConversationRow(id, "scenario", ref, _ui.value.title, startedAt, json.encodeToString(Api.Evaluation.serializer(), e)))
                    learning.record(EventType.CONVERSATION, ref, Skill.SPEAKING, (e.fluency + e.coherence + e.vocabulary + e.grammar) / 400.0, clock.millis() - startedAt, _ui.value.scenario?.category)
                    _ui.update { it.copy(evaluating = false, evaluation = e) }
                }
            }
        }
    }

    fun listen() { viewModelScope.launch { speaker.stop(); listener.start(store.state.filterNotNull().first().profile.accent) } }
    override fun onCleared() { speaker.stop(); listener.reset() }
}

@Composable
fun ChatScreen(onBack: () -> Unit, vm: ChatViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val h by vm.listener.state.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf("") }
    var denied by remember { mutableStateOf(false) }
    val mic = rememberMic { denied = true }
    val list = rememberLazyListState()
    // La transcription est placée dans le champ : l'apprenant peut la relire avant l'envoi.
    LaunchedEffect(h) { (h as? Hearing.Heard)?.let { text = it.text; vm.listener.reset() } }
    LaunchedEffect(ui.lines.size) { if (ui.lines.isNotEmpty()) list.animateScrollToItem(ui.lines.lastIndex) }
    val title = if (vm.tutor) t(R.string.tutor) else ui.title
    ui.evaluation?.let { e -> Screen(title, onBack) { EvaluationView(e); PrimaryButton(t(R.string.finish), onBack) }; return }
    Screen(title, onBack, scroll = false, actions = { IconToggleButton(ui.voice, vm::voice) { Icon(painterResource(D.drawable.ic_listen), t(R.string.voice_replies), tint = if (ui.voice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) } }) {
        LazyColumn(Modifier.weight(1f), list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                if (vm.tutor) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(t(R.string.tutor_intro)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Choice(t(R.string.mode_bilingual), ui.bilingual, { vm.bilingual(true) }); Choice(t(R.string.mode_english), !ui.bilingual, { vm.bilingual(false) }) } }
                ui.scenario?.let { s -> HbhCard { Text(s.goal, style = MaterialTheme.typography.titleSmall); Muted(s.expressions.joinToString("   ")) } }
            }
            items(ui.lines.size) { i ->
                val m = ui.lines[i]
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start) {
                    Surface(Modifier.widthIn(max = 320.dp), shape = MaterialTheme.shapes.medium, color = if (m.mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, contentColor = if (m.mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text(m.text, Modifier.weight(1f, false).padding(12.dp)); if (!m.mine) SpeakButton(m.text) { vm.speaker.say(it) } }
                    }
                }
            }
            if (ui.busy || ui.evaluating) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            ui.failure?.let { f -> item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { FailureNotice(f); if (ui.pending != null) SecondaryButton(t(R.string.retry), vm::retry) } } }
            if (denied) item { Notice(t(R.string.mic_denied), t(R.string.mic_denied_body), Tone.WARNING) }
            (h as? Hearing.Problem)?.let { p -> item { HearingNotice(p.kind) } }
        }
        if (vm.tutor && ui.bilingual && ui.lines.any { !it.mine }) SecondaryButton(t(R.string.french_explanation), { vm.send("Explique ta dernière réponse en français, s'il te plaît.") }, enabled = !ui.busy)
        if (!vm.tutor && ui.lines.count { it.mine } >= 3 && ui.pending == null) SecondaryButton(t(R.string.finish_evaluate), vm::finish, Modifier.fillMaxWidth(), !ui.evaluating && !ui.busy)
        Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f)) { Field(if (h is Hearing.Active) (h as Hearing.Active).partial else text, { text = it }, t(if (h is Hearing.Active) R.string.listening_now else R.string.your_message), english = true) }
            IconButton({ if (h is Hearing.Active) vm.listener.stop() else { denied = false; mic(vm::listen) } }) { Icon(painterResource(if (h is Hearing.Active) D.drawable.ic_stop else D.drawable.ic_mic), t(if (h is Hearing.Active) R.string.done_speaking else R.string.speak_now)) }
            TextButton({ vm.send(text); text = "" }, enabled = text.isNotBlank() && !ui.busy && ui.pending == null) { Text(t(R.string.send)) }
        }
    }
}

@Composable
fun EvaluationView(e: Api.Evaluation) {
    Text(e.summary, style = MaterialTheme.typography.bodyLarge)
    Notice(t(R.string.eval_note_title), t(R.string.eval_note), Tone.INFO)
    HbhCard { listOf(R.string.fluency to e.fluency, R.string.coherence to e.coherence, R.string.vocabulary to e.vocabulary, R.string.grammar to e.grammar).forEach { (k, v) -> Meter(t(k), v / 100.0, "$v / 100") } }
    CorrectionsView(e.corrections)
    listOf(R.string.better_phrasings to e.betterPhrasings, R.string.useful_expressions to e.recommendedExpressions, R.string.your_exercises to e.exercises).forEach { (k, v) -> if (v.isNotEmpty()) { SectionTitle(t(k)); HbhCard { v.forEach { Text(it) } } } }
}

@Composable
fun CorrectionsView(list: List<Api.Correction>) {
    if (list.isEmpty()) return
    SectionTitle(t(R.string.corrections))
    list.forEach { c -> HbhCard { Muted(c.category); Text(c.original, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(c.corrected, style = MaterialTheme.typography.titleSmall); Text(c.explanation, style = MaterialTheme.typography.bodyMedium); if (!c.certain) Muted(t(R.string.uncertain)) } }
}

@HiltViewModel
class ConversationViewModel @Inject constructor(handle: SavedStateHandle, private val dao: ProductionDao, val speaker: Speaker) : ViewModel() {
    private val id = handle.get<String>("id")!!
    val row = flow { emit(dao.conversation(id)) }.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val messages = dao.messages(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun delete(then: () -> Unit) = viewModelScope.launch { dao.deleteConversation(id); then() }
    fun evaluation(r: ConversationRow) = r.evaluationJson?.let { runCatching { Json { ignoreUnknownKeys = true }.decodeFromString<Api.Evaluation>(it) }.getOrNull() }
    override fun onCleared() = speaker.stop()
}

@Composable
fun ConversationScreen(onBack: () -> Unit, vm: ConversationViewModel = hiltViewModel()) {
    val r by vm.row.collectAsStateWithLifecycle()
    val m by vm.messages.collectAsStateWithLifecycle()
    Screen(r?.title.orEmpty(), onBack) {
        SecondaryButton(t(R.string.replay_all), { vm.speaker.play(m.map { Turn(if (it.fromLearner) "B" else "A", it.text) }) }, Modifier.fillMaxWidth())
        SectionTitle(t(R.string.transcript))
        m.forEach { Text((if (it.fromLearner) t(R.string.me) else "HBH") + " : " + it.text) }
        r?.let { vm.evaluation(it) }?.let { EvaluationView(it) }
        TextButton({ vm.delete(onBack) }) { Text(t(R.string.delete), color = MaterialTheme.colorScheme.error) }
    }
}
