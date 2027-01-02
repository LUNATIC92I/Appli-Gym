package com.banaye.gym.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.banaye.data.*
import com.banaye.domain.*
import java.time.LocalDate

private val poses = listOf("Face", "Profil", "Dos")
/** Choix d'une image : galerie système ou appareil photo, sans autorisation de lecture des fichiers. */
@Composable fun rememberPhotoPicker(store: PhotoStore, onImage: (Uri) -> Unit): Pair<() -> Unit, () -> Unit> { val c = LocalContext.current; val file = remember { store.capture() }
    fun uri() = FileProvider.getUriForFile(c, "${c.packageName}.fichiers", file)
    val g = rememberLauncherForActivityResult(PickVisualMedia()) { it?.let(onImage) }; val cam = rememberLauncherForActivityResult(TakePicture()) { if (it) onImage(uri()) }; return { g.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) } to { runCatching { cam.launch(uri()) }.onFailure { android.widget.Toast.makeText(c, "Aucun appareil photo disponible.", android.widget.Toast.LENGTH_SHORT).show() } } }

@Composable fun Tracking(nav: Nav, vm: BodyViewModel = hiltViewModel()) {
    var tab by rememberSaveable { mutableStateOf("Corps") }; val msg by vm.message.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().statusBarsPadding()) { Text("Suivi", Modifier.padding(16.dp, 12.dp, 16.dp, 0.dp), style = T.hero); Tabs(listOf("Corps", "Photos", "Séances"), tab, { it }) { tab = it }; Scroll(state = key(tab) { rememberScrollState() }) { Spacer(Modifier.height(2.dp)); when (tab) { "Corps" -> BodyTab(nav, vm); "Photos" -> PhotosTab(nav, vm); else -> SessionsTab(nav, vm) } } }
    msg?.let { m -> AlertDialog({ vm.message.value = null }, { TextButton({ vm.message.value = null }) { Text("Compris") } }, text = { Text(m, style = T.body) }) }
}
@Composable private fun BodyTab(nav: Nav, vm: BodyViewModel) {
    val all by vm.entries.collectAsStateWithLifecycle(); val account by vm.account.collectAsStateWithLifecycle(); val l = all; val a = account; if (l == null || a == null) return Box(Modifier.height(300.dp)) { Loading() }
    var add by remember { mutableStateOf<LocalDate?>(null) }; var metric by rememberSaveable { mutableStateOf(Metric.WEIGHT) }; var period by rememberSaveable { mutableIntStateOf(90) }; var del by remember { mutableStateOf<BodyEntry?>(null) }; var more by rememberSaveable { mutableStateOf(false) }; val w = l.lastOrNull { it.weight != null }?.weight
    if (w != null) { val b = Body.bmi(w, a.heightCm); val c = Body.classify(b); val (lo, hi) = Body.healthyRange(a.heightCm)
        Panel(Modifier.fillMaxWidth()) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Indice de masse corporelle", style = T.label); Counter(b, T.hero, digits = 1); Text(c.label, style = T.strong, color = if (c == Body.BmiClass.NORMAL) C.orange else C.white) }; Column(horizontalAlignment = Alignment.End) { Text("${fr(w, 1)} kg", style = T.title); Text("${fr(a.heightCm)} cm", style = T.body) } }; Spacer(Modifier.height(14.dp)); BmiScale(b); Spacer(Modifier.height(8.dp)); Text("Repère pour votre taille : de ${fr(lo, 0)} à ${fr(hi, 0)} kg. L'IMC ne distingue pas le muscle de la graisse : il est peu adapté aux personnes très musclées, aux moins de 18 ans et pendant la grossesse.", style = T.small) } }
    Primary("Ajouter des mesures", Modifier.fillMaxWidth(), Icons.Rounded.Add) { add = vm.today }
    Section("Évolution"); Chips(Metric.entries.toList(), metric, { it.label }) { metric = it }; val from = if (period == 0) LocalDate.MIN else vm.today.minusDays(period.toLong()); val pts = l.mapNotNull { e -> metric.get(e)?.let { LocalDate.ofEpochDay(e.day) to it } }.filter { it.first >= from }
    Panel(Modifier.fillMaxWidth()) { Chips(listOf(30, 90, 365, 0), period, { when (it) { 30 -> "1 mois"; 90 -> "3 mois"; 365 -> "1 an"; else -> "Tout" } }) { period = it }; if (pts.size < 2) Empty(Icons.Rounded.ShowChart, "Pas encore de courbe", "Il faut au moins deux mesures sur la période choisie.") else { val d = pts.last().second - pts.first().second; FlowRow(Modifier.fillMaxWidth().padding(vertical = 6.dp), Arrangement.SpaceBetween) { Text("${fr(pts.last().second, 1)} ${metric.unit}", style = T.number); Text("${signed(d)} ${metric.unit} depuis le ${pts.first().first.short()}", style = T.body) }; TimeChart(pts, metric.unit, "Évolution : ${metric.label}", target = if (metric == Metric.WEIGHT) a.targetWeight else null); if (metric == Metric.WEIGHT) Stats.weeklyTrend(pts.map { it.first.toEpochDay() to it.second })?.let { Text("Tendance : ${signed(it, 2)} kg par semaine. Touchez la courbe pour lire une valeur.", style = T.small) } } }
    Section("Dernières mensurations", action = "Comparer") { nav.to("comparer") }
    Panel(Modifier.fillMaxWidth()) { Metric.entries.forEach { m -> val v = l.mapNotNull(m.get); Line("Tour de ${m.label.lowercase()}".takeIf { m != Metric.WEIGHT } ?: "Poids", if (v.isEmpty()) "À mesurer" else "${fr(v.last(), 1)} ${m.unit}" + if (v.size > 1) "  (${signed(v.last() - v.first())})" else "") } }
    Section("Journal des mesures"); val shown = l.reversed().let { if (more) it else it.take(5) }; shown.forEach { e -> Panel(Modifier.fillMaxWidth(), 12.dp) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(LocalDate.ofEpochDay(e.day).long(), style = T.item); Text(Metric.entries.mapNotNull { m -> m.get(e)?.let { "${m.label.lowercase()} ${fr(it, 1)} ${m.unit}" } }.joinToString().replaceFirstChar { it.uppercase() }, style = T.small) }; IconBtn(Icons.Rounded.Edit, "Modifier", tint = C.grey) { add = LocalDate.ofEpochDay(e.day) }; IconBtn(Icons.Rounded.Delete, "Supprimer", tint = C.grey) { del = e } } } }; if (l.size > 5) LinkText(if (more) "Réduire" else "Afficher les ${l.size} fiches") { more = !more }
    add?.let { d -> EntrySheet(d, l, vm.today, { add = null }) { day, v -> vm.save(day, v); add = null } }; del?.let { e -> Confirm("Supprimer cette fiche ?", LocalDate.ofEpochDay(e.day).long(), "Supprimer", { del = null }) { vm.delete(e) } }
}
fun signed(d: Double, digits: Int = 1) = (if (d > 0 && fr(d, digits) != "0") "+" else "") + fr(d, digits)
@Composable private fun BmiScale(b: Double) = Column(Modifier.semantics(true) { contentDescription = "IMC ${fr(b, 1)}" }) { val lo = 15.0; val hi = 40.0; val f = ((b - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f); BoxWithConstraints(Modifier.fillMaxWidth().height(18.dp)) { Row(Modifier.align(Alignment.Center).fillMaxWidth().height(8.dp).clip(CircleShape), Arrangement.spacedBy(2.dp)) { listOf(3.5f to C.grey, 6.5f to C.orange, 5f to Color(0xFFB88A6B), 10f to Color(0xFF6E5A4D)).forEach { (w, c) -> Box(Modifier.weight(w).fillMaxHeight().background(c)) } }; Box(Modifier.offset(x = (maxWidth - 6.dp) * f).width(6.dp).fillMaxHeight().clip(CircleShape).background(C.white)) }; Row(Modifier.fillMaxWidth()) { listOf(3.5f to "15", 6.5f to "18,5", 5f to "25", 10f to "30").forEach { (w, t) -> Text(t, Modifier.weight(w), style = T.small, maxLines = 1, softWrap = false) } } }
@Composable private fun EntrySheet(initial: LocalDate, all: List<BodyEntry>, today: LocalDate, onDismiss: () -> Unit, onSave: (LocalDate, Map<Metric, Double?>) -> Unit) = Sheet(onDismiss) {
    var day by remember { mutableStateOf(initial) }; val e = all.firstOrNull { it.day == day.toEpochDay() }; val v = remember(day) { mutableStateMapOf<Metric, String>().apply { Metric.entries.forEach { m -> put(m, e?.let(m.get)?.let { fr(it, 1) } ?: "") } } }; fun err(m: Metric) = v[m].orEmpty().let { if (it.isBlank()) null else Validation.number(it, if (m == Metric.WEIGHT) Limits.weight else Limits.girth, m.unit) }
    Text("Mesures", style = T.title); DateField("Date", day, max = today) { day = it }; Metric.entries.forEach { m -> NumberField(v[m].orEmpty(), { v[m] = it }, if (m == Metric.WEIGHT) "Poids" else "Tour de ${m.label.lowercase()}", m.unit, error = err(m), ime = if (m == Metric.THIGH) ImeAction.Done else ImeAction.Next) }; Text("Mesurez toujours au même endroit, ruban à plat et sans serrer. Les champs vides ne modifient rien.", style = T.small)
    Primary("Enregistrer", Modifier.fillMaxWidth(), enabled = v.values.any { it.isNotBlank() } && Metric.entries.all { err(it) == null }) { onSave(day, v.mapValues { parseNumber(it.value) }) }
}
@Composable private fun PhotosTab(nav: Nav, vm: BodyViewModel) {
    val all by vm.photos.collectAsStateWithLifecycle(); val l = all ?: return Box(Modifier.height(300.dp)) { Loading() }; var add by remember { mutableStateOf(false) }; var pose by rememberSaveable { mutableStateOf("Face") }; var day by remember { mutableStateOf(vm.today) }; var view by remember { mutableStateOf<ProgressPhoto?>(null) }; var del by remember { mutableStateOf<ProgressPhoto?>(null) }; val (gallery, camera) = rememberPhotoPicker(vm.store) { vm.addPhoto(it, pose, day); add = false }
    Info("Les photos restent dans l'espace privé de l'application. Elles n'apparaissent pas dans votre galerie et ne sont envoyées nulle part.", icon = Icons.Rounded.Lock); Primary("Ajouter une photo", Modifier.fillMaxWidth(), Icons.Rounded.AddAPhoto) { day = vm.today; add = true }
    if (l.size > 1) Secondary("Comparer deux photos", Modifier.fillMaxWidth(), Icons.AutoMirrored.Rounded.CompareArrows) { nav.to("comparer") }
    if (l.isEmpty()) Empty(Icons.Rounded.PhotoCamera, "Aucune photo", "Une photo par mois, au même endroit et sous la même lumière, montre mieux l'évolution que la balance.")
    l.groupBy { it.day }.toSortedMap(reverseOrder()).forEach { (d, p) -> Section(LocalDate.ofEpochDay(d).long()); p.chunked(3).forEach { r -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) { r.forEach { x -> Column(Modifier.weight(1f)) { AsyncImage(vm.store.file(x.file), "Photo de ${x.pose.lowercase()}", Modifier.fillMaxWidth().aspectRatio(.75f).clip(RoundedCornerShape(12.dp)).background(C.card).clickable { view = x }, contentScale = ContentScale.Crop); Text(x.pose, style = T.small) } }; repeat(3 - r.size) { Spacer(Modifier.weight(1f)) } } } }
    if (add) Sheet({ add = false }) { Text("Nouvelle photo", style = T.title); DateField("Date", day, max = vm.today) { day = it }; Chips(poses, pose, { it }) { pose = it }; Primary("Prendre une photo", Modifier.fillMaxWidth(), Icons.Rounded.PhotoCamera, onClick = camera); Secondary("Choisir dans la galerie", Modifier.fillMaxWidth(), Icons.Rounded.PhotoLibrary, onClick = gallery) }
    view?.let { p -> Dialog({ view = null }, DialogProperties(usePlatformDefaultWidth = false)) { Box(Modifier.fillMaxSize().background(C.black).systemBarsPadding()) { AsyncImage(vm.store.file(p.file), "Photo de ${p.pose.lowercase()}", Modifier.fillMaxSize(), contentScale = ContentScale.Fit); Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) { IconBtn(Icons.Rounded.Close, "Fermer", bg = Color(0xB3101010)) { view = null }; Text("${p.pose}, ${LocalDate.ofEpochDay(p.day).long()}", Modifier.weight(1f).padding(horizontal = 10.dp), style = T.strong); IconBtn(Icons.Rounded.Delete, "Supprimer la photo", bg = Color(0xB3101010)) { del = p } } } } }; del?.let { p -> Confirm("Supprimer cette photo ?", "Elle sera effacée définitivement de l'application.", "Supprimer", { del = null }) { vm.delete(p); view = null } }
}
@Composable private fun SessionsTab(nav: Nav, vm: BodyViewModel) { val h by vm.history.collectAsStateWithLifecycle(); val l = h ?: return Box(Modifier.height(300.dp)) { Loading() }; if (l.isEmpty()) return Empty(Icons.Rounded.History, "Aucune séance terminée", "Votre première séance apparaîtra ici avec ses séries, sa durée et ses records.", action = "Choisir un programme") { nav.tab("programmes") }; VolumeCard(l); MonthCard(l); Section("Dernières séances", action = "Tout voir") { nav.to("historique") }; l.take(5).forEach { SessionRow(it) { nav.to("detail-seance/${it.session.id}") } } }

