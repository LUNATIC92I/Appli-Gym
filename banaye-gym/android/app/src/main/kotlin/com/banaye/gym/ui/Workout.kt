package com.banaye.gym.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.banaye.data.SetLog
import com.banaye.data.monday
import com.banaye.domain.*
import java.time.LocalDate

@Composable fun Player(nav: Nav, app: AppViewModel, vm: PlayerViewModel = hiltViewModel()) {
    val st by vm.state.collectAsStateWithLifecycle(); val missing by vm.missing.collectAsStateWithLifecycle(); val prefs by app.prefs.collectAsStateWithLifecycle(); val now by vm.now.collectAsStateWithLifecycle(); var leave by remember { mutableStateOf(false) }; var drop by remember { mutableStateOf(false) }; var finishing by remember { mutableStateOf(false) }
    val s = st ?: return if (missing && !finishing) Missing(nav) else Loading(); val x = s.data.session; val view = LocalView.current
    DisposableEffect(prefs?.keepAwake) { view.keepScreenOn = prefs?.keepAwake == true; onDispose { view.keepScreenOn = false } }; BackHandler { leave = true }
    fun finish() { finishing = true; vm.finish { ok -> if (ok) nav.summary(vm.id) else nav.home() } }
    if (x.finishedAt != null && !finishing) { LaunchedEffect(Unit) { nav.summary(vm.id) }; return Loading() }
    val sets = s.sets; val e = vm.catalog.byId.getValue(sets.first().exerciseId); val rest = x.restUntil?.let { it - now }?.takeIf { it > 0 }; val elapsed = ((now - x.startedAt) / 1000).coerceAtLeast(0)
    Column(Modifier.fillMaxSize().background(C.black).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) { IconBtn(Icons.Rounded.Close, "Quitter la séance") { leave = true }; Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text(clock(elapsed), Modifier.semantics { contentDescription = "Durée de la séance ${clock(elapsed)}" }, style = T.title.copy(fontFeatureSettings = "tnum")); Text("Exercice ${s.position + 1} sur ${s.exercises.size}", style = T.small) }; LinkText("Terminer", color = C.orange) { if (s.complete) finish() else leave = true } }
        Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), Arrangement.spacedBy(4.dp)) { s.exercises.forEachIndexed { i, l -> val f by animateFloatAsState(l.count { it.done } / l.size.toFloat(), label = "avance"); Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (i == s.position) Color(0xFF555555) else C.line)) { Box(Modifier.fillMaxHeight().fillMaxWidth(f).background(C.orange)) } } }
        AnimatedContent(s.position, Modifier.weight(1f), transitionSpec = { val k = if (targetState > initialState) 1 else -1; (slideInHorizontally(tween(280)) { it / 3 * k } + fadeIn(tween(280))) togetherWith (slideOutHorizontally(tween(200)) { -it / 4 * k } + fadeOut(tween(160))) }, label = "exercice") { pos ->
            val l = s.exercises[pos.coerceIn(s.exercises.indices)]; val ex = vm.catalog.byId.getValue(l.first().exerciseId); ExercisePane(vm, s, l, ex, rest == null && pos == s.position) { nav.exercise(ex.id) }
        }
        Row(Modifier.fillMaxWidth().background(C.deep).navigationBarsPadding().padding(12.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            IconBtn(Icons.AutoMirrored.Rounded.ArrowBack, "Exercice précédent", bg = C.line, enabled = s.position > 0) { vm.goTo(s.position - 1) }
            if (s.complete) Primary("TERMINER LA SÉANCE", Modifier.weight(1f), Icons.Rounded.Check) { finish() } else Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text(s.exercises.getOrNull(s.position + 1)?.let { "Ensuite : ${vm.catalog.byId.getValue(it.first().exerciseId).name}" } ?: "Dernier exercice", style = T.label, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center); Text("${s.done} série${if (s.done > 1) "s" else ""} sur ${s.data.sets.size}", style = T.small) }
            IconBtn(Icons.AutoMirrored.Rounded.ArrowForward, "Exercice suivant", bg = C.line, enabled = s.position < s.exercises.lastIndex) { vm.goTo(s.position + 1) }
        }
    }
    AnimatedVisibility(rest != null, enter = fadeIn(tween(250)), exit = fadeOut(tween(250))) { val total = remember(x.restUntil != null) { s.data.sets.filter { it.done }.maxByOrNull { it.doneAt ?: 0 }?.rest ?: 60 }; RestPane(rest ?: 0, total, s, vm) }
    if (leave) Sheet({ leave = false }) { Text("Séance en cours", style = T.title); Text("${s.done} série${if (s.done > 1) "s validées" else " validée"} sur ${s.data.sets.size}. Chaque série validée est déjà enregistrée.", style = T.body); Primary("Continuer l'entraînement", Modifier.fillMaxWidth()) { leave = false }; if (s.done > 0) Secondary("Terminer et voir le bilan", Modifier.fillMaxWidth()) { leave = false; finish() }; Secondary("Reprendre plus tard", Modifier.fillMaxWidth()) { leave = false; nav.home() }; Secondary("Abandonner et supprimer", Modifier.fillMaxWidth(), color = C.danger) { leave = false; drop = true } }
    if (drop) Confirm("Supprimer cette séance ?", "Tout ce qui a été validé sera perdu.", "Supprimer", { drop = false }) { finishing = true; vm.abandon { nav.home() } }
}

