package com.banaye.domain

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/** Limites acceptées à la saisie, pour écarter les fautes de frappe. */
object Limits {
    val age = 14..95; val height = 120.0..230.0; val weight = 30.0..300.0; val girth = 15.0..220.0; val load = 0.0..600.0; val reps = 0..1000; val grams = 1.0..3000.0
}

object Body {
    fun bmi(weightKg: Double, heightCm: Double) = weightKg / (heightCm / 100).let { it * it }
    enum class BmiClass(val label: String, val upTo: Double) {
        UNDER("Insuffisance pondérale", 18.5), NORMAL("Corpulence normale", 25.0), OVER("Surpoids", 30.0), OBESE1("Obésité modérée", 35.0), OBESE2("Obésité sévère", 40.0), OBESE3("Obésité massive", Double.MAX_VALUE)
    }
    fun classify(bmi: Double) = BmiClass.entries.first { bmi < it.upTo }
    /** Intervalle de poids correspondant à un IMC de 18,5 à 25. */
    fun healthyRange(heightCm: Double) = (heightCm / 100).let { h -> 18.5 * h * h to 24.9 * h * h }
}

data class EnergyPlan(val bmr: Int, val expenditure: Int, val target: Int, val protein: Int, val carbs: Int, val fat: Int, val note: String?)

object Energy {
    /** Mifflin-St Jeor (1990). Sans sexe précisé, moyenne des deux constantes. */
    fun bmr(sex: Sex, weightKg: Double, heightCm: Double, age: Int) = 10 * weightKg + 6.25 * heightCm - 5 * age + when (sex) { Sex.MALE -> 5.0; Sex.FEMALE -> -161.0; Sex.OTHER -> -78.0 }

    fun plan(sex: Sex, weightKg: Double, heightCm: Double, age: Int, activity: Activity, goal: Goal, customKcal: Int? = null): EnergyPlan {
        val bmr = bmr(sex, weightKg, heightCm, age); val tdee = bmr * activity.factor; val bmi = Body.bmi(weightKg, heightCm)
        var note: String? = null
        val adjust = when {
            goal.energy < 0 && age < 18 -> { note = "Avant 18 ans, l'application ne propose pas de restriction calorique. Parlez-en à un professionnel de santé."; 0.0 }
            goal.energy < 0 && bmi < 18.5 -> { note = "Votre IMC est déjà bas : aucun déficit n'est appliqué. Un avis médical est conseillé avant de perdre du poids."; 0.0 }
            else -> goal.energy
        }
        val floor = max(bmr, if (sex == Sex.MALE) 1500.0 else 1200.0)
        var target = tdee * (1 + adjust)
        if (target < floor) { target = floor; note = note ?: "L'objectif est relevé à votre métabolisme de base pour éviter une restriction excessive." }
        if (customKcal != null) { target = customKcal.toDouble(); note = "Objectif calorique personnalisé." }
        // Au-delà d'un IMC de 30, les besoins par kilo sont calculés sur un poids de référence.
        val ref = if (bmi > 30) 27 * (heightCm / 100) * (heightCm / 100) else weightKg
        val p = (goal.protein * ref).coerceAtMost(target * .40 / 4); val f = (goal.fat * ref).coerceIn(target * .20 / 9, target * .38 / 9); val c = max(0.0, (target - 4 * p - 9 * f) / 4)
        return EnergyPlan(bmr.roundToInt(), tdee.roundToInt(), (target / 10).roundToInt() * 10, p.roundToInt(), c.roundToInt(), f.roundToInt(), note)
    }
    /** Dépense brute estimée : équivalents métaboliques × poids × durée. */
    fun burned(met: Double, weightKg: Double, seconds: Long) = met * weightKg * seconds / 3600.0
}

