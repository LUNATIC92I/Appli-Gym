package com.hbh.academy.feature

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hbh.academy.R
import com.hbh.academy.Route
import com.hbh.academy.common.*
import com.hbh.design.*
import com.hbh.domain.*

@Composable
fun LearnScreen(l: Learner, go: (String) -> Unit) {
    var level by rememberSaveable { mutableStateOf(l.nextLesson?.level ?: l.profile.level) }
    Screen(t(R.string.tab_learn), null) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { Cefr.entries.forEach { Choice(it.name, it == level, { level = it }) } }
        val list = l.lessons.filter { it.level == level }
        val done = list.count { it.id in l.passed }
        Meter(levelName(level), done.toDouble() / list.size, t(R.string.modules_done, done, list.size))
        list.forEach { x ->
            val best = l.events.filter { it.type == EventType.LESSON && it.ref == x.id }.mapNotNull { it.score }.maxOrNull()
            NavRow("${x.order}. ${x.title}", x.titleFr, { go(Route.lesson(x.id)) }, trailing = when { best == null -> null; best >= Analytics.LESSON_PASS -> t(R.string.passed, (best * 100).toInt()); else -> t(R.string.to_redo, (best * 100).toInt()) })
        }
    }
}

@Composable
fun LessonScreen(x: Lesson, english: Boolean, onBack: () -> Unit, onExercises: () -> Unit, say: (String) -> Unit) {
    // En B2 et au-delà, l'explication anglaise est présentée d'abord ; le français reste à portée d'un bouton.
    var french by rememberSaveable { mutableStateOf(!english && x.level < Cefr.B2) }
    Screen(x.title, onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Tag(x.level.name, true); Tag(x.titleFr) }
        Text(x.goal, style = MaterialTheme.typography.titleMedium)
        HbhCard {
            Text(x.explanationEn, style = MaterialTheme.typography.bodyLarge)
            if (french) { HorizontalDivider(); Text(x.explanationFr, style = MaterialTheme.typography.bodyLarge) }
            TextButton({ french = !french }) { Text(t(if (french) R.string.hide_french else R.string.french_explanation)) }
        }
        SectionTitle(t(R.string.examples))
        HbhCard { x.examples.forEach { Bilingual(it.en, it.fr, say) } }
        SectionTitle(t(R.string.pronunciation)); Text(x.pronunciation, style = MaterialTheme.typography.bodyLarge)
        SectionTitle(t(R.string.vocabulary))
        HbhCard { x.words.forEach { w -> Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(w.word, style = MaterialTheme.typography.titleSmall); Muted("${w.ipa}   ${w.fr}") }; SpeakButton(w.word, say) } } }
        PrimaryButton(t(R.string.start_exercises, x.exercises.size), onExercises)
    }
}
