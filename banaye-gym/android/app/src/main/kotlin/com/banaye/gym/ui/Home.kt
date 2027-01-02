package com.banaye.gym.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.banaye.data.Account
import com.banaye.domain.*
import com.banaye.gym.R

@Composable fun Avatar(a: Account, app: AppViewModel, size: Dp, modifier: Modifier = Modifier) = Box(modifier.size(size).clip(CircleShape).background(C.ember).border(2.dp, C.orange, CircleShape), Alignment.Center) { if (a.photo != null) AsyncImage(app.photos.file(a.photo!!), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Text("${a.firstName.take(1)}${a.lastName.take(1)}".uppercase(), style = T.title.copy(fontSize = androidx.compose.ui.unit.TextUnit(size.value * .38f, androidx.compose.ui.unit.TextUnitType.Sp))) }
fun goalPhoto(g: Goal) = when (g) { Goal.MASS -> R.drawable.photo_masse; Goal.LOSS -> R.drawable.photo_perte; Goal.CUT -> R.drawable.photo_seche; Goal.STRENGTH -> R.drawable.photo_force; Goal.FITNESS -> R.drawable.photo_forme; Goal.ENDURANCE -> R.drawable.photo_endurance; Goal.COMPLETE -> R.drawable.photo_complet }

@Composable fun Home(nav: Nav, app: AppViewModel, vm: HomeViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle(); val s = state ?: return Loading(); val a = s.account; var choose by remember { mutableStateOf(false) }; var replace by remember { mutableStateOf<(() -> Unit)?>(null) }
    val next = vm.nextDay(s); val scroll = rememberScrollState(); val launch: (() -> Unit) -> Unit = { f -> if (s.running != null) replace = f else f() }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 24.dp + LocalBottom.current)) {
        Box(Modifier.fillMaxWidth()) {
            Photo(R.drawable.photo_accueil, Modifier.matchParentSize().graphicsLayer { translationY = scroll.value * .35f }, shade = 1f, top = .35f)
            Column(Modifier.statusBarsPadding().padding(16.dp, 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Brand(Modifier.weight(1f), 21); IconBtn(Icons.Rounded.Timer, "Outils") { nav.to("outils") }; Spacer(Modifier.width(4.dp)); Avatar(a, app, 48.dp, Modifier.press({ nav.to("profil") }, "Ouvrir mon profil").semantics { contentDescription = "Mon profil" }) }
                Spacer(Modifier.height(104.dp)); Text("${greeting()} ${a.firstName}", style = T.item, color = C.soft); Slogan(40)
                if (a.demo) { Spacer(Modifier.height(10.dp)); Tag("Profil de démonstration : données fictives", C.white, C.ember) }; Spacer(Modifier.height(12.dp))
            }
        }
        Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(14.dp)) {
            TodayCard(s, next, vm.exercises, nav)
            Primary(if (s.running != null) "REPRENDRE MON ENTRAÎNEMENT" else "COMMENCER MON ENTRAÎNEMENT", Modifier.fillMaxWidth(), Icons.Rounded.PlayArrow) { if (s.running != null) nav.workout(s.running.session.id) else if (next != null) vm.start(s.plan!!.program.id, next.first, next.second.name, next.second.items) { nav.workout(it) } else choose = true }
            Box(Modifier.fillMaxWidth(), Alignment.Center) { LinkText("Choisir une autre séance", color = C.soft) { choose = true } }

            Section("Cette semaine", action = "Historique") { nav.to("historique") }
            Panel { Row(verticalAlignment = Alignment.CenterVertically) { Ring(s.thisWeek.size / a.weeklyGoal.toFloat(), Modifier.size(92.dp).semantics(true) { contentDescription = "${s.thisWeek.size} séances sur ${a.weeklyGoal} cette semaine" }) { Row(verticalAlignment = Alignment.Bottom) { Text("${s.thisWeek.size}", style = T.number); Text("/${a.weeklyGoal}", Modifier.padding(bottom = 3.dp), style = T.item, color = C.grey) } }; Column(Modifier.padding(start = 16.dp)) { Text(when { s.thisWeek.size >= a.weeklyGoal -> "Objectif de la semaine atteint"; s.thisWeek.isEmpty() -> "La semaine commence"; else -> "Encore ${a.weeklyGoal - s.thisWeek.size} séance${if (a.weeklyGoal - s.thisWeek.size > 1) "s" else ""}" }, style = T.item); Text(if (s.streak > 1) "${s.streak} semaines réussies de suite" else if (s.thisWeek.isEmpty()) "Aucune séance pour le moment" else "${duration(s.thisWeek.sumOf { it.session.seconds })} d'entraînement", style = T.body) } }
                Spacer(Modifier.height(16.dp)); Text("Minutes par jour", style = T.label); Spacer(Modifier.height(8.dp)); WeekBars(s.minutes, s.today.dayOfWeek.value, planned = s.plan?.enrollment?.days?.toSet().orEmpty(), describe = "Minutes d'entraînement de lundi à dimanche : ${s.minutes.joinToString { fr(it, 0) }}") }

            Section("Mon profil", action = "Modifier") { nav.to("modifier-profil") }
            Row2 { Stat("Poids actuel", s.weight ?: 0.0, "kg", Icons.Rounded.MonitorWeight, Modifier.weight(1f).fillMaxHeight(), 1) { nav.tab("suivi") }; Stat("Taille", a.heightCm, "cm", Icons.Rounded.Height, Modifier.weight(1f).fillMaxHeight()) { nav.to("modifier-profil") } }
            Panel(Modifier.fillMaxWidth(), onClick = { nav.to("modifier-profil") }) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.Flag, null, Modifier.size(20.dp), C.orange); Text("Objectif : ${a.goal.short.lowercase()}", Modifier.padding(start = 8.dp), style = T.item) }
                val t = a.targetWeight; val w = s.weight; val f = s.firstWeight; if (t != null && w != null && f != null) { Spacer(Modifier.height(10.dp)); val part = if (kotlin.math.abs(t - f) < .05) 1f else ((w - f) / (t - f)).toFloat(); Bar(part); Spacer(Modifier.height(6.dp)); FlowRow(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text("Départ ${fr(f, 1)} kg", style = T.small); Text(if (kotlin.math.abs(t - w) < .05) "Objectif atteint" else "Encore ${fr(kotlin.math.abs(t - w), 1)} kg", style = T.small, color = C.white); Text("Visé ${fr(t, 1)} kg", style = T.small) } } else Text("Ajoutez un poids visé pour suivre votre avancée.", style = T.small) }

            Section("Depuis le début")
            Row2 { Stat("Séances", s.history.size.toDouble(), "", Icons.Rounded.FitnessCenter, Modifier.weight(1f).fillMaxHeight()) { nav.to("historique") }; Stat("Temps total", s.seconds / 3600.0, "h", Icons.Rounded.Schedule, Modifier.weight(1f).fillMaxHeight(), 1) { nav.to("historique") } }
            Stat("Calories dépensées (estimation)", s.calories.toDouble(), "kcal", Icons.Rounded.LocalFireDepartment, Modifier.fillMaxWidth()) { nav.to("historique") }
            s.energy?.let { e -> Panel(Modifier.fillMaxWidth(), onClick = { nav.tab("nutrition") }) { Row(verticalAlignment = Alignment.CenterVertically) { Ring((s.eaten.kcal / e.target).toFloat(), Modifier.size(56.dp), 7.dp); Column(Modifier.padding(start = 14.dp).weight(1f)) { Text("Nutrition du jour", style = T.item); Text("${fr(s.eaten.kcal, 0)} sur ${fr(e.target.toDouble())} kcal", style = T.body) }; Icon(Icons.Rounded.ChevronRight, null, tint = C.grey) } } }
        }
    }
    if (choose) Sheet({ choose = false }) { Text("Commencer une séance", style = T.title); s.plan?.program?.let { p -> p.days.forEachIndexed { i, d -> Choice(d.name, "${d.focus}. ${Programs.minutes(d, vm.exercises)} min environ", false) { choose = false; launch { vm.start(p.id, i, d.name, d.items) { nav.workout(it) } } } } } ?: Choice("Suivre un programme", "28 programmes selon l'objectif et le niveau", false) { choose = false; nav.tab("programmes") }
        Choice("Full body express", "4 exercices pour tout le corps, selon votre niveau", false) { choose = false; launch { vm.express { nav.workout(it) } } }; Choice("Mes séances", "Composer ou lancer une séance personnelle", false) { choose = false; nav.to("mes-seances") } }
    replace?.let { f -> Confirm("Une séance est en cours", "En commencer une autre supprimera la séance non terminée.", "Commencer", { replace = null }) { f() } }
}
private fun greeting() = java.time.LocalTime.now().hour.let { if (it in 5..17) "Bonjour" else "Bonsoir" }

