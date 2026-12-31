package com.alquran.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.net.Uri
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.alquran.app.R
import com.alquran.data.ContentRepository
import com.alquran.data.UserRepository
import com.alquran.design.LocalArabicUi
import com.alquran.design.PaperCard
import com.alquran.design.ReadingText
import com.alquran.design.SectionTitle
import com.alquran.design.StarNumber
import com.alquran.design.arabicNumerals
import com.alquran.domain.AskedQuestion
import com.alquran.domain.GuideModule
import com.alquran.domain.GuideRules
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import javax.inject.Inject

/** Choix d'une question. La couleur est doublée d'une icône décrite. */
fun LazyListScope.answers(choices: List<String>, answer: Int, chosen: Int, pick: (Int) -> Unit) = itemsIndexed(choices) { i, c ->
    val shown = chosen >= 0; val good = i == answer; val cs = MaterialTheme.colorScheme
    Surface({ pick(i) }, Modifier.fillMaxWidth().testTag("choice_$i"), enabled = !shown, shape = MaterialTheme.shapes.medium, color = if (shown && good) cs.primaryContainer else if (shown && chosen == i) cs.errorContainer else cs.surfaceContainerLow, border = BorderStroke(1.dp, if (shown && good) cs.primary else cs.outlineVariant)) {
        Row(Modifier.padding(14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) { ReadingText(c, Modifier.weight(1f)); if (shown && good) Ic(R.drawable.ic_check, t(R.string.right_answer), tint = cs.primary) else if (shown && chosen == i) Ic(R.drawable.ic_close, t(R.string.wrong_answer), tint = cs.error) }
    }
}

data class ExamState(val module: GuideModule, val questions: List<AskedQuestion> = emptyList(), val index: Int = 0, val chosen: Int = -1, val given: List<Int> = emptyList()) {
    val finished get() = questions.isNotEmpty() && index >= questions.size
    val correct get() = given.indices.count { given[it] == questions[it].answer }
}

@HiltViewModel
class GuideExamViewModel @Inject constructor(saved: SavedStateHandle, private val content: ContentRepository, private val user: UserRepository, progress: GuideProgressSource) : ViewModel() {
    private val id = saved.toRoute<GuideExamRoute>().id
    val state = MutableStateFlow<ExamState?>(null); val progress = progress.of(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    init { start() }
    fun start() { viewModelScope.launch { state.value = ExamState(content.guideModules().first { it.id == id }, GuideRules.ask(content.guideQuestions(id), GuideRules.EXAM)) } }
    fun answer(i: Int) { val s = state.value ?: return; if (s.chosen < 0 && !s.finished) state.value = s.copy(chosen = i, given = s.given + i) }
    fun next() { val s = state.value ?: return; if (s.chosen < 0) return; val n = s.copy(index = s.index + 1, chosen = -1); state.value = n; if (n.finished) viewModelScope.launch { user.saveGuideResult("exam", id, "", n.correct, n.questions.size) } }
}

@Composable
fun GuideExamScreen(go: (Any) -> Unit, back: () -> Unit, vm: GuideExamViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val m by vm.progress.collectAsStateWithLifecycle(); val s = state
    Page(t(R.string.guide_exam), back) { p ->
        if (s == null || s.questions.isEmpty()) { Loading(Modifier.padding(p)); return@Page }
        ListPage(p, gap = 14.dp) {
            if (!s.finished) {
                val q = s.questions[s.index]
                item { Meta(loc(s.module.titleFr, s.module.titleAr)); Gap(6.dp); LinearProgressIndicator({ s.index / s.questions.size.toFloat() }, Modifier.fillMaxWidth(), drawStopIndicator = {}); Gap(6.dp); Meta(t(R.string.done_of, s.index + 1, s.questions.size)) }
                item { ReadingText(q.question.question, size = 21) }
                answers(q.choices, q.answer, s.chosen, vm::answer)
                if (s.chosen >= 0) item { PaperCard(Modifier.fillMaxWidth()) { ReadingText(q.question.explanation) }; Gap(12.dp); Button(vm::next, Modifier.fillMaxWidth().testTag("continue")) { Text(t(if (s.index + 1 == s.questions.size) R.string.see_result else R.string.next)) } }
            } else {
                val ok = GuideRules.passed(s.correct, s.questions.size)
                item {
                    Column(Modifier.fillMaxWidth().padding(top = 24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                        Text(t(R.string.done_of, s.correct, s.questions.size), style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary); Text(t(if (ok) R.string.exam_passed else R.string.exam_failed, GuideRules.PASS_PERCENT), textAlign = TextAlign.Center)
                        m?.let { x -> if (x.certified) Button({ go(CertificateRoute(x.module.id)) }) { Text(t(R.string.see_certificate)) } else if (ok && x.next != null) Meta(t(R.string.certificate_missing, x.steps.size - x.validated.size)) }
                        OutlinedButton(vm::start) { Text(t(R.string.again)) }
                    }
                }
                val wrong = s.questions.indices.filter { s.given[it] != s.questions[it].answer }
                if (wrong.isNotEmpty()) item { SectionTitle(t(R.string.exam_review)) }
                items(wrong) { i -> val q = s.questions[i].question; PaperCard(Modifier.fillMaxWidth(), onClick = { go(GuideStepRoute(q.step)) }) { ReadingText(q.question); Gap(6.dp); ReadingText(q.good, color = MaterialTheme.colorScheme.primary); Gap(4.dp); ReadingText(q.explanation, size = 16, color = MaterialTheme.colorScheme.onSurfaceVariant); Meta(t(R.string.exam_open_step)) } }
            }
        }
    }
}

data class OrderState(val module: GuideModule, val shuffled: List<String>, val placed: Int = 0, val errors: Set<Int> = emptySet(), val wrong: String? = null) { val finished get() = placed == module.order.size; val correct get() = module.order.size - errors.size }

@HiltViewModel
class GuideOrderViewModel @Inject constructor(saved: SavedStateHandle, private val content: ContentRepository, private val user: UserRepository) : ViewModel() {
    private val id = saved.toRoute<GuideOrderRoute>().id; val state = MutableStateFlow<OrderState?>(null)
    init { start() }
    fun start() { viewModelScope.launch { val m = content.guideModules().first { it.id == id }; state.value = OrderState(m, GuideRules.scramble(m.order)) } }
    fun tap(x: String) {
        val s = state.value ?: return; if (s.finished) return
        if (s.module.order[s.placed] != x) { state.value = s.copy(errors = s.errors + s.placed, wrong = x); return }
        val n = s.copy(placed = s.placed + 1, wrong = null); state.value = n
        if (n.finished) viewModelScope.launch { user.saveGuideResult("order", id, "", n.correct, n.module.order.size) }
    }
}

@Composable
fun GuideOrderScreen(back: () -> Unit, vm: GuideOrderViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val s = state; val cs = MaterialTheme.colorScheme
    Page(t(R.string.guide_order), back) { p ->
        if (s == null) { Loading(Modifier.padding(p)); return@Page }
        val order = s.module.order
        ListPage(p, gap = 10.dp) {
            item { ReadingText(s.module.exercise, size = 20); Gap(4.dp); Meta(t(R.string.order_hint)) }
            itemsIndexed(order.take(s.placed)) { i, x -> PaperCard(Modifier.fillMaxWidth(), color = cs.primaryContainer, border = false, padding = 12.dp) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { StarNumber("${i + 1}", size = 34.dp, color = cs.primary); ReadingText(x, Modifier.weight(1f)); Ic(R.drawable.ic_check, tint = cs.primary) } } }
            if (!s.finished) {
                val left = s.shuffled.filter { it !in order.take(s.placed) }
                items(left, key = { it }) { x -> PaperCard(Modifier.fillMaxWidth().testTag("order_${order.indexOf(x)}"), onClick = { vm.tap(x) }, color = if (s.wrong == x) cs.errorContainer else cs.surfaceContainerLow, padding = 14.dp) { ReadingText(x); if (s.wrong == x) Meta(t(R.string.order_wrong), color = cs.onErrorContainer) } }
            } else item { Column(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) { Text(t(if (s.errors.isEmpty()) R.string.order_perfect else R.string.order_done, s.correct, order.size), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center); Button(vm::start) { Text(t(R.string.again)) } } }
        }
    }
}

@HiltViewModel
class CertificateViewModel @Inject constructor(saved: SavedStateHandle, progress: GuideProgressSource) : ViewModel() {
    val state = progress.of(saved.toRoute<CertificateRoute>().id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val message = MutableStateFlow<Int?>(null)
    fun save(c: Context, u: Uri, b: Bitmap) { viewModelScope.launch { message.value = try { withContext(Dispatchers.IO) { c.contentResolver.openOutputStream(u, "w")!!.use { check(b.compress(Bitmap.CompressFormat.PNG, 100, it)) } }; R.string.certificate_saved } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { R.string.export_failed } } }
}

@Composable
fun CertificateScreen(go: (Any) -> Unit, back: () -> Unit, vm: CertificateViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val msg by vm.message.collectAsStateWithLifecycle(); val x = state; val c = LocalContext.current; val ar = LocalArabicUi.current; val name = LocalSettings.current.name
    Page(t(R.string.guide_certificate), back) { p ->
        if (x == null) { Loading(Modifier.padding(p)); return@Page }
        val b = if (x.certified) remember(x, name, ar) { certificate(c, name, if (ar) x.module.titleAr else x.module.titleFr, x.steps.size, x.best!!.correct, x.best.total, x.certifiedAt, ar) } else null
        ListPage(p, gap = 14.dp) {
            if (b == null) {
                item { Text(t(R.string.certificate_how, GuideRules.PASS_PERCENT)) }
                item {
                    val ok = GuideRules.passed(x.best?.correct ?: 0, x.best?.total ?: 0)
                    NavRow(t(R.string.guide_steps_done, x.validated.size, x.steps.size), t(if (x.next == null) R.string.done else R.string.certificate_todo), if (x.next == null) R.drawable.ic_check else R.drawable.ic_school, { go(x.next?.let { GuideLearnRoute(it.id) } ?: GuideModuleRoute(x.module.id)) })
                    NavRow(t(R.string.guide_exam), if (ok) t(R.string.done) else x.best?.let { t(R.string.guide_best, it.correct, it.total) } ?: t(R.string.certificate_todo), if (ok) R.drawable.ic_check else R.drawable.ic_quiz, { go(GuideExamRoute(x.module.id)) })
                }
            } else {
                item { Image(b.asImageBitmap(), t(R.string.certificate_of, loc(x.module.titleFr, x.module.titleAr)), Modifier.fillMaxWidth().testTag("certificate")) }
                item {
                    val out = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { it?.let { u -> vm.save(c, u, b) } }
                    if (name.isBlank()) { Meta(t(R.string.certificate_name_hint)); Gap(8.dp) }
                    Button({ out.launch("al-quran-${x.module.id}.png") }, Modifier.fillMaxWidth()) { Text(t(R.string.certificate_save)) }; msg?.let { Gap(6.dp); Text(t(it), color = MaterialTheme.colorScheme.secondary) }
                }
            }
            item { Meta(t(R.string.certificate_disclaimer)) }
        }
    }
}

/** Certificat pédagogique dessiné hors écran, identique à l'affichage et à l'export. */
fun certificate(c: Context, name: String, module: String, steps: Int, correct: Int, total: Int, at: Long, ar: Boolean): Bitmap {
    val w = 1600; val h = 1130; val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val g = Canvas(b); val conf = android.content.res.Configuration(c.resources.configuration).apply { setLocale(Locale.forLanguageTag(if (ar) "ar" else "fr")) }; val r = c.createConfigurationContext(conf).resources
    val green = 0xFF0A2E23.toInt(); val gold = 0xFFB9975B.toInt(); val ink = 0xFF16201C.toInt(); val font: (Int) -> Typeface = { ResourcesCompat.getFont(c, it)!! }
    val title = font(if (ar) com.alquran.design.R.font.amiri_bold else com.alquran.design.R.font.eb_garamond); val body = font(if (ar) com.alquran.design.R.font.amiri_regular else com.alquran.design.R.font.eb_garamond)
    g.drawColor(0xFFF8F4E9.toInt())
    val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = gold; strokeWidth = 5f }
    g.drawRect(40f, 40f, w - 40f, h - 40f, line); line.strokeWidth = 1.5f; g.drawRect(56f, 56f, w - 56f, h - 56f, line)
    fun star(x: Float, y: Float, s: Float, col: Int) { val p = Path().apply { for (i in 0 until 16) { val a = i * Math.PI / 8 - Math.PI / 2; val q = if (i % 2 == 0) s.toDouble() else s * Math.cos(Math.PI / 4) / Math.cos(Math.PI / 8); val px = (x + q * Math.cos(a)).toFloat(); val py = (y + q * Math.sin(a)).toFloat(); if (i == 0) moveTo(px, py) else lineTo(px, py) }; close() }; g.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }) }
    for (x in listOf(56f, w - 56f)) for (y in listOf(56f, h - 56f)) { star(x, y, 30f, 0xFFF8F4E9.toInt()); star(x, y, 24f, gold) }
    star(w / 2f, 150f, 46f, green); star(w / 2f, 150f, 22f, gold)
    var y = 225f
    fun text(s: String, size: Float, col: Int, f: Typeface, gap: Float, width: Int = 1240) {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; color = col; typeface = f }; val v = if (ar) arabicNumerals(s) else s
        val l = StaticLayout.Builder.obtain(v, 0, v.length, tp, width).setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.05f).build(); g.save(); g.translate((w - width) / 2f, y); l.draw(g); g.restore(); y += l.height + gap
    }
    text("AL-QURAN", 34f, gold, font(com.alquran.design.R.font.eb_garamond), 8f); text(r.getString(R.string.certificate_title), if (ar) 62f else 68f, green, title, 26f)
    if (name.isNotBlank()) { text(r.getString(R.string.certificate_to), 34f, ink, body, 6f); text(name, 60f, ink, title, 20f) }
    text(r.getString(R.string.certificate_body), 34f, ink, body, 8f); text(module, 58f, green, title, 18f)
    val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.forLanguageTag(if (ar) "ar" else "fr")).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
    text(r.getString(R.string.certificate_line, steps, correct, total), 34f, ink, body, 8f); text(date, 34f, ink, body, 0f)
    y = h - 178f; text(r.getString(R.string.certificate_disclaimer), 26f, 0xFF5B645F.toInt(), body, 0f, 1300)
    return b
}

