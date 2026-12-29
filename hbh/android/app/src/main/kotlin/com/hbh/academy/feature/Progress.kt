package com.hbh.academy.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.hbh.academy.R
import com.hbh.academy.Route
import com.hbh.academy.common.*
import com.hbh.design.*
import com.hbh.domain.*
import java.time.format.TextStyle

@Composable
fun badgeName(b: Badge) = t(
    when (b) {
        Badge.FIRST_WORDS -> R.string.badge_words; Badge.FIRST_CONVERSATION -> R.string.badge_conversation; Badge.SEVEN_DAYS -> R.string.badge_seven; Badge.FIRST_PRESENTATION -> R.string.badge_presentation
        Badge.B1_PATH -> R.string.badge_b1; Badge.B2_PATH -> R.string.badge_b2; Badge.ADVANCED_SPEAKER -> R.string.badge_speaker; Badge.COMMUNICATION_MASTER -> R.string.badge_master
    },
)

@Composable
fun ProgressScreen(l: Learner, go: (String) -> Unit) {
    var month by rememberSaveable { mutableStateOf(false) }
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Screen(t(R.string.tab_progress), null) {
        HbhCard { Muted(t(R.string.estimated_level)); Text(levelName(l.profile.level), style = MaterialTheme.typography.headlineSmall); Muted(t(if (l.profile.placement != null) R.string.level_from_test else R.string.level_declared)) }
        SectionTitle(t(R.string.mastery)); Muted(t(R.string.mastery_note, Analytics.MIN_MEASURES))
        HbhCard { Skill.entries.forEach { s -> val m = l.mastery.getValue(s); if (s != Skill.CONSTRUCTION) Meter(skillName(s), m.mastery, if (m.mastery == null) t(R.string.n_measures, m.measured, Analytics.MIN_MEASURES) else percent(m.mastery)) } }
        SectionTitle(t(R.string.activity)); Muted(t(R.string.activity_note))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) { Choice(t(R.string.week), !month, { month = false }); Choice(t(R.string.month), month, { month = true }) }
        val bars = if (!month) Analytics.minutesPerDay(l.events, l.today, l.zone, 7).map { (d, m) -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) to m }
        else Analytics.minutesPerDay(l.events, l.today, l.zone, 28).chunked(7).map { w -> "${w.first().first.dayOfMonth}/${w.first().first.monthValue}" to w.sumOf { it.second } }
        HbhCard { Bars(bars, " min", t(R.string.activity) + " : " + bars.joinToString(", ") { "${it.first} ${it.second} min" }) }
        HbhCard {
            Meter(t(R.string.words_retained), l.retained.toDouble() / l.words.size, "${l.retained} / ${l.words.size}")
            Meter(t(R.string.lessons_passed), l.passed.size.toDouble() / l.lessons.size, "${l.passed.size} / ${l.lessons.size}")
            Text(t(R.string.streak_days, l.streak)); Text(t(R.string.total_time, l.events.sumOf { it.durationMs } / 60_000))
        }
        if (l.weaknesses.isNotEmpty()) { SectionTitle(t(R.string.recurring_errors)); l.weaknesses.take(3).forEach { w -> l.lessons.firstOrNull { it.id == w.topic }?.let { x -> NavRow(x.titleFr, t(R.string.why_mistakes, w.errors, w.attempts), { go(Route.session(SessionKind.WEAKNESS, x.id)) }) } } }
        SectionTitle(t(R.string.badges))
        HbhCard { Badge.entries.forEach { b -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(badgeName(b), Modifier.weight(1f)); Muted(t(if (b in l.badges) R.string.earned else R.string.not_yet)) } } }
        NavRow(t(R.string.certificates), t(R.string.certificates_sub), { go(Route.CERTIFICATES) }, com.hbh.design.R.drawable.ic_certificate)
    }
}
