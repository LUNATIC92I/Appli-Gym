package com.alquran.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.alquran.app.R
import com.alquran.data.ContentRepository
import com.alquran.data.SettingsRepository
import com.alquran.data.UserRepository
import com.alquran.design.ArabicText
import com.alquran.design.GoldRule
import com.alquran.design.LocalArabicUi
import com.alquran.design.PaperCard
import com.alquran.design.QuranText
import com.alquran.design.ReadingText
import com.alquran.design.SectionTitle
import com.alquran.design.Star
import com.alquran.domain.Category
import com.alquran.domain.Hadith
import com.alquran.domain.Surah
import com.alquran.domain.Verse
import com.alquran.domain.Topic
import com.alquran.domain.TopicDetail
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TopicsViewModel @Inject constructor(saved: SavedStateHandle, content: ContentRepository) : ViewModel() {
    val kind = saved.toRoute<TopicsRoute>().kind
    val state = flow { emit(content.topicCategories(kind).map { it to content.topics(it.id) }) }.stateIn(viewModelScope, SharingStarted.Lazily, null as List<Pair<Category, List<Topic>>>?)
}

@Composable
fun TopicsScreen(go: (Any) -> Unit, back: () -> Unit, vm: TopicsViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); var open by rememberSaveable { mutableStateOf("") }; val wonder = vm.kind == "wonder"
    Page(t(if (wonder) R.string.wonders_short else R.string.history), back) { p ->
        val s = state; if (s == null) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p, gap = 0.dp) {
            item { if (wonder) Text(t(R.string.wonders), style = MaterialTheme.typography.headlineSmall); Gap(6.dp); Meta(t(if (wonder) R.string.wonders_intro else R.string.history_intro)); Gap(10.dp) }
            s.forEach { (c, topics) ->
                item(key = c.id) {
                    val on = open == c.id
                    Row(Modifier.fillMaxWidth().clickable { open = if (on) "" else c.id }.padding(vertical = 14.dp).testTag(c.id), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        Star(22.dp, MaterialTheme.colorScheme.secondary, filled = on)
                        Column(Modifier.weight(1f)) { Text(com.alquran.design.mixed(loc(c.titleFr, c.titleAr)), style = MaterialTheme.typography.titleMedium); Meta(t(R.string.topics_count, topics.size)) }
                        Ic(R.drawable.ic_expand_more, modifier = Modifier.rotate(if (on) 180f else 0f), tint = MaterialTheme.colorScheme.outline)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                if (open == c.id) items(topics, key = { it.id }) { x -> Column(Modifier.padding(start = 36.dp)) { NavRow(loc(x.titleFr, x.titleAr), if (LocalArabicUi.current) null else x.dateFr, onClick = { go(TopicRoute(x.id)) }) } }
            }
        }
    }
}

data class TopicState(val detail: TopicDetail, val surahs: List<Surah>, val favorite: Boolean)

