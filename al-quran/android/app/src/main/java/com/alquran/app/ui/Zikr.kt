package com.alquran.app.ui

import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import com.alquran.data.UserRepository
import com.alquran.design.ArabicText
import com.alquran.design.Fonts
import com.alquran.design.LocalArabicUi
import com.alquran.design.PaperCard
import com.alquran.design.QuranText
import com.alquran.design.ReadingText
import com.alquran.design.SectionTitle
import com.alquran.design.starPath
import com.alquran.domain.Category
import com.alquran.domain.Dhikr
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

fun vibrate(c: android.content.Context, strong: Boolean) {
    val v = c.getSystemService(Vibrator::class.java) ?: return
    if (v.hasVibrator()) v.vibrate(VibrationEffect.createOneShot(if (strong) 180 else 25, if (strong) 220 else 90))
}

data class HubState(val zikr: List<Category>, val dua: List<Category>, val done: Map<String, Int>)

@HiltViewModel
class ZikrHubViewModel @Inject constructor(content: ContentRepository, user: UserRepository) : ViewModel() {
    val state = combine(flow { emit(content.categories("zikr") to content.categories("dua")) }, user.dao.progressOn(user.today())) { (z, d), p -> HubState(z, d, p.filter { it.count >= it.goal }.groupingBy { it.category }.eachCount()) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}

@Composable
fun ZikrHubScreen(initial: Int, go: (Any) -> Unit, vm: ZikrHubViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); var tab by rememberSaveable(initial) { mutableIntStateOf(initial) }
    Page(t(R.string.zikr_title), actions = { IcButton(R.drawable.ic_search, t(R.string.search), { go(SearchRoute) }) }) { p ->
        Column(Modifier.fillMaxSize().padding(p)) {
            PrimaryTabRow(tab, containerColor = MaterialTheme.colorScheme.background) { Tab(tab == 0, { tab = 0 }, text = { Text(t(R.string.zikr_daily)) }); Tab(tab == 1, { tab = 1 }, text = { Text(t(R.string.duas)) }) }
            val s = state ?: return@Column Loading()
            ListPage(androidx.compose.foundation.layout.PaddingValues(0.dp), gap = 0.dp) {
                if (tab == 0) item {
                    PaperCard(Modifier.fillMaxWidth().padding(vertical = 8.dp), onClick = { go(TasbihRoute(0)) }, color = MaterialTheme.colorScheme.primaryContainer, border = false) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(Modifier.weight(1f)) { Text(t(R.string.tasbih_counter), style = MaterialTheme.typography.titleLarge); Text(t(R.string.tasbih_hint), style = MaterialTheme.typography.bodyMedium) }
                            com.alquran.design.Star(44.dp, MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                items(if (tab == 0) s.zikr else s.dua, key = { it.id }) { c ->
                    val done = s.done[c.id] ?: 0
                    NavRow(loc(c.titleFr, c.titleAr), if (tab == 0 && done > 0) t(R.string.done_of, done, c.count) else t(R.string.items_count, c.count), onClick = { go(DhikrListRoute(c.id)) })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

data class DhikrListState(val category: Category, val items: List<Dhikr>, val counts: Map<Int, Int>, val favorites: Set<String>)

@HiltViewModel
class DhikrListViewModel @Inject constructor(saved: SavedStateHandle, private val content: ContentRepository, private val user: UserRepository) : ViewModel() {
    private val route = saved.toRoute<DhikrListRoute>(); val focus = route.focus
    private val base = flow { emit((content.categories("zikr") + content.categories("dua")).first { it.id == route.category } to content.dhikrOf(route.category)) }
    val state = combine(base, user.dao.progress(user.today(), route.category), user.dao.favorites()) { (c, l), p, f -> DhikrListState(c, l, p.associate { it.dhikr to it.count }, f.filter { it.type == "dhikr" }.map { it.ref }.toSet()) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun count(d: Dhikr, n: Int) { viewModelScope.launch { user.saveProgress(route.category, d.id, n, d.repeat) } }
    fun reset() { viewModelScope.launch { user.dao.resetProgress(user.today(), route.category) } }
    fun favorite(d: Dhikr) { viewModelScope.launch { user.toggleFavorite("dhikr", d.id.toString()) } }
}

@Composable
fun DhikrListScreen(go: (Any) -> Unit, back: () -> Unit, vm: DhikrListViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val st = state; val s = LocalSettings.current; val c = LocalContext.current; val zikr = st?.category?.kind == "zikr"
    val list = rememberLazyListState(); val scope = rememberCoroutineScope()
    Page(st?.let { loc(it.category.titleFr, it.category.titleAr) } ?: "", back, actions = { if (zikr && st!!.counts.isNotEmpty()) IcButton(R.drawable.ic_restart_alt, t(R.string.reset), vm::reset) }) { p ->
        if (st == null) { Loading(Modifier.padding(p)); return@Page }
        LaunchedEffect(Unit) { if (vm.focus > 0) st.items.indexOfFirst { it.id == vm.focus }.takeIf { it >= 0 }?.let { list.scrollToItem(it + if (zikr) 1 else 0) } }
        val done = st.items.count { (st.counts[it.id] ?: 0) >= it.repeat }
        ListPage(p, list, 16.dp) {
            if (zikr) item {
                LinearProgressIndicator({ done / st.items.size.toFloat() }, Modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {}); Gap(6.dp)
                Meta(if (done == st.items.size) t(R.string.session_done) else t(R.string.done_of, done, st.items.size))
            }
            itemsIndexed(st.items, key = { _, d -> d.id }) { i, d ->
                val n = st.counts[d.id] ?: 0
                DhikrCard(d, s.arabicSize, d.id.toString() in st.favorites, { vm.favorite(d) }, { c.share(shareDhikr(d)) }, if (d.fromQuran) ({ go(TafsirRoute(d.ayahFrom)) }) else null) {
                    if (zikr) CountButton(n, d.repeat) {
                        if (n < d.repeat) { val last = n + 1 == d.repeat; if (s.vibrate) vibrate(c, last); vm.count(d, n + 1); if (last && i + 1 < st.items.size) scope.launch { list.animateScrollToItem(i + 2) } }
                    } else if (d.repeat > 1) Meta(t(R.string.repeat_n, d.repeat), color = MaterialTheme.colorScheme.secondary)
                    TextButton({ go(TasbihRoute(d.id)) }) { Text(t(R.string.open_counter)) }
                }
            }
            item { Meta(t(R.string.dhikr_source_note)) }
        }
    }
}

/** Invocation complète : texte arabe, phonétique, traduction, référence. */
@Composable
fun DhikrCard(d: Dhikr, size: Int, fav: Boolean, onFav: () -> Unit, onShare: () -> Unit, onTafsir: (() -> Unit)?, footer: @Composable () -> Unit) {
    val ar = LocalArabicUi.current
    PaperCard(Modifier.fillMaxWidth().testTag("dhikr_${d.id}"), padding = 18.dp) {
        Text(loc(d.titleFr, d.titleAr), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary); Gap(8.dp)
        if (d.fromQuran) QuranText(d.arabic, size - 3, Modifier.fillMaxWidth()) else ArabicText(d.arabic, Modifier.fillMaxWidth(), size - 5)
        if (!ar) {
            if (d.translit.isNotBlank()) { Gap(10.dp); ReadingText(d.translit, size = 16, italic = true, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Gap(10.dp); ReadingText(d.french)
        }
        Gap(12.dp); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant); Gap(8.dp)
        Meta(t(R.string.reference_line, d.reference))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { footer() }
            if (onTafsir != null) IcButton(R.drawable.ic_auto_stories, t(R.string.tafsir), onTafsir)
            IcButton(if (fav) R.drawable.ic_favorite_fill else R.drawable.ic_favorite, t(if (fav) R.string.remove_favorite else R.string.add_favorite), onFav, tint = if (fav) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
            IcButton(R.drawable.ic_share, t(R.string.share), onShare)
        }
    }
}

@Composable
private fun CountButton(n: Int, goal: Int, onTap: () -> Unit) {
    val done = n >= goal; val label = t(R.string.count_action); val value = t(R.string.done_of, n, goal)
    Box(Modifier.size(60.dp).clip(CircleShape).background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer).clickable(enabled = !done, role = Role.Button, onClick = onTap).semantics { contentDescription = label; stateDescription = value }.testTag("count"), Alignment.Center) {
        if (done) Ic(R.drawable.ic_check, tint = MaterialTheme.colorScheme.onPrimary) else Text("$n/$goal", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

data class TasbihState(val dhikr: Dhikr?, val count: Int = 0, val goal: Int = 33, val rounds: Int = 0)

@HiltViewModel
class TasbihViewModel @Inject constructor(private val saved: SavedStateHandle, private val content: ContentRepository, private val user: UserRepository) : ViewModel() {
    private val _state = MutableStateFlow<TasbihState?>(null); val state = _state
    val choices = flow { emit(listOf("zikr_tasbih", "zikr_tahmid", "zikr_takbir", "zikr_tahlil", "zikr_istighfar", "zikr_salat_prophete").flatMap { content.dhikrOf(it) }.distinctBy { it.id }.filter { it.arabic.length < 260 }) }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val stats = combine(user.dao.tasbihTotals(), user.dao.tasbih(30), user.dao.dhikrDays(user.today() - 6)) { a, b, c -> Triple(a, b, c) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val today get() = user.today()
    init {
        viewModelScope.launch {
            val id = saved.get<Int>("d") ?: saved.toRoute<TasbihRoute>().dhikr; val d = id.takeIf { it > 0 }?.let { content.dhikr(listOf(it)).firstOrNull() }
            _state.value = TasbihState(d, saved["count"] ?: 0, saved["goal"] ?: d?.repeat?.takeIf { it > 1 } ?: 33, saved["rounds"] ?: 0)
        }
    }
    private fun set(f: (TasbihState) -> TasbihState) { _state.update { it?.let(f) }; _state.value?.let { saved["count"] = it.count; saved["goal"] = it.goal; saved["rounds"] = it.rounds; saved["d"] = it.dhikr?.id ?: 0 } }
    /** Renvoie vrai lorsque l'objectif vient d'être atteint. */
    fun tap(): Boolean { set { it.copy(count = it.count + 1) }; return _state.value?.let { it.goal > 0 && it.count % it.goal == 0 } == true }
    fun undo() = set { it.copy(count = (it.count - 1).coerceAtLeast(0)) }
    fun reset() = set { it.copy(count = 0) }
    fun goal(n: Int) = set { it.copy(goal = n) }
    fun pick(d: Dhikr?) { save(); set { TasbihState(d, 0, d?.repeat?.takeIf { r -> r > 1 } ?: 33) } }
    fun save() { val s = _state.value ?: return; if (s.count == 0) return; set { it.copy(count = 0) }; viewModelScope.launch { user.saveTasbih(s.dhikr?.arabic?.take(60).orEmpty(), s.dhikr?.id ?: 0, s.goal, s.count) } }
    fun remove(id: Long) { viewModelScope.launch { user.dao.removeTasbih(id) } }
}

@Composable
fun TasbihScreen(back: () -> Unit, vm: TasbihViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val choices by vm.choices.collectAsStateWithLifecycle(); val stats by vm.stats.collectAsStateWithLifecycle()
    val c = LocalContext.current; val set = LocalSettings.current; val sv = hiltViewModel<SettingsViewModel>()
    var pick by remember { mutableStateOf(false) }; var goalDialog by remember { mutableStateOf(false) }; val s = state
    Page(t(R.string.tasbih), back, actions = { IcButton(R.drawable.ic_vibration, t(if (set.vibrate) R.string.vibration_on else R.string.vibration_off), { sv.set { copy(vibrate = !vibrate) } }, tint = if (set.vibrate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline) }) { p ->
        if (s == null) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p, gap = 14.dp) {
            item {
                PaperCard(Modifier.fillMaxWidth(), onClick = { pick = true }) {
                    if (s.dhikr == null) Text(t(R.string.free_count), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    else { ArabicText(s.dhikr.arabic, Modifier.fillMaxWidth(), 24, align = TextAlign.Center, maxLines = 4); if (!LocalArabicUi.current) ReadingText(s.dhikr.french, Modifier.fillMaxWidth(), 16, MaterialTheme.colorScheme.onSurfaceVariant, align = TextAlign.Center, maxLines = 3) }
                    Meta(t(R.string.change_formula), Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp), MaterialTheme.colorScheme.secondary)
                }
            }
            item { Box(Modifier.fillMaxWidth(), Alignment.Center) { Dial(s) { val goal = vm.tap(); if (set.vibrate) vibrate(c, goal) } } }
            item {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                    IcButton(R.drawable.ic_remove, t(R.string.undo_one), vm::undo, enabled = s.count > 0); IcButton(R.drawable.ic_restart_alt, t(R.string.reset), vm::reset, enabled = s.count > 0)
                    OutlinedButton({ goalDialog = true }) { Text(t(R.string.goal_value, s.goal)) }; Button(vm::save, enabled = s.count > 0) { Text(t(R.string.save)) }
                }
                Choices(listOf(33, 34, 99, 100), s.goal, { "$it" }) { vm.goal(it) }
            }
            val st = stats
            if (st != null) {
                item { SectionTitle(t(R.string.statistics), Modifier.padding(top = 12.dp)) }
                if (st.first.isEmpty()) item { Meta(t(R.string.no_session)) }
                else {
                    item { WeekBars((vm.today - 6..vm.today).map { d -> com.alquran.data.user.DayCount(d, st.third.firstOrNull { it.day == d }?.count ?: 0) }, set.goalDhikr); Meta(t(R.string.dhikr_week_caption)) }
                    items(st.first, key = { "t" + it.label }) { l -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Text(l.total.toString(), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary); if (l.label.isEmpty()) Text(t(R.string.free_count), Modifier.weight(1f)) else ArabicText(l.label, Modifier.weight(1f), 18, maxLines = 1) } }
                    item { SectionTitle(t(R.string.sessions), Modifier.padding(top = 8.dp)) }
                    items(st.second, key = { it.id }) { x -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(t(R.string.session_line, x.count, x.goal)); Meta(shortDate(x.at)) }; IcButton(R.drawable.ic_delete, t(R.string.delete), { vm.remove(x.id) }) } }
                }
            }
        }
        if (pick) Sheet({ pick = false }) {
            Text(t(R.string.choose_formula), style = MaterialTheme.typography.titleLarge); Gap(8.dp)
            NavRow(t(R.string.free_count), onClick = { vm.pick(null); pick = false }, trailing = {})
            choices.forEach { d -> HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant); Column(Modifier.fillMaxWidth().clickable { vm.pick(d); pick = false }.padding(vertical = 10.dp)) { ArabicText(d.arabic, Modifier.fillMaxWidth(), 20); if (!LocalArabicUi.current) Meta(d.french) } }
        }
        if (goalDialog) NumberDialog(t(R.string.goal), t(R.string.goal_hint), 1..10000, { goalDialog = false }, vm::goal)
    }
}

/** Compteur : toute la surface est tactile, l'anneau suit la progression du tour. */
@Composable
private fun Dial(s: TasbihState, onTap: () -> Unit) {
    val inRound = if (s.count > 0 && s.count % s.goal == 0) s.goal else s.count % s.goal
    val f by animateFloatAsState(inRound / s.goal.toFloat(), tween(180), label = "anneau")
    val track = MaterialTheme.colorScheme.outlineVariant; val ring = MaterialTheme.colorScheme.primary; val gold = MaterialTheme.colorScheme.secondary; val face = MaterialTheme.colorScheme.surfaceContainerLow
    val label = t(R.string.count_action); val value = t(R.string.done_of, inRound, s.goal)
    Box(Modifier.size(280.dp).clip(CircleShape).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onTap).semantics { contentDescription = label; stateDescription = value }.testTag("dial"), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 10.dp.toPx(); val r = size.minDimension / 2 - w; val c = Offset(size.width / 2, size.height / 2)
            drawCircle(face, r, c); drawCircle(track, r, c, style = Stroke(2.dp.toPx()))
            drawArc(ring, -90f, 360 * f, false, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(w * .7f, cap = StrokeCap.Round))
            drawPath(starPath(c, r * .84f), gold.copy(alpha = .55f), style = Stroke(1.dp.toPx())); drawPath(starPath(c, r * .76f), gold.copy(alpha = .25f), style = Stroke(1.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.count.toString(), style = MaterialTheme.typography.displayLarge.copy(fontFamily = Fonts.Sans, fontSize = androidx.compose.ui.unit.TextUnit(60f, androidx.compose.ui.unit.TextUnitType.Sp), lineHeight = androidx.compose.ui.unit.TextUnit(66f, androidx.compose.ui.unit.TextUnitType.Sp)), color = MaterialTheme.colorScheme.onSurface)
            Meta(if (s.count >= s.goal) t(R.string.rounds, s.count / s.goal) else t(R.string.goal_value, s.goal))
        }
    }
}
