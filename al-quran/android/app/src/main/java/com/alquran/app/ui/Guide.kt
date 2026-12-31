package com.alquran.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.alquran.app.R
import com.alquran.app.audio.AudioController
import com.alquran.data.ContentRepository
import com.alquran.data.SettingsRepository
import com.alquran.data.UserRepository
import com.alquran.data.user.GuideResult
import com.alquran.design.ArabicText
import com.alquran.design.LocalArabicUi
import com.alquran.design.PaperCard
import com.alquran.design.ReadingText
import com.alquran.design.SectionTitle
import com.alquran.design.Star
import com.alquran.design.StarNumber
import com.alquran.domain.Citation
import com.alquran.domain.GuideModule
import com.alquran.domain.GuideRules
import com.alquran.domain.GuideStep
import com.alquran.domain.GuideStepDetail
import com.alquran.domain.Reciters
import com.alquran.domain.School
import com.alquran.domain.SchoolViews
import com.alquran.domain.Surah
import com.alquran.domain.Verse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Avancement d'un module : étapes validées, actions cochées, meilleure évaluation. */
data class ModuleProgress(val module: GuideModule, val steps: List<GuideStep>, val validated: Set<String>, val checked: Map<String, Int>, val actions: Map<String, Int>, val best: GuideResult?, val lastAt: Long) {
    val certified get() = GuideRules.certified(steps.size, validated.size, best?.correct ?: 0, best?.total ?: 0)
    /** Le certificat porte la date de la dernière condition remplie. */
    val certifiedAt get() = maxOf(best?.at ?: 0, lastAt)
    val next get() = steps.firstOrNull { it.id !in validated }
    val title: Pair<String, String> get() = module.titleFr to module.titleAr
}

class GuideProgressSource @Inject constructor(private val content: ContentRepository, private val user: UserRepository) {
    val all: Flow<List<ModuleProgress>> = combine(flow { emit(Triple(content.guideModules(), content.guideSteps(), content.guideActions())) }, user.dao.guideProgress(), user.dao.guideResults()) { (m, s, a), p, r ->
        val byStep = p.groupBy { it.step }
        m.map { x ->
            val steps = s.filter { it.module == x.id }; val mine = steps.filter { st -> byStep[st.id].orEmpty().any { it.item == GuideRules.STEP } }.map { it.id }.toSet()
            ModuleProgress(x, steps, mine, steps.associate { st -> st.id to byStep[st.id].orEmpty().count { it.item >= 0 } }, a, r.filter { it.module == x.id && it.kind == "exam" }.sortedWith(compareByDescending<GuideResult> { it.correct * 100 / it.total.coerceAtLeast(1) }.thenBy { it.at }).firstOrNull(),
                steps.flatMap { byStep[it.id].orEmpty() }.filter { it.item == GuideRules.STEP }.maxOfOrNull { it.at } ?: 0)
        }
    }
    fun of(id: String) = all.map { l -> l.first { it.module.id == id } }
}

@HiltViewModel
class GuideViewModel @Inject constructor(progress: GuideProgressSource, private val settings: SettingsRepository) : ViewModel() {
    val state = progress.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun school(s: School?) { viewModelScope.launch { settings.update { it.copy(school = s) } } }
}

fun schoolName(s: School?) = when (s) { School.HANAFI -> R.string.school_hanafi; School.MALIKI -> R.string.school_maliki; School.SHAFII -> R.string.school_shafii; School.HANBALI -> R.string.school_hanbali; null -> R.string.school_all }

@Composable
fun SchoolChoice(current: School?, pick: (School?) -> Unit) = Choices(listOf(null) + School.entries, current, { t(schoolName(it)) }, pick)

@Composable
private fun Progress(done: Int, total: Int, modifier: Modifier = Modifier) = LinearProgressIndicator({ if (total == 0) 0f else done / total.toFloat() }, modifier.fillMaxWidth(), trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {})

