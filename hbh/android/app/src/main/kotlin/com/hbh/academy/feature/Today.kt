package com.hbh.academy.feature

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.hbh.academy.R
import com.hbh.academy.Route
import com.hbh.academy.common.*
import com.hbh.design.*
import com.hbh.domain.*
import com.hbh.design.R as D

@Composable
fun TodayScreen(l: Learner, go: (String) -> Unit, say: (String) -> Unit) = Screen(
    if (l.profile.name.isBlank()) t(R.string.today) else t(R.string.hello, l.profile.name.substringBefore(" ")), null,
    actions = { IconButton({ go(Route.PROFILE) }) { Icon(painterResource(D.drawable.ic_person), t(R.string.profile)) } },
) {
    HbhCard(color = MaterialTheme.colorScheme.primaryContainer, border = false) {
        Meter(t(R.string.today_goal), l.todayMinutes.toDouble() / l.profile.minutesPerDay, "${l.todayMinutes} / ${l.profile.minutesPerDay} min")
        Muted(if (l.streak > 0) t(R.string.streak_days, l.streak) else t(R.string.streak_zero))
    }
    SectionTitle(t(R.string.todays_plan))
    l.plan.forEach { b ->
        val lesson = b.ref?.let { r -> l.lessons.firstOrNull { it.id == r } }
        val (label, icon, route) = when (b.kind) {
            PlanKind.REVIEW -> Triple(t(R.string.vocabulary), D.drawable.ic_words, Route.WORDS)
            PlanKind.LESSON -> Triple(lesson?.titleFr ?: t(R.string.lesson), D.drawable.ic_learn, Route.lesson(b.ref!!))
            PlanKind.CORRECTION -> Triple(t(R.string.fix_point, lesson?.titleFr.orEmpty()), D.drawable.ic_practice, Route.session(SessionKind.WEAKNESS, b.ref!!))
            PlanKind.LISTENING -> Triple(t(R.string.sk_listening), D.drawable.ic_listen, Route.LISTENING)
            PlanKind.SPEAKING -> Triple(t(R.string.sk_speaking), D.drawable.ic_mic, Route.PRONUNCIATION)
            PlanKind.READING -> Triple(t(R.string.sk_reading), D.drawable.ic_read, Route.READING)
            PlanKind.WRITING -> Triple(t(R.string.sk_writing), D.drawable.ic_write, Route.WRITING)
        }
        val why = when (b.reason) {
            PlanReason.DUE -> t(R.string.why_due, b.a); PlanReason.NEW_WORDS -> t(R.string.why_new); PlanReason.NEXT_LESSON -> t(R.string.why_next, lesson?.level?.name.orEmpty())
            PlanReason.MISTAKES -> t(R.string.why_mistakes, b.a, b.b); PlanReason.WEAK -> t(R.string.why_weak); PlanReason.NEVER -> t(R.string.why_never); PlanReason.UPKEEP -> t(R.string.why_upkeep)
        }
        NavRow(label, why, { go(route) }, icon, "${b.minutes} min")
    }
    l.wordOfDay?.let { w ->
        SectionTitle(t(R.string.word_of_day))
        HbhCard({ go(Route.word(w.id)) }) {
            Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(w.word, style = MaterialTheme.typography.headlineSmall); Muted("${w.ipa}   ${w.fr}") }; SpeakButton(w.word, say) }
            Text(w.example, style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (l.profile.placement == null) NavRow(t(R.string.placement), t(R.string.placement_prompt), { go(Route.PLACEMENT) }, D.drawable.ic_exam)
    // Bilans : proposés à partir de l'activité réelle, jamais imposés.
    val week = l.events.count { it.at > l.now - 7 * SpacedRepetition.DAY && it.type == EventType.EXERCISE }
    val month = l.events.lastOrNull { it.type == EventType.EXAM }?.at ?: l.events.firstOrNull()?.at ?: l.now
    if (week >= 20) NavRow(t(R.string.weekly_review), t(R.string.weekly_review_body, week), { go(Route.PROGRESS) }, D.drawable.ic_progress)
    if (l.now - month > 30 * SpacedRepetition.DAY) NavRow(t(R.string.monthly_exam), t(R.string.monthly_exam_body), { go(Route.EXAMS) }, D.drawable.ic_exam)
}