/** Lecture à voix haute des explications françaises par la synthèse vocale du téléphone. Aucun texte arabe, ni verset, ni invocation, ne lui est confié. */
class Speaker(private val context: Context, private val before: () -> Unit) {
    var speaking by mutableStateOf(false); private set
    var unavailable by mutableStateOf(false); private set
    private var tts: TextToSpeech? = null; private var ready = false
    fun toggle(parts: List<String>) { if (speaking) { stop(); return }; before(); speaking = true; unavailable = false; if (ready) speak(parts) else { tts?.shutdown(); tts = TextToSpeech(context.applicationContext) { s -> val v = tts; ready = s == TextToSpeech.SUCCESS && v != null && v.setLanguage(Locale.FRANCE) >= TextToSpeech.LANG_AVAILABLE; if (ready) { if (speaking) speak(parts) } else fail() } } }
    private fun fail() { speaking = false; unavailable = true }
    private fun speak(parts: List<String>) {
        val v = tts ?: return fail(); val l = parts.map(::spoken).filter { it.isNotBlank() }; if (l.isEmpty()) { speaking = false; return }
        v.setOnUtteranceProgressListener(object : UtteranceProgressListener() { override fun onStart(id: String?) {}; override fun onDone(id: String?) { if (id == "${l.lastIndex}") speaking = false }; @Deprecated("Deprecated in Java") override fun onError(id: String?) { fail() } })
        l.forEachIndexed { i, x -> if (v.speak(x, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "$i") == TextToSpeech.ERROR) return fail() }
    }
    fun stop() { speaking = false; tts?.stop() }
    fun close() { speaking = false; tts?.shutdown(); tts = null; ready = false }
    companion object { fun spoken(s: String) = s.replace("ﷺ", ", paix et bénédiction sur lui,").replace(Regex("[\\u0600-\\u06FF\\uFB50-\\uFDFF\\uFE70-\\uFEFF]+"), " ") }
}
@Composable
fun rememberSpeaker(before: () -> Unit): Speaker { val c = LocalContext.current; val s = remember { Speaker(c, before) }; DisposableEffect(s) { onDispose { s.close() } }; return s }
@Composable
fun SpeakButton(s: Speaker, parts: List<String>) { if (LocalArabicUi.current) return; TextButton({ s.toggle(parts) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Ic(if (s.speaking) R.drawable.ic_pause else R.drawable.ic_headphones); Gap(8.dp); Text(t(if (s.speaking) R.string.stop else R.string.speak_explanation)) }; if (s.unavailable) Meta(t(R.string.speak_unavailable)) }