@Composable
fun GuideScreen(go: (Any) -> Unit, back: () -> Unit, vm: GuideViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val settings = LocalSettings.current
    Page(t(R.string.guide), back) { p ->
        val l = state; if (l == null) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p, gap = 14.dp) {
            item { Text(t(R.string.guide_intro)); if (LocalArabicUi.current) { Gap(6.dp); Meta(t(R.string.guide_french_only)) } }
            item {
                val done = l.sumOf { it.validated.size }; val total = l.sumOf { it.steps.size }; val current = l.filter { it.validated.isNotEmpty() && it.next != null }.maxByOrNull { it.lastAt }
                PaperCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primaryContainer, border = false, padding = 20.dp) {
                    Text(t(R.string.guide_progress, done, total), style = MaterialTheme.typography.titleLarge); Gap(10.dp); Progress(done, total)
                    if (current != null) { Gap(12.dp); Text(loc(current.module.titleFr, current.module.titleAr) + t(R.string.colon) + loc(current.next!!.titleFr, current.next!!.titleAr)); Gap(8.dp); Button({ go(GuideLearnRoute(current.next!!.id)) }) { Text(t(R.string.guide_resume)) } }
                }
            }
            items(l, key = { it.module.id }) { x ->
                PaperCard(Modifier.fillMaxWidth().testTag("module_${x.module.id}"), onClick = { go(GuideModuleRoute(x.module.id)) }) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        Ic(guideIcon(x.module.icon), tint = MaterialTheme.colorScheme.primary, size = 30.dp)
                        Column(Modifier.weight(1f)) {
                            Text(loc(x.module.titleFr, x.module.titleAr), style = MaterialTheme.typography.titleMedium); if (!LocalArabicUi.current) ArabicText(x.module.titleAr, size = 17, color = MaterialTheme.colorScheme.secondary)
                            Meta(loc(x.module.subtitleFr, x.module.subtitleAr))
                        }
                        if (x.certified) Ic(R.drawable.ic_verified, t(R.string.guide_certificate), tint = MaterialTheme.colorScheme.secondary) else Ic(R.drawable.ic_chevron_right, tint = MaterialTheme.colorScheme.outline)
                    }
                    Gap(10.dp); Progress(x.validated.size, x.steps.size); Gap(4.dp); Meta(t(R.string.guide_steps_done, x.validated.size, x.steps.size))
                }
            }
            item {
                SectionTitle(t(R.string.guide_tools))
                NavRow(t(R.string.zakat_calculator), t(R.string.zakat_calculator_text), R.drawable.ic_g_scale, { go(ZakatRoute()) }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(t(R.string.fitr_calculator), t(R.string.fitr_calculator_text), R.drawable.ic_g_rows, { go(ZakatRoute(1)) }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(t(R.string.compare_title), t(R.string.compare_text), R.drawable.ic_g_kaaba, { go(HajjUmraRoute) })
            }
            item { SectionTitle(t(R.string.school_title)); Meta(t(R.string.school_text)); Gap(6.dp); SchoolChoice(settings.school, vm::school) }
            item { GuideNotice(go) }
        }
    }
}

