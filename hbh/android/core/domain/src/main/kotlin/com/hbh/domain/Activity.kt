package com.hbh.domain

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.pow

enum class EventType { EXERCISE, LESSON, REVIEW, LISTENING, READING, CONVERSATION, WRITING, PRONUNCIATION, PRESENTATION, EXAM, PLACEMENT }

/** Journal d'apprentissage en ajout seul : chaque événement a un identifiant unique, la synchronisation est une union sans conflit. */
@Serializable
data class LearningEvent(
    val id: String, val type: EventType, val ref: String, val skill: Skill? = null,
    /** Résultat entre 0 et 1, null lorsque rien n'a été mesuré. */
    val score: Double? = null, val durationMs: Long = 0, val at: Long, val topic: String? = null,
)

data class SkillMastery(val skill: Skill, val mastery: Double?, val measured: Int, val minutes: Int)

data class Weakness(val topic: String, val errors: Int, val attempts: Int) { val rate get() = errors.toDouble() / attempts }

object Analytics {
    const val MIN_MEASURES = 8
    const val LESSON_PASS = 0.7

    /** Réussite pondérée par l'ancienneté (demi-vie de 30 jours). Aucune valeur avant [MIN_MEASURES] réponses. */
    fun mastery(events: List<LearningEvent>, skill: Skill, now: Long): SkillMastery {
        val own = events.filter { it.skill == skill }
        val scored = own.filter { it.score != null }
        val value = if (scored.size < MIN_MEASURES) null else {
            var w = 0.0
            var s = 0.0
            scored.forEach { e ->
                val k = 0.5.pow((now - e.at).coerceAtLeast(0) / (30.0 * SpacedRepetition.DAY))
                w += k
                s += k * e.score!!
            }
            if (w == 0.0) null else s / w
        }
        return SkillMastery(skill, value, scored.size, (own.sumOf { it.durationMs } / 60_000).toInt())
    }

    fun days(events: List<LearningEvent>, zone: ZoneId): Set<LocalDate> = events.mapTo(mutableSetOf()) { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }

    /** Série de jours consécutifs ; la journée en cours ne casse pas la série tant qu'elle n'est pas terminée. */
    fun streak(events: List<LearningEvent>, today: LocalDate, zone: ZoneId): Int {
        val d = days(events, zone)
        var day = if (today in d) today else today.minusDays(1)
        var n = 0
        while (day in d) { n++; day = day.minusDays(1) }
        return n
    }

    fun minutesPerDay(events: List<LearningEvent>, today: LocalDate, zone: ZoneId, span: Int): List<Pair<LocalDate, Int>> {
        val by = events.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }
        return (span - 1 downTo 0).map { today.minusDays(it.toLong()) }.map { d -> d to ((by[d]?.sumOf { it.durationMs } ?: 0) / 60_000).toInt() }
    }

    fun passedLessons(events: List<LearningEvent>): Set<String> =
        events.filter { it.type == EventType.LESSON && (it.score ?: 0.0) >= LESSON_PASS }.mapTo(mutableSetOf()) { it.ref }

    fun weaknesses(events: List<LearningEvent>): List<Weakness> = events
        .filter { it.type == EventType.EXERCISE && it.topic != null && it.score != null }
        .groupBy { it.topic!! }
        .map { (t, l) -> Weakness(t, l.count { it.score!! < 1 }, l.size) }
        .filter { it.errors >= 2 && it.rate >= 0.3 }
        .sortedByDescending { it.errors * it.rate }
}