@Composable private fun ExercisePane(vm: PlayerViewModel, s: PlayerState, sets: List<SetLog>, e: Exercise, active: Boolean, onInfo: () -> Unit) {
    val cur = sets.firstOrNull { !it.done }; val haptic = LocalHapticFeedback.current; val last = sets.lastOrNull { it.done }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 8.dp), Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints { ExerciseVideo(e, Modifier.fillMaxWidth().height(minOf(maxWidth, 236.dp)).clip(RoundedCornerShape(18.dp)), active) }
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(e.name, style = T.hero.copy(fontSize = androidx.compose.ui.unit.TextUnit(28f, androidx.compose.ui.unit.TextUnitType.Sp))); Text("${target(sets.first().min, sets.first().max, e.mode)}, ${e.primary.joinToString().lowercase()}", style = T.small) }; IconBtn(Icons.Rounded.Info, "Fiche de l'exercice", tint = C.grey, onClick = onInfo) }
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            sets.forEach { x -> val on = x == cur; val d = if (e.timed) "${x.seconds} s" else if (e.weighted) "${fr(x.weight)} kg × ${x.reps}" else "${x.reps} rép."
                Row(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).background(if (x.done) C.ember else C.card).border(1.5.dp, if (on) C.orange else Color.Transparent, RoundedCornerShape(12.dp)).then(if (x.done) Modifier.clickable(onClickLabel = "Annuler la série") { vm.undo(x) } else Modifier).padding(12.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { if (x.done) { Icon(Icons.Rounded.Check, "Validée", Modifier.size(16.dp), C.orange); Spacer(Modifier.width(6.dp)) }; Text(if (x.done) d else "Série ${x.number}", style = T.label, color = if (x.done || on) C.white else C.grey) } }
            IconBtn(Icons.Rounded.Add, "Ajouter une série", tint = C.grey) { vm.addSet() }; IconBtn(Icons.Rounded.Remove, "Retirer une série", tint = C.grey, enabled = sets.size > 1 && cur != null) { vm.removeSet() }
        }
        if (cur == null) Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.CheckCircle, null, tint = C.orange); Text("Exercice terminé", Modifier.padding(start = 10.dp), style = T.item) }; Text("Touchez une série pour la corriger.", style = T.small) }
        else {
            s.suggestions[e.id]?.let { Info(it.reason, icon = Icons.Rounded.TipsAndUpdates) }
            key(cur.id) {
                if (e.timed) Hold(cur, e) { sec -> haptic.performHapticFeedback(HapticFeedbackType.Confirm); vm.validate(cur, 0.0, 0, sec) }
                else { var w by rememberSaveable { mutableDoubleStateOf(cur.weight) }; var r by rememberSaveable { mutableIntStateOf(last?.reps?.takeIf { it > 0 } ?: cur.max) }; var counting by rememberSaveable { mutableStateOf(false) }; var n by rememberSaveable { mutableIntStateOf(0) }
                    Panel(Modifier.fillMaxWidth(), 12.dp) { val load: @Composable (Modifier) -> Unit = { m -> Stepper("Charge", w, if (w < 20) 1.0 else 2.5, Limits.load, "kg", m) { w = it } }; val reps: @Composable (Modifier) -> Unit = { m -> Stepper("Répétitions", r.toDouble(), 1.0, 0.0..300.0, "sur ${cur.max}", m) { r = it.r() } }
                        if (!counting && e.weighted) BoxWithConstraints { if (maxWidth >= 300.dp && androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1.15f) Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { load(Modifier.weight(1f)); reps(Modifier.weight(1f)) } else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { load(Modifier); reps(Modifier) } } else if (e.weighted) load(Modifier)
                        if (!counting) { if (!e.weighted) reps(Modifier); Spacer(Modifier.height(8.dp)); Secondary("Compter pendant l'effort", Modifier.fillMaxWidth(), Icons.Rounded.TouchApp) { n = 0; counting = true } }
                        else Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Ring(n / cur.max.toFloat(), Modifier.size(190.dp).clip(CircleShape).press({ n++; haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }, "Ajouter une répétition").semantics { contentDescription = "Compteur de répétitions : $n sur ${cur.max}" }, 12.dp) { Column(horizontalAlignment = Alignment.CenterHorizontally) { AnimatedContent(n, transitionSpec = { slideInVertically { -it / 2 } + fadeIn() togetherWith slideOutVertically { it / 2 } + fadeOut() }, label = "compte") { Text("$it", style = T.giant) }; Text("Touchez à chaque répétition", style = T.small) } }; Row { LinkText("Retirer une", color = C.soft) { if (n > 0) n-- }; Spacer(Modifier.width(16.dp)); LinkText("Saisir", color = C.soft) { if (n > 0) r = n; counting = false } } } }
                    Spacer(Modifier.height(12.dp)); Primary("VALIDER LA SÉRIE ${cur.number}", Modifier.fillMaxWidth(), Icons.Rounded.Check, enabled = if (counting) n > 0 else r > 0) { haptic.performHapticFeedback(HapticFeedbackType.Confirm); vm.validate(cur, if (e.weighted) w else 0.0, if (counting) n else r, 0) } }
            }
        }
    }
}
/** Exercice au temps : compte à rebours lancé par l'utilisateur, calé sur l'horloge. */
@Composable private fun Hold(x: SetLog, e: Exercise, onDone: (Int) -> Unit) {
    var goal by rememberSaveable { mutableIntStateOf(x.max) }; var start by rememberSaveable { mutableLongStateOf(0L) }; var kept by rememberSaveable { mutableLongStateOf(0L) }; var t by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(start) { while (start > 0) { t = System.currentTimeMillis(); kotlinx.coroutines.delay(100) } }; val done = ((kept + if (start > 0) (t - start).coerceAtLeast(0) else 0) / 1000).toInt(); val run = start > 0; val haptic = LocalHapticFeedback.current
    LaunchedEffect(done >= goal) { if (run && done >= goal) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    Panel(Modifier.fillMaxWidth()) { Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Text("Série ${x.number}", style = T.label); Spacer(Modifier.height(8.dp)); Ring(done / goal.toFloat(), Modifier.size(164.dp), 11.dp) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(clock((if (done < goal) goal - done else done - goal).toLong()), style = T.giant.copy(fontSize = androidx.compose.ui.unit.TextUnit(48f, androidx.compose.ui.unit.TextUnitType.Sp))); Text(if (done < goal) "restant" else "au-delà de l'objectif", style = T.small) } }; Spacer(Modifier.height(10.dp))
        Secondary(if (run) "Pause" else if (kept > 0) "Reprendre" else "Démarrer", Modifier.fillMaxWidth(), if (run) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) { if (run) { kept += System.currentTimeMillis() - start; start = 0 } else { t = System.currentTimeMillis(); start = t } }; if (!run && kept == 0L) { Spacer(Modifier.height(10.dp)); Stepper("Durée visée", goal.toDouble(), if (e.max >= 600) 60.0 else 5.0, 5.0..7200.0, if (goal >= 120) "s, soit ${duration(goal.toLong())}" else "s") { goal = it.r() } } } }
    Spacer(Modifier.height(12.dp)); Primary(if (done > 0) "VALIDER ${duration(done.toLong()).uppercase()}" else "VALIDER SANS CHRONO", Modifier.fillMaxWidth(), Icons.Rounded.Check) { onDone(if (done > 0) done else goal) }
}
@Composable private fun RestPane(ms: Long, total: Int, s: PlayerState, vm: PlayerViewModel) {
    val sec = (ms + 999) / 1000; val n = s.active; val e = vm.catalog.byId.getValue(s.sets.first().exerciseId); BackHandler { vm.endRest() }
    Column(Modifier.fillMaxSize().background(C.black).clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}.systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp), Arrangement.spacedBy(20.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Text("Récupération", style = T.title); Ring(ms / (total * 1000f), Modifier.size(250.dp).semantics(true) { contentDescription = "Repos, $sec secondes restantes" }, 14.dp) { Text(clock(sec), style = T.giant) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Secondary("− 15 s") { vm.extendRest(-15_000) }; Secondary("+ 15 s") { vm.extendRest(15_000) } }
        if (n != null) Panel(Modifier.fillMaxWidth(), 10.dp) { Row(verticalAlignment = Alignment.CenterVertically) { ExercisePoster(e, Modifier.size(84.dp).clip(RoundedCornerShape(12.dp))); Column(Modifier.padding(start = 14.dp)) { Text("À suivre", style = T.label, color = C.orange); Text(e.name, style = T.item); Text("Série ${n.number} sur ${s.sets.size}" + if (e.weighted && n.weight > 0) ", ${fr(n.weight)} kg" else "", style = T.small) } } }
        Primary("Passer le repos", Modifier.fillMaxWidth()) { vm.endRest() }
    }
}

