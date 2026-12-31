package com.alquran.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Intent
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.os.LocaleListCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.testing.WorkManagerTestInitHelper
import com.alquran.app.reminders.Reminders
import com.alquran.app.reminders.ReplanReceiver
import com.alquran.data.*
import com.alquran.domain.*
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
import java.time.*
import javax.inject.Inject

private const val PHONE = "w392dp-h850dp-420dpi"

/** Parcours dans la véritable activité, avec la base livrée, la base personnelle et les préférences réelles. Seule l'horloge est fixée. */
@HiltAndroidTest
@UninstallModules(ClockModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "fr-$PHONE")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppTest {
    @BindValue @JvmField val clock: Clock = Clock.fixed(Instant.parse("2027-01-10T09:00:00Z"), ZoneId.systemDefault())
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val setup = object : ExternalResource() {
        override fun before() {
            androidx.test.espresso.IdlingPolicies.setMasterPolicyTimeout(15, java.util.concurrent.TimeUnit.SECONDS); hilt.inject(); val app = RuntimeEnvironment.getApplication(); AlQuranApp.createChannels(app)
            WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().setWorkerFactory(workers).build())
            runBlocking { settings.update { Settings() } }
        }
    }
    @get:Rule(order = 2) val ui = createAndroidComposeRule<MainActivity>()
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var user: UserRepository
    @Inject lateinit var content: ContentRepository
    @Inject lateinit var workers: HiltWorkerFactory
    private val app get() = RuntimeEnvironment.getApplication()
    private val place = Place("N'Djamena", "TD", 12.1067, 15.0444, "Africa/Ndjamena")

    private fun wait(m: SemanticsMatcher) = try { ui.waitUntil(15_000) { ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() } } catch (e: ComposeTimeoutException) { shot("echec"); throw AssertionError("Introuvable : ${m.description}", e) }
    /** Laisse la boucle principale avancer entre deux lectures : les écritures passent par les ViewModel. */
    private fun until(f: () -> Boolean) = ui.waitUntil(8_000) { ui.waitForIdle(); f() }
    private fun wait(text: String, sub: Boolean = false) = wait(hasText(text, sub))
    private fun reveal(m: SemanticsMatcher) { if (ui.onAllNodes(m).fetchSemanticsNodes().isEmpty()) ui.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(m) }
    private fun tap(m: SemanticsMatcher) { ui.waitForIdle(); runCatching { reveal(m) }; wait(m); val n = ui.onAllNodes(m).onFirst(); runCatching { n.performScrollTo() }; n.performSemanticsAction(SemanticsActions.OnClick); ui.waitForIdle() }
    private fun tap(text: String, sub: Boolean = false) = tap(hasText(text, sub) and hasClickAction())
    private fun icon(d: String) = tap(hasContentDescription(d) and hasClickAction())
    private fun tag(s: String) = tap(hasTestTag(s))
    private fun back() { ui.runOnUiThread { ui.activity.onBackPressedDispatcher.onBackPressed() }; ui.waitForIdle() }
    private fun closeSheet() { ui.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)).onFirst().performSemanticsAction(SemanticsActions.Dismiss); ui.waitForIdle() }
    private fun shot(name: String) { ui.waitForIdle(); ui.onAllNodes(isRoot()).onLast().captureRoboImage("build/shots/$name.png") }
    private fun start() { wait(hasTestTag("start")); tag("start"); wait(hasTestTag("home")) }

    @Test fun accueil_lecture_et_signets() {
        wait("Prénom (facultatif)"); shot("01-bienvenue"); ui.onNode(hasSetTextAction()).performTextInput("Exemple"); start(); wait("As-salamu alaykum, Exemple"); shot("02-accueil")
        runBlocking { settings.update { it.copy(place = place) } }; wait("Dhouhr"); shot("03-accueil-priere")
        ui.onNode(hasTestTag("home")).performScrollToNode(hasText("Mon parcours spirituel")); shot("04-parcours")
        tap("Coran"); wait(hasTestTag("surah_1")); shot("05-sourates"); ui.onNode(hasSetTextAction()).performTextInput("yusuf"); wait(hasTestTag("surah_12")); ui.onNode(hasSetTextAction()).performTextClearance()
        tag("surah_1"); wait(hasTestTag("verse_1")); shot("06-lecture"); tag("verse_2"); wait("Écouter à partir d'ici"); shot("07-actions"); tap("Ajouter un signet")
        until { runBlocking { user.dao.allBookmarks().map { it.ayah } == listOf(2) } }
        icon("Réglages de lecture"); wait("Affichage"); shot("08-reglages-lecture"); tap("Traduction française"); until { runBlocking { !settings.get().showTranslation } }; closeSheet(); shot("09-lecture-continue")
        ui.mainClock.advanceTimeBy(8000); until { runBlocking { user.dao.allRead().isNotEmpty() } }; until { runBlocking { settings.get().lastAyah } in 1..7 }
        back(); tap("Signets"); wait("Al-Fatihah, verset 2"); shot("10-signets"); tap("Hizb"); wait("Hizb 1"); tap("Pages"); wait("Page 1"); tap("Juz"); wait("Juz 2"); shot("11-juz")
    }
    @Test fun tafsir_hors_connexion() {
        start(); tap("Coran"); tag("surah_2"); wait(hasTestTag("verse_1")); icon("Aller à un verset"); ui.onNode(hasSetTextAction() and hasText("Entre 1 et 286")).performTextInput("255"); tap("Valider"); wait(hasTestTag("verse_255")); shot("12-kursi")
        tag("verse_255"); tap("Tafsir, contexte et sens des mots"); wait("Al-Mukhtasar"); ui.waitForIdle(); reveal(hasText("Source : ", true)); shot("13-tafsir"); tap("As-Sa'di"); until { ui.onAllNodesWithText("Allah, pas de divinité hormis", true).fetchSemanticsNodes().isEmpty() }; reveal(hasText("Cet ouvrage est proposé", true)); wait("هذه الآية", true); shot("14-saadi"); tap("Sens des mots"); ui.waitForIdle(); shot("15-mots")
        tap("Enseignements"); ui.waitForIdle(); shot("16-enseignements"); icon("Verset suivant"); wait("Al-Baqarah, verset 256")
    }
    @Test fun zikr_tasbih_et_invocations() {
        start(); tap("Zikr"); wait("Zikr du matin"); shot("17-zikr"); tap("Zikr du matin"); wait(hasTestTag("count")); shot("18-zikr-matin"); tag("count")
        until { runBlocking { user.dao.allProgress().size == 1 } }; assertEquals(1, runBlocking { user.dao.allProgress()[0].count }); back()
        tap("Compteur de tasbih"); wait(hasTestTag("dial")); repeat(33) { ui.onNodeWithTag("dial").performSemanticsAction(SemanticsActions.OnClick) }; wait("Tours complets : 1"); shot("19-tasbih"); icon("Retirer une répétition"); wait("32"); tap("Enregistrer")
        until { runBlocking { user.dao.allTasbih().singleOrNull()?.count == 32 } }; wait("0"); ui.onNodeWithTag("list").performScrollToNode(hasText("Séances")); shot("20-statistiques"); back()
        tap("Invocations"); tap("Anxiété et peine"); wait(hasText("Référence : ", true)); shot("21-invocation"); icon("Ajouter aux favoris"); until { runBlocking { user.dao.allFavorites().size == 1 } }
        icon("Partager"); val sent = shadowOf(ui.activity).nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!.getStringExtra(Intent.EXTRA_TEXT)!!; assertTrue(sent.contains("Rapporté") || sent.contains("Coran") || sent.contains("Bukhârî") || sent.contains("Ahmad"))
    }
    @Test fun merveilles_et_histoire() {
        start(); tap("Merveilles du Coran"); wait("Les merveilles et enseignements du Coran"); tag("wonder_science"); wait("Les étapes de la formation humaine"); shot("22-merveilles"); tap("Les étapes de la formation humaine"); wait("Présentation pédagogique"); shot("23-sujet"); ui.onNodeWithTag("list").performScrollToNode(hasText("Enseignements à retenir")); shot("24-sujet-fin")
        back(); back(); tap("Histoire de l'islam"); tag("history_sira"); shot("25-histoire"); val t = runBlocking { content.topics("history_sira").first() }; tap(t.titleFr); wait("Présentation pédagogique"); shot("26-sira")
    }
    @Test fun apprentissage() {
        start(); tap("Apprendre"); wait("Programme débutant"); shot("27-apprendre"); tap("Programme débutant"); wait("Al-Ikhlas"); shot("28-programme"); tap("Al-Ikhlas"); wait("1. Écouter et répéter"); shot("29-memoriser")
        ui.onNodeWithTag("mask").performSemanticsAction(SemanticsActions.SetProgress) { it(2f) }; wait("La moitié des mots masqués"); ui.onNodeWithTag("list").performScrollToNode(hasText("J'ai mémorisé ce passage")); shot("30-masque"); tap("J'ai mémorisé ce passage")
        until { runBlocking { user.dao.allMemos().size == 4 && user.dao.allLessons().singleOrNull()?.lesson == "s112" } }; back(); back()
        tap("Commencer la révision"); wait("Afficher le verset"); shot("31-revision"); repeat(4) { tap("Afficher le verset"); if (it == 0) shot("32-revision-verset"); tap("Bien") }; wait("Séance terminée", true); assertTrue(runBlocking { user.dao.due(user.today()) }.isEmpty()); tap("Retour à l'apprentissage")
        tap("Vocabulaire du Coran"); wait("Leçon 1", true); tap("Leçon 1"); tap("Afficher le sens"); wait("Exemple dans le Coran"); shot("33-vocabulaire"); tap("Facile"); until { runBlocking { user.dao.allVocab().size == 1 } }; back(); back()
        tap("Quiz"); wait("Sur quel passage ?"); shot("34-quiz"); tap("Commencer"); wait(hasTestTag("choice_0")); repeat(10) { i -> tag("choice_0"); if (i == 0) shot("35-question"); wait(hasText("Suivant") or hasText("Voir le résultat")); tap(if (i == 9) "Voir le résultat" else "Suivant") }; wait("Recommencer"); shot("36-resultat"); until { runBlocking { user.dao.allQuiz().singleOrNull()?.total == 10 } }
    }
    @Test fun prieres_ville_qibla_calendrier() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS); start(); tap("Prières"); wait("Où êtes-vous ?"); shot("37-lieu"); ui.onNodeWithTag("city").performTextInput("ndjam"); tap("N'Djamena"); wait("Fajr"); shot("38-horaires")
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java)); assertEquals(0, alarms.scheduledAlarms.size); tag("alert_DHUHR"); until { alarms.scheduledAlarms.size >= 2 }; assertEquals(2, alarms.scheduledAlarms.size)
        val expected = PrayerCalculator.day(place.lat, place.lon, LocalDate.of(2027, 1, 10), Method.MWL, false).times.getValue(Prayer.DHUHR).toEpochMilli(); assertEquals(expected.toDouble(), alarms.scheduledAlarms.minOf { it.triggerAtMs }.toDouble(), 60_000.0)
        tap("Qibla"); wait("depuis le nord", true); shot("39-qibla"); tap("Calendrier"); wait("Chaabane", true); shot("40-calendrier"); tap("Horaires"); icon("Désactiver le rappel pour Dhouhr"); until { alarms.scheduledAlarms.isEmpty() }
    }
    @Test fun recherche_generale() {
        start(); icon("Recherche"); wait("Par exemple")
        fun q(s: String) = ui.onNodeWithTag("search").performTextReplacement(s)
        q("2:255"); wait(hasTestTag("hit_2:255")); q("miséricorde"); wait("Enseignements"); shot("41-recherche"); q("رحمة"); wait("Versets"); q("zzzqx"); wait("Aucun résultat", true); shot("42-sans-resultat"); q("yusuf"); wait(hasTestTag("surah_12"))
    }
    @Test fun espace_reglages_sources() {
        runBlocking { user.toggleFavorite("ayah", "262"); user.recordReading(2, (1..30).map { it + 7 }); user.saveTasbih("سبحان الله", 0, 33, 99) }; start(); icon("Mon espace"); wait("Al-Baqarah, 255"); shot("43-espace"); icon("Réglages"); wait("Langue"); shot("44-reglages"); tap("Sombre"); until { runBlocking { settings.get().theme == ThemeMode.DARK } }; shot("45-reglages-sombre")
        ui.onNodeWithTag("list").performScrollToNode(hasText("Mes données")); shot("46-donnees"); tap("Sources et authenticité"); tap("Vérifier maintenant"); wait("Les 6236 versets sont identiques à la source Tanzil."); shot("47-sources"); back(); back(); back(); wait(hasTestTag("home")); shot("48-accueil-sombre")
        tap("Coran"); icon("Téléchargements"); wait("Espace utilisé", true); shot("49-telechargements"); back(); tag("surah_2"); wait(hasTestTag("verse_1")); shot("50-lecture-sombre")
    }
    @Test fun redemarrage_replace_les_rappels_et_notification_affichee() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS); runBlocking { settings.update { it.copy(readingAt = 22 * 60) } }; val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
        ReplanReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED)); until { alarms.scheduledAlarms.isNotEmpty() }
        val i = shadowOf(alarms.scheduledAlarms.minBy { it.triggerAtMs }.operation).savedIntent; val n = shadowOf(app.getSystemService(NotificationManager::class.java)); assertEquals(0, n.size())
        com.alquran.app.reminders.ReminderReceiver().onReceive(app, Intent(i).putExtra("at", clock.millis())); assertEquals(1, n.size()); val x = n.allNotifications[0]; assertEquals(Reminders.PRACTICE, x.channelId); assertEquals("Lecture du Coran", x.extras.getString("android.title"))
        com.alquran.app.reminders.ReminderReceiver().onReceive(app, Intent(i).putExtra("at", clock.millis() - 3_600_000).putExtra("kind", "MORNING")); assertEquals("trop tard : rien", 1, n.size())
    }
    @Test @Config(qualifiers = "ar-ldrtl-$PHONE") fun interface_arabe() {
        wait("الاسم (اختياري)"); shot("51-ar-bienvenue"); start(); wait("السلام عليكم"); shot("52-ar-accueil"); tap("القرآن"); wait(hasTestTag("surah_1")); shot("53-ar-sourates"); tag("surah_1"); wait("الصفحة ١"); shot("54-ar-lecture"); back(); tap("الأذكار"); tap("أذكار الصباح"); wait(hasTestTag("count")); shot("55-ar-zikr"); back(); tap("التعلم"); wait("مفردات القرآن"); shot("56-ar-apprendre"); tap("الصلاة"); tap("التقويم"); shot("57-ar-calendrier")
    }
    @Test @Config(qualifiers = "fr-w1024dp-h768dp-land-mdpi") fun tablette() { start(); shot("58-tablette-accueil"); tap("Coran"); wait(hasTestTag("surah_1")); tag("surah_2"); wait(hasTestTag("verse_1")); shot("59-tablette-lecture") }
    @Test @Config(qualifiers = "fr-w320dp-h568dp-xhdpi", fontScale = 1.5f) fun petit_ecran_grands_caracteres() { start(); shot("60-petit-accueil"); tap("Prières"); shot("61-petit-prieres"); runBlocking { settings.update { it.copy(place = place) } }; wait("Fajr"); shot("62-petit-horaires"); tap("Zikr"); tap("Compteur de tasbih"); shot("63-petit-tasbih") }
}
