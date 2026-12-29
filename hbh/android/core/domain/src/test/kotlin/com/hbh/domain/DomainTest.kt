package com.hbh.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

private val json = Json { ignoreUnknownKeys = true }
private fun raw(n: String) = File("../../app/src/main/assets/content/$n.json").readText()
private val lessons by lazy { json.decodeFromString<List<Lesson>>(raw("lessons")) }
private val placement by lazy { json.decodeFromString<List<PlacementItem>>(raw("placement")) }

class ContentTest {
    @Test fun `le programme compte les 87 modules demandes`() {
        assertEquals(mapOf(Cefr.A1 to 15, Cefr.A2 to 15, Cefr.B1 to 15, Cefr.B2 to 15, Cefr.C1 to 15, Cefr.C2 to 12), lessons.groupingBy { it.level }.eachCount())
    }

    @Test fun `chaque reponse officielle est acceptee par le correcteur`() {
        lessons.flatMap { it.exercises }.forEach { x -> x.answers.forEach { assertEquals("${x.id} : $it", Verdict.CORRECT, Grading.grade(x, it)) } }
    }

    @Test fun `la phrase fautive et les mauvaises options sont refusees`() {
        lessons.flatMap { it.exercises }.forEach { x ->
            if (x.kind == ExerciseKind.FIX) assertEquals(x.id, Verdict.WRONG, Grading.grade(x, x.prompt))
            x.options.filter { it !in x.answers }.forEach { assertEquals(x.id, Verdict.WRONG, Grading.grade(x, it)) }
        }
    }

    @Test fun `les mots a ordonner ne sont jamais donnes dans l ordre`() {
        lessons.flatMap { it.exercises }.filter { it.kind == ExerciseKind.ORDER }.forEach {
            val w = Grading.shuffledWords(it)
            assertNotEquals(it.answers.first(), w.joinToString(" "))
            assertEquals(it.answers.first().split(" ").sorted(), w.sorted())
        }
    }

    @Test fun `un examen peut etre construit pour chaque niveau et chaque format`() {
        val li = json.decodeFromString<List<ListeningUnit>>(raw("listening"))
        val re = json.decodeFromString<List<ReadingUnit>>(raw("reading"))
        for (s in ExamStyle.entries) for (l in Cefr.entries) {
            val e = ExamBuilder.build(s, l, lessons, li, re, 1)
            assertTrue("$s $l : ${e.size}", e.size >= 7)
            assertEquals(e.size, e.map { it.id }.toSet().size)
        }
    }
}

class GradingTest {
    private fun x(kind: ExerciseKind, prompt: String, vararg a: String) = Exercise("t", kind, Skill.GRAMMAR, prompt, answers = a.toList())

    @Test fun `contractions, ponctuation et casse sont tolerees`() {
        val e = x(ExerciseKind.TRANSLATE, "Je n'aime pas cela.", "I do not like it.")
        assertEquals(Verdict.CORRECT, Grading.grade(e, "i don\u2019t like it"))
    }

    @Test fun `la majuscule est exigee quand elle est l objet de l exercice`() {
        val e = x(ExerciseKind.FIX, "The course starts on monday.", "The course starts on Monday.")
        assertEquals(Verdict.WRONG, Grading.grade(e, "The course starts on monday"))
        assertEquals(Verdict.CORRECT, Grading.grade(e, "The course starts on Monday"))
    }

    @Test fun `une lettre d ecart est signalee sans etre validee`() =
        assertEquals(Verdict.CLOSE, Grading.grade(x(ExerciseKind.GAP, "The two ___", "hypotheses"), "hypothesis"))

    @Test fun `une reponse vide est fausse`() = assertEquals(Verdict.WRONG, Grading.grade(x(ExerciseKind.GAP, "a ___", "b"), " "))
}

class SpacedRepetitionTest {
    @Test fun `suite SM-2 de reference`() {
        var c = CardState("w")
        val intervals = (1..4).map { c = SpacedRepetition.review(c, Recall.GOOD, 0); c.intervalDays }
        assertEquals(listOf(1, 6, 15, 38), intervals)
        assertEquals(2.5, c.ease, 1e-9)
        assertTrue(c.retained)
    }

    @Test fun `un oubli remet la carte a zero et la facilite reste bornee`() {
        var c = CardState("w", intervalDays = 40, repetitions = 5)
        repeat(20) { c = SpacedRepetition.review(c, Recall.AGAIN, 1000) }
        assertEquals(0, c.repetitions); assertEquals(20, c.lapses); assertEquals(1.3, c.ease, 1e-9)
    }

    @Test fun `la revision la plus recente gagne`() {
        val a = CardState("w", updatedAt = 10)
        val b = CardState("w", updatedAt = 20, repetitions = 3)
        assertEquals(b, SpacedRepetition.merge(a, b)); assertEquals(b, SpacedRepetition.merge(b, a)); assertEquals(a, SpacedRepetition.merge(null, a))
    }
}

class PlacementSimulationTest {
    /** Apprenant simulé : réussit les items jusqu'à son niveau, répond au hasard au-delà. */
    private fun run(level: Int, seed: Int): PlacementReport {
        val r = kotlin.random.Random(seed)
        val t = PlacementTest(placement)
        while (true) { val i = t.next() ?: break; t.answer(i, if (i.level.ordinal <= level) r.nextDouble() < 0.95 else r.nextDouble() < 1.0 / 3) }
        assertEquals(t.total, t.done)
        return t.report(null, null, 0)
    }

