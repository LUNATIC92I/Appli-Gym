package com.banaye.gym.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import com.banaye.domain.Meal
import com.banaye.gym.reminders.Foreground
import kotlinx.coroutines.flow.MutableStateFlow

/** Actions de navigation partagées par les écrans. */
class Nav(private val c: NavHostController) {
    fun back() { if (c.previousBackStackEntry != null) c.popBackStack() }
    fun to(route: String) = c.navigate(route) { launchSingleTop = true }
    fun tab(route: String) = c.navigate(route) { popUpTo("accueil") { saveState = true }; launchSingleTop = true; restoreState = true }
    fun home() { if (!c.popBackStack("accueil", false)) c.navigate("accueil") { popUpTo(0) } }
    fun exercise(id: String) = to("exercice/$id"); fun program(id: String) = to("programme/$id"); fun workout(id: Long) = to("seance/$id")
    fun summary(id: Long) = c.navigate("bilan/$id") { popUpTo("accueil") }
}
private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(Tab("accueil", "Accueil", Icons.Rounded.Home), Tab("exercices", "Exercices", Icons.Rounded.FitnessCenter), Tab("programmes", "Programmes", Icons.Rounded.CalendarMonth), Tab("suivi", "Suivi", Icons.Rounded.Insights), Tab("nutrition", "Nutrition", Icons.Rounded.Restaurant))

@Composable fun Root(target: MutableStateFlow<String?>, app: AppViewModel = hiltViewModel()) = BanayeTheme {
    val gate by app.gate.collectAsStateWithLifecycle(); val prefs by app.prefs.collectAsStateWithLifecycle()
    LifecycleStartEffect(Unit) { Foreground.active = true; onStopOrDispose { Foreground.active = false } }
    CompositionLocalProvider(LocalMotion provides (prefs?.animations ?: true)) { Surface(Modifier.fillMaxSize(), color = C.black) {
        AnimatedContent(gate, transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(200)) }, contentKey = { when (it) { is Gate.Ready -> it.account.id; else -> it } }, label = "entree") { g -> when (g) { Gate.Loading -> Loading(); is Gate.SignedOut -> Entry(app, g.onboarded); is Gate.Ready -> Main(app, target) } }
    } }
}

@Composable private fun Main(app: AppViewModel, target: MutableStateFlow<String?>) {
    val c = rememberNavController(); val nav = remember(c) { Nav(c) }; val entry by c.currentBackStackEntryAsState(); val route = entry?.destination?.route; val running by app.running.collectAsStateWithLifecycle(); val want by target.collectAsStateWithLifecycle(); val d = LocalDensity.current; var bar by remember { mutableStateOf(0.dp) }; val motion = LocalMotion.current
    LaunchedEffect(want, route != null, running?.session?.id) { val t = want; if (t != null && route != null) { if (t == "seance") running?.let { target.value = null; nav.workout(it.session.id) } else { target.value = null; if (t == "accueil") nav.home() else nav.tab(t) } } }
    val onTab = tabs.any { it.route == route }
    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBottom provides if (onTab) bar else 0.dp) {
            val ms = if (motion) 260 else 0; fun isTab(r: String?) = tabs.any { it.route == r }
            NavHost(c, "accueil", enterTransition = { if (isTab(targetState.destination.route)) fadeIn(tween(ms)) else slideInHorizontally(tween(ms)) { it / 5 } + fadeIn(tween(ms)) }, exitTransition = { fadeOut(tween(ms / 2)) }, popEnterTransition = { fadeIn(tween(ms)) }, popExitTransition = { slideOutHorizontally(tween(ms)) { it / 5 } + fadeOut(tween(ms / 2)) }) {
                composable("accueil") { Home(nav, app) }
                composable("exercices") { Groups(nav) }
                composable("groupe/{id}") { ExerciseList(nav, it.arguments?.getString("id") ?: "") }
                composable("exercice/{id}") { ExerciseDetail(nav, it.arguments?.getString("id") ?: "") }
                composable("programmes") { ProgramsScreen(nav) }
                composable("programme/{id}") { ProgramDetail(nav, it.arguments?.getString("id") ?: "") }
                composable("mes-seances") { CustomList(nav) }
                composable("ma-seance/{id}") { CustomEdit(nav, it.arguments?.getString("id")?.toLongOrNull() ?: 0) }
                composable("seance/{id}", enterTransition = { slideInVertically(tween(ms)) { it / 6 } + fadeIn(tween(ms)) }) { Player(nav, app) }
                composable("bilan/{id}") { SummaryScreen(nav) }
                composable("historique") { HistoryScreen(nav) }
                composable("detail-seance/{id}") { SessionDetail(nav, it.arguments?.getString("id")?.toLongOrNull() ?: 0) }
                composable("suivi") { Tracking(nav) }
                composable("comparer") { Compare(nav) }
                composable("nutrition") { Nutrition(nav) }
                composable("menu/{id}") { MenuDetail(nav, it.arguments?.getString("id") ?: "") }
                composable("outils") { Tools(nav) }
                composable("outil/{id}") { Tool(nav, it.arguments?.getString("id") ?: "") }
                composable("profil") { Profile(nav, app) }
                composable("modifier-profil") { EditProfile(nav, app) }
                composable("rappels") { Reminders(nav, app) }
                composable("preferences") { Preferences(nav, app) }
                composable("a-propos") { About(nav) }
            }
        }
        AnimatedVisibility(onTab, Modifier.align(Alignment.BottomCenter), enter = slideInVertically(tween(if (motion) 220 else 0)) { it }, exit = slideOutVertically(tween(if (motion) 160 else 0)) { it }) {
            Column(Modifier.fillMaxWidth().onSizeChanged { bar = with(d) { it.height.toDp() } }.background(C.deep)) {
                running?.let { r -> if (route != "accueil") Row(Modifier.fillMaxWidth().background(C.orange).press({ nav.workout(r.session.id) }).heightIn(min = 48.dp).padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Rounded.PlayArrow, null, tint = C.black); Text("Séance en cours : ${r.session.title}", Modifier.weight(1f).padding(horizontal = 8.dp), style = T.item, color = C.black, maxLines = 1, overflow = TextOverflow.Ellipsis); Text("Reprendre", style = T.button, color = C.black) } }
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(4.dp, 6.dp)) { tabs.forEach { t -> val on = t.route == route; Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).selectable(on, role = Role.Tab) { if (!on) { if (t.route == "accueil") nav.home() else nav.tab(t.route) } }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(t.icon, null, Modifier.size(24.dp), if (on) C.orange else C.grey); Text(t.label, style = T.small.copy(fontSize = androidx.compose.ui.unit.TextUnit(11.5f * minOf(d.fontScale, 1.08f) / d.fontScale, androidx.compose.ui.unit.TextUnitType.Sp)), color = if (on) C.white else C.grey, maxLines = 1, softWrap = false, textAlign = TextAlign.Center) } } }
            }
        }
    }
}
