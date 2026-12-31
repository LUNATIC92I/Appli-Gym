package com.alquran.domain

import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.random.Random

class ZakatTest {
    private fun n(s: String) = BigDecimal(s)
    private fun same(a: String, b: BigDecimal?) = assertEquals(a, 0, n(a).compareTo(b))
    /** Or à 100 le gramme : seuil de 8500. */
    private fun run(vararg a: Pair<ZakatItem, String>, rules: ZakatRules = ZakatRules.of(null), hawl: HawlState = HawlState.COMPLETE, price: String? = "100", metal: Metal = Metal.GOLD, weight: NisabWeight = NisabWeight.COMMON, decimals: Int = 2) =
        Zakat.compute(ZakatInput(a.associate { it.first to n(it.second) }, metal, weight, price?.let(::n), hawl, rules), decimals)

    @Test fun un_quart_de_dixieme_au_dessus_du_seuil() { val r = run(ZakatItem.CASH to "4000", ZakatItem.BANK to "6000"); assertEquals(ZakatStatus.DUE, r.status); same("8500", r.nisab); same("10000", r.base); same("250", r.due) }
    @Test fun seuil_exact_et_juste_en_dessous() { assertEquals(ZakatStatus.DUE, run(ZakatItem.BANK to "8500").status); val r = run(ZakatItem.BANK to "8499.99"); assertEquals(ZakatStatus.BELOW_NISAB, r.status); same("0", r.due); same("0", r.estimate) }
    @Test fun reference_or_ou_argent_et_deux_estimations() {
        same("595", run(ZakatItem.CASH to "1", price = "1", metal = Metal.SILVER).nisab); same("612.36", run(ZakatItem.CASH to "1", price = "1", metal = Metal.SILVER, weight = NisabWeight.SUBCONTINENT).nisab)
        same("8748", run(ZakatItem.CASH to "1", weight = NisabWeight.SUBCONTINENT).nisab)
    }
    @Test fun annee_lunaire_non_ecoulee_ou_inconnue() { val r = run(ZakatItem.CASH to "10000", hawl = HawlState.NOT_YET); assertEquals(ZakatStatus.HAWL_PENDING, r.status); same("0", r.due); same("250", r.estimate); assertEquals(ZakatStatus.HAWL_UNKNOWN, run(ZakatItem.CASH to "10000", hawl = HawlState.UNKNOWN).status) }
    @Test fun sans_prix_aucun_montant() { for (p in listOf(null, "0")) { val r = run(ZakatItem.CASH to "99999", price = p); assertEquals(ZakatStatus.NO_PRICE, r.status); assertNull(r.nisab); same("0", r.due) } }
    @Test fun dettes_selon_la_regle() {
        val a = arrayOf(ZakatItem.CASH to "20000", ZakatItem.DEBTS to "5000")
        same("15000", run(*a, rules = ZakatRules.of(School.HANAFI)).base); same("20000", run(*a, rules = ZakatRules.of(School.SHAFII)).base)
        same("0", run(ZakatItem.CASH to "100", ZakatItem.DEBTS to "900").base)
    }
    @Test fun bijoux_portes_selon_l_ecole() { val a = arrayOf(ZakatItem.CASH to "9000", ZakatItem.WORN to "1000"); same("10000", run(*a, rules = ZakatRules.of(School.HANAFI)).base); for (s in School.entries - School.HANAFI) same("9000", run(*a, rules = ZakatRules.of(s)).base) }
    @Test fun creances_selon_l_ecole() { val a = arrayOf(ZakatItem.CASH to "9000", ZakatItem.RECEIVABLES to "1000"); same("10000", run(*a, rules = ZakatRules.of(School.SHAFII)).base); same("9000", run(*a, rules = ZakatRules.of(School.HANBALI)).base) }
    @Test fun sommes_recentes() {
        val a = arrayOf(ZakatItem.BANK to "12000", ZakatItem.RECENT to "2000"); same("12000", run(*a, rules = ZakatRules.of(School.HANAFI)).base); same("10000", run(*a, rules = ZakatRules.of(School.MALIKI)).base)
        same("9000", run(ZakatItem.BANK to "500", ZakatItem.RECENT to "2000", ZakatItem.GOODS to "9000", rules = ZakatRules.of(null)).base)
    }
    @Test fun detail_complet_des_lignes() { val r = run(*ZakatItem.entries.map { it to "10" }.toTypedArray()); assertEquals(ZakatItem.entries.toSet(), r.lines.map { it.item }.toSet()); same(r.lines.fold(BigDecimal.ZERO) { s, l -> s + l.amount * BigDecimal(l.effect) }.toPlainString(), r.base) }
    @Test fun arrondi_et_montants_exacts() { same("250.01", run(ZakatItem.CASH to "10000.40").due); same("250", run(ZakatItem.CASH to "10000.40", decimals = 0).due); same("0.3", run(ZakatItem.CASH to "0.1", ZakatItem.BANK to "0.2").base); assertTrue(runCatching { run(ZakatItem.CASH to "-1") }.isFailure) }
    @Test fun metal_pur() { same("7500", Zakat.metalValue(n("100"), Zakat.karats(18), n("100"))); same("925", Zakat.metalValue(n("1000"), n("0.925"), n("1"))) }
    @Test fun annee_lunaire() {
        val s = LocalDate.of(2026, 1, 10); val e = Zakat.hawlEnd(s); val a = HijriDate.of(s); val b = HijriDate.of(e); assertEquals(Triple(a.year + 1, a.month, a.day), Triple(b.year, b.month, b.day)); assertTrue(e.toEpochDay() - s.toEpochDay() in 354..355)
        assertEquals(HawlState.NOT_YET, Zakat.hawl(s, e.minusDays(1))); assertEquals(HawlState.COMPLETE, Zakat.hawl(s, e))
        for (d in 0L..400L) assertTrue(Zakat.hawlEnd(s.plusDays(d)).toEpochDay() - s.plusDays(d).toEpochDay() in 353..356)
    }
    @Test fun montants_saisis() {
        for ((t, v) in listOf("1 500 000" to "1500000", "1500,50" to "1500.5", "1.500.000" to "1500000", "1.500.000,25" to "1500000.25", "1,500.75" to "1500.75", "١٢٣٤٫٥" to "1234.5", "0" to "0", ",5" to "0.5", "12," to "12")) same(v, Amounts.parse(t))
        same("1500", Amounts.parse("1.500", 0)); same("1.5", Amounts.parse("1.500", 2)); same("12.5", Amounts.parse("12,5", 0)); for (t in listOf("", "abc", "-5", ".", "9999999999999999")) assertNull(t, Amounts.parse(t))
    }
    @Test fun zakat_al_fitr() { same("15", Zakat.fitrFood(6, n("2.5"))); same("10500", Zakat.fitrMoney(7, n("1500"), 0)); same("0", Zakat.fitrFood(0, n("3"))) }
}

class GuideTest {
    private val q = (1..14).map { GuideQuestion(it, "s", "q$it", "bon$it", listOf("a$it", "b$it"), "e") }
    @Test fun questions_melangees_sans_perdre_la_reponse() { val r = GuideRules.ask(q, GuideRules.EXAM, Random(3)); assertEquals(10, r.map { it.question.id }.toSet().size); r.forEach { assertEquals(it.question.good, it.choices[it.answer]); assertEquals(3, it.choices.size) }; assertTrue(r.map { it.answer }.toSet().size > 1) }
    @Test fun certificat_seulement_si_tout_est_fait() { assertTrue(GuideRules.certified(12, 12, 8, 10)); assertFalse(GuideRules.certified(12, 11, 10, 10)); assertFalse(GuideRules.certified(12, 12, 7, 10)); assertFalse(GuideRules.certified(0, 0, 0, 0)) }
    @Test fun exercice_toujours_melange() { val l = listOf("a", "b", "c"); repeat(200) { val r = GuideRules.scramble(l, Random(it)); assertNotEquals(l, r); assertEquals(l, r.sorted()) } }
}