    @Test fun `le niveau estime est exact ou voisin`() {
        for (l in 0..5) {
            val res = (1..300).map { run(l, it).level.ordinal }
            val close = res.count { kotlin.math.abs(it - l) <= 1 } / 300.0
            val exact = res.count { it == l } / 300.0
            println("niveau ${Cefr.of(l)} : exact ${(exact * 100).toInt()} %, à un palier près ${(close * 100).toInt()} %")
            assertTrue("niveau $l : $close", close >= 0.95)
            assertTrue("niveau $l exact : $exact", exact >= 0.5)
        }
    }

    @Test fun `tout faux donne A1, tout juste donne C2`() {
        fun all(ok: Boolean) = PlacementTest(placement).let { t -> while (true) { val i = t.next() ?: break; t.answer(i, ok) }; t.report(null, null, 0).level }
        assertEquals(Cefr.A1, all(false)); assertEquals(Cefr.C2, all(true))
    }
}

class PlanAndAnalyticsTest {
    private val now = 1_800_000_000_000L
    private fun e(n: Int, score: Double, skill: Skill = Skill.GRAMMAR, at: Long = now, topic: String? = null) = LearningEvent("$n", EventType.EXERCISE, "x", skill, score, 60_000, at, topic)

    @Test fun `la seance respecte exactement la duree choisie`() {
        for (m in DailyPlanner.DURATIONS) for (due in listOf(0, 12)) for (w in listOf(emptyList(), listOf(Weakness("Articles", 4, 6)))) {
            val p = DailyPlanner.build(PlanInput(m, Cefr.B1, due, lessons.first(), w, emptyMap(), emptyMap(), now))
            assertEquals("$m minutes", m, p.sumOf { it.minutes })
        }
        assertEquals(30, DailyPlanner.build(PlanInput(30, Cefr.C2, 0, null, emptyList(), emptyMap(), emptyMap(), now)).sumOf { it.minutes })
    }

    @Test fun `une ecoute faible passe en premier parmi les competences`() {
        val p = DailyPlanner.build(PlanInput(45, Cefr.B1, 3, lessons.first(), emptyList(), mapOf(Skill.LISTENING to 0.3, Skill.SPEAKING to 0.9, Skill.READING to 0.9, Skill.WRITING to 0.9), emptyMap(), now))
        assertEquals(PlanKind.LISTENING, p.first { it.kind !in setOf(PlanKind.REVIEW, PlanKind.LESSON) }.kind)
    }

    @Test fun `la competence jamais travaillee passe avant celle vue recemment`() {
        val p = DailyPlanner.build(PlanInput(45, Cefr.B1, 3, lessons.first(), emptyList(), emptyMap(), mapOf(Skill.LISTENING to now, Skill.READING to now), now))
        assertEquals(PlanKind.SPEAKING, p.first { it.kind !in setOf(PlanKind.REVIEW, PlanKind.LESSON) }.kind)
    }

    @Test fun `aucune maitrise affichee sans mesures suffisantes`() {
        assertNull(Analytics.mastery((1..7).map { e(it, 1.0) }, Skill.GRAMMAR, now).mastery)
        assertEquals(1.0, Analytics.mastery((1..8).map { e(it, 1.0) }, Skill.GRAMMAR, now).mastery!!, 1e-9)
    }

    @Test fun `les resultats recents pesent davantage`() {
        val old = (1..10).map { e(it, 0.0, at = now - 90 * SpacedRepetition.DAY) }
        assertTrue(Analytics.mastery(old + (11..20).map { e(it, 1.0) }, Skill.GRAMMAR, now).mastery!! > 0.85)
    }

    @Test fun `serie de jours`() {
        val t = LocalDate.of(2026, 12, 29)
        fun at(d: LocalDate) = d.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        val ev = listOf(1L, 2, 3, 5).map { e(it.toInt(), 1.0, at = at(t.minusDays(it))) }
        assertEquals(3, Analytics.streak(ev, t, ZoneOffset.UTC))
        assertEquals(4, Analytics.streak(ev + e(9, 1.0, at = at(t)), t, ZoneOffset.UTC))
    }

    @Test fun `les erreurs repetees sont reperees`() {
        val w = Analytics.weaknesses((1..3).map { e(it, 0.0, topic = "Articles") } + (4..9).map { e(it, 1.0, topic = "Modals") })
        assertEquals(listOf("Articles"), w.map { it.topic })
    }

    @Test fun `un certificat exige des resultats mesures`() {
        val none = Achievements.requirements(CertificatePath.BEGINNER, emptyList(), lessons, emptyMap())
        assertTrue(none.none { it.met })
        val ev = lessons.filter { it.level == Cefr.A1 }.mapIndexed { i, l -> LearningEvent("l$i", EventType.LESSON, l.id, null, 0.8, 0, now) } + LearningEvent("x", EventType.EXAM, "A1", null, 0.75, 0, now)
        assertTrue(Achievements.requirements(CertificatePath.BEGINNER, ev, lessons, emptyMap()).all { it.met })
    }
}

class SpeechTest {
    @Test fun `alignement mot a mot`() {
        val f = SpeechAnalysis.compare("The meeting is on the third of May.", "the meeting on the bird of may", 3000)
        assertEquals(listOf("is", "third"), f.words.filter { it.heard == null }.map { it.expected })
        assertEquals(6.0 / 8, f.recognition, 1e-9); assertEquals(140, f.wordsPerMinute)
    }

    @Test fun `silence`() { val f = SpeechAnalysis.compare("Good morning", "", null); assertEquals(0.0, f.recognition, 0.0); assertNull(f.wordsPerMinute) }
}
