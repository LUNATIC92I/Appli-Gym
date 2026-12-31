package com.alquran.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.alquran.app.R
import com.alquran.app.audio.AudioController
import com.alquran.data.ContentRepository
import com.alquran.data.Settings
import com.alquran.data.SettingsRepository
import com.alquran.data.UserRepository
import com.alquran.data.user.DayCount
import com.alquran.design.Palette
import com.alquran.design.PaperCard
import com.alquran.design.PatternBanner
import com.alquran.design.QuranText
import com.alquran.design.ReadingText
import com.alquran.design.SectionTitle
import com.alquran.domain.HijriDate
import com.alquran.domain.HijriEvent
import com.alquran.domain.NextPrayer
import com.alquran.domain.PrayerCalculator
import com.alquran.domain.Reciters
import com.alquran.domain.Streak
import com.alquran.domain.Surah
import com.alquran.domain.Verse
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

data class HomeState(
    val settings: Settings, val today: LocalDate, val verse: Verse, val verseSurah: Surah, val last: Pair<Surah, Int>?, val readToday: Int,
    val week: List<DayCount>, val streak: Int, val dhikrToday: Int, val memorized: Int, val due: Int, val next: NextPrayer?,
)

@HiltViewModel
class HomeViewModel @Inject constructor(private val content: ContentRepository, private val user: UserRepository, settings: SettingsRepository, private val audio: AudioController, private val clock: Clock) : ViewModel() {
    /** Se renouvelle au changement de jour ou de prière. */
    private val ticks = flow { while (true) { emit(clock.millis() / 60_000); delay(30_000) } }
    private val activity = combine(user.dao.readDays(user.today() - 400), user.dao.dhikrDays(user.today() - 400), user.dao.memos()) { r, d, m -> Triple(r, d, m) }
    val state = combine(settings.flow, activity, ticks) { s, (read, dhikr, memos), _ ->
        val today = LocalDate.now(clock); val day = today.toEpochDay()
        val v = content.verseOfDay(day, s.translation)
        HomeState(s, today, v, content.surah(v.ayah.surah), s.lastAyah.takeIf { it > 0 }?.let { content.ref(it) }, read.firstOrNull { it.day == day }?.count ?: 0,
            (day - 6..day).map { d -> DayCount(d, read.firstOrNull { it.day == d }?.count ?: 0) }, Streak.of((read + dhikr).filter { it.count > 0 }.map { it.day }.toSet(), day),
            dhikr.firstOrNull { it.day == day }?.count ?: 0, memos.count { it.step > 0 }, memos.count { it.dueDay <= day },
            s.place?.let { p -> ZoneId.of(p.tz).let { z -> val d = clock.instant().atZone(z).toLocalDate(); PrayerCalculator.next(clock.instant(), PrayerCalculator.day(p.lat, p.lon, d, s.method, s.hanafi, s.offsets), PrayerCalculator.day(p.lat, p.lon, d.plusDays(1), s.method, s.hanafi, s.offsets)) } })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun now() = clock.millis()
    fun hour() = java.time.LocalTime.now(clock).hour
    fun listen(s: HomeState) = audio.play(s.verseSurah, Reciters.of(s.settings.reciter), s.verse.ayah.number, s.verse.ayah.number, speed = s.settings.speed)
}

@Composable
fun HomeScreen(go: (Any) -> Unit, vm: HomeViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val s = state ?: return Loading(Modifier.fillMaxSize())
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), Alignment.TopCenter) {
        LazyColumn(Modifier.fillMaxSize().testTag("home"), verticalArrangement = Arrangement.spacedBy(20.dp), horizontalAlignment = Alignment.CenterHorizontally, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
            item { Header(s, vm::now, go) }
            item { Block { ContinueCard(s, go) } }
            item { Block { SectionTitle(t(R.string.quick_access)); Gap(10.dp); QuickAccess(vm.hour(), go) } }
            item {
                Block {
                    SectionTitle(t(R.string.verse_of_day)); Gap(10.dp)
                    PaperCard(Modifier.fillMaxWidth(), padding = 20.dp) {
                        QuranText(s.verse.ayah.body, 27, Modifier.fillMaxWidth(), align = TextAlign.Center)
                        Gap(6.dp); ReadingText(s.verse.translation.replace(ContentRepository.NOTE, ""), Modifier.fillMaxWidth(), align = TextAlign.Center); Gap(8.dp)
                        Meta(t(R.string.verse_ref, s.verseSurah.label(), s.verse.ayah.key), Modifier.align(Alignment.CenterHorizontally), MaterialTheme.colorScheme.secondary)
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.Center) {
                            IcButton(R.drawable.ic_play_arrow, t(R.string.listen), { vm.listen(s) })
                            IcButton(R.drawable.ic_menu_book, t(R.string.open_verse), { go(ReaderRoute(s.verseSurah.id, s.verse.ayah.number)) })
                            IcButton(R.drawable.ic_auto_stories, t(R.string.tafsir), { go(TafsirRoute(s.verse.ayah.id)) })
                            IcButton(R.drawable.ic_share, t(R.string.share), { context.share(shareVerse(context, s.verse, s.verseSurah, s.settings.translation)) })
                        }
                    }
                }
            }
            item { Block { Journey(s, go) } }
        }
    }
}

