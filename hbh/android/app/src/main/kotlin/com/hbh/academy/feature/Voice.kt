package com.hbh.academy.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hbh.academy.R
import com.hbh.academy.common.*
import com.hbh.academy.speech.*
import com.hbh.data.LearningRepository
import com.hbh.data.PreferencesRepository
import com.hbh.design.*
import com.hbh.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class VoiceViewModel @Inject constructor(private val learning: LearningRepository, private val prefs: PreferencesRepository, val speaker: Speaker, val listener: Listener, val recorder: Recorder) : ViewModel() {
    fun listen() { viewModelScope.launch { speaker.stop(); recorder.reset(); listener.start(prefs.profile.first().accent) } }
    fun record() { speaker.stop(); listener.reset(); recorder.start() }
    fun save(type: EventType, ref: String, score: Double?, ms: Long) { viewModelScope.launch { learning.record(type, ref, Skill.SPEAKING, score, ms) } }
    override fun onCleared() { speaker.stop(); listener.reset(); recorder.reset() }
}

@Composable
fun PronunciationScreen(l: Learner, onBack: () -> Unit, vm: VoiceViewModel = hiltViewModel()) {
    val pool = remember(l.profile.level) { l.lessons.filter { it.level == l.profile.level }.flatMap { x -> x.exercises.filter { it.kind == ExerciseKind.SPEAK }.map { x to it.prompt } } }
    var i by rememberSaveable { mutableIntStateOf((l.today.toEpochDay() % pool.size).toInt()) }
    var result by remember { mutableStateOf<SpeechFeedback?>(null) }
    val h by vm.listener.state.collectAsStateWithLifecycle()
    val (lesson, sentence) = pool[i % pool.size]
    Screen(t(R.string.pronunciation), onBack) {
        HbhCard {
            Row(verticalAlignment = Alignment.CenterVertically) { Text(sentence, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall); SpeakButton(sentence) { vm.speaker.say(it) } }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SecondaryButton(t(R.string.slowly), { vm.speaker.say(sentence, rate = 0.6f) }); SecondaryButton("GB", { vm.speaker.say(sentence, "GB") }); SecondaryButton("US", { vm.speaker.say(sentence, "US") }) }
            Muted(lesson.pronunciation)
        }
        SectionTitle(t(R.string.step_record)); RecorderBox(vm.recorder, vm::record)
        SectionTitle(t(R.string.step_check))
        key(sentence) {
            SpeakBox(vm.listener, { result = null; vm.listen() }) { heard ->
                val ms = (h as? Hearing.Heard)?.speechMs
                val f = SpeechAnalysis.compare(sentence, heard, ms)
                result = f
                vm.save(EventType.PRONUNCIATION, lesson.id, f.recognition, ms ?: 0)
                vm.listener.reset()
            }
        }
        result?.let { f ->
            HbhCard {
                Meter(t(R.string.recognised_words), f.recognition, percent(f.recognition))
                f.words.filter { it.heard == null }.map { it.expected }.let { if (it.isNotEmpty()) Text(t(R.string.words_missed, it.joinToString(", "))) }
                f.wordsPerMinute?.let { Text(t(R.string.pace_wpm, it)) }
                HorizontalDivider()
                Text(t(R.string.pron_accuracy), style = MaterialTheme.typography.titleSmall); Muted(t(R.string.pron_accuracy_na))
            }
        }
        SecondaryButton(t(R.string.another_sentence), { vm.listener.reset(); vm.recorder.reset(); result = null; i = (i + 1) % pool.size }, Modifier.fillMaxWidth())
        SectionTitle(t(R.string.word_coach))
        l.words.filter { it.level == l.profile.level }.take(12).forEach { w -> HbhCard { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(w.word, style = MaterialTheme.typography.titleSmall); Muted(w.ipa + "   " + stressHint(w.ipa)) }; SpeakButton(w.word) { vm.speaker.say(it) } } } }
    }
}

/** Nombre de syllabes et place de l'accent, déduits de la transcription phonétique. */
@Composable
fun stressHint(ipa: String): String {
    val n = Ipa.syllables(ipa)
    val s = Ipa.stressed(ipa)
    return if (n <= 1 || s == null) t(R.string.syllables, n) else t(R.string.syllables_stress, n, s)
}

object Ipa {
    private val nucleus = Regex("(aɪə|aʊə|eɪ|aɪ|ɔɪ|əʊ|oʊ|aʊ|ɪə|eə|ʊə|uə|iə|iː|ɑː|ɔː|uː|ɜː|juː|[ɪeæʌɒʊəiuɑɔɜɒ]̃?|(?<=[tdbpkɡszfvʃ])l(?=[^a-zɪeæʌɒʊəiuɑɔɜ]|$)|(?<=[tdszʃʒ])n(?=[^a-zɪeæʌɒʊəiuɑɔɜ]|$))")
    fun syllables(ipa: String) = nucleus.findAll(ipa.trim('/')).count().coerceAtLeast(1)
    fun stressed(ipa: String): Int? = ipa.trim('/').indexOf('ˈ').takeIf { it >= 0 }?.let { p -> nucleus.findAll(ipa.trim('/').substring(0, p)).count() + 1 }
}

