package com.banaye.domain

import com.banaye.domain.Goal.*
import com.banaye.domain.Level.*
import com.banaye.domain.Split.*

/**
 * Programmes composés à partir de séances types. L'objectif fixe séries, répétitions et repos ;
 * le niveau fixe le nombre de séances, le volume et la difficulté des exercices.
 */
object Programs {
    private class Session(val name: String, val focus: String, val ids: List<String>)
    private fun s(name: String, focus: String, vararg ids: String) = Session(name, focus, ids.toList())

    private val fullA = s("Full body A", "Corps entier, accent sur les jambes", "goblet_squat", "developpe_couche_halteres", "tirage_horizontal", "elevations_laterales", "curl_halteres", "gainage")
    private val fullB = s("Full body B", "Corps entier, accent sur le dos", "presse_cuisses", "tirage_vertical", "developpe_halteres_assis", "pont_fessier", "extension_poulie", "crunch")
    private val fullC = s("Full body C", "Corps entier, accent sur la poussée", "fentes", "pompes", "rowing_haltere", "leg_curl_allonge", "curl_marteau", "gainage_lateral")
    private val fullD = s("Full body D", "Corps entier, mobilité et gainage", "souleve_jambes_tendues", "developpe_incline", "tirage_visage", "montee_banc", "mollets_debout", "crunch_velo")
    private val strengthA = s("Force A", "Squat et développé couché", "squat", "developpe_couche", "rowing_barre", "gainage")
    private val strengthB = s("Force B", "Soulevé de terre et développé militaire", "souleve_de_terre", "developpe_militaire", "tirage_vertical", "releve_de_jambes")
    private val strengthC = s("Force C", "Squat avant et tirage", "goblet_squat", "developpe_incline", "tractions", "extension_lombaire")
    private val pushA = s("Push A", "Pectoraux, épaules, triceps", "developpe_couche", "developpe_incline", "developpe_halteres_assis", "elevations_laterales", "extension_poulie", "dips_banc")
    private val pushB = s("Push B", "Épaules, haut des pectoraux, triceps", "developpe_militaire", "developpe_couche_halteres", "poulie_vis_a_vis", "elevations_laterales", "extension_nuque", "developpe_serre")
    private val pullA = s("Pull A", "Dos en largeur, biceps", "tractions", "tirage_horizontal", "rowing_haltere", "tirage_visage", "curl_barre", "curl_marteau")
    private val pullB = s("Pull B", "Dos en épaisseur, biceps", "souleve_de_terre", "rowing_barre", "tirage_vertical", "oiseau", "curl_incline", "curl_inverse")
    private val legsA = s("Legs A", "Quadriceps, fessiers, mollets", "squat", "presse_cuisses", "souleve_roumain", "leg_extension", "leg_curl_allonge", "mollets_debout")
    private val legsB = s("Legs B", "Ischio-jambiers, fessiers, mollets", "hip_thrust", "squat_bulgare", "souleve_jambes_tendues", "leg_curl_assis", "abduction_hanche", "mollets_assis")
    private val upperA = s("Upper A", "Haut du corps, accent sur la poussée", "developpe_couche", "tirage_horizontal", "developpe_halteres_assis", "tirage_vertical", "curl_barre", "extension_poulie")
    private val upperB = s("Upper B", "Haut du corps, accent sur le tirage", "rowing_barre", "developpe_incline", "tractions", "elevations_laterales", "curl_marteau", "barre_au_front")
    private val upperC = s("Upper C", "Haut du corps, isolation", "developpe_couche_halteres", "rowing_haltere", "oiseau", "poulie_vis_a_vis", "curl_poulie", "kickback_triceps")
    private val lowerA = s("Lower A", "Bas du corps, accent sur les quadriceps", "squat", "souleve_roumain", "leg_extension", "leg_curl_allonge", "mollets_debout", "gainage")
    private val lowerB = s("Lower B", "Bas du corps, accent sur les fessiers", "hip_thrust", "presse_cuisses", "fentes", "leg_curl_assis", "mollets_assis", "rotation_russe")
    private val lowerC = s("Lower C", "Bas du corps, unilatéral et gainage", "squat_bulgare", "souleve_jambes_tendues", "kickback_poulie", "abduction_hanche", "mollets_unilateral", "crunch_velo")
    private val chest = s("Pectoraux", "Pectoraux sous tous les angles", "developpe_couche", "developpe_incline", "ecarte_halteres", "dips", "poulie_vis_a_vis", "crunch")
    private val back = s("Dos", "Largeur et épaisseur du dos", "souleve_de_terre", "tractions", "rowing_barre", "tirage_horizontal", "tirage_vertical", "extension_lombaire")
    private val shoulders = s("Épaules et trapèzes", "Les trois faisceaux du deltoïde", "developpe_militaire", "elevations_laterales", "oiseau", "elevations_frontales", "tirage_visage", "haussements_epaules")
    private val legs = s("Jambes", "Cuisses, fessiers, mollets", "squat", "presse_cuisses", "souleve_roumain", "leg_extension", "leg_curl_allonge", "mollets_debout")
    private val arms = s("Bras et avant-bras", "Biceps, triceps, avant-bras", "curl_barre", "developpe_serre", "curl_pupitre", "extension_nuque", "curl_marteau", "extension_poulie", "curl_poignets")
    private val cardioA = s("Cardio tapis et circuit", "Souffle et bas du corps", "course_tapis", "goblet_squat", "pompes", "montees_de_genoux", "gainage")
    private val cardioB = s("Circuit brûle-calories", "Intervalles sur tout le corps", "jumping_jacks", "kettlebell_swing", "fentes", "grimpeur", "crunch_velo")
    private val cardioC = s("Vélo et haut du corps", "Endurance douce et renforcement", "velo", "tirage_horizontal", "developpe_couche_halteres", "corde_a_sauter", "gainage_lateral")
    private val cardioD = s("Rameur et jambes", "Endurance complète", "rameur", "presse_cuisses", "pont_fessier", "burpees", "rotation_russe")
    private val cardioE = s("Intervalles avancés", "Haute intensité, récupérations courtes", "corde_a_sauter", "burpees", "kettlebell_swing", "grimpeur", "releve_de_jambes")
    private val cardioF = s("Endurance longue", "Effort continu et gainage", "course_tapis", "velo", "extension_lombaire", "gainage", "marche_du_fermier")

