package com.hbh.academy

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.work.testing.WorkManagerTestInitHelper
import com.github.takahirom.roborazzi.captureRoboImage
import com.hbh.data.*
import com.hbh.domain.*
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import kotlinx.coroutines.flow.first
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
import javax.inject.Inject

private const val PHONE = "w392dp-h850dp-420dpi"

/** Parcours complets dans la véritable activité : navigation, base Room et préférences réelles. */
@HiltAndroidTest
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "fr-$PHONE")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppTest {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val work = object : ExternalResource() { override fun before() { WorkManagerTestInitHelper.initializeTestWorkManager(RuntimeEnvironment.getApplication()); hilt.inject(); runBlocking { prefs.clear() } } }
    @get:Rule(order = 2) val ui = createAndroidComposeRule<MainActivity>()
    @Inject lateinit var prefs: PreferencesRepository
    @Inject lateinit var learning: LearningRepository
    @Inject lateinit var content: ContentRepository

    private fun wait(text: String, sub: Boolean = false) = ui.waitUntil(8_000) { ui.onAllNodesWithText(text, sub).fetchSemanticsNodes().isNotEmpty() }
    private fun tap(text: String, sub: Boolean = false, index: Int = 0) { wait(text, sub); val n = ui.onAllNodes(hasText(text, sub) and hasClickAction())[index]; runCatching { n.performScrollTo() }; n.performClick(); ui.waitForIdle() }
    private fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun shot(name: String) { ui.waitForIdle(); ui.onRoot().captureRoboImage("build/shots/$name.png") }

    private fun onboard() {
        tap("Commencer"); wait("Nom complet")
        ui.onNode(hasSetTextAction() and hasText("Nom complet")).performTextInput("Awa Exemple")
        shot("02-profil"); tap("Continuer")
        tap("Participer à des réunions internationales"); tap("Continuer")
        tap("Cybersécurité"); tap("Continuer")
        tap("A1, découverte"); tap("Commencer avec le niveau indiqué"); wait("Votre programme")
    }

    @Test fun parcours_complet_et_captures() {
        shot("01-bienvenue"); onboard(); shot("03-accueil")
        tap("Apprendre"); shot("04-parcours")
        val lesson = runBlocking { content.lessons().first() }
        tap(lesson.title, true); wait(lesson.goal); shot("05-lecon")
        tap("Passer aux exercices", true)
        lesson.exercises.forEachIndexed { i, x ->
            wait("Question ${i + 1} sur", true)
            when (x.kind) {
                ExerciseKind.MCQ, ExerciseKind.LISTEN -> { ui.onAllNodes(hasText(x.answers.first()) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))[0].performScrollTo().performClick(); if (i == 0) shot("06-exercice") }
                ExerciseKind.GAP, ExerciseKind.FIX, ExerciseKind.TRANSLATE -> { ui.onNode(hasSetTextAction()).performTextReplacement(x.answers.first()); tap("Vérifier") }
                ExerciseKind.ORDER -> { val left = x.answers.first().trimEnd('.', '?', '!').split(" "); left.forEach { w -> ui.onAllNodes(hasClickAction() and (hasText(w) or hasText(w, true, true)) and SemanticsMatcher.expectValue(SemanticsProperties.Selected, false))[0].performScrollTo().performClick() }; tap("Vérifier") }
                ExerciseKind.SPEAK -> { tap("Je ne peux pas parler maintenant"); return@forEachIndexed }
            }
            ui.waitForIdle()
            assertTrue("${x.id} ${x.kind} doit être exact", ui.onAllNodesWithText("Exact").fetchSemanticsNodes().isNotEmpty())
            tap("Continuer")
        }
        wait("Objectif atteint"); shot("07-resultat"); tap("Terminer")
        runBlocking { assertEquals(1.0, learning.events.first().last { it.type == EventType.LESSON }.score!!, 0.0) }
        back(); tap("Pratiquer"); shot("08-pratique")
        tap("Vocabulaire"); wait("Réviser maintenant"); shot("09-vocabulaire"); tap("Réviser maintenant"); tap("Voir la réponse"); shot("10-carte"); tap("Bien")
        runBlocking { assertEquals(1, learning.cards.first().size) }
        back(); back(); tap("Grammaire"); tap("Present simple"); shot("11-grammaire"); back()
        tap("Écoute"); wait("Les dialogues sont lus", true); tap(runBlocking { content.listening().first().title }); tap("Afficher la transcription"); shot("12-ecoute"); back(); back()
        tap("Lecture"); tap(runBlocking { content.reading().first().title }); wait("Touchez un mot", true); shot("13-lecture"); back(); back()
        tap("Expression écrite"); wait("Type de document"); shot("14-ecriture"); back()
        tap("Centre d'examens"); shot("15-examens"); tap("Usage de la langue"); wait("Question 1 sur", true); shot("16-epreuve"); back(); back()
        tap("Prononciation"); wait("Mots à prononcer"); shot("17-prononciation"); back()
        tap("Parler"); wait("Service en ligne non configuré"); shot("18-parler")
        tap("Entretien d'embauche"); tap(runBlocking { content.interviews().first().type }); wait("Autoévaluation"); shot("19-entretien"); back(); back()
        tap("Prise de parole en public"); wait("Plan conseillé"); shot("20-presentation"); back()
        tap("Votre professeur"); wait("Bilingue"); shot("21-professeur"); back()
        tap("Progrès"); wait("Maîtrise démontrée"); shot("22-progres"); tap("Certificats"); wait("Certificats internes"); shot("23-certificats"); back()
        tap("Accueil"); ui.onNodeWithContentDescription("Profil").performClick(); wait("Réglages"); shot("24-profil")
        ui.onNodeWithText("Sombre").performScrollTo().performClick()
        // Le choix est enregistré de façon asynchrone : on attend que l'écran ait réellement changé.
        ui.waitUntil(8_000) { ui.onAllNodes(hasText("Sombre") and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)).fetchSemanticsNodes().isNotEmpty() }
        back(); shot("25-accueil-sombre")
        val pixel = android.graphics.BitmapFactory.decodeFile("build/shots/25-accueil-sombre.png").getPixel(3, 300)
        assertTrue("le fond doit être sombre", android.graphics.Color.luminance(pixel) < 0.1f)
    }

    /** Les réponses du test sont lues dans le contenu : un apprenant qui sait tout doit sortir au plus haut niveau. */
    @Test fun test_de_positionnement() {
        tap("Commencer"); wait("Nom complet"); ui.onNode(hasSetTextAction() and hasText("Nom complet")).performTextInput("Awa Exemple")
        repeat(3) { tap("Continuer") }; tap("Passer le test de positionnement"); wait("Le test s'ajuste", true); tap("Commencer")
        val items = runBlocking { content.placement() }
        repeat(25) {
            ui.waitForIdle()
            val shown = ui.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)).fetchSemanticsNodes().map { n -> n.config[SemanticsProperties.Text].joinToString("") { it.text } }
            val item = items.first { i -> i.exercise.options == shown && (i.exercise.prompt.isBlank() || ui.onAllNodesWithText(i.exercise.prompt).fetchSemanticsNodes().isNotEmpty()) }
            ui.onAllNodes(hasText(item.exercise.answers.first()) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))[0].performScrollTo().performClick()
        }
        wait("présentez votre travail", true); tap("Passer cette étape"); wait("Lisez cette phrase", true); tap("Passer cette étape"); wait("Niveau estimé"); shot("26-positionnement")
        val p = runBlocking { prefs.profile.first().placement!! }
        assertEquals(Cefr.C2, p.level); assertNull(p.speakingMatch)
        tap("Voir mon programme"); wait("Votre programme")
    }

    @Test @Config(sdk = [28]) fun ancienne_version_android() { onboard(); tap("Pratiquer"); wait("Grammaire") }

    @Test @Config(qualifiers = "fr-w320dp-h568dp-320dpi", fontScale = 1.5f) fun petit_ecran_grand_texte() { shot("30-petit-bienvenue"); onboard(); shot("31-petit-accueil"); tap("Pratiquer"); shot("32-petit-pratique") }

    @Test @Config(qualifiers = "fr-w1280dp-h800dp-land-240dpi") fun tablette() { onboard(); shot("33-tablette"); tap("Progrès"); shot("34-tablette-progres") }

    @Test @Config(qualifiers = "en-$PHONE") fun anglais() { tap("Start"); wait("Full name"); shot("35-english") }

    @Test fun compte_sans_serveur_explique() {
        tap("J'ai déjà un compte"); ui.onNode(hasSetTextAction() and hasText("Adresse électronique")).performTextInput("a@example.org"); ui.onNode(hasSetTextAction() and hasText("Mot de passe")).performTextInput("motdepasse12")
        tap("Se connecter"); wait("Service en ligne non configuré")
    }

    /** Tout élément cliquable porte un texte ou une description et offre une cible d'au moins 44 dp. */
    @Test fun accessibilite() {
        onboard()
        listOf("Accueil", "Apprendre", "Pratiquer", "Parler", "Progrès").forEach { tab ->
            tap(tab)
            val min = 44 * ui.activity.resources.displayMetrics.density
            ui.onAllNodes(hasClickAction()).fetchSemanticsNodes().forEach { n ->
                val label = n.config.getOrElse(SemanticsProperties.Text) { emptyList() }.isNotEmpty() || n.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }.isNotEmpty()
                assertTrue("élément sans nom sur $tab", label)
                assertTrue("cible trop petite sur $tab : ${n.touchBoundsInRoot}", n.touchBoundsInRoot.isEmpty || n.touchBoundsInRoot.height >= min - 1 || n.boundsInRoot.height < n.size.height)
            }
        }
    }
}