/** Limites du contenu, dites clairement à l'endroit où il est consulté. */
@Composable
fun GuideNotice(go: (Any) -> Unit) = PaperCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer, border = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Ic(R.drawable.ic_info, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        Column(Modifier.weight(1f)) { Text(t(R.string.guide_notice_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSecondaryContainer); Text(t(R.string.guide_notice), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer); TextButton({ go(SourcesRoute) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(t(R.string.sources)) } }
    }
}

@HiltViewModel
class GuideModuleViewModel @Inject constructor(saved: SavedStateHandle, progress: GuideProgressSource, private val user: UserRepository) : ViewModel() {
    private val id = saved.toRoute<GuideModuleRoute>().id
    val state = progress.of(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun toggle(step: String, actions: Int, done: Boolean) { viewModelScope.launch { if (done) user.validateGuide(step, actions) else user.checkGuide(step, GuideRules.STEP, false) } }
    fun reset() { viewModelScope.launch { user.dao.resetGuide(id) } }
}

@Composable
fun GuideModuleScreen(go: (Any) -> Unit, back: () -> Unit, vm: GuideModuleViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); var reset by remember { mutableStateOf(false) }; val x = state
    Page(if (x == null) "" else loc(x.module.titleFr, x.module.titleAr), back, actions = { if (x != null && (x.validated.isNotEmpty() || x.checked.values.any { it > 0 })) IcButton(R.drawable.ic_restart_alt, t(R.string.guide_reset), { reset = true }) }) { p ->
        if (x == null) { Loading(Modifier.padding(p)); return@Page }
        val rite = x.module.id == "hajj" || x.module.id == "umra"
        ListPage(p, gap = 14.dp) {
            item {
                if (!LocalArabicUi.current) ArabicText(x.module.titleAr, Modifier.fillMaxWidth(), 26, MaterialTheme.colorScheme.secondary, bold = true)
                Text(loc(x.module.subtitleFr, x.module.subtitleAr)); Gap(12.dp); Progress(x.validated.size, x.steps.size); Gap(4.dp); Meta(t(R.string.guide_steps_done, x.validated.size, x.steps.size)); Gap(12.dp)
                Button({ go(GuideLearnRoute((x.next ?: x.steps.first()).id)) }, Modifier.fillMaxWidth().testTag("learn")) { Text(t(if (x.next == null) R.string.guide_learn_again else if (x.validated.isEmpty()) R.string.guide_learn else R.string.guide_learn_next)) }
            }
            if (x.module.id == "lavage") item { PaperCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer, border = false) { Text(t(R.string.washing_notice), color = MaterialTheme.colorScheme.onSecondaryContainer) } }
            item { SectionTitle(t(if (rite) R.string.guide_path else R.string.guide_lessons)); Meta(t(if (rite) R.string.guide_path_text else R.string.guide_lessons_text)) }
            itemsIndexed(x.steps, key = { _, s -> s.id }) { i, s ->
                val done = s.id in x.validated; val n = x.actions[s.id] ?: 0; val c = x.checked[s.id] ?: 0
                PaperCard(Modifier.fillMaxWidth().testTag(s.id), onClick = { go(GuideStepRoute(s.id)) }, padding = 10.dp) {
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                        StarNumber("${i + 1}", size = 36.dp, color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary)
                        Column(Modifier.weight(1f)) { Text(loc(s.titleFr, s.titleAr), style = MaterialTheme.typography.titleMedium); if (!LocalArabicUi.current) ArabicText(s.titleAr, size = 15, color = MaterialTheme.colorScheme.onSurfaceVariant); Meta(if (done) t(R.string.guide_done) else t(R.string.guide_actions_done, c, n)) }
                        val label = t(R.string.guide_check, loc(s.titleFr, s.titleAr))
                        Checkbox(done, { vm.toggle(s.id, n, it) }, Modifier.testTag("check_${s.id}").semantics { this[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription] = listOf(label) })
                    }
                }
            }
            item {
                SectionTitle(t(R.string.guide_practice))
                NavRow(t(R.string.guide_order), x.module.exercise.takeUnless { LocalArabicUi.current }, R.drawable.ic_repeat, { go(GuideOrderRoute(x.module.id)) }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(t(R.string.guide_exam), x.best?.let { t(R.string.guide_best, it.correct, it.total) } ?: t(R.string.guide_exam_text, GuideRules.EXAM, GuideRules.PASS_PERCENT), R.drawable.ic_quiz, { go(GuideExamRoute(x.module.id)) }); HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavRow(t(R.string.guide_certificate), t(if (x.certified) R.string.certificate_ready else R.string.certificate_locked, GuideRules.PASS_PERCENT), R.drawable.ic_verified, { go(CertificateRoute(x.module.id)) })
                if (x.module.id == "zakat") { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant); NavRow(t(R.string.zakat_calculator), t(R.string.zakat_calculator_text), R.drawable.ic_g_scale, { go(ZakatRoute()) }) }
                if (rite) { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant); NavRow(t(R.string.compare_title), t(R.string.compare_text), R.drawable.ic_g_kaaba, { go(HajjUmraRoute) }) }
            }
            item { GuideNotice(go) }
        }
        if (reset) Confirm(t(R.string.guide_reset), t(R.string.guide_reset_confirm), { reset = false }, vm::reset)
    }
}

data class StepState(val detail: GuideStepDetail, val surahs: List<Surah>, val checked: Set<Int>, val favorite: Boolean, val dhikrFavorites: Set<String>, val previous: GuideStep?, val next: GuideStep?) { val done get() = GuideRules.STEP in checked }

