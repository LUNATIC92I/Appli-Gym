package com.hbh.domain

enum class PlanKind { REVIEW, LESSON, LISTENING, SPEAKING, READING, WRITING, CORRECTION }

data class PlanBlock(val kind: PlanKind, val minutes: Int, val ref: String?, val reason: String)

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
        fun add(kind: PlanKind, minutes: Int, ref: String?, reason: String) {
            val m = minutes.coerceAtMost(left)
            if (m >= 5) { out += PlanBlock(kind, m, ref, reason); left -= m }
        }
        val share = if (i.minutes <= 15) 5 else 10
        if (i.dueCards > 0) add(PlanKind.REVIEW, share, null, "${i.dueCards} mots à réviser aujourd'hui")
        else add(PlanKind.REVIEW, 5, null, "Nouveaux mots du jour")
        i.nextLesson?.let { add(PlanKind.LESSON, if (i.minutes >= 60) 20 else if (i.minutes >= 30) 15 else 10, it.id, "Prochaine leçon de votre parcours ${it.level}") }
        i.weaknesses.firstOrNull()?.let { add(PlanKind.CORRECTION, 5, it.topic, "Erreurs répétées sur ce point : ${it.errors} sur ${it.attempts}") }
        val order = listOf(Skill.LISTENING to PlanKind.LISTENING, Skill.SPEAKING to PlanKind.SPEAKING, Skill.READING to PlanKind.READING, Skill.WRITING to PlanKind.WRITING)
            .sortedWith(compareBy({ i.mastery[it.first] ?: 0.5 }, { i.lastPractised[it.first] ?: 0 }))
        for ((skill, kind) in order) {
            val m = i.mastery[skill]
            val reason = when {
                m != null && m < 0.6 -> "Compétence à renforcer"
                i.lastPractised[skill] == null -> "Pas encore travaillé"
                else -> "Entretien régulier"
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
