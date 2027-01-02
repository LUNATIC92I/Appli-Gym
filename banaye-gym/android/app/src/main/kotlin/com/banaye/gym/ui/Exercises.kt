package com.banaye.gym.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.banaye.domain.*
import java.text.Normalizer

fun fold(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").replace('\u2019', '\'')
fun List<Exercise>.search(q: String): List<Exercise> { val w = fold(q).split(" ").filter { it.isNotBlank() }; return if (w.isEmpty()) this else filter { e -> val t = fold("${e.name} ${e.group.label} ${e.primary.joinToString(" ")} ${e.equipment.joinToString(" ")}"); w.all { it in t } } }

@Composable fun Groups(nav: Nav, vm: TrainingViewModel = hiltViewModel()) {
    var q by rememberSaveable { mutableStateOf("") }; val all = vm.catalog.exercises; val counts = remember { all.groupingBy { it.groupId }.eachCount() }; val bottom = 24.dp + LocalBottom.current
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text("Exercices", Modifier.padding(16.dp, 12.dp), style = T.hero); Field(q, { q = it.take(40) }, "Rechercher un exercice ou un muscle", Modifier.padding(horizontal = 16.dp), ime = ImeAction.Search)
        if (q.isNotBlank()) { val r = remember(q) { all.search(q) }; LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, bottom), verticalArrangement = Arrangement.spacedBy(10.dp)) { if (r.isEmpty()) item { Empty(Icons.Rounded.SearchOff, "Aucun exercice trouvé", "Essayez un nom de muscle ou de matériel, par exemple haltères.") }; items(r, { it.id }) { ExerciseRow(it) { nav.exercise(it.id) } } } }
        else LazyVerticalGrid(GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, bottom), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(MuscleGroup.entries, { it.id }) { g -> Box(Modifier.clip(RoundedCornerShape(18.dp)).press({ nav.to("groupe/${g.id}") })) { GroupImage(g.id, Modifier.fillMaxWidth().aspectRatio(.86f)); Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, C.black.copy(alpha = .9f)))).padding(14.dp, 24.dp, 14.dp, 12.dp)) { Text(g.label, style = T.title); Text("${counts[g.id] ?: 0} exercices", style = T.small, color = C.soft) } } } }
    }
}
@Composable fun ExerciseRow(e: Exercise, trailing: @Composable () -> Unit = { Icon(Icons.Rounded.ChevronRight, null, tint = C.grey) }, sub: String? = null, onClick: () -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.card).press(onClick).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) { ExercisePoster(e, Modifier.size(88.dp)); Column(Modifier.weight(1f).padding(12.dp, 8.dp)) { Text(e.name, style = T.item); Text(sub ?: "${e.level.label}, ${e.equipment.joinToString().lowercase()}", style = T.small) }; trailing() }

@Composable fun ExerciseList(nav: Nav, id: String, vm: TrainingViewModel = hiltViewModel()) {
    val g = MuscleGroup.entries.firstOrNull { it.id == id } ?: return Missing(nav); val all = vm.catalog.exercises.filter { it.groupId == id }; var level by rememberSaveable { mutableStateOf<Level?>(null) }; var tool by rememberSaveable { mutableStateOf<String?>(null) }
    val list = all.filter { (level == null || it.level == level) && (tool == null || tool in it.equipment) }
    Page(g.label, nav::back) { LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { GroupImage(g.id, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(18.dp))) }
        item { Chips(listOf(null) + Level.entries.filter { l -> all.any { it.level == l } }, level, { it?.label ?: "Tous niveaux" }) { level = it } }; item { Chips(listOf(null) + all.flatMap { it.equipment }.distinct().sorted(), tool, { it ?: "Tout matériel" }) { tool = it } }
        if (list.isEmpty()) item { Empty(Icons.Rounded.FilterAltOff, "Aucun exercice", "Aucun exercice ne réunit ces deux critères.", action = "Effacer les filtres") { level = null; tool = null } }; items(list, { it.id }) { ExerciseRow(it) { nav.exercise(it.id) } }
    } }
}
@Composable fun Missing(nav: Nav) = Page("Introuvable", nav::back) { Empty(Icons.Rounded.SearchOff, "Contenu introuvable", "Cet élément n'existe plus.", action = "Retour à l'accueil") { nav.home() } }
@Composable private fun Block(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) = Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, Modifier.size(20.dp), C.orange); Text(title, Modifier.padding(start = 8.dp), style = T.item) }; Spacer(Modifier.height(8.dp)); content() }

