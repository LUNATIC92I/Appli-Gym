package com.hbh.data

import androidx.room.Room
import com.hbh.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** Chiffrement neutralisé : Robolectric ne fournit pas l'Android Keystore. */
private object PlainCipher : TokenCipher { override fun encrypt(plain: String) = plain; override fun decrypt(sealed: String) = sealed }

@RunWith(RobolectricTestRunner::class)
class SyncTest {
    private val server = MockWebServer()
    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var db: HbhDatabase
    private lateinit var prefs: PreferencesRepository
    private lateinit var api: HbhApi
    private lateinit var sync: SyncRepository
    private lateinit var learning: LearningRepository
    private lateinit var account: AccountRepository
    private val clock = Clock.fixed(Instant.ofEpochMilli(10_000_000), ZoneOffset.UTC)
    private fun session(token: String, user: String = "u1") = Api.Session(token, "r-$token", user, "learner", "free")
    private fun ok(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    @Before fun open() {
        server.start()
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, HbhDatabase::class.java).allowMainThreadQueries().build()
        prefs = PreferencesRepository(context, PlainCipher)
        runBlocking { prefs.clear() }
        val config = ServerConfig(server.url("/").toString())
        api = DataModule.api(prefs, config)
        sync = SyncRepository(api, db.learning(), prefs, config, clock, ContentRepository(context))
        learning = LearningRepository(db.learning(), clock)
        account = AccountRepository(api, prefs, config, db)
    }

    @After fun close() { db.close(); server.shutdown() }

    @Test fun envoie_puis_fusionne_sans_perte() = runBlocking {
        prefs.saveSession(session("a"))
        learning.record(EventType.EXERCISE, "x1", Skill.GRAMMAR, 1.0, 1000, "a1-01")
        learning.review("w-local", Recall.GOOD, 500)
        val distant = LearningEvent("e-remote", EventType.LESSON, "a1-02", null, 0.9, 0, 5_000_000, null)
        val old = Api.Card("w-local", 1.3, 1, 0, 3, 0, 1)
        val fresh = Api.Card("w-new", 2.5, 6, 2, 0, 9, 9_000_000)
        server.enqueue(ok(json.encodeToString(Api.SyncResponse.serializer(), Api.SyncResponse(7, listOf(distant), listOf(old, fresh)))))
        server.enqueue(ok("""{"revision":0,"lessons":[],"vocabulary":[]}"""))
        assertTrue(sync.sync() is Outcome.Ok)
        val sent = json.decodeFromString<Api.SyncRequest>(server.takeRequest().body.readUtf8())
        assertEquals(2, sent.events.size); assertEquals("w-local", sent.cards.single().wordId)
        assertEquals(3, learning.events.first().size)
        val cards = learning.cards.first()
        assertEquals("la carte locale plus récente est gardée", 0, cards.getValue("w-local").lapses)
        assertEquals(6, cards.getValue("w-new").intervalDays)
        assertEquals(7, prefs.cursor()); assertTrue(db.learning().unsyncedEvents(10).isEmpty())
    }

