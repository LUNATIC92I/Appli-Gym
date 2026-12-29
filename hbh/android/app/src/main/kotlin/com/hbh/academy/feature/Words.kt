package com.hbh.academy.feature

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hbh.academy.R
import com.hbh.academy.Route
import com.hbh.academy.common.*
import com.hbh.data.LearningRepository
import com.hbh.design.*
import com.hbh.domain.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class ReviewUi(val queue: List<VocabularyItem>? = null, val index: Int = 0, val revealed: Boolean = false, val known: Int = 0) { val current get() = queue?.getOrNull(index) }

@HiltViewModel
class WordsViewModel @Inject constructor(private val learning: LearningRepository, private val store: LearnerStore, private val clock: Clock) : ViewModel() {
    private val _ui = MutableStateFlow(ReviewUi())
    val ui: StateFlow<ReviewUi> = _ui
    private var shown = clock.millis()

    fun start(only: List<VocabularyItem>? = null) = viewModelScope.launch {
        val l = store.state.filterNotNull().first()
        _ui.value = ReviewUi(only ?: learning.queue(l.words, l.cards, l.events, l.profile.level, l.profile.newWordsPerDay, l.startOfDay()))
        shown = clock.millis()
    }

    fun reveal() = _ui.update { it.copy(revealed = true) }

    fun grade(r: Recall) {
        val w = _ui.value.current ?: return
        val spent = clock.millis() - shown
        shown = clock.millis()
        viewModelScope.launch { learning.review(w.id, r, spent) }
        // Un mot oublié revient en fin de séance.
        _ui.update { it.copy(queue = if (r == Recall.AGAIN) it.queue!! + w else it.queue, index = it.index + 1, revealed = false, known = it.known + if (r == Recall.AGAIN) 0 else 1) }
    }

    fun toggleSaved(id: String, on: Boolean) = viewModelScope.launch { learning.setSaved(id, "Favoris", on) }
}

@Composable
fun WordsScreen(l: Learner, go: (String) -> Unit, onBack: () -> Unit) {
    var domain by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val savedOnly = domain == SAVED
    val saved = remember(l.saved) { l.saved.map { it.wordId }.toSet() }
    val forgotten = remember(l.cards) { l.words.filter { (l.cards[it.id]?.lapses ?: 0) > 0 && l.cards[it.id]?.retained == false } }
    Screen(t(R.string.vocabulary), onBack, scroll = false) {
        val list = l.words.filter { w -> (domain == null || (savedOnly && w.id in saved) || w.domain == domain) && (query.isBlank() || w.word.contains(query, true) || w.fr.contains(query, true)) }
        androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HbhCard { Meter(t(R.string.words_retained), l.retained.toDouble() / l.words.size, "${l.retained} / ${l.words.size}"); Muted(t(R.string.words_status, l.dueCount, l.cards.size)) }
                    PrimaryButton(t(R.string.review_now), { go(Route.review("today")) })
                    if (forgotten.isNotEmpty()) SecondaryButton(t(R.string.review_forgotten, forgotten.size), { go(Route.review("forgotten")) }, Modifier.fillMaxWidth())
                    Field(query, { query = it }, t(R.string.search_word))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Choice(t(R.string.all), domain == null, { domain = null }); Choice(t(R.string.my_words), savedOnly, { domain = SAVED })
                        l.words.map { it.domain }.distinct().forEach { d -> Choice(d, domain == d, { domain = d }) }
                    }
                    if (list.isEmpty()) Notice(t(R.string.no_words), t(if (savedOnly) R.string.no_saved_words else R.string.no_result), Tone.INFO)
                }
            }
            items(list.size, { list[it].id }) { i -> val w = list[i]; NavRow(w.word, w.fr, { go(Route.word(w.id)) }, trailing = w.level.name) }
        }
    }
}

private const val SAVED = "\u0000saved"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordScreen(w: VocabularyItem, l: Learner, onBack: () -> Unit, say: (String) -> Unit, vm: WordsViewModel = hiltViewModel()) {
    val saved = l.saved.any { it.wordId == w.id }
    Screen(w.word, onBack, actions = { IconToggleButton(saved, { vm.toggleSaved(w.id, it) }) { Icon(painterResource(com.hbh.design.R.drawable.ic_save), t(if (saved) R.string.unsave else R.string.save), tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(w.fr, style = MaterialTheme.typography.headlineSmall); Text(w.ipa, style = MaterialTheme.typography.bodyLarge) }; SpeakButton(w.word, say) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Tag(w.level.name, true); Tag(w.domain); if (w.register.isNotBlank()) Tag(w.register) }
        if (w.definition.isNotBlank()) { SectionTitle(t(R.string.definition)); Text(w.definition, style = MaterialTheme.typography.bodyLarge) }
        if (w.example.isNotBlank()) { SectionTitle(t(R.string.examples)); HbhCard { Bilingual(w.example, w.exampleFr, say) } }
        listOf(R.string.collocations to w.collocations, R.string.synonyms to w.synonyms, R.string.antonyms to w.antonyms).forEach { (k, v) -> if (v.isNotEmpty()) { SectionTitle(t(k)); Text(v.joinToString(", "), style = MaterialTheme.typography.bodyLarge) } }
        l.cards[w.id]?.let { c -> Muted(t(R.string.card_status, c.repetitions, c.intervalDays)) }
    }
}

@Composable
fun ReviewScreen(mode: String, l: Learner, onBack: () -> Unit, say: (String) -> Unit, vm: WordsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(mode) { if (ui.queue == null) vm.start(if (mode == "forgotten") l.words.filter { (l.cards[it.id]?.lapses ?: 0) > 0 && l.cards[it.id]?.retained == false } else null) }
    Screen(t(R.string.review), onBack) {
        val q = ui.queue
        val w = ui.current
        when {
            q == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            q.isEmpty() -> Notice(t(R.string.nothing_due), t(R.string.nothing_due_body), Tone.SUCCESS)
            w == null -> { Notice(t(R.string.review_done), t(R.string.review_done_body, ui.known), Tone.SUCCESS); PrimaryButton(t(R.string.finish), onBack) }
            else -> {
                Meter(t(R.string.card_n, ui.index + 1, q.size), ui.index.toDouble() / q.size, "")
                // Deux sens de rappel : reconnaître le mot anglais, puis le produire depuis le français.
                val produce = (l.cards[w.id]?.repetitions ?: 0) % 2 == 1
                HbhCard {
                    Spacer(Modifier.height(12.dp))
                    Muted(t(if (produce) R.string.say_in_english else R.string.what_means))
                    Text(if (produce) w.fr else w.word, style = MaterialTheme.typography.headlineMedium)
                    if (!produce) Row(verticalAlignment = Alignment.CenterVertically) { Text(w.ipa); SpeakButton(w.word, say) }
                    if (ui.revealed) {
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) { Text(if (produce) w.word else w.fr, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall); if (produce) SpeakButton(w.word, say) }
                        if (w.definition.isNotBlank()) Text(w.definition)
                        if (w.example.isNotBlank()) Bilingual(w.example, w.exampleFr, say)
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (!ui.revealed) PrimaryButton(t(R.string.show_answer), vm::reveal)
                else {
                    Muted(t(R.string.how_recalled))
                    listOf(listOf(Recall.AGAIN to R.string.recall_again, Recall.HARD to R.string.recall_hard), listOf(Recall.GOOD to R.string.recall_good, Recall.EASY to R.string.recall_easy)).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { (r, s) -> SecondaryButton(t(s), { vm.grade(r) }, Modifier.weight(1f)) } }
                    }
                }
            }
        }
    }
}