@Composable fun ExerciseDetail(nav: Nav, id: String, vm: TrainingViewModel = hiltViewModel()) {
    val e = vm.catalog.byId[id] ?: return Missing(nav); val sets by remember(id) { vm.sets(id) }.collectAsStateWithLifecycle(emptyList()); val running by vm.running.collectAsStateWithLifecycle(); var ask by remember { mutableStateOf(false) }
    val start = { vm.start(e.name, listOf(Prescription(e.id, e.sets, e.min, e.max, e.rest))) { nav.workout(it) } }
    Page(e.name, nav::back, bottom = { Primary("Lancer cet exercice", Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow) { if (running != null) ask = true else start() } }) { Scroll {
        ExerciseVideo(e, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Tag(e.group.label, C.black, C.orange); Tag(e.level.label); e.equipment.forEach { Tag(it) } }
        val dose = listOf("Séries" to "${e.sets}", (if (e.timed) "Durée" else "Répétitions") to (if (e.timed) target(e.min, e.max, e.mode) else if (e.min == e.max) "${e.min}" else "${e.min} à ${e.max}"), "Repos" to clock(e.rest.toLong())); if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f) Panel(Modifier.fillMaxWidth()) { dose.forEach { (l, v) -> Line(l, v) } } else Row2 { dose.forEach { (l, v) -> Panel(Modifier.weight(1f).fillMaxHeight(), 12.dp) { Text(l, style = T.label, maxLines = 1); Text(v, style = T.title) } } }
        Block("Muscles", Icons.Rounded.Accessibility) { Text("Principaux", style = T.label, color = C.orange); Text(e.primary.joinToString(), style = T.strong); if (e.secondary.isNotEmpty()) { Spacer(Modifier.height(6.dp)); Text("Secondaires", style = T.label); Text(e.secondary.joinToString(), style = T.body) } }
        Block("Position de départ", Icons.Rounded.AccessibilityNew) { Text(e.start, style = T.body) }
        Block("Exécution", Icons.Rounded.FormatListNumbered) { e.steps.forEachIndexed { i, s -> Row(Modifier.padding(vertical = 5.dp)) { Box(Modifier.size(26.dp).clip(CircleShape).background(C.ember), Alignment.Center) { Text("${i + 1}", style = T.label, color = C.orange) }; Text(s, Modifier.padding(start = 10.dp), style = T.body) } } }
        Block("Respiration", Icons.Rounded.Air) { Text(e.breathing, style = T.body) }
        Block("Erreurs fréquentes", Icons.Rounded.ReportProblem) { e.mistakes.forEach { m -> Row(Modifier.padding(vertical = 4.dp)) { Icon(Icons.Rounded.Close, null, Modifier.padding(top = 2.dp).size(18.dp), C.danger); Text(m, Modifier.padding(start = 8.dp), style = T.body) } } }
        Block("Conseil", Icons.Rounded.Lightbulb) { Text(e.tip, style = T.body) }
        if (sets.isNotEmpty()) { Section("Ma progression"); val byDay = sets.groupBy { it.startedAt.date() }; val pts = byDay.map { (d, l) -> d to if (e.timed) l.maxOf { it.seconds } / 1.0 else if (e.weighted) l.maxOf { it.weight } else l.maxOf { it.reps }.toDouble() }; val unit = if (e.timed) "s" else if (e.weighted) "kg" else "rép."
            Panel(Modifier.fillMaxWidth()) { Text(if (e.timed) "Meilleure durée par séance" else if (e.weighted) "Charge maximale par séance" else "Meilleure série par séance", style = T.label); if (pts.size > 1) TimeChart(pts, unit, "Progression sur ${e.name}") else Text("${fr(pts.first().second)} $unit le ${pts.first().first.long()}", style = T.strong); if (e.weighted) sets.mapNotNull { Strength.oneRepMax(it.weight, it.reps) }.maxOrNull()?.let { Line("Meilleure 1RM estimée", "${fr(it, 1)} kg") } } }
        Info("Arrêtez l'exercice en cas de douleur vive ou de vertige, et demandez l'avis d'un professionnel de santé.")
    } }
    if (ask) Confirm("Une séance est en cours", "En commencer une autre supprimera la séance non terminée.", "Commencer", { ask = false }) { start() }
}
