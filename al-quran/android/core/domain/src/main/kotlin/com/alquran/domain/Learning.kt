package com.alquran.domain

import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

data class ReviewState(val step: Int, val ease: Double, val intervalDays: Int, val dueDay: Long)
enum class Recall { FORGOT, HARD, GOOD, EASY }

/** Répétition espacée simple, dérivée de SM-2 : un oubli ramène au lendemain, une réussite allonge l'intervalle. */
object Spacing {
    const val LEARNED_DAYS = 21
    fun start(today: Long) = ReviewState(0, 2.5, 0, today)
    fun next(s: ReviewState, r: Recall, today: Long): ReviewState {
        if (r == Recall.FORGOT) return ReviewState(0, max(1.3, s.ease - 0.2), 1, today + 1)
        val ease = (s.ease + when (r) { Recall.HARD -> -0.15; Recall.EASY -> 0.1; else -> 0.0 }).coerceIn(1.3, 3.0)
        val days = when (s.step) {
            0 -> if (r == Recall.EASY) 3 else 1
            1 -> if (r == Recall.HARD) 2 else 4
            else -> max(s.intervalDays + 1, (s.intervalDays * if (r == Recall.HARD) 1.2 else ease).roundToInt())
        }.coerceAtMost(180)
        return ReviewState(s.step + 1, ease, days, today + days)
    }
}

object Streak {
    /** Jours consécutifs jusqu'à aujourd'hui. Une journée en cours non commencée n'interrompt pas la série. */
    fun of(days: Set<Long>, today: Long): Int {
        var d = if (today in days) today else today - 1
        var n = 0
        while (d in days) { n++; d-- }
        return n
    }
}

enum class QuizKind { NEXT_VERSE, WHICH_SURAH, MISSING_WORD, SURAH_FACTS, MEANING }
/** [arabic] : l'énoncé [prompt] est un texte coranique. Les choix sont tous extraits de la base, jamais rédigés. */
data class Question(val kind: QuizKind, val prompt: String, val choices: List<String>, val answer: Int, val arabicChoices: Boolean, val ayah: Int, val surah: Int)

/** Exercices construits uniquement à partir des versets et des traductions publiés. */
class QuizFactory(private val verses: List<Verse>, private val surahs: List<Surah>, private val random: Random = Random.Default, private val all: List<Verse> = verses) {
    private val byId = all.associateBy { it.ayah.id }
    /** Versets de même texte dans tout le Coran : ils rendraient une question ambiguë. */
    private val twins by lazy { all.groupBy { SearchText.arabic(it.ayah.body) } }
    private fun same(v: Verse) = twins[SearchText.arabic(v.ayah.body)].orEmpty()

    fun build(kinds: Set<QuizKind>, count: Int): List<Question> {
        val out = mutableListOf<Question>(); val seen = mutableSetOf<Pair<QuizKind, Int>>()
        var guard = 0
        while (out.size < count && guard++ < count * 40) {
            val q = make(kinds.random(random)) ?: continue
            if (seen.add(q.kind to (if (q.kind == QuizKind.SURAH_FACTS) q.surah else q.ayah))) out += q
        }
        return out
    }

    private fun make(k: QuizKind): Question? = when (k) {
        QuizKind.NEXT_VERSE -> nextVerse()
        QuizKind.WHICH_SURAH -> whichSurah()
        QuizKind.MISSING_WORD -> missingWord()
        QuizKind.SURAH_FACTS -> facts()
        QuizKind.MEANING -> meaning()
    }

    private fun options(answer: String, pool: Sequence<String>): Pair<List<String>, Int>? {
        val norm = SearchText.arabic(answer).ifEmpty { answer }
        val wrong = pool.filter { (SearchText.arabic(it).ifEmpty { it }) != norm }.distinctBy { SearchText.arabic(it).ifEmpty { it } }.take(3).toList()
        if (wrong.size < 3) return null
        val all = (wrong + answer).shuffled(random)
        return all to all.indexOf(answer)
    }
    private fun draws() = generateSequence { (if (verses.size < 40) all else verses).random(random) }.take(400)