/** Validation : un anneau se trace, la coche apparaît, une onde légère s'efface. */
@Composable private fun Success(modifier: Modifier = Modifier) { val motion = LocalMotion.current; val a = remember { Animatable(if (motion) 0f else 1f) }; LaunchedEffect(Unit) { a.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    Canvas(modifier.size(150.dp)) { val t = a.value; val r = size.minDimension * .3f; val ring = (t / .55f).coerceAtMost(1f); val mark = ((t - .4f) / .35f).coerceIn(0f, 1f); val wave = ((t - .5f) / .5f).coerceIn(0f, 1f); if (wave > 0 && wave < 1) drawCircle(C.orange.copy(alpha = .5f * (1 - wave)), r * (1 + .6f * wave), style = Stroke(5f * (1 - wave) + 1)); drawArc(C.orange, -90f, 360 * ring, false, Offset(center.x - r, center.y - r), androidx.compose.ui.geometry.Size(2 * r, 2 * r), style = Stroke(9f, cap = StrokeCap.Round))
        val p = Path().apply { moveTo(center.x - r * .42f, center.y + r * .04f); lineTo(center.x - r * .1f, center.y + r * .36f); lineTo(center.x + r * .46f, center.y - r * .32f) }; if (mark > 0) { val m = PathMeasure().apply { setPath(p, false) }; val o = Path(); m.getSegment(0f, m.length * mark, o); drawPath(o, C.white, style = Stroke(11f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } } }
val feelings = listOf("Très dur", "Dur", "Correct", "Bien", "Excellent")
@Composable fun SummaryScreen(nav: Nav, vm: SummaryViewModel = hiltViewModel()) {
    val b by vm.summary.collectAsStateWithLifecycle(); val s = b ?: return Loading(); var note by rememberSaveable { mutableStateOf(s.session.session.note) }; var feel by rememberSaveable { mutableIntStateOf(s.session.session.feeling) }; val x = s.session.session; val end = { vm.save(note, feel) { nav.home() } }; BackHandler { end() }; val ex = vm.catalog.byId
    Page("Bilan de la séance", null, bottom = { Primary("Enregistrer et revenir à l'accueil", Modifier.fillMaxWidth(), onClick = end) }) { Scroll {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Success(); Text("Séance terminée", style = T.hero); Text(x.title, style = T.body) }
        Row2 { Stat("Durée", 0.0, "", Icons.Rounded.Schedule, Modifier.weight(1f).fillMaxHeight(), text = duration(x.seconds)); Stat("Calories estimées", x.calories.toDouble(), "kcal", Icons.Rounded.LocalFireDepartment, Modifier.weight(1f).fillMaxHeight()) }
        Row2 { Stat("Exercices", s.done.map { it.exerciseId }.distinct().size.toDouble(), "", Icons.Rounded.FitnessCenter, Modifier.weight(1f).fillMaxHeight()); Stat("Séries", s.done.size.toDouble(), "sur ${s.session.sets.size}", Icons.Rounded.Repeat, Modifier.weight(1f).fillMaxHeight()) }
        if (x.volume > 0) Panel(Modifier.fillMaxWidth()) { Text("Volume soulevé", style = T.label); Counter(x.volume, T.number, suffix = " kg"); s.previousVolume?.let { p -> Progression.change(p, x.volume)?.let { Text("${if (it >= 0) "+" else ""}${fr(it, 1)} % par rapport à la séance précédente du même nom", style = T.small, color = C.soft) } } }
        if (s.records.isNotEmpty()) { Section("Records personnels"); s.records.forEach { r -> Panel(Modifier.fillMaxWidth(), color = C.ember) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.EmojiEvents, null, Modifier.size(28.dp), C.orange); Column(Modifier.padding(start = 12.dp)) { Text(ex.getValue(r.exerciseId).name, style = T.item); Text("${r.kind} : ${r.value}", style = T.body) } } } } }
        Section("Performances"); SetTable(s.done, ex)
        Section("Votre ressenti"); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { feelings.forEachIndexed { i, f -> Chip(f, feel == i + 1) { feel = if (feel == i + 1) 0 else i + 1 } } }; Field(note, { note = it.take(500) }, "Note pour la prochaine fois", single = false, caps = KeyboardCapitalization.Sentences, ime = ImeAction.Default)
        Text("Les calories sont une estimation fondée sur la durée, votre poids et le type d'exercice.", style = T.small)
    } }
}
@Composable fun SetTable(sets: List<SetLog>, ex: Map<String, Exercise>) = sets.groupBy { it.rank }.toSortedMap().values.forEach { l -> val e = ex.getValue(l.first().exerciseId); Panel(Modifier.fillMaxWidth(), 12.dp) { Row { ExercisePoster(e, Modifier.size(60.dp).clip(RoundedCornerShape(10.dp))); Column(Modifier.padding(start = 12.dp)) { Text(e.name, style = T.item); FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) { l.sortedBy { it.number }.forEach { Tag(if (e.timed) duration(it.seconds.toLong()) else if (e.weighted) "${fr(it.weight)} kg × ${it.reps}" else "${it.reps} rép.") } } } } } }