@Composable private fun Block(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) = Column(Modifier.widthIn(max = 720.dp).fillMaxWidth().padding(horizontal = 16.dp), content = content)

@Composable
private fun Header(s: HomeState, now: () -> Long, go: (Any) -> Unit) {
    LightStatusIcons()
    val hijri = HijriDate.of(s.today, s.settings.hijriAdjust)
    PatternBanner(Modifier.fillMaxWidth()) {
        Column(Modifier.align(Alignment.Center).widthIn(max = 720.dp).fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("AL-QURAN", Modifier.weight(1f), textAlign = if (com.alquran.design.LocalArabicUi.current) TextAlign.Right else TextAlign.Left, style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.alquran.design.Fonts.Reading, letterSpacing = androidx.compose.ui.unit.TextUnit(2f, androidx.compose.ui.unit.TextUnitType.Sp)), color = Palette.GoldNight)
                IcButton(R.drawable.ic_search, t(R.string.search), { go(SearchRoute) }, tint = Palette.Ivory)
                IcButton(R.drawable.ic_person, t(R.string.profile), { go(ProfileRoute) }, tint = Palette.Ivory)
            }
            Gap(12.dp)
            Text(if (s.settings.name.isBlank()) t(R.string.greeting) else t(R.string.greeting_name, s.settings.name), style = MaterialTheme.typography.headlineMedium, color = Palette.Ivory)
            Gap(4.dp)
            Text(t(R.string.hijri_date, hijri.day, loc(hijri.monthFr, hijri.monthAr), hijri.year), style = MaterialTheme.typography.titleMedium, color = Palette.GoldNight)
            Text(com.alquran.design.num(s.today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(LocalConfiguration.current.locales[0])).replaceFirstChar { it.uppercase() }), style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory.copy(alpha = .8f))
            HijriEvent.on(hijri)?.let { Text(loc(it.fr, it.ar), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium, color = Palette.Ivory) }
            Gap(16.dp)
            Row(Modifier.padding(end = 12.dp).fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Palette.Ivory.copy(alpha = .08f)).clickable { go(PrayersRoute) }.padding(16.dp, 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val n = s.next
                if (n == null) { Text(t(R.string.choose_city_prompt), Modifier.weight(1f), color = Palette.Ivory, style = MaterialTheme.typography.bodyMedium); Ic(R.drawable.ic_chevron_right, tint = Palette.GoldNight) }
                else {
                    var ms by remember { mutableLongStateOf(now()) }
                    LaunchedEffect(n) { while (true) { ms = now(); delay(15_000) } }
                    val min = ((n.at.toEpochMilli() - ms).coerceAtLeast(0) + 59_999) / 60_000
                    Column { Text(t(prayerName(n.prayer)), style = MaterialTheme.typography.titleLarge, color = Palette.Ivory); Text(s.settings.place!!.name, style = MaterialTheme.typography.bodySmall, color = Palette.Ivory.copy(alpha = .75f)) }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(com.alquran.design.num(DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.ROOT).format(n.at.atZone(ZoneId.of(s.settings.place!!.tz)))), style = MaterialTheme.typography.titleLarge, color = Palette.GoldNight)
                        Text(if (min >= 60) t(R.string.in_hours, min / 60, min % 60) else t(R.string.in_minutes, min), style = MaterialTheme.typography.bodySmall, color = Palette.Ivory.copy(alpha = .75f))
                    }
                }
            }
        }
    }
}

/** Icônes système claires sur le bandeau vert sombre, puis retour à l'état précédent. */
@Composable
fun LightStatusIcons() {
    val view = androidx.compose.ui.platform.LocalView.current; val dark = com.alquran.design.LocalDark.current
    androidx.compose.runtime.DisposableEffect(view, dark) {
        val c = (view.context as? android.app.Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view) }
        c?.isAppearanceLightStatusBars = false
        onDispose { c?.isAppearanceLightStatusBars = !dark }
    }
}