/** Partagé par la fiche d'une étape et par le mode apprentissage. */
@HiltViewModel
class GuideStepViewModel @Inject constructor(saved: SavedStateHandle, private val content: ContentRepository, private val settings: SettingsRepository, private val user: UserRepository, private val audio: AudioController) : ViewModel() {
    private val id: String = saved["id"]!!
    private val detail = settings.flow.map { it.translation }.distinctUntilChanged().map { tr -> val d = content.guideStep(id, tr)!!; Triple(d, content.surahs(), content.guideSteps().filter { it.module == d.module.id }) }
    val state = combine(detail, user.dao.guideProgressOf(id), user.dao.favorites()) { (d, s, all), p, f ->
        val i = all.indexOfFirst { it.id == id }
        StepState(d, s, p.map { it.item }.toSet(), f.any { it.type == "guide" && it.ref == id }, f.filter { it.type == "dhikr" }.map { it.ref }.toSet(), all.getOrNull(i - 1), all.getOrNull(i + 1))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun check(item: Int, on: Boolean) { viewModelScope.launch { user.checkGuide(id, item, on) } }
    fun validate(done: Boolean) { val n = state.value?.detail?.actions?.size ?: return; viewModelScope.launch { if (done) user.validateGuide(id, n) else user.checkGuide(id, GuideRules.STEP, false) } }
    fun finish(correct: Int, total: Int) { val d = state.value?.detail ?: return; viewModelScope.launch { user.validateGuide(id, d.actions.size); if (total > 0) user.saveGuideResult("lesson", d.module.id, id, correct, total) } }
    fun favorite(type: String, ref: String) { viewModelScope.launch { user.toggleFavorite(type, ref) } }
    fun listen(s: Surah, v: List<Verse>) { viewModelScope.launch { val x = settings.get(); audio.play(s, Reciters.of(x.reciter), v.first().ayah.number, v.last().ayah.number, speed = x.speed) } }
    fun pauseAudio() = audio.pause()
}

@Composable
fun Illustration(name: String, title: String, modifier: Modifier = Modifier) = Image(painterResource(illustration(name)), t(R.string.illustration_of, title), modifier.fillMaxWidth().aspectRatio(360f / 220f).clip(MaterialTheme.shapes.medium).testTag("illustration"))

@Composable
fun ActionRow(i: Int, text: String, on: Boolean, set: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).toggleable(on, role = Role.Checkbox, onValueChange = set).testTag("action_$i").padding(vertical = 6.dp), Arrangement.spacedBy(10.dp), Alignment.Top) {
    Checkbox(on, null, Modifier.padding(top = 2.dp)); ReadingText(text, Modifier.weight(1f))
}

@Composable
private fun Bullets(l: List<String>, icon: Int?) = l.forEach { x -> Row(Modifier.padding(vertical = 5.dp), Arrangement.spacedBy(10.dp)) { if (icon == null) Star(12.dp, MaterialTheme.colorScheme.secondary, Modifier.padding(top = 7.dp), true) else Ic(icon, modifier = Modifier.padding(top = 4.dp), tint = MaterialTheme.colorScheme.error, size = 18.dp); ReadingText(x, Modifier.weight(1f)) } }

private fun LazyListScope.dhikrs(st: StepState, vm: GuideStepViewModel, go: (Any) -> Unit) {
    if (st.detail.dhikr.isEmpty()) return
    item { SectionTitle(t(R.string.guide_invocations)) }
    items(st.detail.dhikr, key = { "d${it.id}" }) { d -> val c = LocalContext.current; DhikrCard(d, LocalSettings.current.arabicSize, d.id.toString() in st.dhikrFavorites, { vm.favorite("dhikr", d.id.toString()) }, { c.share(shareDhikr(d)) }, if (d.fromQuran) ({ go(TafsirRoute(d.ayahFrom)) }) else null) {} }
}

