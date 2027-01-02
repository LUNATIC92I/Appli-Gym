package com.banaye.gym

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.banaye.data.*
import com.banaye.domain.*
import com.banaye.gym.reminders.*
import com.github.takahirom.roborazzi.captureRoboImage
import dagger.hilt.android.testing.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.*
import javax.inject.Inject

const val PHONE = "fr-w392dp-h850dp-420dpi"

/** Parcours dans la véritable activité, avec la base et les réglages réels. */
@Config(application = HiltTestApplication::class, qualifiers = PHONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class UiBase {
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val setup = object : ExternalResource() { override fun before() { androidx.test.espresso.IdlingPolicies.setMasterPolicyTimeout(20, java.util.concurrent.TimeUnit.SECONDS); hilt.inject(); scheduler.createChannels(); catalog.preload(); runBlocking { settings.update { Settings() } }; before0() } }
    @get:Rule(order = 2) val ui = createAndroidComposeRule<MainActivity>()
    @Inject lateinit var settings: SettingsRepository; @Inject lateinit var accounts: Accounts; @Inject lateinit var dao: GymDao; @Inject lateinit var catalog: Catalog; @Inject lateinit var scheduler: Scheduler; @Inject lateinit var messages: Messages; @Inject lateinit var workouts: Workouts; @Inject lateinit var photos: PhotoStore
    open fun before0() {}
    protected val app get() = RuntimeEnvironment.getApplication()
    protected fun wait(m: SemanticsMatcher) = try { ui.waitUntil(15_000) { ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() } } catch (e: ComposeTimeoutException) { shot("echec-${System.nanoTime() % 1000}"); throw AssertionError("Introuvable : ${m.description}", e) }
    protected fun until(what: String, f: suspend () -> Boolean) = try { ui.waitUntil(10_000) { ui.waitForIdle(); runBlocking { f() } } } catch (e: ComposeTimeoutException) { shot("echec-${System.nanoTime() % 1000}"); throw AssertionError("Attendu : $what", e) }
    protected fun wait(text: String, sub: Boolean = false) = wait(hasText(text, sub))
    protected fun gone(text: String) = until("disparition de $text") { ui.onAllNodes(hasText(text)).fetchSemanticsNodes().isEmpty() }
    private fun reveal(m: SemanticsMatcher) { if (ui.onAllNodes(m).fetchSemanticsNodes().isEmpty()) ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(m) }
    protected fun tap(m: SemanticsMatcher) { ui.waitForIdle(); runCatching { reveal(m) }; wait(m); val n = ui.onAllNodes(m).onFirst(); runCatching { n.performScrollTo() }; n.performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    protected fun tap(text: String, sub: Boolean = false) = tap(hasText(text, sub) and hasClickAction())
    protected fun icon(d: String) = tap(hasContentDescription(d) and hasClickAction())
    protected fun type(label: String, value: String) { val m = hasText(label) and hasSetTextAction(); wait(m); val n = ui.onAllNodes(m).onFirst(); runCatching { n.performScrollTo() }; n.performTextReplacement(value); ui.waitForIdle() }
    protected fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    protected fun scrollTo(text: String) { wait(text); ui.onAllNodes(hasText(text)).onFirst().performScrollTo(); ui.waitForIdle() }
    open val prefix = ""
    protected fun shot(name: String) { ui.waitForIdle(); ui.onAllNodes(isRoot()).onLast().captureRoboImage("build/shots/$prefix$name.png") }
    protected fun tab(t: String) = tap(hasText(t) and SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Role, androidx.compose.ui.semantics.Role.Tab))
    protected suspend fun me() = accounts.current.first()!!
    protected fun signUp(level: Level = Level.BEGINNER, goal: Goal = Goal.FITNESS) = runBlocking { (accounts.register(Registration("essai@exemple.org", "muscle2027", "Mariam", "Essai", LocalDate.now().minusYears(29), Sex.FEMALE, 168.0, 64.0, level, goal, Activity.LIGHT, 61.0)) as AuthResult.Ok).id }
}

@HiltAndroidTest @RunWith(RobolectricTestRunner::class)
class AccountTest : UiBase() {
    @Test fun inscription_deconnexion_connexion_suppression() {
        wait("Créer mon profil"); shot("01-bienvenue"); tap("Créer mon profil"); wait("Faisons connaissance"); tap("Continuer"); wait("Champ obligatoire."); shot("02-inscription-erreurs")
        type("Prénom", "Mariam"); type("Nom", "Essai"); type("Adresse e-mail", "mariam@exemple.org"); type("Mot de passe", "muscle2027"); tap("Continuer"); wait("Vos mesures"); tap("Continuer"); wait("Indiquez votre date de naissance."); tap("Date de naissance"); tap("Valider"); tap("Femme"); type("Taille", "1680"); wait("Entre 120 et 230 cm."); type("Taille", "168"); type("Poids actuel", "64,5"); type("Poids visé (facultatif)", "61"); shot("03-inscription-mesures"); tap("Continuer"); wait("Votre objectif"); tap("Perte de poids", true); shot("04-inscription-objectif"); tap("Continuer"); wait("Votre niveau"); tap("Débutant", true); shot("05-inscription-niveau"); tap("Créer mon profil")
        wait("COMMENCER MON ENTRAÎNEMENT"); wait("Aucun programme suivi"); shot("06-accueil-neuf"); val a = runBlocking { me() }; assertEquals(Goal.LOSS, a.goal); assertEquals(168.0, a.heightCm, .0); assertEquals(64.5, runBlocking { dao.lastWeight(a.id) }!!, .0)
        icon("Mon profil"); wait("Mariam Essai"); tap("Changer le mot de passe"); type("Mot de passe actuel", "faux12345"); type("Nouveau mot de passe", "nouveau2027"); tap("Enregistrer"); wait("Mot de passe actuel incorrect."); type("Mot de passe actuel", "muscle2027"); tap("Enregistrer"); gone("Mot de passe actuel")
        tap("Se déconnecter", true); wait("Se déconnecter ?"); ui.onAllNodes(hasText("Se déconnecter") and hasClickAction()).onLast().performClick(); wait("Ouvrir mon profil"); tap("Ouvrir mon profil"); wait("Content de vous revoir"); type("Adresse e-mail", "mariam@exemple.org"); type("Mot de passe", "muscle2027"); tap("Se connecter"); wait("Adresse ou mot de passe incorrect."); shot("07-connexion"); type("Mot de passe", "nouveau2027"); tap("Se connecter"); wait("COMMENCER MON ENTRAÎNEMENT")
        icon("Mon profil"); tap("Modifier mes informations", true); type("Prénom", "Mariame"); tap("Enregistrer"); wait("Mariame Essai"); tap("Supprimer ce profil", true); wait("Supprimer ce profil ?"); tap("Supprimer"); wait("Créer mon profil"); assertNull(runBlocking { dao.accountNow(a.id) })
    }
    @Test fun profil_de_demonstration_depuis_l_accueil() { wait("Créer mon profil"); tap("Essayer avec un profil de démonstration"); wait("Profil de démonstration : données fictives"); assertTrue(runBlocking { me() }.demo); runBlocking { dao.delete(me()) } }
    @Test fun notifications_reglages_et_contenu() {
        val id = signUp(); wait("COMMENCER MON ENTRAÎNEMENT"); shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS); icon("Mon profil"); tap("Notifications", true); wait("Suivi du poids"); tap("Suivi du poids", true); until("rappel activé") { settings.get().alerts.getValue(Reminder.WEIGHT).enabled }; wait("08:00"); tap("Rappel d'entraînement", true); shot("70-rappels")
        val am = shadowOf(app.getSystemService(AlarmManager::class.java)); until("alarme posée") { am.scheduledAlarms.size == 2 }
        runBlocking { assertNull("déjà pesé aujourd'hui", messages.of(Reminder.WEIGHT)); assertEquals("Vos repas du jour", messages.of(Reminder.DAILY)!!.title); assertNull(messages.of(Reminder.RECOVERY)); assertEquals("C'est l'heure de votre séance", messages.of(Reminder.TRAINING)!!.title); val w = LocalDate.now().dayOfWeek.value; val p = catalog.program("fitness_beginner")!!; dao.put(Enrollment(id, p.id, LocalDate.now().toEpochDay(), setOf(w, w % 7 + 1, (w + 1) % 7 + 1).sorted().joinToString(","))); assertTrue(messages.of(Reminder.TRAINING)!!.title.startsWith("Full body")); dao.put(Enrollment(id, p.id, LocalDate.now().toEpochDay(), setOf(w % 7 + 1, (w + 1) % 7 + 1, (w + 2) % 7 + 1).sorted().joinToString(","))); assertNull("jour de repos", messages.of(Reminder.TRAINING)) }
        for (r in Reminder.entries) scheduler.post(10 + r.ordinal, Scheduler.REMINDERS, Notice(r.label, "Essai", "accueil")); assertEquals(5, shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.size); ReplanReceiver().onReceive(app, Intent(Intent.ACTION_TIME_CHANGED))
        val now = ZonedDateTime.of(2027, 1, 4, 18, 0, 0, 0, ZoneId.of("Africa/Ndjamena")); assertEquals(6, Scheduler.next(Alert(true, 18, 0, setOf(1, 3)), now)!!.dayOfMonth); assertEquals(11, Scheduler.next(Alert(true, 18, 0, setOf(1)), now)!!.dayOfMonth); assertEquals(4, Scheduler.next(Alert(true, 18, 1, setOf(1)), now)!!.dayOfMonth)
    }
}

