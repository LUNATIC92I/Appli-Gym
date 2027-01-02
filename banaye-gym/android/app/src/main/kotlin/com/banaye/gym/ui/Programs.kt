package com.banaye.gym.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.banaye.data.CustomWorkout
import com.banaye.domain.*
import java.time.LocalDate

@Composable fun ProgramsScreen(nav: Nav, vm: TrainingViewModel = hiltViewModel()) {
    val account by vm.account.collectAsStateWithLifecycle(); val en by vm.enrollment.collectAsStateWithLifecycle(); val a = account ?: return Loading(); var goal by rememberSaveable { mutableStateOf<Goal?>(null) }; var split by rememberSaveable { mutableStateOf<Split?>(null) }; var level by rememberSaveable { mutableStateOf<Level?>(a.level) }
    val list = vm.catalog.programs.filter { (goal == null || it.goal == goal) && (split == null || it.split == split) && (level == null || it.level == level) }.sortedByDescending { it.goal == a.goal }; val current = vm.catalog.program(en?.programId)
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp + LocalBottom.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Programmes", style = T.hero) }
        if (current != null) item { Panel(Modifier.fillMaxWidth(), color = C.ember, onClick = { nav.program(current.id) }) { Text("Programme suivi", style = T.label, color = C.orange); Text(current.name, style = T.title); val t = vm.plan(LocalDate.now(), en); if (t != null) { Spacer(Modifier.height(8.dp)); Bar(t.week / current.weeks.toFloat()); Spacer(Modifier.height(6.dp)); Text(if (t.finished) "Programme terminé" else "Semaine ${t.week} sur ${current.weeks}", style = T.small, color = C.soft) } } }
        item { Panel(Modifier.fillMaxWidth(), onClick = { nav.to("mes-seances") }) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.EditNote, null, Modifier.size(26.dp), C.orange); Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text("Mes séances", style = T.item); Text("Composez vos propres séances", style = T.small) }; Icon(Icons.Rounded.ChevronRight, null, tint = C.grey) } } }
        item { Column { Chips(listOf(null) + Level.entries, level, { it?.label ?: "Tous niveaux" }) { level = it }; Chips(listOf(null) + Goal.entries, goal, { it?.short ?: "Tous objectifs" }) { goal = it }; Chips(listOf(null) + Split.entries, split, { it?.label ?: "Tous formats" }) { split = it } } }
        if (list.isEmpty()) item { Empty(Icons.Rounded.FilterAltOff, "Aucun programme", "Aucun programme ne réunit ces critères.", action = "Effacer les filtres") { goal = null; split = null; level = null } }
        items(list, { it.id }) { p -> Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).press({ nav.program(p.id) })) { Photo(goalPhoto(p.goal), Modifier.matchParentSize(), if (p.goal == Goal.CUT) Alignment.Center else Alignment.TopCenter, .95f, .2f); Column(Modifier.fillMaxWidth().heightIn(min = 190.dp).padding(16.dp), Arrangement.Bottom) { if (p.goal == a.goal && p.level == a.level) { Tag("Conseillé pour vous", C.black, C.orange); Spacer(Modifier.height(6.dp)) }; Text(p.name, style = T.title); Text("${p.split.label}, ${p.perWeek} séances par semaine, ${p.weeks} semaines", style = T.small, color = C.soft) } } }
    }
}
@Composable fun ProgramDetail(nav: Nav, id: String, vm: TrainingViewModel = hiltViewModel()) {
    val p = vm.catalog.program(id) ?: return Missing(nav); val en by vm.enrollment.collectAsStateWithLifecycle(); val read by vm.enrollmentRead.collectAsStateWithLifecycle(); val running by vm.running.collectAsStateWithLifecycle(); val mine = en?.programId == id; var plan by remember { mutableStateOf(false) }; var quit by remember { mutableStateOf(false) }; var open by rememberSaveable { mutableIntStateOf(0) }; var ask by remember { mutableStateOf<Int?>(null) }; val ex = vm.catalog.byId
    fun start(i: Int) { vm.start(p.days[i].name, p.days[i].items, p.id, i) { nav.workout(it) } }; val days = if (mine) en!!.days else Programs.defaultDays(p.perWeek)
    Page("Programme", nav::back, bottom = { if (mine) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Secondary("Changer les jours", Modifier.weight(1f)) { plan = true }; Secondary("Arrêter", Modifier.weight(1f), color = C.danger) { quit = true } } else if (!read) Spacer(Modifier.height(52.dp)) else Primary("Suivre ce programme", Modifier.fillMaxWidth()) { plan = true } }) { Scroll {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))) { Photo(goalPhoto(p.goal), Modifier.matchParentSize(), Alignment.TopCenter, .95f); Column(Modifier.fillMaxWidth().heightIn(min = 230.dp).padding(16.dp), Arrangement.Bottom) { Tag(p.split.label, C.black, C.orange); Spacer(Modifier.height(8.dp)); Text(p.name, style = T.hero); Text(p.summary, style = T.body, color = C.white) } }
        Section("Calendrier type"); Panel(Modifier.fillMaxWidth()) { (1..7).forEach { d -> val i = days.sorted().indexOf(d).takeIf { it in p.days.indices }; Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) { Text(dayNames[d - 1], Modifier.weight(.75f), style = T.body); Text(i?.let { p.days[it].name } ?: "Repos", Modifier.weight(1f), style = T.strong, color = if (i != null) C.white else C.grey) } } }
        Section("Séances"); p.days.forEachIndexed { i, d -> Panel(Modifier.fillMaxWidth(), 0.dp) { Row(Modifier.fillMaxWidth().clickable { open = if (open == i) -1 else i }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(d.name, style = T.item); Text("${d.focus}. ${Programs.minutes(d, ex)} min environ", style = T.small) }; Icon(if (open == i) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, if (open == i) "Replier" else "Déplier", tint = C.grey) }
            AnimatedVisibility(open == i) { Column(Modifier.padding(12.dp, 0.dp, 12.dp, 12.dp), Arrangement.spacedBy(8.dp)) { d.items.forEach { x -> val e = ex.getValue(x.exerciseId); Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.deep).press({ nav.exercise(e.id) }), verticalAlignment = Alignment.CenterVertically) { ExercisePoster(e, Modifier.size(72.dp)); Column(Modifier.padding(12.dp, 6.dp)) { Text(e.name, style = T.item); Text("${x.sets} × ${target(x.min, x.max, e.mode)}, repos ${clock(x.rest.toLong())}", style = T.small) } } }; Secondary("Faire cette séance", Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow) { if (running != null) ask = i else start(i) } } } } }
        Section("Objectifs"); Panel(Modifier.fillMaxWidth()) { p.targets.forEach { Row(Modifier.padding(vertical = 5.dp)) { Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), C.orange); Text(it, Modifier.padding(start = 10.dp), style = T.body) } } }
        Section("Comment progresser"); Panel(Modifier.fillMaxWidth()) { Text(p.progression, style = T.body); Spacer(Modifier.height(8.dp)); Text("Avant chaque séance, 5 à 10 minutes d'échauffement et une ou deux séries légères sur le premier exercice.", style = T.body) }
        Info("Programme général, à adapter à votre état de santé. En cas de doute, demandez un avis médical avant de commencer.")
    } }
    if (plan) PlanSheet(p, days, { plan = false }) { d, s -> plan = false; vm.enroll(p, d, s) { nav.home() } }
    if (quit) Confirm("Arrêter ce programme ?", "Vos séances déjà réalisées restent dans l'historique.", "Arrêter", { quit = false }) { vm.quit() }
    ask?.let { i -> Confirm("Une séance est en cours", "En commencer une autre supprimera la séance non terminée.", "Commencer", { ask = null }) { start(i) } }
}
@Composable private fun PlanSheet(p: Program, initial: List<Int>, onDismiss: () -> Unit, onSave: (List<Int>, LocalDate) -> Unit) = Sheet(onDismiss) {
    var days by remember { mutableStateOf(initial.toSet()) }; var nextWeek by remember { mutableStateOf(false) }; val t = LocalDate.now(); Text("Mes jours d'entraînement", style = T.title); Text("Choisissez ${p.perWeek} jours. Gardez si possible un jour de repos entre deux séances qui sollicitent les mêmes muscles.", style = T.body); DayPicker(days, { days = it }); Text("${days.size} jours choisis sur ${p.perWeek}", style = T.label, color = if (days.size == p.perWeek) C.soft else C.danger)
    Text("Début", style = T.label); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Chip("Cette semaine", !nextWeek) { nextWeek = false }; Chip("Lundi prochain", nextWeek) { nextWeek = true } }; Primary("Valider", Modifier.fillMaxWidth(), enabled = days.size == p.perWeek) { onSave(days.sorted(), if (nextWeek) t.with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY)) else t) }
}