private fun LazyListScope.references(st: StepState, vm: GuideStepViewModel, go: (Any) -> Unit) {
    val d = st.detail; if (d.passages.isEmpty() && d.hadiths.isEmpty() && d.citations.isEmpty()) return
    item { SectionTitle(t(R.string.guide_references)) }
    itemsIndexed(d.passages, key = { i, v -> "a$i-${v.first().ayah.id}" }) { _, v -> val s = st.surahs[v.first().ayah.surah - 1]; PassageCard(v, s, go) { vm.listen(s, v) } }
    items(d.citations, key = { it.id }) { CitationCard(it) }
    items(d.hadiths, key = { "h${it.id}" }) { val c = LocalContext.current; HadithCard(it) { x -> c.share(x) } }
}

@Composable
private fun collectionName(c: String) = t(when (c) { "bukhari" -> R.string.col_bukhari; "muslim" -> R.string.col_muslim; "abudawud" -> R.string.col_abudawud; "tirmidhi" -> R.string.col_tirmidhi; "nasai" -> R.string.col_nasai; else -> R.string.col_ibnmajah })

/** Extrait exact d'un recueil. Le français est présenté comme un sens, non comme une traduction publiée. */
@Composable
fun CitationCard(c: Citation) = PaperCard(Modifier.fillMaxWidth()) {
    ArabicText(c.arabic, Modifier.fillMaxWidth(), 21); if (!LocalArabicUi.current) { Gap(8.dp); ReadingText(c.meaning) }
    Gap(8.dp); Meta(t(R.string.citation_ref, collectionName(c.collection), c.number) + ". " + loc(c.gradeFr, c.gradeAr), color = MaterialTheme.colorScheme.secondary); if (!LocalArabicUi.current) Meta(t(R.string.citation_note))
}

/** Avis des quatre écoles, ou d'abord celui de l'école choisie dans les réglages. */
@Composable
private fun SchoolCard(v: SchoolViews, school: School?) {
    var all by rememberSaveable(v.subject, school) { mutableStateOf(school == null) }
    PaperCard(Modifier.fillMaxWidth()) {
        Text(v.subject, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary); Gap(4.dp)
        School.entries.filter { all || it == school }.forEach { s -> Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Text(t(schoolName(s)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary); ReadingText(v.opinions.getValue(s), size = 17) } }
        Gap(4.dp); Meta(t(R.string.school_ref, v.pages)); if (school != null) TextButton({ all = !all }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text(t(if (all) R.string.reduce else R.string.school_see_all)) }
    }
}

@Composable
fun GuideStepScreen(go: (Any) -> Unit, back: () -> Unit, vm: GuideStepViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val st = state; val school = LocalSettings.current.school; val speaker = rememberSpeaker(vm::pauseAudio)
    Page(if (st == null) "" else loc(st.detail.module.titleFr, st.detail.module.titleAr), back, actions = { if (st != null) IcButton(if (st.favorite) R.drawable.ic_favorite_fill else R.drawable.ic_favorite, t(if (st.favorite) R.string.remove_favorite else R.string.add_favorite), { vm.favorite("guide", st.detail.step.id) }) }) { p ->
        if (st == null) { Loading(Modifier.padding(p)); return@Page }
        val d = st.detail; val s = d.step
        ListPage(p, gap = 14.dp) {
            item { Illustration(s.illustration, loc(s.titleFr, s.titleAr)); Gap(6.dp); Meta(t(R.string.guide_step_of, s.position, d.count)); Text(loc(s.titleFr, s.titleAr), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium); if (!LocalArabicUi.current) ArabicText(s.titleAr, size = 22, color = MaterialTheme.colorScheme.secondary) else Meta(t(R.string.guide_french_only)) }
            item { d.explanations.forEach { ReadingText(it, size = 19); Gap(6.dp) }; SpeakButton(speaker, listOf(s.titleFr) + d.explanations + d.actions) }
            if (d.actions.isNotEmpty()) item { SectionTitle(t(R.string.guide_actions)); d.actions.forEachIndexed { i, a -> ActionRow(i, a, i in st.checked) { on -> vm.check(i, on) } } }
            dhikrs(st, vm, go)
            if (d.conditions.isNotEmpty()) item { SectionTitle(t(R.string.guide_conditions)); Bullets(d.conditions, null) }
            if (d.errors.isNotEmpty()) item { SectionTitle(t(R.string.guide_errors)); Bullets(d.errors, R.drawable.ic_close) }
            if (d.notes.isNotEmpty()) item { PaperCard(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer, border = false) { d.notes.forEachIndexed { i, n -> if (i > 0) Gap(8.dp); ReadingText(n, size = 17, color = MaterialTheme.colorScheme.onSecondaryContainer) } } }
            references(st, vm, go)
            if (d.schools.isNotEmpty()) { item { SectionTitle(t(R.string.guide_schools)) }; items(d.schools, key = { "f" + it.subject }) { SchoolCard(it, school) } }
            if (d.module.id == "zakat") item { OutlinedButton({ go(ZakatRoute(if (s.id == "zakat_14") 1 else 0)) }, Modifier.fillMaxWidth()) { Text(t(if (s.id == "zakat_14") R.string.fitr_calculator else R.string.zakat_calculator)) } }
            if (s.id == "hajj_03" || s.id == "umra_01") item { OutlinedButton({ go(HajjUmraRoute) }, Modifier.fillMaxWidth()) { Text(t(R.string.compare_title)) } }
            item {
                Button({ vm.validate(!st.done) }, Modifier.fillMaxWidth().testTag("validate")) { if (st.done) { Ic(R.drawable.ic_check); Gap(8.dp) }; Text(t(if (st.done) R.string.guide_step_done else R.string.guide_step_validate)) }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween) { TextButton({ st.previous?.let { go(GuideStepRoute(it.id)) } }, enabled = st.previous != null) { Text(t(R.string.previous)) }; TextButton({ st.next?.let { go(GuideStepRoute(it.id)) } }, Modifier.testTag("next_step"), enabled = st.next != null) { Text(t(R.string.next)) } }
            }
        }
    }
}

