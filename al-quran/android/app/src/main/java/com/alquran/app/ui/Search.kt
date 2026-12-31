package com.alquran.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.alquran.app.R
import com.alquran.data.ContentRepository
import com.alquran.data.SearchResults
import com.alquran.data.SettingsRepository
import com.alquran.design.ArabicText
import com.alquran.design.LocalArabicUi
import com.alquran.design.QuranText
import com.alquran.design.ReadingText
import com.alquran.design.SectionTitle
import com.alquran.domain.Surah
import com.alquran.domain.Verse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class SearchUi(val query: String, val results: SearchResults, val surahs: List<Surah>)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModel @Inject constructor(private val saved: SavedStateHandle, content: ContentRepository, settings: SettingsRepository) : ViewModel() {
    val query = saved.getStateFlow("q", "")
    val state = query.mapLatest { q -> if (q.isBlank()) null else { delay(200); SearchUi(q, content.search(q.trim(), settings.get().translation), content.surahs()) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun type(q: String) { saved["q"] = q }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(go: (Any) -> Unit, back: () -> Unit, vm: SearchViewModel = hiltViewModel()) {
    val q by vm.query.collectAsStateWithLifecycle(); val state by vm.state.collectAsStateWithLifecycle(); val focus = remember { FocusRequester() }; val ar = LocalArabicUi.current
    LaunchedEffect(Unit) { if (q.isEmpty()) focus.requestFocus() }
    Page(t(R.string.search), back) { p ->
        ListPage(p, gap = 0.dp) {
            item { OutlinedTextField(q, vm::type, Modifier.fillMaxWidth().padding(bottom = 10.dp).focusRequester(focus).testTag("search"), placeholder = { Text(t(R.string.search_hint)) }, leadingIcon = { Ic(R.drawable.ic_search) }, trailingIcon = { if (q.isNotEmpty()) IcButton(R.drawable.ic_close, t(R.string.clear), { vm.type("") }) }, singleLine = true, shape = MaterialTheme.shapes.medium, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)) }
            val s = state
            if (q.isBlank()) { item { Meta(t(R.string.search_examples)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("2:255", "Yusuf", "miséricorde", "patience", "رحمة", "voyage", "Moïse", "pardon").forEach { x -> SuggestionChip({ vm.type(x) }, { Text(x) }) } } }; return@ListPage }
            if (s == null) { item { Loading() }; return@ListPage }
            val r = s.results
            if (r.isEmpty) { item { Empty(t(R.string.no_result, s.query)) }; return@ListPage }
            @Composable fun verse(v: Verse) { val u = s.surahs[v.ayah.surah - 1]; Column(Modifier.fillMaxWidth().clickable { go(ReaderRoute(u.id, v.ayah.number)) }.padding(vertical = 10.dp).testTag("hit_${v.ayah.key}")) { Meta(t(R.string.surah_verse, u.label(), v.ayah.number), color = MaterialTheme.colorScheme.secondary); QuranText(v.ayah.body, 22, Modifier.fillMaxWidth()); if (!ar) ReadingText(v.translation.replace(ContentRepository.NOTE, ""), size = 16) }; HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
            r.direct?.let { v -> item { SectionTitle(t(R.string.verse)); verse(v) } }
            if (r.surahs.isNotEmpty()) { item { SectionTitle(t(R.string.surahs), Modifier.padding(top = 12.dp)) }; items(r.surahs, key = { "s${it.id}" }) { x -> SurahRow(x, { go(ReaderRoute(x.id)) }) } }
            if (r.guide.isNotEmpty()) { item { SectionTitle(t(R.string.guide), Modifier.padding(top = 12.dp)) }; items(r.guide, key = { "g${it.step.id}" }) { x -> NavRow(loc(x.step.titleFr, x.step.titleAr), loc(x.moduleFr, x.moduleAr), R.drawable.ic_auto_stories, { go(GuideStepRoute(x.step.id)) }) } }
            if (r.topics.isNotEmpty()) { item { SectionTitle(t(R.string.teachings), Modifier.padding(top = 12.dp)) }; items(r.topics, key = { "t${it.id}" }) { x -> NavRow(loc(x.titleFr, x.titleAr), t(if (x.category.startsWith("history")) R.string.history else R.string.wonders_short), R.drawable.ic_lightbulb, { go(TopicRoute(x.id)) }) } }
            if (r.dhikr.isNotEmpty()) {
                item { SectionTitle(t(R.string.duas_and_zikr), Modifier.padding(top = 12.dp)) }
                items(r.dhikr, key = { "d${it.id}" }) { d -> Column(Modifier.fillMaxWidth().clickable { d.categories.firstOrNull()?.let { go(DhikrListRoute(it, d.id)) } }.padding(vertical = 10.dp)) { Text(loc(d.titleFr, d.titleAr), style = MaterialTheme.typography.titleMedium); ArabicText(d.arabic, Modifier.fillMaxWidth(), 19, maxLines = 2); Meta(d.reference) }; HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
            }
            if (r.verses.isNotEmpty()) { item { SectionTitle(t(R.string.verses), Modifier.padding(top = 12.dp)); Meta(if (r.verseCount > r.verses.size) t(R.string.verses_limited, r.verseCount, r.verses.size) else t(R.string.verses_found, r.verseCount)) }; items(r.verses, key = { "v${it.ayah.id}" }) { verse(it) } }
            if (r.hadiths.isNotEmpty()) { item { SectionTitle(t(R.string.hadiths), Modifier.padding(top = 12.dp, bottom = 8.dp)) }; items(r.hadiths, key = { "h${it.id}" }) { h -> val c = androidx.compose.ui.platform.LocalContext.current; HadithCard(h) { c.share(it) }; Gap(12.dp) } }
        }
    }
}