object Strength {
    /** Moyenne des formules d'Epley et de Brzycki, fiables jusqu'à une douzaine de répétitions. */
    fun oneRepMax(weight: Double, reps: Int): Double? = when {
        weight <= 0 || reps !in 1..15 -> null
        reps == 1 -> weight
        else -> (weight * (1 + reps / 30.0) + weight * 36 / (37.0 - reps)) / 2
    }
    fun loadFor(oneRepMax: Double, reps: Int): Double { var lo = 0.0; var hi = oneRepMax; repeat(40) { val m = (lo + hi) / 2; if ((oneRepMax(m, reps) ?: 0.0) < oneRepMax) lo = m else hi = m }; return lo }
    data class Zone(val percent: Int, val reps: String, val use: String)
    val zones = listOf(Zone(95, "1 à 2", "Force maximale"), Zone(90, "3 à 4", "Force maximale"), Zone(85, "5 à 6", "Force"), Zone(80, "7 à 8", "Force et volume"), Zone(75, "9 à 10", "Hypertrophie"), Zone(70, "11 à 12", "Hypertrophie"), Zone(60, "15 à 20", "Endurance musculaire"), Zone(50, "20 et plus", "Échauffement, vitesse"))

    val plates = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
    data class Loading(val perSide: List<Double>, val total: Double, val missing: Double)
    /** Disques à placer de chaque côté, du plus lourd au plus léger. */
    fun plates(target: Double, bar: Double): Loading {
        var side = (target - bar) / 2; val out = mutableListOf<Double>()
        if (side < 0) return Loading(emptyList(), bar, target - bar)
        for (p in plates) while (side >= p - 1e-9) { out += p; side -= p }
        val total = bar + 2 * out.sum(); return Loading(out, total, target - total)
    }
    fun roundLoad(x: Double, step: Double = 2.5) = (x / step).roundToInt() * step
}

data class DoneSet(val weight: Double, val reps: Int, val seconds: Int = 0)
data class Suggestion(val weight: Double?, val min: Int, val max: Int, val reason: String)

object Progression {
    /** Double progression : on monte d'abord les répétitions, puis la charge. */
    fun next(last: List<DoneSet>, e: Exercise, p: Prescription): Suggestion {
        if (e.timed) { val best = last.maxOfOrNull { it.seconds } ?: 0; return Suggestion(null, p.min, p.max, if (best >= p.max) "Durée maximale atteinte : passez à une version plus difficile." else if (best > 0) "Dernière fois : $best s. Visez quelques secondes de plus." else "Choisissez une durée que vous tenez avec une bonne posture.") }
        val w = last.maxOfOrNull { it.weight } ?: 0.0
        if (last.isEmpty()) return Suggestion(null, p.min, p.max, if (e.weighted) "Première fois : choisissez une charge qui laisse deux répétitions en réserve." else "Première fois : arrêtez-vous deux répétitions avant l'échec.")
        val reps = last.filter { it.weight >= w - .01 }.map { it.reps }; val step = if (e.group in heavy && "Barre" in e.equipment || "Presse à cuisses" in e.equipment) 5.0 else if ("Barre" in e.equipment) 2.5 else 1.0
        return when {
            !e.weighted -> Suggestion(null, p.min, p.max, if (reps.min() >= p.max) "Haut de la fourchette atteint : ajoutez une série ou ralentissez la descente." else "Dernière fois : ${reps.max()} répétitions. Essayez d'en faire une de plus.")
            reps.size >= p.sets && reps.min() >= p.max -> Suggestion(w + step, p.min, p.max, "Toutes les séries au maximum la dernière fois : ajoutez ${fr(step)} kg.")
            reps.max() < p.min -> Suggestion(Strength.roundLoad(w * .9, if (step < 2) 1.0 else 2.5), p.min, p.max, "Objectif non atteint la dernière fois : baissez un peu la charge.")
            else -> Suggestion(w, p.min, p.max, "Gardez ${fr(w)} kg et ajoutez une répétition par série.")
        }
    }
    private val heavy = setOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.BACK)

    data class Week(val week: Int, val load: Double, val deload: Boolean)
    /** Plan de charge linéaire, avec une semaine allégée toutes les [deloadEvery] semaines. */
    fun plan(start: Double, step: Double, weeks: Int, deloadEvery: Int = 4): List<Week> {
        var w = start; return (1..weeks).map { i -> if (deloadEvery > 0 && i % deloadEvery == 0) Week(i, Strength.roundLoad(w * .8, 1.25), true) else Week(i, w, false).also { w += step } }
    }
    fun change(from: Double, to: Double) = if (from == 0.0) null else (to - from) / from * 100
}

