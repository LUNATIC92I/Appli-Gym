package com.alquran.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.alquran.app.R
import com.alquran.data.ContentRepository
import com.alquran.data.Downloads
import com.alquran.data.SettingsRepository
import com.alquran.data.TafsirRepository
import com.alquran.data.TafsirResult
import com.alquran.data.Transfer
import com.alquran.data.TransferState
import com.alquran.design.ArabicText
import com.alquran.design.PaperCard
import com.alquran.design.QuranText
import com.alquran.design.ReadingText
import com.alquran.domain.Integrity
import com.alquran.domain.Source
import com.alquran.domain.Surah
import com.alquran.domain.Topic
import com.alquran.domain.Verse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class TafsirState(val src: String, val verse: Verse, val surah: Surah, val source: Source?, val result: TafsirResult?, val topics: List<Topic>, val downloaded: Int = 0, val transfer: Transfer = Transfer(TransferState.NONE))

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class TafsirViewModel @Inject constructor(saved: SavedStateHandle, private val content: ContentRepository, private val repo: TafsirRepository, private val settings: SettingsRepository, private val downloads: Downloads) : ViewModel() {
    val ayah = MutableStateFlow(saved.toRoute<TafsirRoute>().ayah); val source = MutableStateFlow("mokhtasar"); private val retry = MutableStateFlow(0)
    val state = combine(ayah, source, retry) { a, s, _ -> a to s }.flatMapLatest { (a, src) ->
        flow {
            val (s, _) = content.ref(a); val v = content.verses(a, a, settings.get().translation).first(); val meta = content.sources().firstOrNull { it.id == src }
            val base = TafsirState(src, v, s, meta, null, content.topicsForAyah(a))
            emit(base)
            if (src == TOPICS) return@flow
            val r = repo.get(src, a, s.firstAyah)
            if (src !in TafsirRepository.REMOTE) emit(base.copy(result = r))
            else combine(repo.downloaded(src, s.firstAyah, s.lastAyah), downloads.tafsirState(src, s.id)) { n, tr -> base.copy(result = r, downloaded = n, transfer = tr) }.collect { emit(it) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun move(d: Int) { ayah.value = (ayah.value + d).coerceIn(1, Integrity.AYAH_COUNT) }
    fun retry() { retry.value++ }
    fun download() { state.value?.let { downloads.tafsir(source.value, it.surah.id) } }
    companion object { const val TOPICS = "topics" }
}

@Composable
fun TafsirScreen(go: (Any) -> Unit, back: () -> Unit, vm: TafsirViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val src by vm.source.collectAsStateWithLifecycle(); val st = state
    Page(st?.let { t(R.string.surah_verse, it.surah.label(), it.verse.ayah.number) } ?: "", back, actions = {
        IcButton(R.drawable.ic_skip_previous, t(R.string.previous_verse), { vm.move(-1) }, enabled = (st?.verse?.ayah?.id ?: 1) > 1); IcButton(R.drawable.ic_skip_next, t(R.string.next_verse), { vm.move(1) }, enabled = (st?.verse?.ayah?.id ?: 1) < Integrity.AYAH_COUNT)
    }) { p ->
        if (st == null) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p) {
            // Les ouvrages restent accessibles pendant la lecture d'un long commentaire.
            stickyHeader {
                Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    listOf("mokhtasar" to R.string.src_mokhtasar, "saadi" to R.string.src_saadi, "ibn_kathir" to R.string.src_ibn_kathir, "tabari" to R.string.src_tabari, "qurtubi" to R.string.src_qurtubi, "wahidi" to R.string.src_wahidi, "gharib" to R.string.src_gharib, TafsirViewModel.TOPICS to R.string.src_topics)
                        .forEach { (id, label) -> FilterChip(src == id, { vm.source.value = id }, { Text(t(label)) }) }
                }
            }
            item { PaperCard(Modifier.fillMaxWidth(), onClick = { go(ReaderRoute(st.surah.id, st.verse.ayah.number)) }) { QuranText(st.verse.ayah.body, 26, Modifier.fillMaxWidth(), align = TextAlign.Center); Gap(6.dp); ReadingText(st.verse.translation, notes = true) } }
            // Tant que l'ouvrage choisi n'est pas chargé, rien du précédent n'est montré sous son nom.
            if (st.src != src) item { Loading() }
            else if (src == TafsirViewModel.TOPICS) {
                item { Meta(t(R.string.topics_note)) }
                if (st.topics.isEmpty()) item { Empty(t(R.string.no_topics), t(R.string.browse_topics)) { go(TopicsRoute("wonder")) } }
                items(st.topics, key = { it.id }) { x -> NavRow(loc(x.titleFr, x.titleAr), icon = R.drawable.ic_lightbulb, onClick = { go(TopicRoute(x.id)) }) }
            } else {
                item { TafsirBody(st, src, vm) }
                st.source?.let { s -> item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant); Gap(8.dp); Meta(t(R.string.source_line, loc(s.titleFr, s.titleAr), s.author)); if (s.version.isNotEmpty()) Meta(t(R.string.version_line, s.version)); Meta(t(R.string.tafsir_disclaimer), Modifier.padding(top = 6.dp)) } }
            }
        }
    }
}

@Composable
private fun TafsirBody(st: TafsirState, src: String, vm: TafsirViewModel) {
    val arabic = src != "mokhtasar"
    @Composable fun body(text: String) = SelectionContainer { if (arabic) ArabicText(text, Modifier.fillMaxWidth(), 21) else ReadingText(text, Modifier.fillMaxWidth()) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (arabic && !com.alquran.design.LocalArabicUi.current) Meta(t(R.string.arabic_only), color = MaterialTheme.colorScheme.secondary)
        when (val r = st.result) {
            null -> Loading()
            is TafsirResult.Text -> body(r.text)
            is TafsirResult.Grouped -> { Meta(t(R.string.tafsir_grouped, r.ayah - st.surah.firstAyah + 1), color = MaterialTheme.colorScheme.secondary); body(r.text) }
            TafsirResult.None -> Empty(t(if (src == "wahidi") R.string.no_asbab else R.string.no_tafsir), t(R.string.read_mokhtasar).takeIf { src != "mokhtasar" }) { vm.source.value = "mokhtasar" }
            TafsirResult.Offline -> Empty(t(R.string.tafsir_offline), t(R.string.retry), vm::retry)
            TafsirResult.Altered -> Empty(t(R.string.tafsir_altered), t(R.string.retry), vm::retry)
        }
        if (src in TafsirRepository.REMOTE) {
            val busy = st.transfer.state == TransferState.RUNNING || st.transfer.state == TransferState.WAITING
            PaperCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer) {
                if (st.downloaded >= st.surah.ayahCount) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Ic(R.drawable.ic_verified, tint = MaterialTheme.colorScheme.primary); Text(t(R.string.tafsir_downloaded)) }
                else { Text(t(R.string.tafsir_download_text, st.surah.label())); Gap(8.dp); OutlinedButton(vm::download, enabled = !busy) { Text(t(if (busy) R.string.waiting else R.string.download)) }; if (st.transfer.state == TransferState.FAILED) Meta(t(R.string.download_failed), color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
