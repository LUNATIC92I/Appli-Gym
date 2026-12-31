package com.alquran.data

import android.database.sqlite.SQLiteDatabase
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.alquran.data.content.ContentDatabase
import com.alquran.data.user.UserDatabase
import com.alquran.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.time.*

/** Guide pratique : base livrée, mise à jour depuis la version 1.0, prix des métaux. */
@RunWith(RobolectricTestRunner::class)
class GuideDataTest {
    @get:Rule val tmp = TemporaryFolder()
    private val app = RuntimeEnvironment.getApplication(); private val clock = Clock.fixed(Instant.parse("2027-01-10T09:00:00Z"), ZoneOffset.UTC)

    @Test fun guide_complet_et_references_presentes() = runBlocking {
        val db = ContentDatabase.open(app); val repo = ContentRepository(db.dao()); val m = repo.guideModules(); val steps = repo.guideSteps()
        assertEquals(listOf("wudu", "ghusl", "lavage", "janaza", "hajj", "umra", "zakat", "piliers", "foi"), m.map { it.id })
        val n = steps.groupingBy { it.module }.eachCount(); assertEquals(20, n["hajj"]); assertEquals(11, n["umra"]); assertEquals(14, n["lavage"]); assertEquals(5, n["piliers"]); assertEquals(6, n["foi"])
        for (s in steps) {
            val d = repo.guideStep(s.id, "rashid")!!; assertTrue(s.id, d.explanations.isNotEmpty() && s.titleAr.isNotBlank() && s.illustration.isNotBlank()); assertEquals(s.id, repo.guideActions()[s.id] ?: 0, d.actions.size)
            assertTrue(s.id, d.passages.isNotEmpty() || d.hadiths.isNotEmpty() || d.citations.isNotEmpty() || d.dhikr.isNotEmpty() || d.schools.isNotEmpty())
            assertTrue(s.id, d.citations.all { it.arabic.isNotBlank() && it.meaning.isNotBlank() && it.gradeFr.isNotBlank() } && d.passages.all { it.isNotEmpty() } && d.dhikr.all { it.arabic.isNotBlank() && it.french.isNotBlank() })
            d.schools.forEach { x -> assertTrue(s.id, x.opinions.size == 4 && x.opinions.values.none { it.isBlank() } && x.pages.isNotBlank()) }
        }
        for (x in m) { val q = repo.guideQuestions(x.id); assertTrue(x.id, q.size >= GuideRules.EXAM); q.forEach { assertEquals(3, (it.wrong + it.good).toSet().size) }; assertTrue(x.id, x.order.size >= 5) }
        assertEquals("janaza_05", repo.guideStep("janaza_05", "rashid")!!.step.id); assertNull(repo.guideStep("inconnu", "rashid")); db.close()
    }
    @Test fun guide_dans_la_recherche() = runBlocking {
        val db = ContentDatabase.open(app); val repo = ContentRepository(db.dao())
        assertTrue(repo.search("tayammum", "rashid").guide.any { it.step.id == "wudu_17" }); assertTrue(repo.search("السعي", "rashid").guide.any { it.step.id == "hajj_10" }); assertTrue(repo.search("nisab", "rashid").guide.any { it.step.module == "zakat" }); db.close()
    }
    /** La base de la version 1.0 déjà installée doit laisser place à la nouvelle. */
    @Test fun contenu_remplace_lors_de_la_mise_a_jour() = runBlocking {
        val f = app.getDatabasePath(ContentDatabase.FILE); f.parentFile!!.mkdirs(); SQLiteDatabase.openOrCreateDatabase(f, null).use { d -> d.execSQL("CREATE TABLE surah(id INTEGER PRIMARY KEY)"); d.version = 1 }
        val db = ContentDatabase.open(app); val repo = ContentRepository(db.dao()); assertEquals(9, repo.guideModules().size); assertEquals(114, repo.surahs().size); assertEquals(Integrity.QURAN_SHA256, repo.quranHash()); db.close()
    }
    /** Base personnelle créée avec le schéma exact de la version 1.0, puis ouverte par la nouvelle version. */
    @Test fun donnees_personnelles_conservees() = runBlocking {
        val f = app.getDatabasePath("user.db"); f.parentFile!!.mkdirs(); val sch = Json.parseToJsonElement(File("schemas/com.alquran.data.user.UserDatabase/1.json").readText()).jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(f, null).use { d ->
            for (e in sch["entities"]!!.jsonArray.map { it.jsonObject }) { val t = e["tableName"]!!.jsonPrimitive.content; d.execSQL(e["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", t)); e["indices"]?.jsonArray?.forEach { d.execSQL(it.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", t)) } }
            sch["setupQueries"]!!.jsonArray.forEach { d.execSQL(it.jsonPrimitive.content) }; d.version = 1
            d.execSQL("INSERT INTO bookmark VALUES(262,'note',5)"); d.execSQL("INSERT INTO favorite VALUES('dhikr','55',6)"); d.execSQL("INSERT INTO memo VALUES(1,2,2.5,4,20000,3,1,19990)"); d.execSQL("INSERT INTO tasbih VALUES(7,'x',1,33,40,20000,9)"); d.execSQL("INSERT INTO lesson_done VALUES('s1',3)")
            d.execSQL("INSERT INTO tafsir_cache VALUES('tabari',1,'texte')"); d.execSQL("INSERT INTO quiz_result VALUES(1,'JUZ30',7,10,20000,8)"); d.execSQL("INSERT INTO reading VALUES(4,2,8,9,11)"); d.execSQL("INSERT INTO ayah_read VALUES(20000,8)"); d.execSQL("INSERT INTO vocab_state VALUES(3,1,2.5,1,20001)"); d.execSQL("INSERT INTO dhikr_progress VALUES(20000,'zikr_matin',1,2,3)")
        }
        val db = UserDatabase.open(app); val dao = db.dao()
        assertEquals("note", dao.allBookmarks().single().note); assertEquals("55", dao.allFavorites().single().ref); assertEquals(4, dao.allMemos().single().intervalDays); assertEquals(7L, dao.allTasbih().single().id); assertEquals("s1", dao.allLessons().single().lesson); assertEquals("texte", dao.cached("tabari", 1)!!.text)
        assertEquals(1, dao.allQuiz().size + dao.allReadings().size + dao.allRead().size + dao.allVocab().size + dao.allProgress().size - 4)
        assertTrue(dao.allGuideProgress().isEmpty() && dao.allZakat().isEmpty()); user(db).validateGuide("wudu_01", 4); assertEquals(5, dao.allGuideProgress().size); db.close()
    }
    private fun user(db: UserDatabase) = UserRepository(db, SettingsRepository(PreferenceDataStoreFactory.create { tmp.root.resolve("s.preferences_pb") }), clock)
    private fun memory() = Room.inMemoryDatabaseBuilder(app, UserDatabase::class.java).build()

    @Test fun progression_cochee_puis_remise_a_zero_d_un_seul_module() = runBlocking {
        val db = memory(); val u = user(db); u.checkGuide("hajj_01", 0, true); u.checkGuide("hajj_01", 0, true); u.checkGuide("hajj_01", 1, true); u.checkGuide("hajj_01", 0, false); assertEquals(listOf(1), db.dao().allGuideProgress().map { it.item })
        u.validateGuide("umra_01", 2); db.dao().resetGuide("hajj"); assertEquals(setOf("umra_01"), db.dao().allGuideProgress().map { it.step }.toSet()); db.close()
    }
    @Test fun sauvegarde_du_guide_et_ancienne_sauvegarde() = runBlocking {
        val db = memory(); val u = user(db); u.import(u.export()); u.bookmark(5); val old = Json.parseToJsonElement(u.export()).jsonObject.filterKeys { it !in setOf("guideProgress", "guideResults", "zakat") }.let { JsonObject(it).toString() }
        u.validateGuide("foi_01", 1); u.saveGuideResult("exam", "foi", "", 9, 10); u.saveZakat("mal", "DUE", "XAF", "10000", "8500", "250", "{}"); val file = u.export(); u.eraseAll(); assertTrue(db.dao().allZakat().isEmpty() && db.dao().allGuideResults().isEmpty() && db.dao().allGuideProgress().isEmpty())
        u.import(file); assertEquals(file, u.export()); assertEquals("250", db.dao().allZakat().single().due); u.import(old); assertEquals(1, db.dao().allBookmarks().size); assertTrue(db.dao().allZakat().isEmpty()); db.close()
    }
    @Test fun prix_des_metaux_miroir_et_reponses_invalides() = runBlocking {
        val db = memory(); val server = MockWebServer(); var answer: (String) -> MockResponse = { MockResponse(code = 500) }; server.dispatcher = object : Dispatcher() { override fun dispatch(request: RecordedRequest) = answer(request.url.encodedPath) }; server.start()
        val base = server.url("/").toString(); val repo = MetalRepository(db.dao(), OkHttpClient(), clock, listOf(base + "a/", base + "b/"))
        fun body(code: String, v: String, date: String = "2027-01-09", but: String = "") = MockResponse(body = """{"date":"$date","$code":{${MetalRepository.CURRENCIES.filter { it != but }.joinToString(",") { "\"${it.lowercase()}\":$v" }}}}""")
        assertFalse(repo.refresh())
        answer = { if (it.startsWith("/a/")) MockResponse(code = 503) else if ("xau" in it) body("xau", "3110.34768") else body("xag", "31.1034768") }; assertTrue(repo.refresh())
        val p = repo.prices("XAF").first().associateBy { it.metal }; assertEquals(100.0, p.getValue("GOLD").perGram, 1e-6); assertEquals(1.0, p.getValue("SILVER").perGram, 1e-6); assertEquals("2027-01-09", p.getValue("GOLD").date)
        for (bad in listOf<(String) -> MockResponse>({ body("xau", "0") }, { body(if ("xau" in it) "xau" else "xag", "5", but = "XAF") }, { body(if ("xau" in it) "xau" else "xag", "5", date = "2030-01-01") }, { MockResponse(body = "<html>") })) { answer = bad; assertFalse(repo.refresh()) }
        assertEquals(100.0, repo.prices("XAF").first().first { it.metal == "GOLD" }.perGram, 1e-6); server.close(); db.close()
    }
}
