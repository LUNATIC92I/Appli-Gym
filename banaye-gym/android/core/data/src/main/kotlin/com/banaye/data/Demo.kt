package com.banaye.data

import com.banaye.domain.*
import java.time.*
import kotlin.random.Random

/** Profil de démonstration. Toutes ces données sont inventées et signalées comme telles dans l'application. */
internal class Demo(private val dao: GymDao, private val catalog: Catalog, private val clock: Clock) {
    private val r = Random(7); private val zone = clock.zone
    suspend fun create(): Long {
        val today = LocalDate.now(clock); val t = today.toEpochDay(); val weeks = 8L
        val id = dao.insert(Account(0, "demo@exemple.invalid", "", "", "Alex", "Démo", today.minusYears(28).minusDays(120).toEpochDay(), Sex.MALE, 178.0, Level.INTERMEDIATE, Goal.MASS, Activity.MODERATE, 80.0, 4, demo = true, createdAt = clock.millis()))
        for (w in 0..weeks) { val k = w.toDouble() / weeks; dao.put(BodyEntry(accountId = id, day = t - 7 * (weeks - w), weight = r1(74.2 + 2.6 * k + r.nextDouble(-.3, .3)), chest = r1(100 + 2.4 * k), waist = r1(82 + .4 * k), arm = r1(35.2 + 1.1 * k), thigh = r1(56.5 + 1.4 * k))) }
        val p = catalog.program("mass_intermediate")!!; val days = Programs.defaultDays(4); val start = today.minusWeeks(weeks).monday(); dao.put(Enrollment(id, p.id, start.toEpochDay(), days.joinToString(",")))
        val base = mapOf("developpe_couche" to 62.5, "developpe_incline" to 50.0, "rowing_barre" to 55.0, "squat" to 80.0, "hip_thrust" to 90.0, "presse_cuisses" to 140.0, "souleve_roumain" to 70.0, "tirage_vertical" to 55.0, "tirage_horizontal" to 52.5, "leg_extension" to 45.0, "leg_curl_allonge" to 40.0, "leg_curl_assis" to 42.5, "mollets_debout" to 70.0, "mollets_assis" to 40.0, "curl_barre" to 27.5, "barre_au_front" to 25.0, "extension_poulie" to 25.0)
        var d = start; while (d < today) {
            val week = Duration.between(start.atStartOfDay(), d.atStartOfDay()).toDays().toInt() / 7; val i = days.indexOf(d.dayOfWeek.value)
            if (i >= 0 && !(week == 3 && i == 2) && !(week == 5 && i == 1)) {
                val at = d.atTime(18, r.nextInt(5, 40)).atZone(zone).toInstant().toEpochMilli(); val day = p.days[i]; val sid = dao.insert(Session(accountId = id, title = day.name, programId = p.id, dayIndex = i, startedAt = at)); var now = at
                val sets = day.items.flatMapIndexed { rank, x ->
                    val e = catalog.byId.getValue(x.exerciseId); val step = if (e.group in setOf(MuscleGroup.QUADS, MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS)) 2.5 else 1.25; val w = if (!e.weighted) 0.0 else Strength.roundLoad((base[e.id] ?: 12.0) + step * week * .8, if (e.id in base) 2.5 else 1.0)
                    (1..x.sets).map { n -> val work = if (e.timed) x.max else 42; now += (work + x.rest) * 1000L; SetLog(sessionId = sid, exerciseId = e.id, rank = rank, number = n, min = x.min, max = x.max, rest = x.rest, weight = w, reps = if (e.timed) 0 else (x.max - (n - 1) / 2 - r.nextInt(0, 2)).coerceAtLeast(x.min), seconds = if (e.timed) x.max else 0, done = true, doneAt = now) }
                }
                dao.insertSets(sets); val sec = (now - at) / 1000; val met = sets.map { catalog.byId.getValue(it.exerciseId).met }.average()
                dao.update(Session(sid, id, day.name, p.id, i, at, now, sec, Energy.burned(met, 75.5, sec).toInt(), sets.sumOf { it.weight * it.reps }, feeling = r.nextInt(3, 6)))
            }
            d = d.plusDays(1)
        }
        val menus = Menus.all.filter { it.kind == MenuKind.MASS }; for (k in 0L..6L) { val m = menus[(k % 2).toInt()].scaled(catalog.foodById, 2750 - (k * 37).toInt()); dao.insertFood(m.meals.filterKeys { k > 0 || it == Meal.BREAKFAST || it == Meal.LUNCH }.flatMap { (meal, l) -> l.map { FoodLog(accountId = id, day = t - k, meal = meal, foodId = it.foodId, grams = it.grams) } }) }
        dao.put(JournalNote(accountId = id, day = t - 2, text = "Bonne séance, le développé couché monte plus facilement. Penser à garder les coudes serrés.", energy = 4, createdAt = clock.millis())); dao.put(JournalNote(accountId = id, day = t - 9, text = "Nuit courte, charges réduites sur les jambes.", energy = 2, createdAt = clock.millis() - 1)); return id
    }
    private fun r1(x: Double) = Math.round(x * 10) / 10.0
}
