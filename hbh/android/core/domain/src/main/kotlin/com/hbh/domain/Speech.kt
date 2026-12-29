package com.hbh.domain

import kotlinx.serialization.Serializable

@Serializable data class WordMatch(val expected: String, val heard: String?)

/**
 * Ce que l'appareil peut honnêtement mesurer. [recognition] indique combien de mots attendus ont été reconnus :
 * ce n'est pas une note de prononciation. La prononciation exige un service d'évaluation phonétique (côté serveur).
 */
data class SpeechFeedback(val words: List<WordMatch>, val recognition: Double, val wordsPerMinute: Int?)

object SpeechAnalysis {
    private fun tokens(s: String) = Grading.normalise(s).split(" ").filter { it.isNotBlank() }

    /** Alignement par plus longue sous-suite commune. */
    fun compare(expected: String, heard: String, durationMs: Long?): SpeechFeedback {
        val e = tokens(expected)
        val h = tokens(heard)
        val t = Array(e.size + 1) { IntArray(h.size + 1) }
        for (i in e.indices.reversed()) for (j in h.indices.reversed())
            t[i][j] = if (e[i] == h[j]) 1 + t[i + 1][j + 1] else maxOf(t[i + 1][j], t[i][j + 1])
        val out = mutableListOf<WordMatch>()
        var j = 0
        for (i in e.indices) {
            while (j < h.size && e[i] != h[j] && t[i][j + 1] >= t[i + 1][j] && t[i][j + 1] == t[i][j]) j++
            if (j < h.size && e[i] == h[j]) out += WordMatch(e[i], h[j++]) else out += WordMatch(e[i], null)
        }
        return SpeechFeedback(out, if (e.isEmpty()) 0.0 else t[0][0].toDouble() / e.size, pace(h.size, durationMs))
    }

    fun pace(words: Int, durationMs: Long?): Int? = durationMs?.takeIf { it >= 1000 && words > 0 }?.let { (words * 60_000L / it).toInt() }

    /** Repères indicatifs pour un exposé en anglais. */
    fun paceComment(wpm: Int): String = when {
        wpm < 100 -> "Débit lent : reliez davantage les mots d'une même idée."
        wpm <= 160 -> "Débit confortable pour un auditoire."
        else -> "Débit rapide : marquez une pause avant chaque idée importante."
    }

    val fillers = setOf("um", "uh", "er", "erm", "like", "basically", "actually")
    fun fillerCount(text: String) = tokens(text).count { it in fillers }
}