object Stats {
    fun volume(sets: List<DoneSet>) = sets.sumOf { it.weight * it.reps }
    /** Nombre de semaines consécutives atteignant l'objectif, semaine en cours comprise si elle est déjà réussie. [weeks] : séances par indice de semaine. */
    fun streak(weeks: Map<Long, Int>, current: Long, goal: Int): Int { var n = if ((weeks[current] ?: 0) >= goal) 1 else 0; var w = current - 1; while ((weeks[w] ?: 0) >= goal) { n++; w-- }; return n }
    /** Tendance du poids par semaine (régression linéaire). Renvoie null si l'historique est trop court. */
    fun weeklyTrend(points: List<Pair<Long, Double>>): Double? {
        if (points.size < 3 || points.last().first - points.first().first < 7) return null
        val mx = points.map { it.first.toDouble() }.average(); val my = points.map { it.second }.average(); val d = points.sumOf { (it.first - mx) * (it.first - mx) }
        return if (d == 0.0) null else points.sumOf { (it.first - mx) * (it.second - my) } / d * 7
    }
    /** Graduations rondes pour un axe. */
    fun ticks(lo: Double, hi: Double, n: Int = 4): List<Double> {
        val span = (hi - lo).coerceAtLeast(1e-6); var s = Math.pow(10.0, floor(Math.log10(span / n))); while (span / s > n) s *= if ((s / Math.pow(10.0, floor(Math.log10(s) + 1e-9))).roundToInt() == 2) 2.5 else 2.0
        val a = floor(lo / s + 1e-9) * s; val b = ceil(hi / s - 1e-9) * s; return generateSequence(a) { it + s }.takeWhile { it <= b + s / 1000 }.toList()
    }
}

/** Nombre à la française, sans décimale inutile. */
fun fr(x: Double, digits: Int = 2): String {
    val k = Math.pow(10.0, digits.toDouble()); val r = Math.round(abs(x) * k); val i = r / k.toLong(); val d = (r % k.toLong()).toString().padStart(digits, '0').trimEnd('0')
    val s = i.toString().reversed().chunked(3).joinToString("\u202f").reversed(); return (if (x < 0 && r != 0L) "\u2212" else "") + s + if (digits == 0 || d.isEmpty()) "" else ",$d"
}
fun parseNumber(s: String): Double? = s.trim().replace(',', '.').replace("\u202f", "").replace(" ", "").toDoubleOrNull()?.takeIf { it.isFinite() }
fun clock(seconds: Long): String { val s = max(0, seconds); val h = s / 3600; return if (h > 0) "%d:%02d:%02d".format(h, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60) }
fun duration(seconds: Long): String { val m = (seconds / 60.0).roundToInt(); return when { seconds < 60 -> "$seconds s"; m < 60 -> "$m min"; else -> "${m / 60} h ${"%02d".format(m % 60)}" } }

object Validation {
    private val mail = Regex("^[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9-]{1,63}(\\.[A-Za-z0-9-]{1,63})*\\.[A-Za-z]{2,24}$")
    fun email(s: String) = if (mail.matches(s.trim())) null else "Adresse e-mail incorrecte."
    fun password(s: String) = when { s.length < 8 -> "Au moins 8 caractères."; s.none { it.isLetter() } || s.none { it.isDigit() } -> "Utilisez des lettres et au moins un chiffre."; s.length > 128 -> "128 caractères au maximum."; else -> null }
    fun name(s: String) = when { s.isBlank() -> "Champ obligatoire."; s.trim().length > 40 -> "40 caractères au maximum."; s.any { it.isDigit() || it in "<>{}[]|\\/@#" } -> "Caractère non autorisé."; else -> null }
    fun number(s: String, range: ClosedFloatingPointRange<Double>, unit: String) = parseNumber(s).let { if (it != null && it in range) null else "Entre ${fr(range.start)} et ${fr(range.endInclusive)} $unit." }
}