@Composable
fun RecorderBox(recorder: Recorder, onRecord: () -> Unit) {
    val r by recorder.state.collectAsStateWithLifecycle()
    var denied by remember { mutableStateOf(false) }
    val mic = rememberMic { denied = true }
    when (val s = r) {
        is Recording.Running -> { Notice(t(R.string.recording, "%d:%02d".format(s.elapsedMs / 60000, s.elapsedMs / 1000 % 60)), null, Tone.INFO); PrimaryButton(t(R.string.stop), recorder::stop) }
        else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton(t(if (s is Recording.Done) R.string.record_again else R.string.record), { denied = false; mic(onRecord) }, Modifier.weight(1f))
            if (s is Recording.Done) SecondaryButton(t(if (s.playing) R.string.stop else R.string.play_mine), recorder::togglePlay, Modifier.weight(1f))
        }
    }
    if (denied) Notice(t(R.string.mic_denied), t(R.string.mic_denied_body), Tone.WARNING)
    if (r is Recording.Failed) Notice(t(R.string.audio_failed), t(R.string.audio_failed_body), Tone.WARNING)
}

@Composable
fun InterviewScreen(lib: Library, onBack: () -> Unit, vm: VoiceViewModel = hiltViewModel()) {
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var i by rememberSaveable { mutableIntStateOf(0) }
    var notes by rememberSaveable { mutableStateOf("") }
    val checks = remember(type, i) { mutableStateListOf<Int>() }
    val r by vm.recorder.state.collectAsStateWithLifecycle()
    val leave = { if (type == null) onBack() else { vm.recorder.reset(); type = null; i = 0 } }
    androidx.activity.compose.BackHandler(onBack = leave)
    Screen(t(R.string.interview), leave) {
        val list = lib.interviews.filter { it.type == type }
        if (type == null) {
            Text(t(R.string.interview_intro))
            lib.interviews.groupBy { it.type }.forEach { (k, v) -> NavRow(k, t(R.string.n_questions, v.size), { type = k }) }
            return@Screen
        }
        val q = list.getOrNull(i)
        if (q == null) { Notice(t(R.string.interview_done), t(R.string.interview_done_body), Tone.SUCCESS); PrimaryButton(t(R.string.finish), onBack); return@Screen }
        key(q.question) {
            Meter(t(R.string.question_n, i + 1, list.size), i.toDouble() / list.size, "")
            Row(verticalAlignment = Alignment.CenterVertically) { Text(q.question, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall); SpeakButton(q.question) { vm.speaker.say(it) } }
            RecorderBox(vm.recorder, vm::record)
            Field(notes, { notes = it }, t(R.string.notes), 3, english = true)
            (r as? Recording.Done)?.let { TakeSummary(it.take, null) }
            SectionTitle(t(R.string.self_check))
            listOf(R.string.check_answered, R.string.check_example, R.string.check_own_words, R.string.check_length).forEachIndexed { k, s -> Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(k in checks, { if (it) checks.add(k) else checks.remove(k) }); Text(t(s)) } }
            Notice(q.looksFor, q.advice, Tone.INFO)
            PrimaryButton(t(R.string.next), { (r as? Recording.Done)?.let { vm.save(EventType.PRONUNCIATION, "interview", null, it.take.durationMs) }; vm.recorder.reset(); notes = ""; i++ })
        }
    }
}

@Composable
private fun TakeSummary(take: Take, words: Int?) = HbhCard {
    Text(t(R.string.take_length, "%d:%02d".format(take.durationMs / 60000, take.durationMs / 1000 % 60))); Text(t(R.string.take_pauses, take.pauses, take.silenceMs / 1000))
    words?.let { SpeechAnalysis.pace(it, take.durationMs) }?.let { w -> Text(t(R.string.pace_wpm, w)); Muted(t(when (SpeechAnalysis.paceOf(w)) { Pace.SLOW -> R.string.pace_slow; Pace.COMFORTABLE -> R.string.pace_good; Pace.FAST -> R.string.pace_fast })) }
}

@Composable
fun PresentationScreen(onBack: () -> Unit, vm: VoiceViewModel = hiltViewModel()) {
    val scenarios = androidx.compose.ui.res.stringArrayResource(R.array.presentations).toList()
    var scenario by rememberSaveable { mutableStateOf(scenarios.first()) }
    var script by rememberSaveable { mutableStateOf("") }
    val r by vm.recorder.state.collectAsStateWithLifecycle()
    var saved by remember { mutableStateOf<Recording.Done?>(null) }
    val words = script.split(Regex("\\s+")).count { it.isNotBlank() }
    val done = r as? Recording.Done
    // Un essai de moins de vingt secondes n'est pas compté comme une présentation.
    LaunchedEffect(done?.take) { if (done != null && saved?.take != done.take && done.take.durationMs >= 20_000) { saved = done; vm.save(EventType.PRESENTATION, scenario, null, done.take.durationMs) } }
    Screen(t(R.string.presentation), onBack) {
        ChoiceGroup(t(R.string.pres_context), scenarios, listOf(scenario)) { scenario = it.first() }
        SectionTitle(t(R.string.pres_plan)); Text(t(R.string.pres_plan_body))
        Field(script, { script = it }, t(R.string.pres_script), 6, english = true); Muted(t(R.string.word_count, words))
        RecorderBox(vm.recorder, vm::record)
        done?.let { TakeSummary(it.take, words.takeIf { n -> n >= 20 }); val f = SpeechAnalysis.fillerCount(script); if (f > 0) Muted(t(R.string.fillers, f)); Muted(t(R.string.pace_note)) }
    }
}
