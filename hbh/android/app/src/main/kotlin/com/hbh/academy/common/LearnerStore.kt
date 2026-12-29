package com.hbh.academy.common

import com.hbh.data.*
import com.hbh.domain.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.*
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class Learner(
    val profile: LearnerProfile, val events: List<LearningEvent>, val cards: Map<String, CardState>, val saved: List<SavedWordRow>,
    val lessons: List<Lesson>, val words: List<VocabularyItem>, val today: LocalDate, val now: Long,
) {
    val zone: ZoneId get() = ZoneId.systemDefault()
    val passed by lazy { Analytics.passedLessons(events) }
    val streak by lazy { Analytics.streak(events, today, zone) }
    val weaknesses by lazy { Analytics.weaknesses(events) }
    val mastery by lazy { Skill.entries.associateWith { Analytics.mastery(events, it, now) } }
    val retained by lazy { cards.values.count { it.retained } }
    val dueCount by lazy { val ids = words.mapTo(HashSet()) { it.id }; cards.values.count { it.dueAt <= now && it.wordId in ids } }
    val badges by lazy { Achievements.earned(events, retained, streak, lessons) }
    val retainedByDomain by lazy { words.filter { cards[it.id]?.retained == true }.groupingBy { it.domain }.eachCount() }

    /** Première leçon non réussie du niveau courant, puis des niveaux suivants. */
    val nextLesson by lazy { lessons.filter { it.level >= profile.level }.firstOrNull { it.id !in passed } }
    val todayMinutes by lazy { Analytics.minutesPerDay(events, today, zone, 1).first().second }
    val plan by lazy {
        val spoken = setOf(EventType.CONVERSATION, EventType.PRONUNCIATION, EventType.PRESENTATION)
        val last = Skill.entries.mapNotNull { s -> events.lastOrNull { it.skill == s || (s == Skill.SPEAKING && it.type in spoken) }?.let { s to it.at } }.toMap()
        DailyPlanner.build(PlanInput(profile.minutesPerDay, profile.level, dueCount, nextLesson, weaknesses, mastery.mapValues { it.value.mastery }, last, now))
    }

    /** Le mot du jour change à minuit et reste identique toute la journée. */
    val wordOfDay by lazy { words.filter { it.definition.isNotBlank() && it.level >= profile.level }.ifEmpty { words }.let { it.getOrNull((today.toEpochDay() % it.size.coerceAtLeast(1)).toInt()) } }
    fun startOfDay() = today.atStartOfDay(zone).toInstant().toEpochMilli()
}

@Singleton
class LearnerStore @Inject constructor(content: ContentRepository, learning: LearningRepository, prefs: PreferencesRepository, clock: Clock) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val tick = flow { while (true) { emit(clock.millis()); kotlinx.coroutines.delay(60_000) } }

    val state: StateFlow<Learner?> = combine(combine(prefs.profile, learning.events, learning.cards, learning.saved, ::Quad), tick) { q, _ ->
        Learner(q.a, q.b, q.c, q.d, content.lessons(), content.vocabulary(), LocalDate.now(clock), clock.millis())
    }.stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    private data class Quad(val a: LearnerProfile, val b: List<LearningEvent>, val c: Map<String, CardState>, val d: List<SavedWordRow>)
}