    private fun nextVerse(): Question? {
        val v = verses.random(random); val n = byId[v.ayah.id + 1]?.takeIf { it.ayah.surah == v.ayah.surah } ?: return null
        if (same(v).size > 1) return null
        val (c, a) = options(n.ayah.body, draws().map { it.ayah.body }) ?: return null
        return Question(QuizKind.NEXT_VERSE, v.ayah.body, c, a, true, v.ayah.id, v.ayah.surah)
    }
    private fun whichSurah(): Question? {
        val v = verses.random(random); if (v.ayah.body.count { it == ' ' } < 3) return null
        if (same(v).any { it.ayah.surah != v.ayah.surah }) return null
        val s = surahs.first { it.id == v.ayah.surah }
        val (c, a) = options(s.nameAr, generateSequence { surahs.random(random).nameAr }.take(60)) ?: return null
        return Question(QuizKind.WHICH_SURAH, v.ayah.body, c, a, true, v.ayah.id, s.id)
    }
    private fun missingWord(): Question? {
        val v = verses.random(random); val w = QuranWords.of(v.ayah.body)
        val at = w.indices.filter { SearchText.arabic(w[it]).length >= 3 }
        if (w.size < 4 || at.isEmpty()) return null
        val i = at.random(random)
        val pool = draws().flatMap { QuranWords.of(it.ayah.body).asSequence() }.filter { SearchText.arabic(it).length >= 3 }.map(::bare)
        val (c, a) = options(bare(w[i]), pool) ?: return null
        return Question(QuizKind.MISSING_WORD, w.toMutableList().also { it[i] = BLANK }.joinToString(" "), c, a, true, v.ayah.id, v.ayah.surah)
    }
    /** Mot sans signe de pause ni de division, pour ne pas donner d'indice. */
    private fun bare(w: String) = w.split(' ').first { SearchText.arabic(it).isNotEmpty() }
    private fun facts(): Question? {
        val s = surahs.random(random)
        val (c, a) = options(s.ayahCount.toString(), generateSequence { surahs.random(random).ayahCount.toString() }.take(60)) ?: return null
        return Question(QuizKind.SURAH_FACTS, s.nameAr, c, a, false, s.firstAyah, s.id)
    }
    private fun meaning(): Question? {
        val v = verses.random(random); if (v.translation.length !in 25..220) return null
        val wrong = draws().map { it.translation }.filter { it.length in 25..220 && it != v.translation }.distinct().take(3).toList()
        if (wrong.size < 3 || all.count { it.translation == v.translation } > 1) return null
        val all = (wrong + v.translation).shuffled(random)
        return Question(QuizKind.MEANING, v.ayah.body, all, all.indexOf(v.translation), false, v.ayah.id, v.ayah.surah)
    }
    companion object { const val BLANK = "ـــــ" }
}

/** Texte à compléter : masque une part croissante des mots, de façon stable pour un même niveau. */
object Masking {
    fun hidden(words: Int, level: Int, seed: Int): Set<Int> {
        if (level <= 0) return emptySet()
        val n = if (level >= 4) words else (words * level / 4).coerceAtLeast(1)
        return (0 until words).shuffled(Random(seed)).take(n).toSet()
    }
}

/** Programme débutant : sourates courtes, puis passages usuels, dans un ordre pédagogique usuel. */
data class Lesson(val id: String, val surah: Int, val from: Int, val to: Int)
object BeginnerProgram {
    val lessons: List<Lesson> = listOf(1, 112, 113, 114, 108, 103, 110, 111, 109, 107, 106, 105, 102, 104, 101, 99, 95, 94, 93, 97, 98, 100, 92, 91, 87, 86, 85, 88, 90, 89, 84, 82, 81, 80, 83, 79, 78)
        .map { Lesson("s$it", it, 1, 0) } + Lesson("kursi", 2, 255, 255) + Lesson("baqara_fin", 2, 285, 286) + Lesson("kahf", 18, 1, 10)
}