@HiltViewModel
class TopicViewModel @Inject constructor(saved: SavedStateHandle, content: ContentRepository, settings: SettingsRepository, private val user: UserRepository) : ViewModel() {
    private val id = saved.toRoute<TopicRoute>().id
    val state = combine(settings.flow.map { it.translation }.distinctUntilChanged().map { content.topicDetail(id, it) to content.surahs() }, user.dao.favorites()) { (d, s), f -> d?.let { TopicState(it, s, f.any { x -> x.type == "topic" && x.ref == id }) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun favorite() { viewModelScope.launch { user.toggleFavorite("topic", id) } }
}

/** Sépare visuellement ce qui relève du Coran, du hadith, de l'exégèse et de la présentation pédagogique. */
@Composable
fun TopicScreen(go: (Any) -> Unit, back: () -> Unit, vm: TopicViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val st = state; val ar = LocalArabicUi.current; val c = LocalContext.current
    Page("", back, actions = { if (st != null) IcButton(if (st.favorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite, t(if (st.favorite) R.string.remove_favorite else R.string.add_favorite), vm::favorite) }) { p ->
        if (st == null) { Loading(Modifier.padding(p)); return@Page }
        val x = st.detail.topic; val history = x.category.startsWith("history")
        ListPage(p, gap = 14.dp) {
            item {
                Text(loc(x.titleFr, x.titleAr), style = MaterialTheme.typography.headlineMedium)
                if (x.dateFr.isNotEmpty() && !ar) Meta(x.dateFr, color = MaterialTheme.colorScheme.secondary)
                Gap(10.dp); GoldRule(); Gap(6.dp)
                Tag(t(if (x.interpretation) R.string.status_interpretation else R.string.status_text), x.interpretation)
            }
            item { Kind(t(R.string.kind_editorial)); if (ar) ArabicText(x.bodyAr, size = 20) else ReadingText(x.bodyFr, size = 19) }
            if (st.detail.passages.isNotEmpty()) item { Kind(t(R.string.kind_quran)) }
            items(st.detail.passages, key = { "a${it.first().ayah.id}" }) { v -> PassageCard(v, st.surahs[v.first().ayah.surah - 1], go) }
            if (st.detail.hadiths.isNotEmpty()) item { Kind(t(R.string.kind_hadith)) }
            items(st.detail.hadiths, key = { "h${it.id}" }) { HadithCard(it) { c.share(it) } }
            val lessons = if (ar) x.lessonsAr else x.lessonsFr
            if (lessons.isNotEmpty()) item { SectionTitle(t(R.string.lessons)); Gap(6.dp); lessons.forEach { l -> Row(Modifier.padding(vertical = 4.dp), Arrangement.spacedBy(10.dp)) { Star(12.dp, MaterialTheme.colorScheme.secondary, Modifier.padding(top = 7.dp), true); if (ar) ArabicText(l, Modifier.weight(1f), 19) else ReadingText(l, Modifier.weight(1f)) } } }
            val works = if (ar) x.worksAr else x.worksFr
            item { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant); Gap(8.dp); if (works.isNotBlank()) { Meta(t(R.string.works, works)); Gap(6.dp) }; Meta(t(if (history) R.string.history_disclaimer else R.string.topic_disclaimer)) }
        }
    }
}

/** Passage du Coran, sa traduction et les accès à la lecture, au tafsir et, si [onListen] est fourni, à la récitation. */
@Composable
fun PassageCard(v: List<Verse>, s: Surah, go: (Any) -> Unit, onListen: (() -> Unit)? = null) {
    val a = v.first().ayah
    PaperCard(Modifier.fillMaxWidth()) {
        QuranText(v.joinToString(" ") { it.ayah.body + "\u00A0﴿" + ContentRepository.arabicDigits(it.ayah.number) + "﴾" }, 25, Modifier.fillMaxWidth())
        if (!LocalArabicUi.current) { Gap(6.dp); ReadingText(v.joinToString(" ") { it.translation.replace(ContentRepository.NOTE, "") }) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Meta(if (v.size > 1) t(R.string.surah_verses, s.label(), a.number, v.last().ayah.number) else t(R.string.surah_verse, s.label(), a.number), Modifier.weight(1f), MaterialTheme.colorScheme.secondary)
            if (onListen != null) IcButton(R.drawable.ic_play_arrow, t(R.string.listen), onListen)
            TextButton({ go(ReaderRoute(a.surah, a.number)) }) { Text(t(R.string.read)) }; TextButton({ go(TafsirRoute(a.id)) }) { Text(t(R.string.tafsir)) }
        }
    }
}

@Composable private fun Kind(text: String) = Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(bottom = 4.dp))
@Composable private fun Tag(text: String, warn: Boolean) = Text(text, Modifier.clip(MaterialTheme.shapes.small).background(if (warn) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer).padding(10.dp, 6.dp), style = MaterialTheme.typography.bodySmall, color = if (warn) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer)

@Composable
fun HadithCard(h: Hadith, onShare: (String) -> Unit) {
    var more by rememberSaveable(h.id) { mutableStateOf(false) }; val ar = LocalArabicUi.current
    PaperCard(Modifier.fillMaxWidth()) {
        if (ar || more) ArabicText(h.textAr, Modifier.fillMaxWidth(), 21)
        if (!ar) ReadingText(h.textFr)
        Gap(8.dp); Meta(loc("${h.attributionFr}. ${h.gradeFr}", "${h.attributionAr} ${h.gradeAr}"), color = MaterialTheme.colorScheme.secondary)
        if (more) { Gap(10.dp); if (ar) ArabicText(h.explanationAr, size = 18) else ReadingText(h.explanationFr, size = 17, color = MaterialTheme.colorScheme.onSurfaceVariant); Gap(6.dp); Meta(t(R.string.hadith_source, h.id)) }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TextButton({ more = !more }) { Text(t(if (more) R.string.reduce else if (ar) R.string.explanation else R.string.arabic_and_explanation)) }
            val credit = t(R.string.hadith_source, h.id)
            IcButton(R.drawable.ic_share, t(R.string.share), { onShare(listOf(h.textAr, h.textFr, "${h.attributionFr}. ${h.gradeFr}", credit).joinToString("\n\n")) })
        }
    }
}
