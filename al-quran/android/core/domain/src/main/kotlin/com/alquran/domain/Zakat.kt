package com.alquran.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoUnit

enum class Metal { GOLD, SILVER }
/** Équivalences en grammes de métal pur de vingt dinars et de deux cents dirhams. */
enum class NisabWeight(val gold: String, val silver: String) {
    COMMON("85", "595"), SUBCONTINENT("87.48", "612.36");
    fun grams(m: Metal) = BigDecimal(if (m == Metal.GOLD) gold else silver)
}
enum class HawlState { COMPLETE, NOT_YET, UNKNOWN }

/**
 * Règles appliquées au calcul. Elles sont proposées selon l'école, puis modifiables une à une.
 * [debts] : déduire les dettes. [worn] : compter les bijoux portés. [receivables] : compter dès maintenant les créances recouvrables.
 * [recent] : joindre à la date annuelle les sommes reçues depuis moins d'une année lunaire.
 */
data class ZakatRules(val debts: Boolean, val worn: Boolean, val receivables: Boolean, val recent: Boolean) {
    companion object {
        /** Sans école choisie : avis majoritaire sur les dettes, les bijoux et les sommes récentes, choix prudent pour les créances. */
        fun of(s: School?) = when (s) {
            School.HANAFI -> ZakatRules(debts = true, worn = true, receivables = false, recent = true)
            School.MALIKI -> ZakatRules(debts = true, worn = false, receivables = false, recent = false)
            School.SHAFII -> ZakatRules(debts = false, worn = false, receivables = true, recent = false)
            School.HANBALI -> ZakatRules(debts = true, worn = false, receivables = false, recent = false)
            null -> ZakatRules(debts = true, worn = false, receivables = true, recent = false)
        }
    }
}

enum class ZakatItem { CASH, BANK, GOLD, SILVER, WORN, GOODS, INVESTMENTS, RECEIVABLES, RECENT, DEBTS }
data class ZakatInput(val amounts: Map<ZakatItem, BigDecimal>, val nisabMetal: Metal, val weight: NisabWeight, val pricePerGram: BigDecimal?, val hawl: HawlState, val rules: ZakatRules)
/** [effect] : +1 ajouté, -1 retiré, 0 non pris en compte par la règle choisie. */
data class ZakatLine(val item: ZakatItem, val amount: BigDecimal, val effect: Int)
enum class ZakatStatus { NO_PRICE, BELOW_NISAB, HAWL_PENDING, HAWL_UNKNOWN, DUE }
/** [due] : montant à verser maintenant. [estimate] : le même calcul si l'année lunaire était écoulée. */
data class ZakatResult(val lines: List<ZakatLine>, val base: BigDecimal, val nisab: BigDecimal?, val status: ZakatStatus, val due: BigDecimal, val estimate: BigDecimal)

object Zakat {
    /** Un quart du dixième, soit 2,5 %. Ne concerne que la monnaie, l'or, l'argent et les biens de commerce. */
    val RATE: BigDecimal = BigDecimal("0.025")
    private val ADDED = listOf(ZakatItem.CASH, ZakatItem.BANK, ZakatItem.GOLD, ZakatItem.SILVER, ZakatItem.GOODS, ZakatItem.INVESTMENTS)

