package com.hbh.academy.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hbh.academy.R
import com.hbh.academy.common.*
import com.hbh.academy.speech.Listener
import com.hbh.academy.speech.Speaker
import com.hbh.data.*
import com.hbh.design.*
import com.hbh.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

enum class PlacementStage { INTRO, QUESTIONS, WRITING, SPEAKING, DONE }

data class PlacementUi(val stage: PlacementStage = PlacementStage.INTRO, val item: PlacementItem? = null, val done: Int = 0, val total: Int = 25, val sentence: Int = 0, val writing: Outcome<Api.WritingFeedback>? = null)

@HiltViewModel
class PlacementViewModel @Inject constructor(
    private val content: ContentRepository, private val prefs: PreferencesRepository, private val learning: LearningRepository, private val ai: AiRepository,
    private val clock: Clock, val speaker: Speaker, val listener: Listener,
) : ViewModel() {
    private var test: PlacementTest? = null
    private var sample: String? = null
    private val spoken = mutableListOf<Double>()
    private val started = clock.millis()
    val sentences = listOf("I live in a small house near the station.", "I have worked here for five years, and I enjoy it.", "Had we been told earlier, we would have changed the schedule.")
    private val _ui = MutableStateFlow(PlacementUi())
    val ui: StateFlow<PlacementUi> = _ui
    val report = prefs.profile.map { it.placement }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun begin() = viewModelScope.launch { test = PlacementTest(content.placement()); advance() }

    private fun advance() {
        val t = test ?: return
        val n = t.next()
        speaker.stop()
        _ui.update { if (n == null) it.copy(stage = PlacementStage.WRITING, item = null, done = t.done) else it.copy(stage = PlacementStage.QUESTIONS, item = n, done = t.done, total = t.total) }
    }

    fun answer(a: String) { val i = _ui.value.item ?: return; test?.answer(i, a in i.exercise.answers); advance() }
    fun writing(text: String?) { sample = text?.trim()?.ifBlank { null }; _ui.update { it.copy(stage = PlacementStage.SPEAKING) } }

    fun heard(text: String?) {
        val k = _ui.value.sentence
        if (text != null) spoken += SpeechAnalysis.compare(sentences[k], text, null).recognition
        listener.reset()
        if (text == null || k == sentences.lastIndex) finish() else _ui.update { it.copy(sentence = k + 1) }
    }

    private fun finish() = viewModelScope.launch {
        val r = test?.report(sample, spoken.takeIf { it.isNotEmpty() }?.average(), clock.millis()) ?: return@launch
        prefs.saveProfile(prefs.profile.first().copy(placement = r, updatedAt = clock.millis()))
        learning.record(EventType.PLACEMENT, r.level.name, null, null, clock.millis() - started)
        _ui.update { it.copy(stage = PlacementStage.DONE) }
        sample?.let { s -> val f = ai.writing(Api.WritingRequest(s, "Placement test", "Neutral", r.level)); _ui.update { it.copy(writing = f) } }
    }

    fun listen() { viewModelScope.launch { listener.start(prefs.profile.first().accent) } }
    override fun onCleared() { speaker.stop(); listener.reset() }
}

@Composable
fun PlacementScreen(onDone: () -> Unit, onBack: () -> Unit, vm: PlacementViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val report by vm.report.collectAsStateWithLifecycle()
    Screen(t(R.string.placement), if (ui.stage == PlacementStage.DONE) null else onBack) {
        when (ui.stage) {
            PlacementStage.INTRO -> {
                Text(t(R.string.placement_intro), style = MaterialTheme.typography.bodyLarge)
                HbhCard { listOf(R.string.placement_p1, R.string.placement_p2, R.string.placement_p3).forEach { Text(t(it), style = MaterialTheme.typography.bodyMedium) } }
                PrimaryButton(t(R.string.start), vm::begin)
            }
            PlacementStage.QUESTIONS -> ui.item?.let { i ->
                Meter(skillName(i.exercise.skill), ui.done.toDouble() / ui.total, "${ui.done + 1} / ${ui.total}")
                key(i.exercise.id) { ExerciseView(i.exercise, null, vm::answer, { vm.speaker.say(it) }, vm.speaker::stop, vm.listener, vm::listen, {}) }
            }
            PlacementStage.WRITING -> {
                var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
                Text(t(R.string.placement_writing), style = MaterialTheme.typography.bodyLarge)
                Field(text, { text = it }, t(R.string.your_text), 8, english = true)
                Muted(t(R.string.word_count, text.split(Regex("\\s+")).count { it.isNotBlank() }))
                PrimaryButton(t(R.string.next), { vm.writing(text) }, enabled = text.isNotBlank())
                TextButton({ vm.writing(null) }) { Text(t(R.string.skip_step)) }
            }
            PlacementStage.SPEAKING -> {
                Text(t(R.string.placement_speaking), style = MaterialTheme.typography.bodyLarge)
                HbhCard { Text(vm.sentences[ui.sentence], style = MaterialTheme.typography.titleLarge) }
                key(ui.sentence) { SpeakBox(vm.listener, vm::listen, vm::heard) }
                TextButton({ vm.heard(null) }) { Text(t(R.string.skip_step)) }
            }
            PlacementStage.DONE -> { report?.let { PlacementReportView(it) }; (ui.writing as? Outcome.Ok)?.let { WritingFeedbackView(it.value) }; PrimaryButton(t(R.string.see_programme), onDone) }
        }
    }
}

@Composable
fun PlacementReportView(r: PlacementReport) {
    Muted(t(R.string.estimated_level))
    Text(levelName(r.level), style = MaterialTheme.typography.displaySmall)
    Notice(t(R.string.estimate_title), t(R.string.estimate_body), Tone.INFO)
    HbhCard { r.estimates.forEach { Meter(skillName(it.skill), it.score / 6, it.level.name) } }
    if (r.strengths.isNotEmpty()) { SectionTitle(t(R.string.strengths)); Text(r.strengths.map { skillName(it) }.joinToString(", ")) }
    SectionTitle(t(R.string.priorities)); Text(r.priorities.map { skillName(it) }.joinToString(", "))
    HbhCard {
        Text(t(R.string.sk_writing), style = MaterialTheme.typography.titleSmall); Muted(t(if (r.writingSample == null) R.string.writing_none else R.string.writing_saved))
        Text(t(R.string.sk_speaking), style = MaterialTheme.typography.titleSmall); Muted(r.speakingMatch?.let { t(R.string.speaking_match, (it * 100).toInt()) } ?: t(R.string.speaking_none))
    }
}