@Composable private fun TodayCard(s: HomeState, next: Pair<Int, ProgramDay>?, ex: Map<String, Exercise>, nav: Nav) {
    val p = s.plan; val title: String; val sub: String
    when { s.running != null -> { title = s.running.session.title; val d = s.running.sets.count { it.done }; sub = "Séance en cours : $d série${if (d > 1) "s" else ""} sur ${s.running.sets.size}" }; p == null -> { title = "Aucun programme suivi"; sub = "Choisissez un programme adapté à votre objectif, ou lancez une séance express." }; p.finished -> { title = "Programme terminé"; sub = "Bravo. Choisissez le programme suivant ou refaites une séance." }; s.doneToday -> { title = "Séance du jour terminée"; sub = p.next?.let { "Prochaine séance : ${it.weekday().lowercase()}" } ?: "Dernière séance du programme" }; p.day != null -> { title = p.day!!.name; sub = p.day!!.focus }; else -> { title = "Jour de repos"; sub = p.next?.let { "Prochaine séance : ${it.weekday().lowercase()}" } ?: "Aucune séance à venir" } }
    val show = s.running == null && p?.day != null && !s.doneToday
    Panel(Modifier.fillMaxWidth(), onClick = { if (s.running != null) nav.workout(s.running.session.id) else if (p != null) nav.program(p.program.id) else nav.tab("programmes") }) {
        Text(if (p != null) "Programme du jour, semaine ${p.week} sur ${p.program.weeks}" else "Programme du jour", style = T.label, color = C.orange); Spacer(Modifier.height(4.dp)); Text(title, style = T.hero); Text(sub, style = T.body)
        if (show) { val d = p!!.day!!; Spacer(Modifier.height(12.dp)); Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { d.items.forEach { i -> val e = ex.getValue(i.exerciseId); Column(Modifier.width(96.dp)) { ExercisePoster(e, Modifier.size(96.dp).clip(RoundedCornerShape(12.dp))); Text(e.name, Modifier.padding(top = 4.dp), style = T.small, maxLines = 2, overflow = TextOverflow.Ellipsis) } } }; Spacer(Modifier.height(10.dp)); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Tag("${d.items.size} exercices"); Tag("${d.items.sumOf { it.sets }} séries"); Tag("${Programs.minutes(d, ex)} min environ") } }
    }
}