    fun compute(i: ZakatInput, decimals: Int = 2): ZakatResult {
        require(i.amounts.values.all { it.signum() >= 0 }) { "Montant négatif" }
        fun v(x: ZakatItem) = i.amounts[x] ?: BigDecimal.ZERO
        val lines = buildList {
            ADDED.forEach { add(ZakatLine(it, v(it), 1)) }
            add(ZakatLine(ZakatItem.WORN, v(ZakatItem.WORN), if (i.rules.worn) 1 else 0))
            add(ZakatLine(ZakatItem.RECEIVABLES, v(ZakatItem.RECEIVABLES), if (i.rules.receivables) 1 else 0))
            // Part des espèces et des comptes : elle ne peut pas dépasser ce qui a été saisi.
            add(ZakatLine(ZakatItem.RECENT, v(ZakatItem.RECENT).min(v(ZakatItem.CASH) + v(ZakatItem.BANK)), if (i.rules.recent) 0 else -1))
            add(ZakatLine(ZakatItem.DEBTS, v(ZakatItem.DEBTS), if (i.rules.debts) -1 else 0))
        }.filter { it.amount.signum() > 0 }
        val base = lines.fold(BigDecimal.ZERO) { s, l -> s + l.amount * BigDecimal(l.effect) }.max(BigDecimal.ZERO)
        val nisab = i.pricePerGram?.takeIf { it.signum() > 0 }?.multiply(i.weight.grams(i.nisabMetal))?.setScale(decimals, RoundingMode.HALF_UP)
        val reached = nisab != null && base >= nisab
        val estimate = if (reached) base.multiply(RATE).setScale(decimals, RoundingMode.HALF_UP) else BigDecimal.ZERO
        val status = when {
            nisab == null -> ZakatStatus.NO_PRICE
            !reached -> ZakatStatus.BELOW_NISAB
            i.hawl == HawlState.NOT_YET -> ZakatStatus.HAWL_PENDING
            i.hawl == HawlState.UNKNOWN -> ZakatStatus.HAWL_UNKNOWN
            else -> ZakatStatus.DUE
        }
        return ZakatResult(lines, base, nisab, status, if (status == ZakatStatus.DUE) estimate else BigDecimal.ZERO, estimate)
    }

    /** Valeur du métal pur contenu : poids x titre x prix. L'or se compte en carats sur 24, l'argent en millièmes. */
    fun metalValue(grams: BigDecimal, fineness: BigDecimal, pricePerGram: BigDecimal, decimals: Int = 2): BigDecimal =
        grams.multiply(fineness).multiply(pricePerGram).setScale(decimals, RoundingMode.HALF_UP)
    fun karats(k: Int): BigDecimal { require(k in 1..24); return BigDecimal(k).divide(BigDecimal(24), 6, RoundingMode.HALF_UP) }

    /** Date à laquelle une année lunaire est écoulée depuis [start]. [adjust] : même correction que le calendrier de l'application. */
    fun hawlEnd(start: LocalDate, adjust: Int = 0): LocalDate = LocalDate.from(HijrahDate.from(start.plusDays(adjust.toLong())).plus(1, ChronoUnit.YEARS)).minusDays(adjust.toLong())
    fun hawl(start: LocalDate, today: LocalDate, adjust: Int = 0) = if (today >= hawlEnd(start, adjust)) HawlState.COMPLETE else HawlState.NOT_YET

    /** Zakat al-Fitr en nourriture : [kilos] par personne. */
    fun fitrFood(people: Int, kilos: BigDecimal): BigDecimal { require(people >= 0 && kilos.signum() >= 0); return kilos.multiply(BigDecimal(people)).stripTrailingZeros() }
    fun fitrMoney(people: Int, perPerson: BigDecimal, decimals: Int = 2): BigDecimal { require(people >= 0 && perPerson.signum() >= 0); return perPerson.multiply(BigDecimal(people)).setScale(decimals, RoundingMode.HALF_UP) }
}

/** Lecture d'un montant saisi : espaces, virgule ou point, chiffres arabes. Renvoie null si le texte n'est pas un montant. */
object Amounts {
    fun parse(text: String, decimals: Int = 2): BigDecimal? {
        val s = buildString { text.forEach { c -> when (c) { in '٠'..'٩' -> append('0' + (c - '٠')); '٫' -> append(','); ' ', '\u00A0', '\u202F', '٬', '\'' -> {}; else -> append(c) } } }
        if (s.isEmpty()) return null
        if (s.any { it !in '0'..'9' && it != ',' && it != '.' } || s.none { it.isDigit() }) return null
        val seps = s.filter { !it.isDigit() }; val last = s.indexOfLast { !it.isDigit() }
        val decimal = when {
            seps.isEmpty() -> false
            seps.length == 1 -> !(decimals == 0 && s.length - last - 1 == 3)       // 1.500 F CFA : un millier, pas une fraction
            else -> seps.last() != seps.first() && seps.count { it == seps.last() } == 1
        }
        val whole = if (decimal) s.substring(0, last).filter { it.isDigit() } else s.filter { it.isDigit() }; val part = if (decimal) s.substring(last + 1) else ""
        if (whole.length > 15) return null
        return BigDecimal(whole.ifEmpty { "0" } + if (part.isEmpty()) "" else ".$part")
    }
}