    private class Scheme(val sets: Int, val min: Int, val max: Int, val rest: Int, val isoMin: Int, val isoMax: Int, val isoRest: Int, val weeks: Int, val progression: String)
    private val schemes = mapOf(
        MASS to Scheme(4, 8, 12, 90, 10, 15, 60, 10, "Montez d'abord les répétitions jusqu'au haut de la fourchette sur toutes les séries, puis ajoutez 2,5 kg (5 kg sur les jambes)."),
        LOSS to Scheme(3, 12, 15, 60, 15, 20, 40, 8, "Raccourcissez les repos de 5 secondes chaque semaine avant d'ajouter de la charge."),
        CUT to Scheme(4, 8, 12, 75, 12, 15, 45, 8, "Gardez vos charges : en déficit calorique, les maintenir est déjà un progrès."),
        STRENGTH to Scheme(5, 3, 6, 180, 8, 10, 90, 8, "Ajoutez 2,5 kg par semaine sur les mouvements de base. Une semaine allégée à 80 % toutes les quatre semaines."),
        FITNESS to Scheme(3, 10, 12, 75, 12, 15, 60, 8, "Ajoutez une répétition par série chaque semaine, puis un peu de charge."),
        ENDURANCE to Scheme(3, 15, 20, 45, 15, 25, 30, 8, "Augmentez la durée des efforts de 10 % par semaine au maximum."),
        COMPLETE to Scheme(4, 8, 12, 90, 12, 15, 60, 12, "Alternez une semaine plus lourde et une semaine avec plus de répétitions.")
    )
    private val compound = setOf("developpe_couche", "developpe_incline", "developpe_couche_halteres", "developpe_serre", "developpe_militaire", "developpe_halteres_assis", "tractions", "tirage_vertical", "tirage_horizontal", "rowing_barre", "rowing_haltere", "souleve_de_terre", "souleve_sumo", "squat", "squat_avant", "goblet_squat", "presse_cuisses", "squat_bulgare", "fentes", "souleve_roumain", "hip_thrust", "dips", "montee_banc")
    /** Variantes plus accessibles proposées aux débutants. */
    private val easier = mapOf("squat" to "goblet_squat", "tractions" to "tirage_vertical", "rowing_barre" to "rowing_haltere", "souleve_de_terre" to "souleve_roumain", "developpe_militaire" to "developpe_halteres_assis", "dips" to "dips_banc", "releve_de_jambes" to "crunch", "burpees" to "jumping_jacks", "developpe_serre" to "extension_poulie", "barre_au_front" to "extension_poulie", "kettlebell_swing" to "montees_de_genoux", "squat_bulgare" to "fentes")
    private val harder = mapOf("goblet_squat" to "squat", "pompes" to "dips", "developpe_couche_halteres" to "developpe_couche", "crunch" to "releve_de_jambes", "gainage" to "roue_abdominale", "leg_extension" to "squat_avant", "leg_curl_allonge" to "nordic_curl", "hip_thrust" to "souleve_sumo")