@Composable fun CustomList(nav: Nav, vm: TrainingViewModel = hiltViewModel()) {
    val list by vm.custom.collectAsStateWithLifecycle(); val running by vm.running.collectAsStateWithLifecycle(); var del by remember { mutableStateOf<CustomWorkout?>(null) }; var ask by remember { mutableStateOf<CustomWorkout?>(null) }; fun start(c: CustomWorkout) { vm.start(c.name, vm.items(c)) { nav.workout(it) } }
    Page("Mes séances", nav::back, bottom = { Primary("Composer une séance", Modifier.fillMaxWidth(), Icons.Rounded.Add) { nav.to("ma-seance/0") } }) { val l = list; if (l == null) Loading() else Scroll { if (l.isEmpty()) Empty(Icons.Rounded.EditNote, "Aucune séance personnelle", "Choisissez vos exercices, vos séries et vos repos, puis lancez la séance quand vous voulez.")
        l.forEach { c -> val items = vm.items(c); Panel(Modifier.fillMaxWidth()) { Text(c.name, style = T.title); Text(items.joinToString { vm.catalog.byId.getValue(it.exerciseId).name }, style = T.small); Spacer(Modifier.height(10.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Primary("Lancer", Modifier.weight(1f), Icons.Rounded.PlayArrow, enabled = items.isNotEmpty()) { if (running != null) ask = c else start(c) }; IconBtn(Icons.Rounded.Edit, "Modifier ${c.name}") { nav.to("ma-seance/${c.id}") }; IconBtn(Icons.Rounded.Delete, "Supprimer ${c.name}") { del = c } } } } } }
    del?.let { c -> Confirm("Supprimer ${c.name} ?", "Les séances déjà réalisées restent dans l'historique.", "Supprimer", { del = null }) { vm.deleteCustom(c) } }; ask?.let { c -> Confirm("Une séance est en cours", "En commencer une autre supprimera la séance non terminée.", "Commencer", { ask = null }) { start(c) } }
}
@Composable fun CustomEdit(nav: Nav, id: Long, vm: TrainingViewModel = hiltViewModel()) {
    val saver = androidx.compose.runtime.saveable.Saver<List<Prescription>, String>({ l -> l.joinToString(";") { "${it.exerciseId},${it.sets},${it.min},${it.max},${it.rest}" } }, { s -> s.split(";").filter { it.isNotEmpty() }.map { it.split(",").let { x -> Prescription(x[0], x[1].toInt(), x[2].toInt(), x[3].toInt(), x[4].toInt()) } } })
    var name by rememberSaveable { mutableStateOf("") }; var items by rememberSaveable(stateSaver = saver) { mutableStateOf(emptyList()) }; var loaded by rememberSaveable { mutableStateOf(id == 0L) }; var pick by remember { mutableStateOf(false) }; var checked by remember { mutableStateOf(false) }; val ex = vm.catalog.byId
    LaunchedEffect(id) { if (!loaded) { vm.loadCustom(id)?.let { name = it.name; items = vm.items(it) }; loaded = true } }
    fun set(i: Int, p: Prescription) { items = items.toMutableList().also { it[i] = p } }
    Page(if (id == 0L) "Composer une séance" else "Modifier la séance", nav::back, bottom = { Primary("Enregistrer", Modifier.fillMaxWidth()) { if (name.isBlank() || items.isEmpty()) checked = true else vm.saveCustom(id, name, items) { nav.back() } } }) { Scroll {
        Field(name, { name = it.take(40) }, "Nom de la séance", error = if (checked && name.isBlank()) "Donnez un nom à la séance." else null, caps = KeyboardCapitalization.Sentences, ime = ImeAction.Done); if (checked && items.isEmpty()) Text("Ajoutez au moins un exercice.", style = T.small, color = C.danger)
        items.forEachIndexed { i, p -> val e = ex.getValue(p.exerciseId); Panel(Modifier.fillMaxWidth(), 12.dp) { Row(verticalAlignment = Alignment.CenterVertically) { ExercisePoster(e, Modifier.size(56.dp).clip(RoundedCornerShape(10.dp))); Text(e.name, Modifier.weight(1f).padding(horizontal = 10.dp), style = T.item); IconBtn(Icons.Rounded.Close, "Retirer ${e.name}", tint = C.grey) { items = items.filterIndexed { k, _ -> k != i } } }
            val step = if (!e.timed) 1 else if (e.max >= 600) 60 else 5; Row(Modifier.padding(vertical = 6.dp), Arrangement.spacedBy(14.dp)) { Stepper("Séries", p.sets.toDouble(), 1.0, 1.0..10.0, "", Modifier.weight(1f)) { set(i, p.copy(sets = it.r())) }; Stepper(if (e.timed) "Durée" else "Répétitions", p.max.toDouble(), step.toDouble(), 1.0..3600.0, if (e.timed) "s" else "", Modifier.weight(1f)) { set(i, p.copy(min = (it.r() - (p.max - p.min)).coerceIn(1, it.r()), max = it.r())) } }
            Row(verticalAlignment = Alignment.CenterVertically) { Stepper("Repos", p.rest.toDouble(), 15.0, 0.0..600.0, "s", Modifier.weight(1f)) { set(i, p.copy(rest = it.r())) }; Row(Modifier.weight(1f), Arrangement.End) { IconBtn(Icons.Rounded.ArrowUpward, "Monter ${e.name}", enabled = i > 0) { items = items.toMutableList().also { it.add(i - 1, it.removeAt(i)) } }; IconBtn(Icons.Rounded.ArrowDownward, "Descendre ${e.name}", enabled = i < items.lastIndex) { items = items.toMutableList().also { it.add(i + 1, it.removeAt(i)) } } } } } }
        Secondary("Ajouter un exercice", Modifier.fillMaxWidth(), Icons.Rounded.Add) { pick = true }
    } }
    if (pick) Sheet({ pick = false }) { var q by remember { mutableStateOf("") }; var g by remember { mutableStateOf<MuscleGroup?>(null) }; Text("Choisir un exercice", style = T.title); Field(q, { q = it }, "Rechercher", ime = ImeAction.Search); Chips(listOf(null) + MuscleGroup.entries, g, { it?.label ?: "Tous" }) { g = it }; vm.catalog.exercises.filter { (g == null || it.group == g) && items.none { x -> x.exerciseId == it.id } }.search(q).forEach { e -> ExerciseRow(e, { Icon(Icons.Rounded.Add, null, tint = C.orange) }) { items = items + Prescription(e.id, e.sets, e.min, e.max, e.rest); pick = false } } }
}
