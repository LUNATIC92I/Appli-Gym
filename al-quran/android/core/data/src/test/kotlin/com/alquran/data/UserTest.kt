package com.alquran.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.alquran.data.user.UserDatabase
import com.alquran.domain.Prayer
import com.alquran.domain.Recall
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.*

@RunWith(RobolectricTestRunner::class)
class UserTest {
    @get:Rule val tmp = TemporaryFolder()
    private class Moving(var at: Instant) : Clock() { override fun getZone() = ZoneOffset.UTC; override fun withZone(z: ZoneId) = this; override fun instant() = at }
    private val clock = Moving(Instant.parse("2027-01-10T09:00:00Z")); private val db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), UserDatabase::class.java).build()
    private val settings by lazy { SettingsRepository(PreferenceDataStoreFactory.create { tmp.root.resolve("s.preferences_pb") }) }
    private val user by lazy { UserRepository(db, settings, clock) }
    @After fun close() = db.close()

    @Test fun lecture_prolongee_puis_nouvelle_seance() = runBlocking {
        user.recordReading(2, listOf(8, 9)); clock.at = clock.at.plusSeconds(600); user.recordReading(2, listOf(10, 9)); assertEquals(1, user.dao.readings(9).first().size)
        assertEquals(3, user.dao.readOn(user.today()).first()); assertEquals(10, settings.get().lastAyah)
        clock.at = clock.at.plusSeconds(3600); user.recordReading(2, listOf(11)); assertEquals(2, user.dao.readings(9).first().size)
    }
    @Test fun sauvegarde_restauree_a_l_identique() = runBlocking {
        settings.update { it.copy(onboarded = true, name = "Exemple", prayerAlerts = setOf(Prayer.FAJR), offsets = mapOf(Prayer.ASR to 2)) }
        user.bookmark(262, "note"); user.toggleFavorite("dhikr", "55"); user.recordReading(1, (1..7).toList()); user.saveTasbih("x", 1, 33, 40); user.saveProgress("zikr_matin", 1, 2, 3); user.memorize(listOf(1, 2)); user.review(user.dao.due(user.today())[0], Recall.GOOD); user.reviewVocab(1, null, Recall.EASY); user.saveQuiz("JUZ30", 7, 10); user.lessonDone("s1")
        val file = user.export(); user.eraseAll(); assertTrue(user.dao.allMemos().isEmpty()); assertEquals("", settings.get().name)
        user.import(file); assertEquals(file, user.export()); assertEquals(2, user.dao.allMemos().size)
    }
    @Test fun fichier_invalide_sans_effet() = runBlocking {
        user.bookmark(5); val good = user.export()
        for (bad in listOf("", "{}", "pas du json", good.replace("AL-QURAN", "Autre"), good.replace("\"ayah\":5", "\"ayah\":99999"))) assertTrue(bad.take(40), runCatching { user.import(bad) }.isFailure)
        assertEquals(good, user.export())
    }
    @Test fun revision_et_favoris() = runBlocking {
        user.memorize(listOf(10, 11)); user.memorize(listOf(10)); assertEquals(2, user.dao.due(user.today()).size); user.review(user.dao.due(user.today())[0], Recall.GOOD); assertEquals(1, user.dao.due(user.today()).size); assertEquals(2, user.dao.due(user.today() + 1).size)
        assertTrue(user.toggleFavorite("ayah", "1")); assertFalse(user.toggleFavorite("ayah", "1")); assertEquals(0, user.dao.favorites().first().size)
    }
    @Test fun reglages_par_defaut_sans_aucun_rappel() = runBlocking { val s = settings.get(); assertTrue(s.prayerAlerts.isEmpty() && s.readingAt == null && s.morningAt == null && s.eveningAt == null && s.place == null) }
}