@Composable fun HistoryScreen(nav: Nav, vm: TrainingViewModel = hiltViewModel()) { val h by vm.history.collectAsStateWithLifecycle(); Page("Historique des séances", nav::back) { val l = h; if (l == null) Loading() else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { if (l.isEmpty()) item { Empty(Icons.Rounded.History, "Aucune séance terminée", "Votre première séance apparaîtra ici avec ses séries, sa durée et ses records.", action = "Choisir un programme") { nav.tab("programmes") } } else { item { VolumeCard(l) }; item { MonthCard(l) }; l.groupBy { it.session.startedAt.date().withDayOfMonth(1) }.forEach { (m, x) -> item { Section(m.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.FRENCH)).replaceFirstChar { it.uppercase() }) }; items(x, { it.session.id }) { SessionRow(it) { nav.to("detail-seance/${it.session.id}") } } } } } } }
@Composable fun SessionRow(s: com.banaye.data.SessionWithSets, onClick: () -> Unit) { val x = s.session; val d = x.startedAt.date(); Panel(Modifier.fillMaxWidth(), 14.dp, onClick = onClick) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.width(52.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text("${d.dayOfMonth}", style = T.number); Text(d.weekday().take(3).lowercase(), style = T.small) }; Column(Modifier.weight(1f).padding(start = 12.dp)) { Text(x.title, style = T.item); Text("${duration(x.seconds)}, ${s.sets.count { it.done }} séries, ${x.calories} kcal estimées", style = T.small) }; Icon(Icons.Rounded.ChevronRight, null, tint = C.grey) } } }
/** Volume hebdomadaire des huit dernières semaines. */
@Composable fun VolumeCard(h: List<com.banaye.data.SessionWithSets>) { val m = LocalDate.now().monday(); val w = (7L downTo 0L).map { m.minusWeeks(it) }; val v = w.map { a -> h.filter { it.session.startedAt.date().monday() == a }.sumOf { it.session.volume } / 1000 }; val n = w.map { a -> h.count { it.session.startedAt.date().monday() == a } }; var pick by remember { mutableIntStateOf(7) }; val max = v.max().takeIf { it > 0 } ?: 1.0; val a = remember { Animatable(0f) }; val motion = LocalMotion.current; LaunchedEffect(Unit) { if (motion) a.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) else a.snapTo(1f) }
    Panel(Modifier.fillMaxWidth()) { Text("Volume par semaine", style = T.item); Text("Semaine du ${w[pick].short()} : ${fr(v[pick], 1)} t soulevées en ${n[pick]} séance${if (n[pick] > 1) "s" else ""}", style = T.body); Spacer(Modifier.height(12.dp)); Row(Modifier.fillMaxWidth().height(130.dp), Arrangement.spacedBy(8.dp), Alignment.Bottom) { v.forEachIndexed { i, x -> Box(Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = "Afficher cette semaine") { pick = i }.semantics { contentDescription = "Semaine du ${w[i].short()}, ${fr(x, 1)} tonnes" }, Alignment.BottomCenter) { Box(Modifier.fillMaxWidth().fillMaxHeight(((x / max).toFloat() * .96f + .04f) * a.value).clip(RoundedCornerShape(6.dp)).background(if (i == pick) C.orange else Color(0xFF4A4A4A))) } } }; Row(Modifier.fillMaxWidth().padding(top = 6.dp), Arrangement.SpaceBetween) { Text(w.first().short(), style = T.small); Text("cette semaine", style = T.small) } } }
