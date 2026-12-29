package com.hbh.domain

enum class PlanKind { REVIEW, LESSON, LISTENING, SPEAKING, READING, WRITING, CORRECTION }

enum class PlanReason { DUE, NEW_WORDS, NEXT_LESSON, MISTAKES, WEAK, NEVER, UPKEEP }

data class PlanBlock(val kind: PlanKind, val minutes: Int, val ref: String?, val reason: PlanReason, val a: Int = 0, val b: Int = 0)

data class PlanInput(
    val minutes: Int, val level: Cefr, val dueCards: Int, val nextLesson: Lesson?, val weaknesses: List<Weakness>,
    val mastery: Map<Skill, Double?>, val lastPractised: Map<Skill, Long>, val now: Long,
)

/** Compose une séance équilibrée. Chaque bloc porte la raison de sa présence, affichée à l'apprenant. */
object DailyPlanner {
    val DURATIONS = listOf(15, 30, 45, 60, 90)

    fun build(i: PlanInput): List<PlanBlock> {
        val out = mutableListOf<PlanBlock>()
        var left = i.minutes
        fun add(kind: PlanKind, minutes: Int, ref: String?, reason: PlanReason, a: Int = 0, b: Int = 0) {
            val m = minutes.coerceAtMost(left)
            if (m >= 5) { out += PlanBlock(kind, m, ref, reason, a, b); left -= m }
        }
        val share = if (i.minutes <= 15) 5 else 10
        if (i.dueCards > 0) add(PlanKind.REVIEW, share, null, PlanReason.DUE, i.dueCards)
        else add(PlanKind.REVIEW, 5, null, PlanReason.NEW_WORDS)
        i.nextLesson?.let { add(PlanKind.LESSON, if (i.minutes >= 60) 20 else if (i.minutes >= 30) 15 else 10, it.id, PlanReason.NEXT_LESSON) }
        i.weaknesses.firstOrNull()?.let { add(PlanKind.CORRECTION, 5, it.topic, PlanReason.MISTAKES, it.errors, it.attempts) }
        val order = listOf(Skill.LISTENING to PlanKind.LISTENING, Skill.SPEAKING to PlanKind.SPEAKING, Skill.READING to PlanKind.READING, Skill.WRITING to PlanKind.WRITING)
            .sortedWith(compareBy({ i.mastery[it.first] ?: 0.5 }, { i.lastPractised[it.first] ?: 0L }))
        for ((skill, kind) in order) {
            val m = i.mastery[skill]
            val reason = when {
                m != null && m < 0.6 -> PlanReason.WEAK
                i.lastPractised[skill] == null -> PlanReason.NEVER
                else -> PlanReason.UPKEEP
            }
            add(kind, if (i.minutes >= 60) 15 else 10, null, reason)
        }
        if (left > 0 && out.isNotEmpty()) {
            val k = out.indexOfFirst { it.kind == PlanKind.LESSON }.coerceAtLeast(0)
            out[k] = out[k].copy(minutes = out[k].minutes + left)
        }
        return out
    }
}