/** Mode apprentissage : observer, pratiquer, réciter, vérifier. L'étape n'est validée qu'au terme du parcours. */
private enum class Phase(val label: Int) { OBSERVE(R.string.phase_observe), PRACTICE(R.string.phase_practice), RECITE(R.string.phase_recite), CHECK(R.string.phase_check), DONE(R.string.phase_done) }

@Composable
fun GuideLearnScreen(go: (Any) -> Unit, back: () -> Unit, vm: GuideStepViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val st = state; val speaker = rememberSpeaker(vm::pauseAudio)
    var phase by rememberSaveable { mutableStateOf(Phase.OBSERVE) }; var practiced by rememberSaveable { mutableStateOf(emptyList<Int>()) }; var question by rememberSaveable { mutableStateOf(0) }; var chosen by rememberSaveable { mutableStateOf(-1) }; var correct by rememberSaveable { mutableStateOf(0) }
    Page(if (st == null) "" else loc(st.detail.module.titleFr, st.detail.module.titleAr), back) { p ->
        if (st == null) { Loading(Modifier.padding(p)); return@Page }
        val d = st.detail; val s = d.step; val phases = Phase.entries.filter { (it != Phase.PRACTICE || d.actions.isNotEmpty()) && (it != Phase.RECITE || d.dhikr.isNotEmpty()) && (it != Phase.CHECK || d.questions.isNotEmpty()) }
        val asked = remember(d.step.id) { GuideRules.ask(d.questions, d.questions.size, kotlin.random.Random(d.step.id.hashCode())) }
        fun advance() { val n = phases[phases.indexOf(phase) + 1]; if (n == Phase.DONE) vm.finish(correct, asked.size); phase = n }
        val scroll = androidx.compose.foundation.lazy.rememberLazyListState(); androidx.compose.runtime.LaunchedEffect(phase) { scroll.scrollToItem(0) }
        ListPage(p, scroll, gap = 14.dp) {
            item { Progress(phases.indexOf(phase), phases.size - 1); Gap(6.dp); Meta(t(R.string.guide_step_of, s.position, d.count) + t(R.string.colon) + t(phase.label)); Text(loc(s.titleFr, s.titleAr), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall) }
            when (phase) {
                Phase.OBSERVE -> { item { Illustration(s.illustration, loc(s.titleFr, s.titleAr)) }; item { d.explanations.forEach { ReadingText(it, size = 19); Gap(6.dp) }; SpeakButton(speaker, listOf(s.titleFr) + d.explanations) } }
                Phase.PRACTICE -> { item { Illustration(s.illustration, loc(s.titleFr, s.titleAr)) }; item { Text(t(R.string.phase_practice_text)); Gap(6.dp); d.actions.forEachIndexed { i, a -> ActionRow(i, a, i in practiced) { on -> practiced = if (on) practiced + i else practiced - i } } }; if (d.errors.isNotEmpty()) item { SectionTitle(t(R.string.guide_errors)); Bullets(d.errors, R.drawable.ic_close) } }
                Phase.RECITE -> { item { Text(t(R.string.phase_recite_text)) }; dhikrs(st, vm, go) }
                Phase.CHECK -> { val q = asked[question]; item { ReadingText(q.question.question, size = 21) }; answers(q.choices, q.answer, chosen) { i -> chosen = i; if (i == q.answer) correct++ }; if (chosen >= 0) item { PaperCard(Modifier.fillMaxWidth()) { ReadingText(q.question.explanation) } } }
                Phase.DONE -> item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                        Star(56.dp, MaterialTheme.colorScheme.secondary, filled = true); Text(t(R.string.lesson_done), style = MaterialTheme.typography.titleLarge); if (asked.isNotEmpty()) Text(t(R.string.lesson_score, correct, asked.size))
                        st.next?.let { n -> Button({ go(GuideLearnRoute(n.id)) }, Modifier.testTag("next_lesson")) { Text(t(R.string.next_step_named, loc(n.titleFr, n.titleAr))) } } ?: Button({ go(GuideExamRoute(d.module.id)) }) { Text(t(R.string.guide_exam)) }
                        OutlinedButton({ go(GuideStepRoute(s.id)) }) { Text(t(R.string.see_references)) }
                    }
                }
            }
            if (phase != Phase.DONE) item {
                val last = phase == Phase.CHECK && question + 1 < asked.size
                Button({ if (last) { question++; chosen = -1 } else advance() }, Modifier.fillMaxWidth().testTag("continue"), enabled = when (phase) { Phase.PRACTICE -> practiced.size == d.actions.size; Phase.CHECK -> chosen >= 0; else -> true }) { Text(t(R.string.continue_)) }
                if (phase == Phase.PRACTICE && practiced.size < d.actions.size) { Gap(6.dp); Meta(t(R.string.phase_practice_hint)) }
            }
        }
    }
}

