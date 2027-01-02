package com.banaye.domain

enum class MenuKind(val label: String, val description: String) {
    MASS("Prise de masse", "Riche en glucides et en protéines, avec un surplus modéré."),
    LOSS("Perte de poids", "Volume important, beaucoup de légumes, protéines élevées."),
    MAINTAIN("Maintien", "Équilibre entre les familles d'aliments."),
    MUSCLE("Développement musculaire", "Protéines réparties sur quatre repas.")
}
data class Portion(val foodId: String, val grams: Double)
data class DayMenu(val id: String, val name: String, val kind: MenuKind, val meals: Map<Meal, List<Portion>>, val tip: String) {
    val portions get() = meals.values.flatten()
    fun nutrients(f: Map<String, Food>) = portions.map { f.getValue(it.foodId).nutrients(it.grams) }.total()
    /** Ajuste les quantités à un besoin calorique, arrondies à 5 g. */
    fun scaled(f: Map<String, Food>, kcal: Int): DayMenu { val k = (kcal / nutrients(f).kcal).coerceIn(.5, 2.0); return copy(meals = meals.mapValues { (_, l) -> l.map { it.copy(grams = (Math.round(it.grams * k / 5) * 5).coerceAtLeast(5).toDouble()) } }) }
}

object Menus {
    private fun m(id: String, name: String, k: MenuKind, b: String, l: String, s: String, d: String, tip: String) = DayMenu(id, name, k, listOf(Meal.BREAKFAST to b, Meal.LUNCH to l, Meal.SNACK to s, Meal.DINNER to d).associate { (a, t) -> a to t.split(" ").map { it.split(":").let { (f, g) -> Portion(f, g.toDouble()) } } }, tip)
    val all = listOf(
        m("masse_1", "Classique force", MenuKind.MASS, "avoine:90 lait_demi:300 banane:120 beurre_cacahuete:20", "riz_blanc:300 poulet_blanc:160 haricots_verts:150 huile_olive:10", "yaourt_grec:200 amandes:30 dattes:40", "pates:280 boeuf_hache_5:140 tomate:150 parmesan:15 huile_olive:10", "Ajoutez une portion de féculents les jours de séance jambes."),
        m("masse_2", "Saveurs du Sahel", MenuKind.MASS, "millet:250 lait_entier:250 arachides:30 mangue:165", "riz_blanc:280 tilapia:180 gombo:120 oignon:50 huile_arachide:12", "pain_complet:80 oeuf:100 banane:120", "niebe:220 plantain:180 poulet_cuisse:120 tomate:120 huile_arachide:10", "Le niébé apporte à la fois protéines végétales, glucides et fibres."),
        m("perte_1", "Léger et rassasiant", MenuKind.LOSS, "yaourt_grec:200 avoine:40 fraises:150", "poulet_blanc:160 quinoa:150 brocoli:200 huile_olive:8", "pomme:180 cottage:120", "cabillaud:200 courgette:200 pomme_de_terre:200 huile_olive:8", "Commencez chaque repas par les légumes."),
        m("perte_2", "Méditerranéen", MenuKind.LOSS, "pain_complet:60 oeuf:100 tomate:120", "lentilles:180 thon_naturel:120 poivron:120 concombre:100 huile_olive:8", "yaourt_grec:200 orange:130", "dinde_blanc:150 semoule:130 courgette:200 pois_chiches:60 huile_olive:6", "Buvez de l'eau ou du thé sans sucre pendant la journée."),
        m("maintien_1", "Équilibre quotidien", MenuKind.MAINTAIN, "pain_complet:80 oeuf:100 orange:130 lait_demi:200", "riz_complet:200 saumon:130 brocoli:150 huile_olive:8", "yaourt_nature:125 noix:25 pomme:180", "pates_completes:200 poulet_blanc:120 tomate:150 salade:60 huile_olive:10", "Variez les sources de protéines au fil de la semaine."),
        m("maintien_2", "Végétarien", MenuKind.MAINTAIN, "avoine:60 lait_demi:250 myrtilles:100 graines_chia:15", "quinoa:200 pois_chiches:150 poivron:120 avocat:70 huile_olive:5", "yaourt_grec:170 amandes:25 poire:170", "tofu:180 riz_complet:180 champignons:120 epinards:150 sesame:10 huile_olive:8", "Associez céréales et légumineuses dans la journée."),
        m("muscle_1", "Protéines réparties", MenuKind.MUSCLE, "oeuf:150 pain_complet:80 kiwi:75 yaourt_grec:150", "boeuf_rumsteck:160 patate_douce:250 haricots_verts:150 huile_olive:10", "whey:30 banane:120 avoine:50 lait_demi:250", "saumon:140 riz_blanc:220 asperges:120 huile_olive:5", "Visez 25 à 40 g de protéines par repas."),
        m("muscle_2", "Cuisine du quotidien", MenuKind.MUSCLE, "avoine:80 lait_demi:300 whey:25 fraises:100", "poulet_blanc:170 semoule:220 courgette:150 pois_chiches:80 huile_olive:10", "cottage:180 ananas:165 cajou:25", "boeuf_hache_5:140 pomme_de_terre:300 salade:80 haricots_rouges:80 huile_olive:10", "Gardez un repas complet dans les trois heures qui suivent la séance.")
    )
    fun kindFor(g: Goal) = when (g) { Goal.MASS, Goal.STRENGTH -> MenuKind.MASS; Goal.LOSS, Goal.CUT -> MenuKind.LOSS; Goal.COMPLETE -> MenuKind.MUSCLE; else -> MenuKind.MAINTAIN }
}
