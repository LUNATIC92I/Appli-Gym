package com.banaye.domain

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class MuscleGroup(val id: String, val label: String) {
    CHEST("pectoraux", "Pectoraux"), BACK("dos", "Dos"), BICEPS("biceps", "Biceps"), TRICEPS("triceps", "Triceps"),
    SHOULDERS("epaules", "Épaules"), ABS("abdominaux", "Abdominaux"), QUADS("quadriceps", "Quadriceps"), HAMSTRINGS("ischios", "Ischio-jambiers"),
    GLUTES("fessiers", "Fessiers"), CALVES("mollets", "Mollets"), FOREARMS("avantbras", "Avant-bras"), CARDIO("cardio", "Cardio");
    companion object { fun of(id: String) = entries.first { it.id == id } }
}

enum class Level(val label: String, val days: Int, val description: String) {
    BEGINNER("Débutant", 3, "Moins de six mois de pratique régulière"),
    INTERMEDIATE("Intermédiaire", 4, "Six mois à deux ans de pratique"),
    ADVANCED("Avancé", 5, "Plus de deux ans, technique maîtrisée"),
    EXPERT("Expert", 6, "Plusieurs années, récupération maîtrisée")
}

/** [energy] : ajustement des calories par rapport au maintien. [protein] et [fat] en grammes par kilo. */
enum class Goal(val label: String, val short: String, val description: String, val energy: Double, val protein: Double, val fat: Double) {
    MASS("Prise de masse musculaire", "Prise de masse", "Construire du muscle avec un léger surplus calorique.", .10, 1.8, 1.0),
    LOSS("Perte de poids", "Perte de poids", "Réduire la masse grasse en préservant le muscle.", -.20, 2.0, .8),
    CUT("Sèche", "Sèche", "Affiner la silhouette en gardant ses charges.", -.15, 2.2, .8),
    STRENGTH("Force", "Force", "Soulever plus lourd sur les mouvements de base.", .05, 1.8, 1.0),
    FITNESS("Remise en forme", "Remise en forme", "Retrouver de l'énergie, de la mobilité et de la régularité.", .0, 1.4, 1.0),
    ENDURANCE("Endurance", "Endurance", "Améliorer le souffle et la résistance musculaire.", .0, 1.5, .9),
    COMPLETE("Développement musculaire complet", "Développement complet", "Développer tout le corps de façon équilibrée.", .05, 1.7, 1.0)
}

enum class Split(val label: String, val description: String) {
    FULL_BODY("FULL BODY", "Tout le corps à chaque séance."),
    PUSH_PULL_LEGS("PUSH / PULL / LEGS", "Poussée, tirage, jambes, en alternance."),
    UPPER_LOWER("UPPER / LOWER", "Haut du corps un jour, bas du corps le suivant."),
    BRO_SPLIT("BRO SPLIT", "Un groupe musculaire principal par séance."),
    CARDIO_FITNESS("CARDIO & FITNESS", "Circuits et travail du souffle.")
}

enum class Sex(val label: String) { MALE("Homme"), FEMALE("Femme"), OTHER("Je préfère ne pas préciser") }

enum class Activity(val label: String, val description: String, val factor: Double) {
    SEDENTARY("Sédentaire", "Travail assis, peu de déplacements", 1.2),
    LIGHT("Légèrement actif", "Marche quotidienne ou 1 à 2 séances par semaine", 1.375),
    MODERATE("Actif", "3 à 4 séances par semaine", 1.55),
    HIGH("Très actif", "5 à 6 séances par semaine", 1.725),
    EXTREME("Extrêmement actif", "Travail physique et entraînement quotidien", 1.9)
}

@Serializable enum class Mode { @SerialName("R") REPS, @SerialName("T") TIME }

@Serializable data class Exercise(
    val id: String, @SerialName("nom") val name: String, @SerialName("groupe") val groupId: String, @SerialName("niveau") val levelRank: Int,
    @SerialName("materiel") val equipment: List<String>, val mode: Mode, @SerialName("series") val sets: Int, val min: Int, val max: Int,
    @SerialName("repos") val rest: Int, val met: Double, @SerialName("charge") val weighted: Boolean,
    @SerialName("principaux") val primary: List<String>, @SerialName("secondaires") val secondary: List<String>,
    @SerialName("depart") val start: String, @SerialName("execution") val steps: List<String>, @SerialName("respiration") val breathing: String,
    @SerialName("erreurs") val mistakes: List<String>, @SerialName("conseil") val tip: String
) {
    val group get() = MuscleGroup.of(groupId)
    val level get() = Level.entries[levelRank - 1]
    val timed get() = mode == Mode.TIME
    val target get() = target(min, max, mode)
}

fun target(min: Int, max: Int, mode: Mode): String = when {
    mode == Mode.REPS -> if (min == max) "$min répétitions" else "$min à $max répétitions"
    min >= 120 -> if (min == max) "${min / 60} min" else "${min / 60} à ${max / 60} min"
    else -> if (min == max) "$min s" else "$min à $max s"
}

@Serializable data class Prescription(val exerciseId: String, val sets: Int, val min: Int, val max: Int, val rest: Int)
data class ProgramDay(val name: String, val focus: String, val items: List<Prescription>)
data class Program(val id: String, val name: String, val goal: Goal, val level: Level, val split: Split, val weeks: Int, val summary: String, val targets: List<String>, val progression: String, val days: List<ProgramDay>) {
    val perWeek get() = days.size
}

@Serializable data class Food(
    val id: String, @SerialName("nom") val name: String, @SerialName("categorie") val category: String, val portion: Double, @SerialName("portionNom") val portionName: String, val usda: Int,
    val kcal: Double, @SerialName("proteines") val protein: Double, @SerialName("glucides") val carbs: Double, @SerialName("lipides") val fat: Double,
    @SerialName("fibres") val fiber: Double = 0.0, @SerialName("sucres") val sugar: Double? = null, @SerialName("satures") val saturated: Double? = null, val sodium: Double? = null
) { fun nutrients(grams: Double) = Nutrients(kcal, protein, carbs, fat, fiber) * (grams / 100) }

data class Nutrients(val kcal: Double = 0.0, val protein: Double = 0.0, val carbs: Double = 0.0, val fat: Double = 0.0, val fiber: Double = 0.0) {
    operator fun plus(o: Nutrients) = Nutrients(kcal + o.kcal, protein + o.protein, carbs + o.carbs, fat + o.fat, fiber + o.fiber)
    operator fun times(k: Double) = Nutrients(kcal * k, protein * k, carbs * k, fat * k, fiber * k)
}
fun Iterable<Nutrients>.total() = fold(Nutrients()) { a, b -> a + b }

enum class Meal(val label: String) { BREAKFAST("Petit déjeuner"), LUNCH("Déjeuner"), SNACK("Collation"), DINNER("Dîner") }
