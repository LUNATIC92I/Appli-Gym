package com.alquran.domain

import kotlin.random.Random

enum class School { HANAFI, MALIKI, SHAFII, HANBALI }

/** Module du guide pratique. [order] : éléments de l'exercice, dans le bon ordre. */
data class GuideModule(val id: String, val icon: String, val titleFr: String, val titleAr: String, val subtitleFr: String, val subtitleAr: String, val exercise: String, val order: List<String>)
data class GuideStep(val id: String, val module: String, val position: Int, val titleFr: String, val titleAr: String, val illustration: String)
data class Citation(val id: String, val collection: String, val number: Int, val arabic: String, val meaning: String, val gradeFr: String, val gradeAr: String)
data class SchoolViews(val subject: String, val opinions: Map<School, String>, val pages: String)
data class GuideQuestion(val id: Int, val step: String, val question: String, val good: String, val wrong: List<String>, val explanation: String)
data class GuideStepDetail(
    val step: GuideStep, val module: GuideModule, val count: Int, val explanations: List<String>, val actions: List<String>, val conditions: List<String>, val errors: List<String>, val notes: List<String>,
    val dhikr: List<Dhikr>, val passages: List<List<Verse>>, val hadiths: List<Hadith>, val citations: List<Citation>, val schools: List<SchoolViews>, val questions: List<GuideQuestion>,
)
data class GuideHit(val step: GuideStep, val moduleFr: String, val moduleAr: String)

/** Question prête à l'affichage : choix mélangés et position de la bonne réponse. */
data class AskedQuestion(val question: GuideQuestion, val choices: List<String>, val answer: Int)

object GuideRules {
    /** Repère enregistré lorsque l'étape entière est validée. Les actions cochées portent leur rang, à partir de 0. */
    const val STEP = -1
    const val EXAM = 10
    const val PASS_PERCENT = 80

    fun ask(questions: List<GuideQuestion>, count: Int, random: Random = Random.Default): List<AskedQuestion> = questions.shuffled(random).take(count).map { q ->
        val c = (q.wrong + q.good).shuffled(random); AskedQuestion(q, c, c.indexOf(q.good))
    }
    fun passed(correct: Int, total: Int) = total > 0 && correct * 100 >= total * PASS_PERCENT
    /** Certificat pédagogique : toutes les étapes validées et une évaluation réussie. */
    fun certified(steps: Int, validated: Int, bestCorrect: Int, bestTotal: Int) = steps > 0 && validated >= steps && passed(bestCorrect, bestTotal)

    /** Mélange qui ne laisse jamais la liste déjà résolue. */
    fun scramble(items: List<String>, random: Random = Random.Default): List<String> {
        if (items.distinct().size < 2) return items
        var r = items.shuffled(random); while (r == items) r = items.shuffled(random); return r
    }
}