    private fun sessions(goal: Goal, level: Level): Pair<Split, List<Session>> = when (level) {
        BEGINNER -> when (goal) { LOSS -> CARDIO_FITNESS to listOf(cardioA, cardioB, cardioC); ENDURANCE -> CARDIO_FITNESS to listOf(cardioA, cardioC, cardioF); COMPLETE -> PUSH_PULL_LEGS to listOf(pushA, pullA, legsA); STRENGTH -> FULL_BODY to listOf(strengthA, strengthB, strengthC); else -> FULL_BODY to listOf(fullA, fullB, fullC) }
        INTERMEDIATE -> when (goal) { LOSS -> CARDIO_FITNESS to listOf(cardioA, cardioB, cardioC, cardioD); ENDURANCE -> CARDIO_FITNESS to listOf(cardioA, cardioD, cardioC, cardioF); FITNESS -> FULL_BODY to listOf(fullA, fullB, fullC, fullD); STRENGTH -> UPPER_LOWER to listOf(upperA, lowerA, upperB, legsB); else -> UPPER_LOWER to listOf(upperA, lowerA, upperB, lowerB) }
        ADVANCED -> when (goal) { LOSS -> CARDIO_FITNESS to listOf(cardioA, cardioB, cardioD, cardioE, cardioC); ENDURANCE -> CARDIO_FITNESS to listOf(cardioF, cardioB, cardioD, cardioE, cardioA); MASS, COMPLETE -> BRO_SPLIT to listOf(chest, back, legs, shoulders, arms); FITNESS -> FULL_BODY to listOf(fullA, fullB, cardioD, fullC, fullD); else -> PUSH_PULL_LEGS to listOf(pushA, pullA, legsA, upperB, lowerB) }
        EXPERT -> when (goal) { LOSS, ENDURANCE -> CARDIO_FITNESS to listOf(cardioA, cardioE, cardioD, cardioB, cardioC, cardioF); FITNESS -> UPPER_LOWER to listOf(upperA, lowerA, upperB, lowerB, upperC, lowerC); else -> PUSH_PULL_LEGS to listOf(pushA, pullA, legsA, pushB, pullB, legsB) }
    }

    private fun adapt(id: String, level: Level, goal: Goal) = when { level == BEGINNER && !(goal == STRENGTH && id in setOf("squat", "souleve_de_terre", "developpe_militaire", "rowing_barre")) -> easier[id] ?: id; level == EXPERT -> harder[id] ?: id; else -> id }