@HiltAndroidTest @RunWith(RobolectricTestRunner::class)
class TrainingTest : UiBase() {
    @Test fun programme_puis_seance_complete_et_bilan() {
        val id = signUp(); wait("COMMENCER MON ENTRAÎNEMENT"); tab("Programmes"); wait("Mes séances"); shot("20-programmes"); tap("Remise en forme débutant", true); wait("Suivre ce programme"); shot("21-programme"); tap("Suivre ce programme"); wait("Mes jours d'entraînement"); val w = LocalDate.now().dayOfWeek.value; val want = setOf(w, w % 7 + 1, (w + 1) % 7 + 1); for (d in 1..7) if ((d in want) != (d in Programs.defaultDays(3))) tap(hasContentDescription(com.banaye.gym.ui.dayNames[d - 1])); shot("22-jours"); tap("Valider"); wait("Programme du jour", true); until("inscrit") { dao.enrollmentNow(id)?.programId == "fitness_beginner" }; shot("23-accueil-programme")
        tap("COMMENCER MON ENTRAÎNEMENT"); wait("VALIDER LA SÉRIE 1"); shot("24-seance"); icon("Augmenter : Charge"); tap("Compter pendant l'effort"); repeat(3) { tap(hasContentDescription("Compteur de répétitions", true)) }; wait(hasContentDescription("Compteur de répétitions : 3", true)); shot("25-compteur"); tap("VALIDER LA SÉRIE 1"); wait("Récupération"); shot("26-repos"); tap("+ 15 s"); tap("Passer le repos"); gone("Récupération"); wait("VALIDER LA SÉRIE 2")
        val r = runBlocking { dao.running(id).first()!! }; val s1 = r.sets.first { it.done }; assertEquals(3, s1.reps); assertEquals(1.0, s1.weight, .0); icon("Exercice suivant"); wait("Exercice 2 sur", true); icon("Quitter la séance"); wait("Reprendre plus tard"); shot("27-quitter"); tap("Reprendre plus tard"); wait("REPRENDRE MON ENTRAÎNEMENT"); tab("Exercices"); wait("Séance en cours", true); tap("Reprendre", true); wait("Exercice 2 sur", true)
        runBlocking { dao.sessionNow(r.session.id)!!.sets.filter { !it.done }.drop(1).forEach { val t = catalog.byId.getValue(it.exerciseId).timed; dao.update(it.copy(done = true, doneAt = System.currentTimeMillis(), reps = if (t) 0 else 10, weight = if (t) 0.0 else 20.0, seconds = if (t) 30 else 0)) }; dao.position(r.session.id, 0) }; wait("Série 2"); tap("VALIDER LA SÉRIE 2"); wait("TERMINER LA SÉANCE"); tap("TERMINER LA SÉANCE"); wait("Séance terminée"); ui.mainClock.advanceTimeBy(1500); shot("28-bilan"); scrollTo("Performances"); shot("29-bilan-detail"); scrollTo("Bien"); tap("Bien"); type("Note pour la prochaine fois", "Monter la charge"); tap("Enregistrer et revenir à l'accueil"); wait("Séance du jour terminée")
        val h = runBlocking { dao.history(id).first() }; assertEquals(1, h.size); assertEquals(4, h[0].session.feeling); assertEquals("Monter la charge", h[0].session.note); assertTrue(h[0].session.volume > 0)
    }
    @Test fun seance_personnelle_et_exercice_au_temps() {
        val id = signUp(); wait("COMMENCER MON ENTRAÎNEMENT"); tab("Programmes"); tap("Mes séances", true); wait("Aucune séance personnelle"); tap("Composer une séance"); tap("Enregistrer"); wait("Donnez un nom à la séance."); type("Nom de la séance", "Gainage du soir"); tap("Ajouter un exercice"); type("Rechercher", "gainage"); tap("Gainage ventral", true); wait("Augmenter : Séries".let { hasContentDescription(it) }); repeat(2) { icon("Diminuer : Séries") }; shot("30-composer"); tap("Enregistrer"); wait("Gainage du soir"); shot("31-mes-seances"); tap("Lancer"); wait("Démarrer"); shot("32-temps"); tap("Démarrer"); Thread.sleep(1300); wait("VALIDER 1 S"); tap("Pause"); tap("VALIDER", true); wait("TERMINER LA SÉANCE"); tap("TERMINER LA SÉANCE"); wait("Séance terminée"); val s = runBlocking { dao.history(id).first().single() }; assertTrue(s.sets.single().seconds in 1..3)
        tap("Enregistrer et revenir à l'accueil"); wait("COMMENCER MON ENTRAÎNEMENT"); tap("Choisir une autre séance"); tap("Full body express", true); wait("Exercice 1 sur 4"); tap("Terminer"); wait("Abandonner et supprimer"); tap("Abandonner et supprimer"); wait("Supprimer cette séance ?"); tap("Supprimer"); wait("COMMENCER MON ENTRAÎNEMENT"); assertNull(runBlocking { dao.running(id).first() })
    }
    @Test fun bibliotheque_recherche_et_fiches() {
        signUp(); wait("COMMENCER MON ENTRAÎNEMENT"); tab("Exercices"); wait("Pectoraux"); shot("10-groupes"); type("Rechercher un exercice ou un muscle", "elevation later"); wait("Élévations latérales"); type("Rechercher un exercice ou un muscle", "zzz"); wait("Aucun exercice trouvé"); type("Rechercher un exercice ou un muscle", "développé couché"); tap("Développé couché à la barre".let { n -> catalog.byId.getValue("developpe_couche").name }); wait("Position de départ"); shot("12-fiche"); scrollTo("Erreurs fréquentes"); shot("13-fiche-suite"); tap("Ralenti"); icon("Mettre l'animation en pause"); wait(hasContentDescription("Lire l'animation")); tap("Lancer cet exercice"); wait("VALIDER LA SÉRIE 1"); back(); tap("Abandonner et supprimer"); tap("Supprimer"); wait("COMMENCER MON ENTRAÎNEMENT")
        tab("Exercices"); type("Rechercher un exercice ou un muscle", ""); tap("Dos", true); wait("Tous niveaux"); shot("11-groupe"); tap("Avancé"); tap("Tout matériel")
    }
}

