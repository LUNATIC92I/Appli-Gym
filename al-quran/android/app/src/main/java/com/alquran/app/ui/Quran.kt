package com.alquran.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.alquran.app.R
import com.alquran.data.ContentRepository
import com.alquran.data.UserRepository
import com.alquran.data.user.Bookmark
import com.alquran.data.user.Reading
import com.alquran.design.ArabicText
import com.alquran.design.LocalArabicUi
import com.alquran.design.QuranText
import com.alquran.design.SectionTitle
import com.alquran.design.StarNumber
import com.alquran.domain.Ayah
import com.alquran.domain.Quran
import com.alquran.domain.SearchText
import com.alquran.domain.Surah
import com.alquran.domain.Verse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

data class QuranIndex(val surahs: List<Surah>, val juz: List<Ayah>, val hizb: List<Ayah>, val pages: List<Ayah>)
data class Marked(val ayah: Int, val surah: Surah, val number: Int, val text: String, val note: String, val at: Long)
data class MarksState(val bookmarks: List<Marked>, val history: List<Pair<Reading, Surah>>)

@HiltViewModel
class QuranViewModel @Inject constructor(private val content: ContentRepository, private val user: UserRepository) : ViewModel() {
    val index = flow { emit(QuranIndex(content.surahs(), content.juzStarts(), content.quarterStarts().filter { it.quarter % 4 == 1 }, content.pageStarts())) }.stateIn(viewModelScope, SharingStarted.Lazily, null)
    val marks = combine(user.dao.bookmarks(), user.dao.readings(50)) { b, r ->
        val s = content.surahs(); val v = content.verses(b.map { it.ayah }, "rashid").associateBy { it.ayah.id }
        MarksState(b.mapNotNull { m -> v[m.ayah]?.let { Marked(m.ayah, s[it.ayah.surah - 1], it.ayah.number, it.ayah.body, m.note, m.createdAt) } }, r.map { it to s[it.surah - 1] })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun remove(b: Marked) { viewModelScope.launch { user.dao.removeBookmark(b.ayah) } }
    fun restore(b: Marked) { viewModelScope.launch { user.dao.put(Bookmark(b.ayah, b.note, b.at)) } }
    fun clearHistory() { viewModelScope.launch { user.dao.clearReadings() } }
}

@Composable fun shortDate(ms: Long): String = com.alquran.design.num(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withLocale(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())))

@Composable
fun SurahRow(s: Surah, onClick: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    val ar = LocalArabicUi.current
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 10.dp).testTag("surah_${s.id}"), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        StarNumber(s.id.toString())
        Column(Modifier.weight(1f)) {
            if (ar) ArabicText(s.nameAr, size = 20, bold = true) else Text(s.nameTr, style = MaterialTheme.typography.titleMedium)
            Meta(commas(if (ar) "" else s.nameFr, t(R.string.verses_count, s.ayahCount), placeLabel(s)))
        }
        if (!ar) ArabicText(s.nameAr, size = 20, color = MaterialTheme.colorScheme.primary)
        trailing?.invoke()
    }
}