    @Test fun coupure_reseau_conserve_la_file() = runBlocking {
        prefs.saveSession(session("a"))
        learning.record(EventType.EXERCISE, "x1", Skill.GRAMMAR, 1.0)
        var down = true
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(r: RecordedRequest) = if (down) MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST) else ok("""{"cursor":1,"events":[],"cards":[]}""")
        }
        assertEquals(Reason.OFFLINE, (sync.sync() as Outcome.Failed).reason)
        assertEquals(1, db.learning().unsyncedEvents(10).size)
        down = false
        assertTrue(sync.sync() is Outcome.Ok)
        assertTrue(db.learning().unsyncedEvents(10).isEmpty())
    }

    @Test fun jeton_expire_renouvele_une_fois() = runBlocking {
        prefs.saveSession(session("old"))
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(r: RecordedRequest) = when {
                r.path == "/v1/auth/refresh" -> ok(json.encodeToString(Api.Session.serializer(), session("new")))
                r.getHeader("Authorization") == "Bearer new" -> ok("""{"cursor":1,"events":[],"cards":[]}""")
                else -> MockResponse().setResponseCode(401)
            }
        }
        assertTrue(sync.sync() is Outcome.Ok)
        assertEquals("new", prefs.session.first()?.accessToken)
    }

    @Test fun renouvellement_refuse_ferme_la_session() = runBlocking {
        prefs.saveSession(session("old"))
        server.dispatcher = object : Dispatcher() { override fun dispatch(r: RecordedRequest) = MockResponse().setResponseCode(401) }
        assertEquals(Reason.SIGNED_OUT, (sync.sync() as Outcome.Failed).reason)
        assertNull(prefs.session.first())
    }

    @Test fun autre_compte_n_herite_pas_des_donnees() = runBlocking {
        prefs.saveSession(session("a", "u1"))
        learning.record(EventType.EXERCISE, "x1", Skill.GRAMMAR, 1.0)
        prefs.saveSession(null)
        server.enqueue(ok(json.encodeToString(Api.Session.serializer(), session("b", "u2"))))
        assertTrue(account.login("b@example.org", "motdepasse12") is Outcome.Ok)
        assertTrue(learning.events.first().isEmpty())
        assertEquals("u2", prefs.session.first()?.userId)
    }

    @Test fun invite_garde_sa_progression_en_creant_un_compte() = runBlocking {
        learning.record(EventType.EXERCISE, "x1", Skill.GRAMMAR, 1.0)
        server.enqueue(ok(json.encodeToString(Api.Session.serializer(), session("a"))))
        account.register("A", "a@example.org", "motdepasse12")
        assertEquals(1, learning.events.first().size)
    }

    @Test fun sans_serveur_aucune_requete() = runBlocking {
        val none = ServerConfig("")
        assertEquals(Reason.NOT_CONFIGURED, (AiRepository(api, prefs, none).status() as Outcome.Failed).reason)
        assertEquals(Reason.SIGNED_OUT, (AiRepository(api, prefs, ServerConfig("https://x/")).status() as Outcome.Failed).reason)
        assertEquals(0, server.requestCount)
    }

    @Test fun limite_et_service_absent_sont_distingues() = runBlocking {
        prefs.saveSession(session("a"))
        val ai = AiRepository(api, prefs, ServerConfig("https://x/"))
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"code":"limit","message":"Limite"}"""))
        assertEquals(Outcome.Failed(Reason.LIMIT, "Limite"), ai.status())
        server.enqueue(MockResponse().setResponseCode(503)); assertEquals(Reason.UNAVAILABLE, (ai.status() as Outcome.Failed).reason)
    }

    /** Client Android réel contre serveur réel. Exécuté seulement si HBH_E2E_URL désigne un serveur de test. */
    @Test fun bout_en_bout_avec_le_serveur() = runBlocking {
        val url = System.getenv("HBH_E2E_URL"); org.junit.Assume.assumeNotNull(url)
        val config = ServerConfig(url); val app = RuntimeEnvironment.getApplication()
        val api = DataModule.api(prefs, config); val account = AccountRepository(api, prefs, config, db)
        val sync = SyncRepository(api, db.learning(), prefs, config, Clock.systemUTC(), ContentRepository(app)); val learning = LearningRepository(db.learning(), Clock.systemUTC())
        val mail = "e2e${System.nanoTime()}@example.org"
        assertEquals(Outcome.Ok(Unit), account.register("Awa Exemple", mail, "motdepasse12"))
        learning.record(EventType.LESSON, "a1-01", null, 0.9); learning.review("w1", Recall.GOOD, 100)
        prefs.saveProfile(LearnerProfile(name = "Awa Exemple", objectives = listOf("Parler avec aisance"), declaredLevel = Cefr.B1, updatedAt = System.currentTimeMillis()))
        assertEquals(Outcome.Ok(Unit), sync.sync())
        // Nouvel appareil : tout est retrouvé.
        account.eraseDevice(); assertTrue(learning.events.first().isEmpty())
        assertEquals(Outcome.Ok(Unit), account.login(mail, "motdepasse12")); assertEquals(Outcome.Ok(Unit), sync.sync())
        assertEquals("a1-01", learning.events.first().single { it.type == EventType.LESSON }.ref); assertEquals(1, learning.cards.first().size); assertEquals("Awa Exemple", prefs.profile.first().name)
        val ai = AiRepository(api, prefs, config)
        assertTrue(ai.status() is Outcome.Ok)
        assertEquals(Reason.INVALID, (ai.requestCertificate(Api.CertificateRequest("BEGINNER", "Awa Exemple")) as Outcome.Failed).reason)
        assertEquals(Reason.INVALID, (account.deleteAccount("faux") as Outcome.Failed).reason)
        assertEquals(Outcome.Ok(Unit), account.deleteAccount("motdepasse12"))
        assertEquals(Reason.SIGNED_OUT, (account.login(mail, "motdepasse12") as Outcome.Failed).reason)
    }
}
