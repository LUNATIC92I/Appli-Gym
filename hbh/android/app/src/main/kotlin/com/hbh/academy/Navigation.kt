package com.hbh.academy

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hbh.academy.common.Learner
import com.hbh.academy.common.t
import com.hbh.academy.feature.*
import com.hbh.design.R as D

object Route {
    const val WELCOME = "welcome"; const val ONBOARDING = "onboarding"; const val PLACEMENT = "placement"; const val ACCOUNT = "account"
    const val TODAY = "today"; const val LEARN = "learn"; const val PRACTICE = "practice"; const val TALK = "talk"; const val PROGRESS = "progress"
    const val WORDS = "words"; const val GRAMMAR = "grammar"; const val LISTENING = "listening"; const val READING = "reading"; const val WRITING = "writing"; const val TEMPLATES = "templates"
    const val EXAMS = "exams"; const val PRONUNCIATION = "pronunciation"; const val INTERVIEW = "interview"; const val PRESENTATION = "presentation"; const val PROFILE = "profile"; const val CERTIFICATES = "certificates"
    fun lesson(id: String) = "lesson/$id"
    fun word(id: String) = "word/$id"
    fun review(mode: String) = "review/$mode"
    fun listening(id: String) = "listening/$id"
    fun reading(id: String) = "reading/$id"
    fun chat(id: String) = "chat/$id"
    fun conversation(id: String) = "conversation/$id"
    fun session(kind: SessionKind, ref: String) = "session/$kind/$ref"
}

private data class Tab(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int)

private val tabs = listOf(
    Tab(Route.TODAY, R.string.tab_today, D.drawable.ic_today), Tab(Route.LEARN, R.string.tab_learn, D.drawable.ic_learn), Tab(Route.PRACTICE, R.string.tab_practice, D.drawable.ic_practice),
    Tab(Route.TALK, R.string.tab_talk, D.drawable.ic_talk), Tab(Route.PROGRESS, R.string.tab_progress, D.drawable.ic_progress),
)

@Composable
fun AppNavigation(onboarded: Boolean, learner: Learner?, say: (String) -> Unit) {
    val nav = rememberNavController()
    val start = remember { if (onboarded) Route.TODAY else Route.WELCOME }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    // launchSingleTop évite d'empiler deux fois le même écran sur un double appui.
    val go: (String) -> Unit = { r -> if (r in tabs.map { it.route }) nav.navigate(r) { popUpTo(Route.TODAY) { saveState = true }; launchSingleTop = true; restoreState = true } else nav.navigate(r) { launchSingleTop = true } }
    val back: () -> Unit = { if (!nav.popBackStack()) nav.navigate(Route.TODAY) }
    val home: () -> Unit = { nav.navigate(Route.TODAY) { popUpTo(nav.graph.id) { inclusive = true } } }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).then(if (tabs.any { it.route == route }) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)) {
            NavHost(nav, start) {
                composable(Route.WELCOME) { Welcome({ go(Route.ONBOARDING) }, { go(Route.ACCOUNT) }) }
                composable(Route.ONBOARDING) { OnboardingScreen({ p -> if (p) nav.navigate(Route.PLACEMENT) { popUpTo(Route.WELCOME) { inclusive = true } } else home() }, back) }
                composable(Route.ACCOUNT) { AccountScreen({ if (onboarded) back() else go(Route.ONBOARDING) }, back) }
                composable(Route.PLACEMENT) { PlacementScreen(home, { if (!nav.popBackStack()) home() }) }
                learnerGraph({ learner }, go, back, say) { nav.navigate(Route.WELCOME) { popUpTo(nav.graph.id) { inclusive = true } } }
            }
        }
        // Les libellés courts de la barre restent lisibles sans être coupés lorsque la taille du texte est très grande.
        val density = androidx.compose.ui.platform.LocalDensity.current
        if (tabs.any { it.route == route }) CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, density.fontScale.coerceAtMost(1f))) { NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            tabs.forEach { x -> NavigationBarItem(route == x.route, { go(x.route) }, { Icon(painterResource(x.icon), null) }, label = { Text(t(x.label), style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false) }) }
        } }
    }
}

