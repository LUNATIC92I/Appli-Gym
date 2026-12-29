package com.hbh.domain

import kotlin.math.roundToInt

enum class Recall(val quality: Int) { AGAIN(1), HARD(3), GOOD(4), EASY(5) }

data class CardState(
    val wordId: String,
    val ease: Double = 2.5,
    val intervalDays: Int = 0,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val dueAt: Long = 0,
    val updatedAt: Long = 0,
) {
    /** Un mot est considéré comme retenu lorsqu'il a été rappelé après au moins trois semaines d'intervalle. */
    val retained get() = intervalDays >= 21
}

/** SM-2 (P. Wozniak, 1987) : quatre boutons de rappel au lieu de l'échelle de 0 à 5. */
object SpacedRepetition {
    const val DAY = 86_400_000L

    fun review(card: CardState, recall: Recall, now: Long): CardState {
        val q = recall.quality
        val ease = (card.ease + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))).coerceAtLeast(1.3)
        if (q < 3) return card.copy(ease = ease, intervalDays = 0, repetitions = 0, lapses = card.lapses + 1, dueAt = now + 10 * 60_000, updatedAt = now)
        val interval = when (card.repetitions) {
            0 -> 1
            1 -> 6
            else -> (card.intervalDays * ease).roundToInt().coerceAtLeast(card.intervalDays + 1)
        }
        return card.copy(ease = ease, intervalDays = interval, repetitions = card.repetitions + 1, dueAt = now + interval * DAY, updatedAt = now)
    }

    /** Fusion entre appareils : la révision la plus récente l'emporte. */
    fun merge(local: CardState?, remote: CardState): CardState = if (local == null || remote.updatedAt > local.updatedAt) remote else local
}