@Composable
fun QuranIndexScreen(go: (Any) -> Unit, vm: QuranViewModel = hiltViewModel()) {
    val data by vm.index.collectAsStateWithLifecycle(); val marks by vm.marks.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }; var q by rememberSaveable { mutableStateOf("") }
    Page(t(R.string.quran), actions = { IcButton(R.drawable.ic_download, t(R.string.downloads), { go(DownloadsRoute) }); IcButton(R.drawable.ic_search, t(R.string.search), { go(SearchRoute) }) }) { p ->
        Column(Modifier.fillMaxSize().padding(p)) {
            PrimaryScrollableTabRow(tab, containerColor = MaterialTheme.colorScheme.background, edgePadding = 8.dp) {
                listOf(R.string.surahs, R.string.juz, R.string.hizb, R.string.pages, R.string.bookmarks).forEachIndexed { i, l -> Tab(tab == i, { tab = i }, text = { Text(t(l)) }) }
            }
            val d = data; if (d == null) { Loading(); return@Column }
            fun surahOf(a: Ayah) = d.surahs[a.surah - 1]
            when (tab) {
                0 -> {
                    val n = if (SearchText.isArabic(q)) SearchText.arabic(q) else SearchText.latin(q)
                    val shown = d.surahs.filter { s -> n.isEmpty() || s.id.toString() == n || SearchText.arabic(s.nameAr).contains(n) || SearchText.latin(s.nameTr).let { it.contains(n) || it.replace(" ", "").contains(n.replace(" ", "")) } || SearchText.latin(s.nameFr).contains(n) }
                    ListPage(androidx.compose.foundation.layout.PaddingValues(0.dp), gap = 0.dp) {
                        item { OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth().padding(vertical = 8.dp), placeholder = { Text(t(R.string.filter_surah)) }, leadingIcon = { Ic(R.drawable.ic_search) }, singleLine = true, shape = MaterialTheme.shapes.medium, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search)) }
                        if (shown.isEmpty()) item { Empty(t(R.string.no_surah), t(R.string.search_everywhere)) { go(SearchRoute) } }
                        items(shown, key = { it.id }) { s -> SurahRow(s, { go(ReaderRoute(s.id)) }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant) }
                    }
                }
                4 -> Marks(marks, vm, go)
                else -> {
                    val list = listOf(d.juz, d.hizb, d.pages)[tab - 1]
                    ListPage(androidx.compose.foundation.layout.PaddingValues(0.dp), gap = 0.dp) {
                        items(list, key = { it.id }) { a ->
                            val n = when (tab) { 1 -> a.juz; 2 -> Quran.hizbOf(a.quarter); else -> a.page }; val s = surahOf(a)
                            Row(Modifier.fillMaxWidth().clickable { go(ReaderRoute(a.surah, a.number)) }.padding(vertical = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                                StarNumber(n.toString())
                                Column(Modifier.weight(1f)) {
                                    Text(t(when (tab) { 1 -> R.string.juz_n; 2 -> R.string.hizb_n; else -> R.string.page_n }, n), style = MaterialTheme.typography.titleMedium)
                                    Meta(t(R.string.surah_verse, s.label(), a.number))
                                }
                                QuranText(com.alquran.domain.QuranWords.of(a.body).take(4).joinToString(" "), 18, color = MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Marks(m: MarksState?, vm: QuranViewModel, go: (Any) -> Unit) {
    if (m == null) return Loading()
    ListPage(androidx.compose.foundation.layout.PaddingValues(0.dp), gap = 0.dp) {
        item { SectionTitle(t(R.string.bookmarks), Modifier.padding(vertical = 10.dp)) }
        if (m.bookmarks.isEmpty()) item { Empty(t(R.string.no_bookmark), t(R.string.open_quran)) { go(ReaderRoute(1)) } }
        items(m.bookmarks, key = { it.ayah }) { b ->
            Row(Modifier.fillMaxWidth().clickable { go(ReaderRoute(b.surah.id, b.number)) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t(R.string.surah_verse, b.surah.label(), b.number), style = MaterialTheme.typography.titleMedium)
                    QuranText(com.alquran.domain.QuranWords.of(b.text).take(8).joinToString(" "), 20, Modifier.fillMaxWidth()); Meta(shortDate(b.at))
                }
                IcButton(R.drawable.ic_delete, t(R.string.remove_bookmark), { vm.remove(b) })
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        item { SectionTitle(t(R.string.reading_history), Modifier.padding(top = 24.dp, bottom = 4.dp)) { if (m.history.isNotEmpty()) androidx.compose.material3.TextButton(vm::clearHistory) { Text(t(R.string.clear)) } } }
        if (m.history.isEmpty()) item { Meta(t(R.string.no_history), Modifier.padding(vertical = 12.dp)) }
        items(m.history, key = { "h${it.first.id}" }) { (r, s) ->
            NavRow(t(R.string.surah_verses, s.label(), r.fromAyah - s.firstAyah + 1, r.toAyah - s.firstAyah + 1), shortDate(r.at), onClick = { go(ReaderRoute(s.id, r.toAyah - s.firstAyah + 1)) })
        }
    }
}
