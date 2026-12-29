package com.hbh.domain

enum class Verdict { CORRECT, CLOSE, WRONG }

/** Correction déterministe : elle ne compare qu'aux réponses validées par la rédaction, sans jamais inventer de règle. */
object Grading {
    private val contractions = listOf(
        "can't" to "cannot", "won't" to "will not", "shan't" to "shall not", "n't" to " not",
        "i'm" to "i am", "'re" to " are", "'ve" to " have", "'ll" to " will",
    )

    fun normalise(raw: String, keepCase: Boolean = false): String {
        var s = raw.replace('\u2019', '\'').replace('\u2018', '\'').replace('\u00A0', ' ')
        if (!keepCase) s = s.lowercase()
        contractions.forEach { (a, b) -> s = s.replace(a, b, ignoreCase = true) }
        return s.replace("can not", "cannot").replace(Regex("[.,!?;:\"]"), " ").replace(Regex("\\s+"), " ").trim()
    }

    fun grade(exercise: Exercise, answer: String): Verdict {
        if (answer.isBlank()) return Verdict.WRONG
        if (exercise.options.isNotEmpty()) return if (answer in exercise.answers) Verdict.CORRECT else Verdict.WRONG
        // La casse compte seulement quand la faute à corriger est précisément une majuscule.
        val caseMatters = exercise.kind == ExerciseKind.FIX &&
            exercise.answers.any { it != exercise.prompt && normalise(it) == normalise(exercise.prompt) }
        val given = normalise(answer, caseMatters)
        val expected = exercise.answers.map { normalise(it, caseMatters) }
        return when {
            given in expected -> Verdict.CORRECT
            !caseMatters && given != normalise(exercise.prompt) && expected.any { it.length >= 5 && distance(it, given) == 1 } -> Verdict.CLOSE
            else -> Verdict.WRONG
        }
    }

    fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            prev = cur
        }
        return prev[b.length]
    }

    /** Mots mélangés de façon stable pour un exercice donné, jamais dans l'ordre attendu si la phrase a plus d'un mot. */
    fun shuffledWords(exercise: Exercise): List<String> {
        val words = exercise.answers.first().split(" ")
        if (words.toSet().size < 2) return words
        var seed = exercise.id.hashCode()
        var out: List<String>
        do out = words.shuffled(kotlin.random.Random(seed++)) while (out == words)
        return out
    }
}
