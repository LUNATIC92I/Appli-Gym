package com.alquran.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import com.alquran.app.R
import com.alquran.app.audio.AudioController
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object QuranRoute
@Serializable data class ZikrRoute(val tab: Int = 0)
@Serializable object LearnRoute
@Serializable object PrayersRoute
@Serializable data class ReaderRoute(val surah: Int, val ayah: Int = 1)
@Serializable data class TafsirRoute(val ayah: Int)
@Serializable data class DhikrListRoute(val category: String, val focus: Int = 0)
@Serializable data class TasbihRoute(val dhikr: Int = 0)
@Serializable data class TopicsRoute(val kind: String)
@Serializable data class TopicRoute(val id: String)
@Serializable data class MemorizeRoute(val surah: Int, val from: Int = 1, val to: Int = 0, val lesson: String = "")
@Serializable object ReviewRoute
@Serializable object QuizRoute
@Serializable object VocabRoute
@Serializable object ProgramRoute
@Serializable object SearchRoute
@Serializable object ProfileRoute
@Serializable object SettingsRoute
@Serializable object DownloadsRoute
@Serializable object SourcesRoute
@Serializable object GuideRoute
@Serializable data class GuideModuleRoute(val id: String)
@Serializable data class GuideStepRoute(val id: String)
@Serializable data class GuideLearnRoute(val id: String)
@Serializable data class GuideExamRoute(val id: String)
@Serializable data class GuideOrderRoute(val id: String)
@Serializable data class CertificateRoute(val id: String)
@Serializable object HajjUmraRoute
@Serializable data class ZakatRoute(val tab: Int = 0)

@Composable
fun AppNav(nav: NavHostController, audio: AudioController) {
    val entry by nav.currentBackStackEntryAsState(); val dest = entry?.destination
    /** Depuis la barre, un onglet retrouve l'état où il a été laissé. Depuis un écran, on arrive toujours à sa racine. */
    fun open(route: Any, fromBar: Boolean) {
        val tab = route is HomeRoute || route is QuranRoute || route is ZikrRoute || route is LearnRoute || route is PrayersRoute
        nav.navigate(route) { launchSingleTop = true; if (tab) { popUpTo(nav.graph.findStartDestination().id) { saveState = fromBar }; restoreState = fromBar } }
    }
    val go: (Any) -> Unit = { open(it, false) }
    val back: () -> Unit = { nav.popBackStack() }
    /** D'une étape à la suivante, l'écran est remplacé : le retour ramène au module et non à chaque étape parcourue. */
    val sibling: (Any) -> Unit = { r -> if (r is GuideStepRoute || r is GuideLearnRoute) nav.navigate(r) { nav.currentBackStackEntry?.destination?.id?.let { popUpTo(it) { inclusive = true } } } else open(r, false) }
    val tabs = listOf(Triple(HomeRoute as Any, R.string.tab_home, R.drawable.ic_home), Triple(QuranRoute, R.string.quran, R.drawable.ic_menu_book), Triple(ZikrRoute(), R.string.zikr, R.drawable.ic_misbaha),
        Triple(LearnRoute, R.string.learn, R.drawable.ic_school), Triple(PrayersRoute, R.string.prayers, R.drawable.ic_mosque))
    val onTab = dest != null && tabs.any { dest.hasRoute(it.first::class) }
    val reading = dest?.hasRoute(ReaderRoute::class) == true
    Scaffold(
        contentWindowInsets = WindowInsets(0), containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Column {
                AudioBar(audio, reading, onTab) { s, a -> if (!reading) go(ReaderRoute(s, a.coerceAtLeast(1))) }
                AnimatedVisibility(onTab, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                    // En grands caractères, les cinq libellés seraient coupés : leur taille est plafonnée.
                    CapFont(1f) { NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        tabs.forEach { (route, label, icon) ->
                            NavigationBarItem(dest?.hasRoute(route::class) == true, { open(route, route !is ZikrRoute) }, { Ic(icon) }, label = { Text(t(label), maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.onSurface, indicatorColor = MaterialTheme.colorScheme.primaryContainer))
                        }
                    } }
                }
            }
        },
    ) { p ->
        NavHost(nav, HomeRoute, Modifier.fillMaxSize().padding(p).consumeWindowInsets(p), enterTransition = { fadeIn(tween(220)) }, exitTransition = { fadeOut(tween(160)) }) {
            composable<HomeRoute> { HomeScreen(go) }
            composable<QuranRoute> { QuranIndexScreen(go) }
            composable<ZikrRoute> { ZikrHubScreen(it.toRoute<ZikrRoute>().tab, go) }
            composable<LearnRoute> { LearnScreen(go) }
            composable<PrayersRoute> { PrayersScreen(go) }
            composable<ReaderRoute> { ReaderScreen(go, back) }
            composable<TafsirRoute> { TafsirScreen(go, back) }
            composable<DhikrListRoute> { DhikrListScreen(go, back) }
            composable<TasbihRoute> { TasbihScreen(back) }
            composable<TopicsRoute> { TopicsScreen(go, back) }
            composable<TopicRoute> { TopicScreen(go, back) }
            composable<MemorizeRoute> { MemorizeScreen(back) }
            composable<ReviewRoute> { ReviewScreen(go, back) }
            composable<QuizRoute> { QuizScreen(go, back) }
            composable<VocabRoute> { VocabScreen(go, back) }
            composable<ProgramRoute> { ProgramScreen(go, back) }
            composable<SearchRoute> { SearchScreen(go, back) }
            composable<ProfileRoute> { ProfileScreen(go, back) }
            composable<SettingsRoute> { SettingsScreen(go, back) }
            composable<DownloadsRoute> { DownloadsScreen(back) }
            composable<SourcesRoute> { SourcesScreen(back) }
            composable<GuideRoute> { GuideScreen(go, back) }
            composable<GuideModuleRoute> { GuideModuleScreen(go, back) }
            composable<GuideStepRoute> { GuideStepScreen(sibling, back) }
            composable<GuideLearnRoute> { GuideLearnScreen(sibling, back) }
            composable<GuideExamRoute> { GuideExamScreen(go, back) }
            composable<GuideOrderRoute> { GuideOrderScreen(back) }
            composable<CertificateRoute> { CertificateScreen(go, back) }
            composable<HajjUmraRoute> { HajjUmraScreen(go, back) }
            composable<ZakatRoute> { ZakatScreen(it.toRoute<ZakatRoute>().tab, go, back) }
        }
    }
}