@HiltAndroidTest @RunWith(RobolectricTestRunner::class)
class TrackingTest : UiBase() {
    /** La photo importée se relit avec ses couleurs. ImageDecoder ne lit pas de fichier sous Robolectric : le décodeur BitmapFactory est donc imposé ici. */
    @Test fun photo_importee_relue_par_l_affichage() { runBlocking {
        val f = File(app.cacheDir, "essai.png"); val b = android.graphics.Bitmap.createBitmap(900, 1200, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(android.graphics.Color.rgb(200, 90, 30)); f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) }
        val stored = photos.file(photos.import(Uri.fromFile(f))!!)
        val r = coil3.SingletonImageLoader.get(app).execute(coil3.request.ImageRequest.Builder(app).data(stored).size(300, 400).decoderFactory(coil3.decode.BitmapFactoryDecoder.Factory()).build())
        if (r is coil3.request.ErrorResult) throw AssertionError("Lecture impossible : ${r.throwable}, ${stored.length()} octets", r.throwable)
        val p = (r as coil3.request.SuccessResult).image.let { (it as coil3.BitmapImage).bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false).getPixel(10, 10) }
        assertTrue("Couleur lue : ${Integer.toHexString(p)}", android.graphics.Color.red(p) > 180 && android.graphics.Color.blue(p) < 60); stored.delete()
    } }
    @Test fun mesures_photos_et_comparaison() {
        val id = signUp(); wait("COMMENCER MON ENTRAÎNEMENT"); tab("Suivi"); wait("Indice de masse corporelle"); wait("Pas encore de courbe"); icon("Supprimer"); wait("Supprimer cette fiche ?"); tap("Supprimer"); wait("Gardez au moins une pesée", true); tap("Compris"); tap("Ajouter des mesures"); type("Poids", "640"); wait("Entre 30 et 300 kg."); type("Poids", "63,2"); type("Tour de bras", "29"); shot("41-saisie"); tap("Enregistrer"); until("mesure enregistrée") { dao.lastWeight(id) == 63.2 }; assertEquals(29.0, runBlocking { dao.bodyOn(id, LocalDate.now().toEpochDay()) }!!.arm!!, .0)
        runBlocking { for (k in 1L..6L) dao.put(BodyEntry(accountId = id, day = LocalDate.now().toEpochDay() - 7 * k, weight = 63.2 + k * .4, waist = 74 + k * .3)) }; tab("Photos"); wait("Aucune photo"); shot("43-photos-vide")
        fun img(c: Int) = File(app.cacheDir, "i$c.png").also { f -> val b = android.graphics.Bitmap.createBitmap(900, 1200, android.graphics.Bitmap.Config.ARGB_8888); b.eraseColor(c); f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 90, it) } }
        runBlocking { for ((c, d) in listOf(0xFF335577.toInt() to 40L, 0xFF775533.toInt() to 0L)) { val f = photos.import(Uri.fromFile(img(c))); assertNotNull(f); assertTrue(photos.file(f!!).length() > 0); dao.insert(ProgressPhoto(accountId = id, day = LocalDate.now().toEpochDay() - d, file = f, pose = "Face")) }; assertNull(photos.import(Uri.parse("file:///absent.png"))) }
        wait("Comparer deux photos"); Thread.sleep(900); shot("44-photos"); tap("Comparer deux photos"); wait("Faites glisser", true); Thread.sleep(900); shot("45-comparer"); scrollTo("Photos"); tap("Changer", true); wait("Date de départ"); tap("Photos", true); gone("Date de départ"); back(); icon("Photo de face"); icon("Supprimer la photo"); tap("Supprimer"); until("photo supprimée") { dao.photosNow(id).size == 1 }
    }
    @Test fun nutrition_journee_menus_aliments() {
        val id = signUp(); val day = LocalDate.now().toEpochDay(); wait("COMMENCER MON ENTRAÎNEMENT"); tab("Nutrition"); wait("Mes besoins"); shot("50-nutrition"); icon("Ajouter au petit déjeuner"); type("Rechercher un aliment", "banane"); tap(catalog.foodById.getValue("banane").name, true); tap("2 portions"); shot("51-aliment"); tap("Ajouter"); until("repas noté") { dao.food(id, day).first().singleOrNull()?.meal == Meal.BREAKFAST }; tap(catalog.foodById.getValue("banane").name, true); type("Quantité", "99999"); wait("Entre 1 et 3 000 g."); type("Quantité", "100"); tap("Enregistrer"); until("quantité corrigée") { dao.food(id, day).first().single().grams == 100.0 }
        tap("Ajuster"); wait("Ajuster mes besoins"); tap("Sèche"); tap("Fixer moi-même les calories", true); type("Objectif quotidien", "500"); wait("Entre 1 200 et 6 000 kcal."); type("Objectif quotidien", "1900"); tap("Enregistrer"); until("objectif") { me().customKcal == 1900 && me().goal == Goal.CUT }; tab("Menus"); wait("Perte de poids"); shot("52-menus"); tap("Léger et rassasiant", true); wait("Adapter à mon objectif"); shot("53-menu"); tap("Ajouter à ma journée"); tap("Ajouter"); until("menu ajouté") { dao.food(id, day).first().size > 8 }; val k = runBlocking { dao.food(id, day).first() }.drop(1).map { catalog.foodById.getValue(it.foodId).nutrients(it.grams) }.total().kcal; assertEquals(1900.0, k, 90.0); tab("Aliments"); wait("Rechercher un aliment"); shot("54-aliments"); type("Rechercher un aliment", "niebe"); wait(catalog.foodById.getValue("niebe").name); tab("Ma journée"); wait("Mes besoins"); shot("55-journee")
    }
    @Test fun outils() {
        val id = signUp(); wait("COMMENCER MON ENTRAÎNEMENT"); icon("Outils"); wait("Chronomètre"); shot("60-outils"); tap("Chronomètre", true); tap("Démarrer"); Thread.sleep(300); tap("Tour"); tap("Tour"); wait("Tour 2", true); tap("Pause"); shot("61-chronometre"); tap("Remettre à zéro"); wait("00:00,0"); back(); tap("Minuteur de récupération", true); tap("00:30"); tap("Démarrer"); wait("Arrêter"); shot("62-minuteur"); tap("Arrêter"); wait("Démarrer"); back(); tap("Compteur de répétitions", true); repeat(4) { tap(hasContentDescription("$it répétitions")) }; tap("Série terminée"); wait("4 répétitions"); shot("63-compteur"); back()
        tap("Calculateur de charges", true); wait("Répétition maximale estimée"); ui.mainClock.advanceTimeBy(1500); shot("64-1rm"); tab("Disques"); wait("De chaque côté"); shot("65-disques"); back(); tap("Calculateur de progression", true); wait("Semaine 8, allégée"); Thread.sleep(800); ui.mainClock.advanceTimeBy(1500); shot("66-progression"); tab("Gain réalisé"); wait("+16,7 %"); shot("67-gain"); back(); tap("Journal d'entraînement", true); wait("Journal vide"); tap("Écrire une note"); type("Votre note", "Bonne séance"); tap("Enregistrer"); until("note") { dao.notes(id).first().size == 1 }; wait("Bonne séance"); shot("68-journal"); icon("Supprimer la note"); tap("Supprimer"); until("note supprimée") { dao.notes(id).first().isEmpty() }
    }
}

