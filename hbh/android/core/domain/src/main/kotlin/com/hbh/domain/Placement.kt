package com.hbh.domain

import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

@Serializable
data class SkillEstimate(val skill: Skill, val score: Double, val answered: Int) {
    val level: Cefr get() = Cefr.of(score.roundToInt().coerceAtLeast(1) - 1)
}

@Serializable
data class PlacementReport(
    val level: Cefr, val estimates: List<SkillEstimate>, val strengths: List<Skill>, val priorities: List<Skill>,
    val writingSample: String?, val speakingMatch: Double?, val takenAt: Long,
)

/**
 * Test adaptatif. Pour chaque compétence, une distribution de probabilité sur sept paliers (0 : avant A1, 6 : C2)
 * est mise à jour après chaque réponse ; l'item suivant est celui qui réduit le plus l'incertitude.
 * Le modèle tient compte de la réponse au hasard (trois options) et de la faute d'inattention.
 */
class PlacementTest(private val items: List<PlacementItem>, private val perSkill: Int = 5) {
    private val skills = listOf(Skill.GRAMMAR, Skill.VOCABULARY, Skill.READING, Skill.LISTENING, Skill.CONSTRUCTION)
    private val belief = skills.associateWith { DoubleArray(LEVELS) { 1.0 / LEVELS } }.toMutableMap()
    private val used = mutableSetOf<String>()
    private val counts = skills.associateWith { 0 }.toMutableMap()

    val total = skills.size * perSkill
    val done get() = counts.values.sum()

    fun next(): PlacementItem? {
        // On alterne les compétences pour qu'une interruption laisse une mesure équilibrée.
        val skill = skills.filter { counts.getValue(it) < perSkill && remaining(it).isNotEmpty() }.minByOrNull { counts.getValue(it) } ?: return null
        return remaining(skill).minBy { expectedEntropy(belief.getValue(skill), it.level) }
    }

    fun answer(item: PlacementItem, correct: Boolean) {
        val skill = item.exercise.skill
        if (!used.add(item.exercise.id)) return
        // Les compétences d'une même personne sont liées : chaque réponse informe aussi, faiblement, les autres.
        for ((other, b) in belief) {
            val weight = if (other == skill) 1.0 else SHARED
            for (t in b.indices) b[t] *= success(t, item.level).let { if (correct) it else 1 - it }.pow(weight)
            val sum = b.sum()
            for (t in b.indices) b[t] /= sum
        }
        counts[skill] = counts.getValue(skill) + 1
    }

    fun report(writingSample: String?, speakingMatch: Double?, now: Long): PlacementReport {
        val estimates = skills.map { SkillEstimate(it, mean(it), counts.getValue(it)) }
        val sorted = estimates.sortedBy { it.score }
        // Médiane : une seule compétence très forte ou très faible ne suffit pas à fixer le niveau.
        val overall = sorted[sorted.size / 2].score
        val avg = estimates.map { it.score }.average()
        return PlacementReport(
            level = Cefr.of(overall.roundToInt().coerceAtLeast(1) - 1), estimates = estimates,
            strengths = sorted.reversed().filter { it.score >= avg + 0.3 }.map { it.skill }.take(2),
            priorities = sorted.take(2).map { it.skill },
            writingSample = writingSample, speakingMatch = speakingMatch, takenAt = now,
        )
    }

    private fun remaining(skill: Skill) = items.filter { it.exercise.skill == skill && it.exercise.id !in used }
    private fun mean(skill: Skill) = belief.getValue(skill).withIndex().sumOf { (i, p) -> i * p }

    private fun success(step: Int, level: Cefr) = GUESS + (1 - GUESS - SLIP) / (1 + exp(-SLOPE * (step - (level.ordinal + 1) + 0.7)))

    /** Incertitude attendue après la question : on choisit l'item le plus informatif. */
    private fun expectedEntropy(b: DoubleArray, level: Cefr): Double = listOf(true, false).sumOf { ok ->
        val joint = b.mapIndexed { t, p -> p * if (ok) success(t, level) else 1 - success(t, level) }
        val sum = joint.sum()
        -joint.filter { it > 1e-12 }.sumOf { it * ln(it / sum) }
    }

    private companion object { const val LEVELS = 7; const val GUESS = 1.0 / 3; const val SLIP = 0.05; const val SLOPE = 4.0; const val SHARED = 0.25 }
}
