package com.alquran.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.alquran.app.ui.certificate
import com.alquran.app.ui.guideIcon
import com.alquran.app.ui.illustration
import com.alquran.data.*
import com.alquran.data.user.MetalPrice
import com.alquran.domain.*
import com.github.takahirom.roborazzi.captureRoboImage
import dagger.hilt.android.testing.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.*
import javax.inject.Inject

private const val PHONE = "w392dp-h850dp-420dpi"

/** Guide pratique dans la véritable activité : parcours, leçons, évaluation, certificat, calculateurs. */
@HiltAndroidTest
@UninstallModules(ClockModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "fr-$PHONE")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuideAppTest {
    @BindValue @JvmField val clock: Clock = Clock.fixed(Instant.parse("2027-01-10T09:00:00Z"), ZoneId.systemDefault())
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val setup = object : ExternalResource() {
        override fun before() {
            androidx.test.espresso.IdlingPolicies.setMasterPolicyTimeout(15, java.util.concurrent.TimeUnit.SECONDS); hilt.inject(); val app = RuntimeEnvironment.getApplication(); AlQuranApp.createChannels(app)
            WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setWorkerFactory(workers).build())
            // Prix d'essai déjà en mémoire et récents : aucun accès au réseau.
            runBlocking { settings.update { Settings(onboarded = true, name = "Exemple", place = Place("N'Djamena", "TD", 12.1067, 15.0444, "Africa/Ndjamena")) }; user.dao.putPrices(listOf("GOLD" to 70000.0, "SILVER" to 1000.0).map { (m, v) -> MetalPrice(m, "XAF", v, "2027-01-09", clock.millis()) }) }
        }
    }
    @get:Rule(order = 2) val ui = createAndroidComposeRule<MainActivity>()
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var user: UserRepository
    @Inject lateinit var content: ContentRepository
    @Inject lateinit var workers: HiltWorkerFactory

    private fun wait(m: SemanticsMatcher) = try { ui.waitUntil(15_000) { ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() } } catch (e: ComposeTimeoutException) { shot("echec"); throw AssertionError("Introuvable : ${m.description}", e) }
    private fun until(f: () -> Boolean) = ui.waitUntil(8_000) { ui.waitForIdle(); f() }
    private fun wait(text: String, sub: Boolean = false) = wait(hasText(text, sub))
    private fun shown(m: SemanticsMatcher) = ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty()
    /** Fait défiler jusqu'à l'élément. Une page peut encore charger son contenu : l'essai est renouvelé. */
    private fun list(m: SemanticsMatcher) { try { ui.waitUntil(15_000) { ui.waitForIdle(); shown(m) && ui.onAllNodes(hasTestTag("list")).fetchSemanticsNodes().isEmpty() || runCatching { ui.onAllNodes(hasTestTag("list")).onLast().performScrollToNode(m) }.isSuccess } } catch (e: ComposeTimeoutException) { shot("echec"); throw AssertionError("Introuvable : ${m.description}", e) } }
    private fun tap(m: SemanticsMatcher) { ui.waitForIdle(); ui.waitUntil(15_000) { ui.waitForIdle(); shown(m) || runCatching { ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(m) }.isSuccess }; wait(m); val n = ui.onAllNodes(m).onFirst(); runCatching { n.performScrollTo() }; n.performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun tap(text: String, sub: Boolean = false) = tap(hasText(text, sub) and hasClickAction())
    private fun icon(d: String) = tap(hasContentDescription(d) and hasClickAction())
    private fun tag(s: String) = tap(hasTestTag(s))
    /** Saisie, puis fermeture du clavier : un champ encore actif et sorti de l'écran empêche le banc d'essai de se dire au repos. */
    private fun type(tag: String, v: String) { list(hasTestTag(tag)); ui.onNodeWithTag(tag).performTextReplacement(v); ui.waitForIdle(); ui.runOnUiThread { ui.activity.currentFocus?.clearFocus() } }
    private fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) { ui.waitForIdle(); ui.onAllNodes(isRoot()).onLast().captureRoboImage("build/shots/$name.png") }
    private fun home() = wait(hasTestTag("home"))
    private fun done(step: String) = runBlocking { user.dao.allGuideProgress().any { it.step == step && it.item == GuideRules.STEP } }

    @Test fun ablutions_mode_apprentissage_et_fiche() {
        home(); shot("64-accueil-guide"); tap("Guide pratique"); wait(hasTestTag("module_wudu")); shot("65-guide"); tag("module_wudu"); wait(hasTestTag("wudu_01")); shot("66-ablutions")
        tag("learn"); wait("Étape 1 sur 17 : Observer"); shot("67-observer"); tag("continue"); wait("Pratiquer", true); list(hasTestTag("continue")); ui.onNodeWithTag("continue").assertIsNotEnabled()
        val n = runBlocking { content.guideActions().getValue("wudu_01") }; repeat(n) { tag("action_$it") }; shot("68-pratiquer"); assertFalse("rien n'est validé avant la fin", done("wudu_01")); tag("continue")
        val q = runBlocking { content.guideStep("wudu_01", "rashid")!!.questions }; repeat(q.size) { i -> wait(hasTestTag("choice_0")); val x = q.first { ui.onAllNodesWithText(it.question).fetchSemanticsNodes().isNotEmpty() }; tap(x.good); if (i == 0) shot("69-verifier"); tag("continue") }
        wait("Leçon validée"); shot("70-lecon-validee"); until { done("wudu_01") }; assertEquals(n + 1, runBlocking { user.dao.allGuideProgress().size }); assertEquals(q.size, runBlocking { user.dao.allGuideResults().single().correct })
        tag("next_lesson"); wait("Étape 2 sur 17 : Observer"); back(); wait("Étapes validées : 1 sur 17", true)
        tag("wudu_07"); wait("Se laver le visage"); shot("71-visage"); tag("action_0"); until { runBlocking { user.dao.allGuideProgress().any { it.step == "wudu_07" && it.item == 0 } } }; list(hasText("Références")); shot("72-references"); tag("validate"); until { done("wudu_07") }
        icon("Ajouter aux favoris"); until { runBlocking { user.dao.allFavorites().singleOrNull()?.ref == "wudu_07" } }; back(); back(); back(); icon("Mon espace"); tap("Les petites ablutions", true); wait("Se laver le visage")
    }
    @Test fun toutes_les_etapes_s_affichent() {
        val steps = runBlocking { content.guideSteps() }; val app = RuntimeEnvironment.getApplication(); steps.map { it.illustration }.toSet().forEach { assertTrue(it, ContextCompat.getDrawable(app, illustration(it))!!.intrinsicWidth > 0) }; runBlocking { content.guideModules() }.forEach { assertNotEquals(R.drawable.ic_auto_stories, guideIcon(it.icon)) }
        home(); tap("Guide pratique")
        for (m in listOf("wudu", "hajj")) { tag("module_$m"); val l = steps.filter { it.module == m }; tag(l.first().id); l.forEachIndexed { i, s -> wait(hasText(s.titleFr) and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.Heading)); ui.onNodeWithTag("illustration").assertExists(); if (s.id == "hajj_08") shot("73-tawaf"); if (s.id == "hajj_10") { list(hasText("Selon les écoles")); shot("74-ecoles") }; if (i < l.size - 1) tag("next_step") }; back(); wait(hasTestTag("learn")); back() }
    }
    @Test fun hajj_suivi_remise_a_zero_et_comparaison() {
        home(); tap("Hajj"); wait("Parcours"); shot("75-hajj"); tag("check_hajj_01"); until { done("hajj_01") }; tag("check_hajj_02"); until { done("hajj_02") }; list(hasText("Étapes validées : 2 sur 20")); tag("check_hajj_02"); until { !done("hajj_02") }; list(hasText("Étapes validées : 1 sur 20")); shot("76-hajj-suivi")
        icon("Remettre à zéro"); tap("Confirmer"); until { runBlocking { user.dao.allGuideProgress().isEmpty() } }; tap("Différences entre Hajj et Oumrah"); wait("Sept tours", true); shot("77-comparaison"); list(hasText("Offrande")); shot("78-comparaison-suite")
    }
    @Test fun ordre_des_quatre_takbir() {
        home(); tap("Guide pratique"); tag("module_janaza"); tap("Remettre dans l'ordre"); wait(hasTestTag("order_0")); val n = runBlocking { content.guideModules().first { it.id == "janaza" }.order.size }
        tag("order_2"); wait("Ce n'est pas encore son tour."); shot("79-ordre"); repeat(n) { tag("order_$it") }; wait("Terminé : ${n - 1} sur $n", true); shot("80-ordre-termine"); until { runBlocking { user.dao.allGuideResults().singleOrNull()?.let { it.kind == "order" && it.correct == n - 1 } == true } }
        back(); tag("janaza_05"); wait("Premier Takbir"); shot("81-takbir")
    }
    @Test fun evaluation_et_certificat() {
        runBlocking { content.guideSteps().filter { it.module == "foi" }.forEach { user.validateGuide(it.id, 0) } }; val bank = runBlocking { content.guideQuestions("foi") }
        home(); tap("Guide pratique"); tag("module_foi"); tap("Certificat pédagogique"); wait("Le certificat s'obtient", true); shot("82-certificat-a-obtenir"); tap("Évaluation du module"); wait(hasTestTag("choice_0"))
        repeat(10) { i -> val q = bank.first { ui.onAllNodesWithText(it.question).fetchSemanticsNodes().isNotEmpty() }; tap(if (i < 2) q.wrong[0] else q.good); if (i == 0) shot("83-evaluation"); tag("continue") }
        wait("8 sur 10"); shot("84-resultat"); until { runBlocking { user.dao.allGuideResults().single().correct == 8 } }; tap("Voir le certificat"); wait(hasTestTag("certificate")); shot("85-certificat")
        val b = certificate(ui.activity, "Exemple", "Les six piliers de la foi", 6, 8, 10, clock.millis(), false); assertEquals(1600 to 1130, b.width to b.height); java.io.File("build/shots/86-certificat-image.png").outputStream().use { assertTrue(b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
    }
    @Test fun zakat_calcul_historique() {
        home(); tap("Zakat"); wait("Vos avoirs et vos dettes"); shot("87-zakat"); type("amount_CASH", "2 000 000"); type("amount_BANK", "5.500.000"); type("amount_DEBTS", "500000"); list(hasTestTag("amount_CASH")); shot("88-saisie")
        type("amount_WORN", "1000000"); list(hasTestTag("prices")); wait("Or : 70", true); shot("89-nisab"); tap("Oui, l'année est écoulée"); list(hasTestTag("result")); wait(hasTestTag("due")); fun due() = ui.onNodeWithTag("due").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text.filter { it.isDigit() }
        // 7 500 000 moins 500 000 = 7 000 000, au-dessus de 85 x 70 000 = 5 950 000. Un quart de dixième : 175 000.
        assertEquals("175000", due()); shot("90-resultat"); list(hasTestTag("save")); shot("91-detail"); tag("save"); until { runBlocking { user.dao.allZakat().singleOrNull()?.due == "175000" } }
        tap("Hanafite"); list(hasTestTag("result")); until { due() == "200000" }; tap("Chaféite"); list(hasTestTag("result")); until { due() == "187500" }; assertEquals(School.SHAFII, runBlocking { settings.get().school })
        tap("Non, pas encore"); list(hasTestTag("result")); wait("Rien n'est dû", true); type("amount_CASH", "abc"); wait("Montant non reconnu"); type("amount_CASH", "0"); type("amount_BANK", "100000"); type("amount_WORN", ""); list(hasTestTag("result")); wait("Le Nisab n'est pas atteint", true)
        tap("Historique"); wait(hasTestTag("record")); shot("92-historique"); tag("record"); wait("Reprendre avec les prix actuels"); shot("93-detail-enregistre"); tap("Reprendre avec les prix actuels"); wait("Vos avoirs et vos dettes"); type("amount_BANK", "5500000"); tap("Historique"); icon("Supprimer"); tap("Confirmer"); until { runBlocking { user.dao.allZakat().isEmpty() } }
    }
    @Test fun poids_de_l_or_et_zakat_al_fitr() {
        home(); tap("Zakat"); tap("Calculer à partir du poids"); wait("Poids en grammes"); ui.onNodeWithTag("grams").performTextInput("100"); wait(hasTestTag("weight_value")); shot("94-poids"); tap("Valider"); list(hasTestTag("amount_GOLD")); wait(hasTestTag("amount_GOLD") and hasText("5250000"))
        tap("Zakat al-Fitr"); wait("Personnes à charge, vous compris"); repeat(5) { icon("Une personne de plus") }; type("kilo_price", "800"); list(hasTestTag("fitr_result")); wait("15 kg de nourriture"); wait("12", true); shot("95-fitr"); tag("save_fitr"); until { runBlocking { user.dao.allZakat().singleOrNull()?.base == "15" } }
        tap("En argent"); type("per_person", "1.500"); list(hasTestTag("fitr_result")); wait("9", true); tag("save_fitr"); until { runBlocking { user.dao.allZakat().any { it.due == "9000" } } }; tap("Historique"); wait("15 kg de nourriture"); shot("96-fitr-historique")
    }
    @Test fun recherche_dans_le_guide() { home(); icon("Recherche"); ui.onNodeWithTag("search").performTextReplacement("tayammum"); wait("Quand l'eau manque", true); shot("97-recherche-guide"); tap("Quand l'eau manque", true); wait(hasTestTag("illustration")) }
    @Test @Config(qualifiers = "ar-ldrtl-$PHONE") fun guide_en_arabe() {
        home(); tap("الدليل العملي"); wait(hasTestTag("module_wudu")); shot("98-ar-guide"); tag("module_umra"); wait(hasTestTag("umra_01")); shot("99-ar-oumrah"); tag("umra_07"); wait(hasTestTag("illustration")); shot("100-ar-tawaf"); back(); back(); back(); tap("الزكاة"); type("amount_CASH", "٩٠٠٠٠٠٠"); tap("نعم، تم الحول"); list(hasTestTag("result")); wait(hasTestTag("due")); shot("101-ar-zakat")
    }
    @Test @Config(qualifiers = "fr-w320dp-h568dp-xhdpi", fontScale = 1.5f) fun petit_ecran_sombre() {
        runBlocking { settings.update { it.copy(theme = ThemeMode.DARK) } }; home(); tap("Guide pratique"); wait(hasTestTag("module_wudu")); shot("102-petit-guide"); tag("module_lavage"); wait(hasTestTag("learn")); shot("103-petit-lavage"); tag("lavage_05"); wait(hasTestTag("illustration")); shot("104-petit-etape"); back(); back(); back(); tap("Zakat"); wait("Monnaie"); shot("105-petit-zakat"); type("amount_CASH", "9000000"); list(hasTestTag("result")); shot("106-petit-resultat")
    }
}