@Composable fun Compare(nav: Nav, vm: BodyViewModel = hiltViewModel()) {
    val e by vm.entries.collectAsStateWithLifecycle(); val p by vm.photos.collectAsStateWithLifecycle(); val l = e; val ph = p; if (l == null || ph == null) return Loading(); val dates = (l.map { it.day } + ph.map { it.day }).distinct().sorted(); var a by rememberSaveable { mutableStateOf<Long?>(null) }; var b by rememberSaveable { mutableStateOf<Long?>(null) }; var pick by remember { mutableStateOf<Int?>(null) }; var pose by rememberSaveable { mutableStateOf("Face") }
    Page("Comparer deux dates", nav::back) { if (dates.size < 2) return@Page Empty(Icons.AutoMirrored.Rounded.CompareArrows, "Il manque une date", "Ajoutez des mesures ou des photos à deux dates différentes pour les comparer.", action = "Revenir au suivi") { nav.back() }; val x = a?.takeIf { it in dates } ?: dates.first(); val y = b?.takeIf { it in dates } ?: dates.last()
        Scroll { Row2 { listOf("Avant" to x, "Après" to y).forEachIndexed { i, (t, d) -> Panel(Modifier.weight(1f).fillMaxHeight(), onClick = { pick = i }) { Text(t, style = T.label, color = C.orange); Text(LocalDate.ofEpochDay(d).long(), style = T.item); Text("Changer", style = T.small) } } }
            // Dernière valeur connue à la date choisie.
            fun at(m: Metric, d: Long) = l.filter { it.day <= d }.mapNotNull(m.get).lastOrNull()
            val n = kotlin.math.abs(y - x); Panel(Modifier.fillMaxWidth()) { Text("$n jours d'écart", style = T.label); Spacer(Modifier.height(6.dp)); Row { Text("", Modifier.weight(1.1f)); listOf("Avant", "Après", "Écart").forEach { Text(it, Modifier.weight(1f), style = T.small, textAlign = androidx.compose.ui.text.style.TextAlign.End) } }; Metric.entries.forEach { m -> val u = at(m, x); val v = at(m, y); Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Text(m.label, Modifier.weight(1.1f), style = T.body); listOf(u?.let { fr(it, 1) } ?: "non noté", v?.let { fr(it, 1) } ?: "non noté", if (u != null && v != null) signed(v - u) else "").forEachIndexed { i, s -> Text(s, Modifier.weight(1f), style = if (s == "non noté") T.small else T.strong, color = if (i == 2) C.orange else if (s == "non noté") C.grey else C.white, textAlign = androidx.compose.ui.text.style.TextAlign.End) } } }; Text("Poids en kilogrammes, tours en centimètres. Valeur la plus récente à chaque date.", style = T.small) }
            Section("Photos"); Chips(poses, pose, { it }) { pose = it }; val q = ph.filter { it.pose == pose }; val pa = q.lastOrNull { it.day <= x } ?: q.firstOrNull(); val pb = q.lastOrNull { it.day <= y }; if (pa == null || pb == null || pa == pb) Empty(Icons.Rounded.PhotoCamera, "Pas de paire de photos", "Il faut deux photos « ${pose.lowercase()} » prises à des dates différentes.") else { BeforeAfter(vm.store, pa, pb); Text("Avant : ${LocalDate.ofEpochDay(pa.day).long()}. Après : ${LocalDate.ofEpochDay(pb.day).long()}. Faites glisser la ligne.", style = T.small) } } }
    pick?.let { i -> Sheet({ pick = null }) { Text(if (i == 0) "Date de départ" else "Date d'arrivée", style = T.title); dates.reversed().forEach { d -> Choice(LocalDate.ofEpochDay(d).long(), listOfNotNull("mesures".takeIf { l.any { it.day == d } }, "photos".takeIf { ph.any { it.day == d } }).joinToString(" et ").replaceFirstChar { it.uppercase() }, d == if (i == 0) (a ?: dates.first()) else (b ?: dates.last())) { if (i == 0) a = d else b = d; pick = null } } } }
}
@Composable private fun BeforeAfter(store: PhotoStore, a: ProgressPhoto, b: ProgressPhoto) { var f by remember { mutableFloatStateOf(.5f) }; Column { BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(.75f).clip(RoundedCornerShape(18.dp)).background(C.card).pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> f = (ch.position.x / size.width).coerceIn(0f, 1f); ch.consume() } }) { AsyncImage(store.file(b.file), "Après", Modifier.fillMaxSize(), contentScale = ContentScale.Crop); AsyncImage(store.file(a.file), "Avant", Modifier.fillMaxSize().clip(GenericShape { s, _ -> addRect(Rect(0f, 0f, s.width * f, s.height)) }), contentScale = ContentScale.Crop); Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((maxWidth * f - 1.5.dp).roundToPx(), 0) }.width(3.dp).fillMaxHeight().background(C.orange)); Row(Modifier.fillMaxWidth().padding(10.dp), Arrangement.SpaceBetween) { Tag("Avant"); Tag("Après") } }; Slider(f, { f = it }, Modifier.semantics { contentDescription = "Position de la comparaison" }) } }