/** Passage sur tous les écrans avec le profil de démonstration, sur un écran courant. */
@HiltAndroidTest @RunWith(RobolectricTestRunner::class)
open class TourTest : UiBase() {
    override fun before0() { runBlocking { accounts.openDemo(catalog) } }
    private fun settle() { ui.mainClock.advanceTimeBy(1500); ui.waitForIdle() }
    private fun slide(name: String, pages: Int) { settle(); shot("$name-1"); for (i in 2..pages) { val n = ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.ScrollBy) and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange)).onLast(); n.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1750f * density) }; settle(); shot("$name-$i") } }
    open val density = 1f; open val extra = 0
    @Test fun accueil_exercices_programmes() { wait(hasText("MON ENTRAÎNEMENT", true)); slide("80-accueil", 3 + extra); tab("Exercices"); wait("Pectoraux"); slide("81-exercices", 1); tap("Quadriceps", true); wait("Tous niveaux"); slide("82-groupe", 1); tap(catalog.byId.getValue("squat").name); wait("Position de départ"); slide("83-fiche", 3 + extra); back(); back(); tab("Programmes"); wait("Programme suivi"); slide("84-programmes", 2); tap("Programme suivi", true); wait("Calendrier type"); slide("85-programme", 2 + extra) }
    @Test fun suivi_nutrition_profil() { wait(hasText("MON ENTRAÎNEMENT", true)); tab("Suivi"); wait("Indice de masse corporelle"); slide("86-suivi", 3 + extra); tab("Séances"); wait("Volume par semaine"); slide("87-seances", 2); tap("Tout voir"); wait("Historique des séances"); wait("Volume par semaine"); slide("88-historique", 2); back(); tab("Nutrition"); wait("Mes besoins"); slide("89-nutrition", 3 + extra); icon("Jour précédent"); gone("Aujourd'hui"); settle(); shot("89-veille"); tab("Accueil"); wait(hasText("MON ENTRAÎNEMENT", true)); icon("Mon profil"); wait("Alex Démo"); slide("90-profil", 2); tap("À propos et sources", true); wait("Vos données"); slide("91-apropos", 2); back(); tap("Préférences", true); wait("Animations"); slide("92-preferences", 1) }
    @Test fun seance_de_demonstration() { wait(hasText("MON ENTRAÎNEMENT", true)); tap("Choisir une autre séance"); wait("Commencer une séance"); shot("93-choix"); tap("Upper A", true); wait("VALIDER LA SÉRIE 1"); slide("94-seance", 1 + extra); tap("VALIDER LA SÉRIE 1"); wait("Récupération"); settle(); shot("95-repos") }
}
/** Même passage sur un petit téléphone avec des caractères agrandis. */
@HiltAndroidTest @RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "fr-w340dp-h600dp-320dpi", fontScale = 1.5f)
class SmallTourTest : TourTest() { override val prefix = "petit-"; override val density = .55f; override val extra = 3 }