private fun NavBackStackEntry.id() = arguments?.getString("id").orEmpty()

private fun NavGraphBuilder.learnerGraph(learner: () -> Learner?, go: (String) -> Unit, back: () -> Unit, say: (String) -> Unit, onErased: () -> Unit) {
    fun page(route: String, content: @Composable (Learner, NavBackStackEntry) -> Unit) = composable(route) { e -> learner()?.let { content(it, e) } ?: Loading() }
    fun library(route: String, content: @Composable (Learner, Library, NavBackStackEntry) -> Unit) = page(route) { l, e ->
        val lib by hiltViewModel<LibraryViewModel>().library.collectAsStateWithLifecycle()
        lib?.let { content(l, it, e) } ?: Loading()
    }

    page(Route.TODAY) { l, _ -> TodayScreen(l, go, say) }
    page(Route.LEARN) { l, _ -> LearnScreen(l, go) }
    page(Route.PRACTICE) { l, _ -> PracticeScreen(l, go) }
    library(Route.TALK) { l, lib, _ -> TalkScreen(lib, l, go) }
    page(Route.PROGRESS) { l, _ -> ProgressScreen(l, go) }
    page("lesson/{id}") { l, e -> l.lessons.firstOrNull { it.id == e.id() }?.let { x -> LessonScreen(x, androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "en", back, { go(Route.session(SessionKind.LESSON, x.id)) }, say) } ?: Missing(back) }
    composable("session/{kind}/{ref}") { SessionScreen(back) }
    page(Route.WORDS) { l, _ -> WordsScreen(l, go, back) }
    page("word/{id}") { l, e -> l.words.firstOrNull { it.id == e.id() }?.let { WordScreen(it, l, back, say) } ?: Missing(back) }
    page("review/{id}") { l, e -> ReviewScreen(e.id(), l, back, say) }
    library(Route.GRAMMAR) { l, lib, _ -> GrammarScreen(lib, l, go, back, say) }
    library(Route.LISTENING) { l, lib, _ -> ListeningListScreen(lib, l, go, back) }
    library("listening/{id}") { _, lib, e -> lib.listening.firstOrNull { it.id == e.id() }?.let { u -> ListeningScreen(u, back, { go(Route.session(SessionKind.LISTENING, u.id)) }) } ?: Missing(back) }
    library(Route.READING) { _, lib, _ -> ReadingListScreen(lib, go, back) }
    library("reading/{id}") { l, lib, e -> lib.reading.firstOrNull { it.id == e.id() }?.let { u -> ReadingScreen(u, l, back, { go(Route.session(SessionKind.READING, u.id)) }, say) } ?: Missing(back) }
    library(Route.WRITING) { _, lib, _ -> WritingScreen(lib, go, back) }
    library(Route.TEMPLATES) { _, lib, _ -> TemplatesScreen(lib, back) }
    page(Route.EXAMS) { l, _ -> ExamsScreen(l, go, back) }
    page(Route.PRONUNCIATION) { l, _ -> PronunciationScreen(l, back) }
    library(Route.INTERVIEW) { _, lib, _ -> InterviewScreen(lib, back) }
    composable(Route.PRESENTATION) { PresentationScreen(back) }
    composable("chat/{id}") { ChatScreen(back) }
    composable("conversation/{id}") { ConversationScreen(back) }
    page(Route.PROFILE) { l, _ -> ProfileScreen(l, go, back, onErased) }
    page(Route.CERTIFICATES) { l, _ -> CertificatesScreen(l, back) }
}

@Composable private fun Loading() = Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

@Composable private fun Missing(back: () -> Unit) = com.hbh.academy.common.Screen("", back) { com.hbh.design.Notice(t(R.string.missing), t(R.string.missing_body), com.hbh.design.Tone.WARNING) }
