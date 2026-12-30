package com.alquran.data

import com.alquran.data.content.ContentDatabase
import com.alquran.domain.Integrity
import com.alquran.domain.QuranWords
import com.alquran.domain.SearchText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Contrôles sur la base réellement livrée, ouverte par Room : le schéma et le contenu sont vérifiés ensemble. */
@RunWith(RobolectricTestRunner::class)
class ContentTest {
    private val db = ContentDatabase.open(RuntimeEnvironment.getApplication()); private val dao = db.dao(); private val repo = ContentRepository(dao)
    @After fun close() = db.close()
    private fun <T> rows(sql: String, f: (android.database.Cursor) -> T): List<T> = runBlocking(kotlinx.coroutines.Dispatchers.IO) { db.query(sql, null).use { c -> buildList { while (c.moveToNext()) add(f(c)) } } }

    @Test fun texte_coranique_intact() = runBlocking {
        assertEquals(Integrity.QURAN_SHA256, repo.quranHash())
        val s = repo.surahs(); assertEquals(114, s.size); assertEquals(6236, s.sumOf { it.ayahCount })
        assertEquals(s.drop(1).map { it.firstAyah }, s.dropLast(1).map { it.lastAyah + 1 })
        assertEquals(30, repo.juzStarts().size); assertEquals(240, repo.quarterStarts().size); assertEquals(604, repo.pageStarts().size)
    }
    @Test fun aucune_traduction_ni_empreinte_manquante() {
        fun n(sql: String) = rows(sql) { it.getLong(0) }.single()
        for (t in listOf("rashid", "montada")) assertEquals(6236, n("SELECT COUNT(*) FROM translation WHERE source='$t' AND length(text)>0"))
        assertEquals(6236, n("SELECT COUNT(*) FROM tafsir WHERE source='mokhtasar' AND length(text)>0"))
        for (t in listOf("ibn_kathir", "tabari", "qurtubi")) assertEquals(6236, n("SELECT COUNT(*) FROM tafsir_hash WHERE source='$t' AND length(hash)=32"))
    }
    /** Le texte cherché par l'application et celui indexé par le générateur doivent subir la même normalisation. */
    @Test fun normalisation_identique_au_generateur() = runBlocking {
        val ar = rows("SELECT rowid, ar, fr FROM ayah_fts") { Triple(it.getLong(0).toInt(), it.getString(1).split(' ').toSet(), it.getString(2).split(' ').toSet()) }.associateBy { it.first }
        val bad = repo.verses(1, 6236, "rashid").filter { v -> val x = ar.getValue(v.ayah.id); !x.second.containsAll(SearchText.arabic(v.ayah.text).split(' ')) || !x.third.containsAll(SearchText.latin(v.translation.replace(ContentRepository.NOTE, "")).split(' ')) }
        assertEquals(emptyList<String>(), bad.map { it.ayah.key })
    }
    @Test fun recherche() = runBlocking {
        assertEquals("2:255", repo.search("2:255", "rashid").direct!!.ayah.key)
        assertEquals(12, repo.search("yusuf", "rashid").surahs.first().id); assertEquals(12, repo.search("يوسف", "rashid").surahs.first().id)
        val m = repo.search("miséricorde", "rashid"); assertTrue(m.verseCount > 50); assertTrue(m.topics.isNotEmpty())
        assertTrue(repo.search("الكرسي", "rashid").isEmpty || repo.search("كرسيه", "rashid").verses.any { it.ayah.key == "2:255" })
        assertTrue(repo.search("voyage", "rashid").dhikr.isNotEmpty()); assertTrue(repo.search("intention", "rashid").hadiths.isNotEmpty())
        assertTrue(repo.search("zzzzqx", "rashid").isEmpty); assertTrue(repo.search("\"'*(", "rashid").isEmpty)
        assertTrue(repo.search("OR AND NOT", "rashid").verses.size >= 0)
    }
    @Test fun invocations_completes() = runBlocking {
        val all = (repo.categories("zikr") + repo.categories("dua")).also { c -> assertTrue(c.all { it.count > 0 }) }.flatMap { repo.dhikrOf(it.id) }.distinctBy { it.id }
        assertTrue(all.size > 150)
        all.forEach { d -> assertTrue("${d.id}", d.arabic.isNotBlank() && d.french.isNotBlank() && d.reference.isNotBlank() && d.translit.isNotBlank() && d.repeat >= 1 && d.titleAr.isNotBlank()) }
        // Le texte d'un passage coranique vient de la table du Coran.
        val kursi = all.first { it.ayahFrom == 262 }; assertTrue(kursi.arabic.contains(repo.verses(262, 262, "rashid")[0].ayah.body))
    }
    @Test fun sujets_references() = runBlocking {
        for (k in listOf("wonder", "history")) for (c in repo.topicCategories(k)) { val l = repo.topics(c.id); assertTrue(c.id, l.isNotEmpty())
            l.forEach { t -> val d = repo.topicDetail(t.id, "rashid")!!; assertTrue(t.id, d.passages.isNotEmpty() || d.hadiths.isNotEmpty() || t.worksFr.isNotBlank()); assertTrue(t.id, t.lessonsFr.size == t.lessonsAr.size && t.lessonsFr.isNotEmpty()); d.hadiths.forEach { assertTrue(it.gradeFr.isNotBlank() && it.attributionFr.isNotBlank()) } } }
        assertEquals(12, repo.topicCategories("wonder").size)
    }
    @Test fun vocabulaire_pointe_vers_le_bon_mot() = runBlocking {
        val w = repo.vocab(); val v = repo.verses(w.map { it.ayah }, "rashid").associateBy { it.ayah.id }
        val pause = Regex("[\u06d6-\u06dc\u06de-\u06ed ]")
        w.forEach { x -> assertEquals(x.word, pause.replace(QuranWords.of(v.getValue(x.ayah).ayah.text)[x.wordIndex], "")) }
        repo.verses(1, 6236, "rashid").forEach { assertEquals(it.ayah.body, QuranWords.of(it.ayah.body).joinToString(" ")) }
    }
    @Test fun villes() = runBlocking {
        for ((q, n) in listOf("ndjamena" to "N'Djamena", "N'Djaména" to "N'Djamena", "paris" to "Paris", "le caire" to "Cairo", "مكة" to "Makkah")) assertEquals(n, repo.cities(q).first().name)
        assertEquals("Africa/Ndjamena", repo.nearest(12.1, 15.05)!!.tz); assertNull(repo.nearest(-48.0, -120.0))
    }
    @Test fun verset_du_jour_stable() = runBlocking { val a = repo.verseOfDay(20000, "rashid"); assertEquals(a, repo.verseOfDay(20000, "rashid")); assertTrue((20000L..20030L).map { repo.verseOfDay(it, "rashid").ayah.id }.toSet().size > 20) }
}