@Composable fun MonthCard(h: List<com.banaye.data.SessionWithSets>) { var month by rememberSaveable { mutableLongStateOf(0) }; val first = LocalDate.now().withDayOfMonth(1).plusMonths(month); val days = h.map { it.session.startedAt.date() }.toSet(); val n = days.count { it.withDayOfMonth(1) == first }
    Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { IconBtn(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Mois précédent") { month-- }; Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) { Text(first.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.FRENCH)).replaceFirstChar { it.uppercase() }, style = T.item); Text("$n jour${if (n > 1) "s" else ""} d'entraînement", style = T.small) }; IconBtn(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Mois suivant", enabled = month < 0) { month++ } }
        Row(Modifier.fillMaxWidth()) { dayLetters.forEach { Text(it, Modifier.weight(1f), style = T.small, textAlign = TextAlign.Center) } }; val off = first.dayOfWeek.value - 1; (0 until (off + first.lengthOfMonth() + 6) / 7).forEach { r -> Row(Modifier.fillMaxWidth()) { (0..6).forEach { c -> val k = r * 7 + c - off; Box(Modifier.weight(1f).aspectRatio(1f).padding(3.dp), Alignment.Center) { if (k in 0 until first.lengthOfMonth()) { val d = first.plusDays(k.toLong()); val on = d in days; Box(Modifier.fillMaxSize().clip(CircleShape).background(if (on) C.orange else Color.Transparent).then(if (d == LocalDate.now()) Modifier.border(1.5.dp, C.grey, CircleShape) else Modifier), Alignment.Center) { Text("${k + 1}", style = T.label, color = if (on) C.black else C.soft) } } } } } } } }
@Composable fun SessionDetail(nav: Nav, id: Long, vm: TrainingViewModel = hiltViewModel()) { val s by remember(id) { vm.session(id) }.collectAsStateWithLifecycle(null); var del by remember { mutableStateOf(false) }; val running by vm.running.collectAsStateWithLifecycle(); var ask by remember { mutableStateOf(false) }; val x = s ?: return Page("Séance", nav::back) { Loading() }; val t = x.session; val done = x.sets.filter { it.done }
    val redo = { vm.start(t.title, x.sets.groupBy { it.rank }.toSortedMap().values.map { l -> l.first().let { Prescription(it.exerciseId, l.size, it.min, it.max, it.rest) } }, t.programId, t.dayIndex) { nav.workout(it) } }
    Page(t.title, nav::back, actions = { IconBtn(Icons.Rounded.Delete, "Supprimer la séance") { del = true } }, bottom = { Primary("Refaire cette séance", Modifier.fillMaxWidth(), Icons.Rounded.Replay) { if (running != null) ask = true else redo() } }) { Scroll { Text("${t.startedAt.date().weekday()} ${t.startedAt.date().long()} à ${t.startedAt.time()}", style = T.body); Panel(Modifier.fillMaxWidth()) { Line("Durée", duration(t.seconds)); Line("Séries validées", "${done.size} sur ${x.sets.size}"); if (t.volume > 0) Line("Volume soulevé", "${fr(t.volume, 0)} kg"); Line("Calories estimées", "${t.calories} kcal"); if (t.feeling > 0) Line("Ressenti", feelings[t.feeling - 1]) }; if (t.note.isNotBlank()) Panel(Modifier.fillMaxWidth()) { Text("Note", style = T.label, color = C.orange); Text(t.note, style = T.body) }; SetTable(done, vm.catalog.byId) } }
    if (del) Confirm("Supprimer cette séance ?", "Elle disparaîtra de l'historique et des statistiques.", "Supprimer", { del = false }) { vm.deleteSession(id) { nav.back() } }; if (ask) Confirm("Une séance est en cours", "En commencer une autre supprimera la séance non terminée.", "Commencer", { ask = false }) { redo() } }
