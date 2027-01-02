package com.banaye.domain

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.abs

class DomainTest {
    private val dir = File("../data/src/main/assets")
    private val ex = Json.decodeFromString<List<Exercise>>(File(dir, "exercices.json").readText()).associateBy { it.id }
    private val foods = Json.decodeFromString<List<Food>>(File(dir, "aliments.json").readText()).associateBy { it.id }
    private val programs = Programs.build(ex)

    @Test fun imc_et_classes() {
        assertEquals(24.69, Body.bmi(80.0, 180.0), .01); assertEquals(Body.BmiClass.NORMAL, Body.classify(24.99)); assertEquals(Body.BmiClass.OVER, Body.classify(25.0)); assertEquals(Body.BmiClass.UNDER, Body.classify(18.4)); assertEquals(Body.BmiClass.OBESE3, Body.classify(41.0))
        val (a, b) = Body.healthyRange(180.0); assertEquals(59.9, a, .1); assertEquals(80.7, b, .1)
    }
    @Test fun metabolisme_mifflin() { assertEquals(1780.0, Energy.bmr(Sex.MALE, 80.0, 180.0, 30), .01); assertEquals(1320.25, Energy.bmr(Sex.FEMALE, 60.0, 165.0, 30), .01) }
    @Test fun plan_energetique_coherent() {
        for (g in Goal.entries) for (s in Sex.entries) for (w in listOf(45.0, 70.0, 95.0, 140.0)) for (age in listOf(16, 30, 70)) {
            val p = Energy.plan(s, w, 172.0, age, Activity.MODERATE, g); assertTrue("$g $s $w $age", p.target >= p.bmr - 10 && p.carbs >= 0 && p.protein > 0)
            assertEquals("$g $s $w", p.target.toDouble(), 4.0 * p.protein + 4.0 * p.carbs + 9.0 * p.fat, 20.0)
        }
    }
    @Test fun pas_de_deficit_pour_les_mineurs_ni_en_insuffisance_ponderale() {
        val m = Energy.plan(Sex.MALE, 70.0, 175.0, 16, Activity.LIGHT, Goal.LOSS); assertEquals(m.expenditure.toDouble(), m.target.toDouble(), 6.0); assertNotNull(m.note)
        val u = Energy.plan(Sex.FEMALE, 48.0, 170.0, 30, Activity.LIGHT, Goal.CUT); assertEquals(u.expenditure.toDouble(), u.target.toDouble(), 6.0); assertNotNull(u.note)
        assertEquals(2500, Energy.plan(Sex.MALE, 70.0, 175.0, 30, Activity.LIGHT, Goal.LOSS, 2500).target)
    }
    @Test fun repetition_maximale_et_disques() {
        assertEquals(100.0, Strength.oneRepMax(100.0, 1)!!, .01); assertEquals(125.0, Strength.oneRepMax(100.0, 8)!!, 1.5); assertNull(Strength.oneRepMax(0.0, 5)); assertNull(Strength.oneRepMax(50.0, 30))
        assertEquals(100.0, Strength.loadFor(Strength.oneRepMax(100.0, 8)!!, 8), .1)
        assertEquals(listOf(25.0, 15.0), Strength.plates(100.0, 20.0).perSide); val l = Strength.plates(63.0, 20.0); assertEquals(62.5, l.total, .001); assertEquals(.5, l.missing, .001); assertTrue(Strength.plates(10.0, 20.0).perSide.isEmpty())
    }
    @Test fun double_progression() {
        val e = ex.getValue("developpe_couche"); val p = Prescription(e.id, 3, 8, 12, 90); fun s(w: Double, vararg r: Int) = r.map { DoneSet(w, it) }
        assertNull(Progression.next(emptyList(), e, p).weight); assertEquals(62.5, Progression.next(s(60.0, 12, 12, 12), e, p).weight!!, .01); assertEquals(60.0, Progression.next(s(60.0, 12, 11, 9), e, p).weight!!, .01); assertEquals(55.0, Progression.next(s(60.0, 6, 5, 5), e, p).weight!!, 1.3)
        assertEquals(105.0, Progression.next(s(100.0, 12, 12, 12), ex.getValue("squat"), p).weight!!, .01)
        val plan = Progression.plan(60.0, 2.5, 8); assertEquals(8, plan.size); assertTrue(plan[3].deload && plan[7].deload); assertEquals(75.0 - 2.5, plan[6].load, .01)
    }
    @Test fun regularite_et_tendance() {
        assertEquals(3, Stats.streak(mapOf(10L to 3, 9L to 4, 8L to 3, 7L to 1), 10, 3)); assertEquals(2, Stats.streak(mapOf(10L to 1, 9L to 3, 8L to 3), 10, 3)); assertEquals(0, Stats.streak(emptyMap(), 10, 3))
        assertEquals(-.7, Stats.weeklyTrend((0L..28L step 7).map { it to 80 - it * .1 })!!, .001); assertNull(Stats.weeklyTrend(listOf(0L to 80.0)))
        for ((a, b) in listOf(0.0 to 4.0, 71.2 to 78.9, 0.0 to 12500.0, 0.0 to 1.0)) { val t = Stats.ticks(a, b); assertTrue("$t", t.first() <= a + 1e-9 && t.last() >= b - 1e-9 && t.size in 2..7) }
    }
    @Test fun formats_francais() {
        assertEquals("72,5", fr(72.5)); assertEquals("1\u202f250", fr(1250.0)); assertEquals("\u22120,4", fr(-.4)); assertEquals("80", fr(80.0)); assertEquals("0", fr(-.001)); assertEquals(72.5, parseNumber("72,5")!!, .0); assertNull(parseNumber("abc")); assertNull(parseNumber("NaN"))
        assertEquals("01:05", clock(65)); assertEquals("1:01:05", clock(3665)); assertEquals("45 s", duration(45)); assertEquals("1 h 05", duration(3900)); assertEquals("8 à 12 répétitions", target(8, 12, Mode.REPS)); assertEquals("15 à 30 min", target(900, 1800, Mode.TIME)); assertEquals("45 s", target(45, 45, Mode.TIME))
    }
    @Test fun validation_des_saisies() {
        assertNull(Validation.email("prenom.nom@exemple.org")); assertNotNull(Validation.email("prenom@")); assertNotNull(Validation.email("a b@c.fr")); assertNull(Validation.password("muscle2027")); assertNotNull(Validation.password("court1")); assertNotNull(Validation.password("sanschiffre"))
        assertNull(Validation.name("Aïcha")); assertNotNull(Validation.name(" ")); assertNotNull(Validation.name("<script>")); assertNull(Validation.number("72,5", Limits.weight, "kg")); assertNotNull(Validation.number("725", Limits.weight, "kg"))
    }
    @Test fun bibliotheque_complete() {
        assertEquals(77, ex.size); for (g in MuscleGroup.entries) assertTrue(g.label, ex.values.count { it.group == g } >= 4)
        for (id in listOf("developpe_couche", "developpe_incline", "ecarte_halteres", "tractions", "tirage_horizontal", "souleve_de_terre", "curl_barre", "extension_poulie", "developpe_militaire", "squat", "presse_cuisses", "leg_extension", "gainage", "crunch")) assertTrue(id, id in ex)
        for (e in ex.values) { assertTrue(e.id, e.steps.size >= 3 && e.mistakes.size >= 3 && e.primary.isNotEmpty() && e.min <= e.max && e.met in 2.0..12.0); e.level }
    }
    @Test fun programmes_conformes() {
        assertEquals(28, programs.size); assertEquals(Split.entries.toSet(), programs.map { it.split }.toSet()); assertEquals(28, programs.map { it.id }.toSet().size)
        for (p in programs) {
            assertEquals(p.name, p.level.days, p.days.size); assertEquals(p.days.size, Programs.defaultDays(p.days.size).size)
            for (d in p.days) { assertTrue("${p.name} ${d.name}", d.items.size in 4..7); assertEquals(d.items.size, d.items.map { it.exerciseId }.toSet().size); val m = Programs.minutes(d, ex); assertTrue("${p.name} ${d.name} $m", m in 20..130); for (i in d.items) assertTrue(i.sets in 1..5 && i.min in 1..i.max && i.rest in 20..240) }
            if (p.level == Level.BEGINNER) for (i in p.days.flatMap { it.items }) assertTrue("${p.name} ${i.exerciseId}", ex.getValue(i.exerciseId).levelRank <= if (p.goal == Goal.STRENGTH) 4 else 2)
        }
    }
    @Test fun menus_proches_de_leur_intention() {
        assertEquals(106, foods.size); for (k in MenuKind.entries) assertTrue(Menus.all.count { it.kind == k } >= 2)
        for (m in Menus.all) {
            val n = m.nutrients(foods); assertTrue("${m.name} $n", n.kcal in 1300.0..3600.0); val share = n.protein * 4 / n.kcal; assertTrue("${m.name} protéines $share", share in .14..(.45)); assertTrue("${m.name} lipides", n.fat * 9 / n.kcal in .15..(.42))
            val s = m.scaled(foods, 2400).nutrients(foods); assertTrue("${m.name} ${s.kcal}", abs(s.kcal - 2400) < 90)
        }
        assertTrue(Menus.all.filter { it.kind == MenuKind.LOSS }.all { it.nutrients(foods).kcal < 1800 }); assertTrue(Menus.all.filter { it.kind == MenuKind.MASS }.all { it.nutrients(foods).kcal > 2400 })
    }
}