@Composable
fun HajjUmraScreen(go: (Any) -> Unit, back: () -> Unit) = Page(t(R.string.compare_title), back) { p ->
    val rows = listOf(R.string.cmp_time to (R.string.cmp_time_h to R.string.cmp_time_u), R.string.cmp_status to (R.string.cmp_status_h to R.string.cmp_status_u), R.string.cmp_common to (R.string.cmp_common_h to R.string.cmp_common_u), R.string.cmp_own to (R.string.cmp_own_h to R.string.cmp_own_u),
        R.string.cmp_offering to (R.string.cmp_offering_h to R.string.cmp_offering_u), R.string.cmp_end to (R.string.cmp_end_h to R.string.cmp_end_u), R.string.cmp_length to (R.string.cmp_length_h to R.string.cmp_length_u))
    ListPage(p, gap = 14.dp) {
        item { Illustration("h_tawaf", t(R.string.cmp_tawaf)); Gap(6.dp); Meta(t(R.string.cmp_tawaf_text)) }
        item { Illustration("h_sai", t(R.string.cmp_sai)); Gap(6.dp); Meta(t(R.string.cmp_sai_text)) }
        items(rows) { (title, v) ->
            PaperCard(Modifier.fillMaxWidth()) {
                Text(t(title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary); Gap(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { listOf(R.string.hajj to v.first, R.string.umra to v.second).forEach { (h, x) -> Column(Modifier.weight(1f)) { Text(t(h), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary); Text(t(x), style = MaterialTheme.typography.bodyMedium) } } }
            }
        }
        item { Meta(t(R.string.cmp_ref)); Gap(8.dp); Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { OutlinedButton({ go(GuideModuleRoute("hajj")) }, Modifier.weight(1f)) { Text(t(R.string.hajj)) }; OutlinedButton({ go(GuideModuleRoute("umra")) }, Modifier.weight(1f)) { Text(t(R.string.umra)) } } }
    }
}
