package com.hbh.academy.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hbh.academy.R
import com.hbh.academy.Route
import com.hbh.academy.common.*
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

data class WritingUi(val busy: Boolean = false, val feedback: Api.WritingFeedback? = null, val failure: Outcome.Failed? = null, val saved: Boolean = false)

@HiltViewModel
class WritingViewModel @Inject constructor(private val ai: AiRepository, private val dao: ProductionDao, private val learning: LearningRepository, private val store: LearnerStore, private val clock: Clock) : ViewModel() {
    private val _ui = MutableStateFlow(WritingUi())
    val ui: StateFlow<WritingUi> = _ui
    val history = dao.writings().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private var opened = clock.millis()
    private var draftId = UUID.randomUUID().toString()

    /** Le texte est enregistré avant l'envoi : un échec du service ne le fait jamais perdre. */
    fun correct(text: String, type: String, tone: String) {
        if (_ui.value.busy) return
        _ui.value = WritingUi(busy = true)
        viewModelScope.launch {
            val row = WritingRow(draftId, type, tone, text, null, clock.millis())
            dao.putWriting(row)
            val level = store.state.filterNotNull().first().profile.level
            when (val o = ai.writing(Api.WritingRequest(text, type, tone, level))) {
                is Outcome.Failed -> _ui.value = WritingUi(failure = o, saved = true)
                is Outcome.Ok -> {
                    val f = o.value
                    dao.putWriting(row.copy(feedbackJson = Json.encodeToString(Api.WritingFeedback.serializer(), f)))
                    learning.record(EventType.WRITING, type, Skill.WRITING, (f.grammar + f.vocabulary + f.structure + f.clarity + f.tone) / 500.0, clock.millis() - opened)
                    _ui.value = WritingUi(feedback = f, saved = true)
                    draftId = UUID.randomUUID().toString(); opened = clock.millis()
                }
            }
        }
    }
}

@Composable
fun WritingScreen(lib: Library, go: (String) -> Unit, onBack: () -> Unit, vm: WritingViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val tones = listOf("Formal", "Neutral", "Diplomatic", "Executive", "Technical", "Concise")
    var type by rememberSaveable { mutableStateOf(lib.templates.first().title) }
    var tone by rememberSaveable { mutableStateOf("Formal") }
    var text by rememberSaveable { mutableStateOf("") }
    Screen(t(R.string.sk_writing), onBack) {
        ChoiceGroup(t(R.string.document_type), lib.templates.map { it.title }, listOf(type)) { type = it.first() }
        ChoiceGroup(t(R.string.tone), tones, listOf(tone)) { tone = it.first() }
        SecondaryButton(t(R.string.use_template), { text = lib.templates.first { it.title == type }.body }, enabled = text.isBlank())
        Field(text, { text = it.take(6000) }, t(R.string.your_text), 10, english = true)
        Muted(t(R.string.word_count, text.split(Regex("\\s+")).count { it.isNotBlank() }))
        PrimaryButton(t(R.string.ask_correction), { vm.correct(text, type, tone) }, enabled = text.length >= 20 && !ui.busy)
        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        ui.failure?.let { FailureNotice(it); Muted(t(R.string.draft_saved)) }
        ui.feedback?.let { WritingFeedbackView(it) }
        NavRow(t(R.string.templates), t(R.string.templates_sub), { go(Route.TEMPLATES) })
        if (history.isNotEmpty()) { SectionTitle(t(R.string.history)); history.take(10).forEach { w -> NavRow(w.documentType, w.text.take(80), { text = w.text; type = w.documentType }, trailing = date(w.at)) } }
    }
}

@Composable
fun WritingFeedbackView(f: Api.WritingFeedback) {
    SectionTitle(t(R.string.corrected_version)); HbhCard { Text(f.correctedText, style = MaterialTheme.typography.bodyLarge) }
    Text(f.summary)
    HbhCard { listOf(R.string.grammar to f.grammar, R.string.vocabulary to f.vocabulary, R.string.structure to f.structure, R.string.clarity to f.clarity, R.string.tone to f.tone).forEach { (k, v) -> Meter(t(k), v / 100.0, "$v / 100") } }
    CorrectionsView(f.corrections)
    Muted(t(R.string.eval_note))
}