@Composable
private fun ContinueCard(s: HomeState, go: (Any) -> Unit) {
    val last = s.last
    PaperCard(Modifier.fillMaxWidth(), onClick = { if (last == null) go(ReaderRoute(1, 1)) else go(ReaderRoute(last.first.id, last.second)) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Ic(R.drawable.ic_menu_book, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Meta(t(if (last == null) R.string.start_reading else R.string.continue_reading))
                Text(if (last == null) t(R.string.surah_fatiha) else t(R.string.surah_verse, last.first.label(), last.second), style = MaterialTheme.typography.titleLarge)
            }
            Ic(R.drawable.ic_chevron_right, tint = MaterialTheme.colorScheme.outline)
        }
        Gap(12.dp)
        val g = s.settings.goalVerses
        LinearProgressIndicator({ (s.readToday / g.toFloat()).coerceAtMost(1f) }, Modifier.fillMaxWidth().height(5.dp), trackColor = MaterialTheme.colorScheme.surfaceVariant, drawStopIndicator = {})
        Gap(6.dp); Meta(if (s.readToday >= g) t(R.string.goal_done, s.readToday) else t(R.string.goal_progress, s.readToday, g))
    }
}

@Composable
private fun QuickAccess(hour: Int, go: (Any) -> Unit) {
    val evening = hour !in 3..14
    val items = listOf(
        Triple(R.drawable.ic_menu_book, t(R.string.quran), QuranRoute as Any), Triple(R.drawable.ic_misbaha, t(if (evening) R.string.evening_zikr else R.string.morning_zikr), DhikrListRoute(if (evening) "zikr_soir" else "zikr_matin")),
        Triple(R.drawable.ic_front_hand, t(R.string.duas), ZikrRoute(1)), Triple(R.drawable.ic_restart_alt, t(R.string.tasbih), TasbihRoute(0)),
        Triple(R.drawable.ic_star, t(R.string.wonders_short), TopicsRoute("wonder")), Triple(R.drawable.ic_history_edu, t(R.string.history), TopicsRoute("history")),
        Triple(R.drawable.ic_auto_stories, t(R.string.guide_short), GuideRoute), Triple(R.drawable.ic_g_kaaba, t(R.string.hajj), GuideModuleRoute("hajj")), Triple(R.drawable.ic_g_scale, t(R.string.zakat), ZakatRoute()),
    )
    items.chunked(3).forEachIndexed { i, row ->
        if (i > 0) Gap(10.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
            row.forEach { (icon, label, route) ->
                PaperCard(Modifier.weight(1f).fillMaxHeight().heightIn(min = 92.dp), onClick = { go(route) }, padding = 12.dp) {
                    Ic(icon, tint = MaterialTheme.colorScheme.primary); Gap(8.dp); Text(label, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun Journey(s: HomeState, go: (Any) -> Unit) {
    SectionTitle(t(R.string.journey)) { TextButton({ go(ProfileRoute) }) { Text(t(R.string.details)) } }
    Gap(6.dp)
    PaperCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Stat(s.streak.toString(), t(R.string.stat_streak), Modifier.weight(1f)); Stat(s.memorized.toString(), t(R.string.stat_memorized), Modifier.weight(1f)); Stat(s.dhikrToday.toString(), t(R.string.stat_dhikr), Modifier.weight(1f))
        }
        Gap(18.dp); WeekBars(s.week, s.settings.goalVerses)
        Gap(6.dp); Meta(t(R.string.week_caption))
    }
    if (s.due > 0) { Gap(10.dp); PaperCard(Modifier.fillMaxWidth(), onClick = { go(ReviewRoute) }) { NavRow(t(R.string.review_due), t(R.string.review_due_count, s.due), R.drawable.ic_school, { go(ReviewRoute) }) } }
}

@Composable
fun Stat(value: String, label: String, modifier: Modifier = Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Text(com.alquran.design.num(value), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary); Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

/** Sept derniers jours, nombre de versets lus. La valeur est écrite, la couleur seule n'informe pas. */
@Composable
fun WeekBars(days: List<DayCount>, goal: Int) {
    val max = maxOf(goal, days.maxOf { it.count }).coerceAtLeast(1); val locale = LocalConfiguration.current.locales[0]
    val fmt = DateTimeFormatter.ofPattern("EEEEE", locale); val description = days.joinToString { "${LocalDate.ofEpochDay(it.day).format(DateTimeFormatter.ofPattern("EEEE", locale))} ${it.count}" }
    Row(Modifier.fillMaxWidth().height(96.dp).clearAndSetSemantics { contentDescription = description }, Arrangement.spacedBy(10.dp), Alignment.Bottom) {
        days.forEach { d ->
            Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.Bottom, Alignment.CenterHorizontally) {
                Text(com.alquran.design.num(d.count), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.padding(vertical = 3.dp).fillMaxWidth().height((52f * d.count / max).coerceAtLeast(2f).dp).background(if (d.count >= goal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = if (d.count == 0) .2f else .55f), RoundedCornerShape(3.dp)))
                Text(LocalDate.ofEpochDay(d.day).format(fmt).uppercase(locale), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