    private fun prescribe(e: Exercise, goal: Goal, level: Level): Prescription {
        val c = schemes.getValue(goal); val sets = { base: Int -> (base + when (level) { BEGINNER -> -1; EXPERT -> if (goal == STRENGTH) 0 else 1; else -> 0 }).coerceIn(2, 5) }
        return when {
            e.timed && e.max >= 600 -> { val k = when (level) { BEGINNER -> 0.0; INTERMEDIATE -> .35; ADVANCED -> .7; EXPERT -> 1.0 }; val t = ((e.min + (e.max - e.min) * k) / 60).toInt() * 60; Prescription(e.id, 1, t, t, e.rest) }
            e.timed -> { val t = e.min + (e.max - e.min) * level.ordinal / 3; val a = t / 5 * 5; Prescription(e.id, sets(e.sets).coerceAtMost(4), a, a, if (goal == LOSS || goal == ENDURANCE) 30 else e.rest) }
            e.group == MuscleGroup.ABS || e.group == MuscleGroup.CARDIO -> Prescription(e.id, sets(3), e.min, e.max, minOf(e.rest, c.isoRest))
            e.id in compound -> Prescription(e.id, sets(c.sets), c.min, c.max, c.rest)
            e.weighted -> Prescription(e.id, sets(3), c.isoMin, c.isoMax, c.isoRest)
            else -> Prescription(e.id, sets(3), e.min, e.max, c.isoRest)
        }
    }

    private val targets = mapOf(
        MASS to listOf("Atteindre le haut des fourchettes de répétitions avec une bonne technique", "Prendre environ 0,25 à 0,5 % du poids du corps par semaine", "Dormir au moins 7 heures par nuit"),
        LOSS to listOf("Perdre au plus 0,5 à 1 % du poids du corps par semaine", "Bouger tous les jours, même sans séance", "Garder au moins deux séances avec charges par semaine"),
        CUT to listOf("Conserver ses charges pendant toute la durée du programme", "Affiner le tour de taille sans perdre de force", "Répartir les protéines sur la journée"),
        STRENGTH to listOf("Améliorer squat, développé couché et soulevé de terre", "Respecter les repos longs entre les séries lourdes", "Garder une technique identique à chaque répétition"),
        FITNESS to listOf("Installer une routine régulière", "Maîtriser les mouvements de base", "Se sentir plus mobile et moins essoufflé"),
        ENDURANCE to listOf("Tenir un effort continu plus longtemps", "Récupérer plus vite entre les intervalles", "Respirer calmement pendant l'effort"),
        COMPLETE to listOf("Travailler chaque groupe musculaire de façon équilibrée", "Corriger les points faibles", "Progresser en force et en volume")
    )
    private val names = mapOf(MASS to "Masse", LOSS to "Perte de poids", CUT to "Sèche", STRENGTH to "Force", FITNESS to "Remise en forme", ENDURANCE to "Endurance", COMPLETE to "Développement complet")

    fun build(exercises: Map<String, Exercise>): List<Program> = Goal.entries.flatMap { goal ->
        Level.entries.map { level ->
            val (split, sessions) = sessions(goal, level); val c = schemes.getValue(goal)
            Program("${goal.name.lowercase()}_${level.name.lowercase()}", "${names.getValue(goal)} ${level.label.lowercase()}", goal, level, split, c.weeks, "${level.days} séances par semaine pendant ${c.weeks} semaines. ${split.description}", targets.getValue(goal), c.progression,
                sessions.map { s -> ProgramDay(s.name, s.focus, s.ids.map { adapt(it, level, goal) }.distinct().map { prescribe(exercises.getValue(it), goal, level) }) })
        }
    }
    /** Jours conseillés (1 = lundi) selon le nombre de séances. */
    fun defaultDays(n: Int) = when (n) { 1 -> listOf(1); 2 -> listOf(1, 4); 3 -> listOf(1, 3, 5); 4 -> listOf(1, 2, 4, 5); 5 -> listOf(1, 2, 3, 5, 6); 6 -> listOf(1, 2, 3, 4, 5, 6); else -> (1..7).toList() }

    /** Durée estimée : temps sous tension, repos et installation. */
    fun minutes(day: ProgramDay, ex: Map<String, Exercise>) = (day.items.sumOf { p -> val e = ex.getValue(p.exerciseId); val work = if (e.timed) p.max else p.max * 4; p.sets * work + (p.sets - 1) * p.rest + 75 } / 60.0).let { Math.round(it / 5) * 5 }.toInt().coerceAtLeast(10)
}
