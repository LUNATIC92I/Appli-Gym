package com.hbh.server

import com.hbh.domain.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.testing.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.*

class MovableClock(var now: Instant = Instant.now()) : Clock() { override fun getZone(): ZoneId = ZoneOffset.UTC; override fun withZone(z: ZoneId) = this; override fun instant() = now }
class Inbox : Mailer { override val configured = true; val sent = mutableListOf<Triple<String, String, String>>(); override suspend fun send(to: String, subject: String, body: String) { sent += Triple(to, subject, body) } }
class FakeModel : LanguageModel { var answer: (String, List<Api.ChatMessage>, JsonObject?) -> String = { _, _, _ -> "Hello." }; override suspend fun complete(system: String, messages: List<Api.ChatMessage>, schema: JsonObject?) = answer(system, messages, schema) }

/** Tests d'intégration sur une base PostgreSQL réelle, désignée par HBH_TEST_DB_URL. */
class ServerTest {
    private val clock = MovableClock()
    private val mail = Inbox()
    private val model = FakeModel()

    private fun app(ai: LanguageModel? = model, mailer: Mailer? = mail, free: Int = 5, block: suspend ApplicationTestBuilder.(Services) -> Unit) {
        val c = Config(0, System.getenv("HBH_TEST_DB_URL") ?: "jdbc:postgresql://localhost:5544/hbh_test", System.getenv("HBH_TEST_DB_USER") ?: "hbh", System.getenv("HBH_TEST_DB_PASSWORD") ?: "hbh", "test-secret-".repeat(4), "http://localhost", false, null, "none", null, "low", free, 50, null)
        val s = Services(c, clock, mailer, ai)
        try { testApplication { application { hbh(s) }; block(s) } } finally { s.db.close() }
    }

    private fun address() = "u${UUID.randomUUID().toString().take(12)}@example.org"
    private suspend fun ApplicationTestBuilder.send(m: HttpMethod, path: String, body: String? = null, token: String? = null, lang: String = "fr") = client.request("/v1$path") {
        method = m; header("Accept-Language", lang); token?.let { bearerAuth(it) }; body?.let { contentType(ContentType.Application.Json); setBody(it) }
    }
    private suspend inline fun <reified T> HttpResponse.read(): T { check(status.isSuccess()) { "$status ${bodyAsText()}" }; return json.decodeFromString(bodyAsText()) }
    private suspend fun ApplicationTestBuilder.join(email: String = address()): Api.Session = send(HttpMethod.Post, "/auth/register", json.encodeToString(Api.Register(email, "motdepasse12", "Test"))).read()
    private fun event(type: EventType, ref: String, score: Double?, topic: String? = null, skill: Skill? = null) = LearningEvent(UUID.randomUUID().toString(), type, ref, skill, score, 60_000, clock.millis(), topic)
    private suspend fun ApplicationTestBuilder.sync(token: String, r: Api.SyncRequest): Api.SyncResponse = send(HttpMethod.Post, "/sync", json.encodeToString(r), token).read()

    @Test fun `compte cree puis connexion et refus d'un doublon`() = app {
        val mail = address(); join(mail)
        assertEquals(HttpStatusCode.Conflict, send(HttpMethod.Post, "/auth/register", json.encodeToString(Api.Register(mail.uppercase(), "motdepasse12", "X"))).status)
        send(HttpMethod.Post, "/auth/login", json.encodeToString(Api.Login(mail, "motdepasse12"))).read<Api.Session>()
        val bad = send(HttpMethod.Post, "/auth/login", json.encodeToString(Api.Login(mail, "mauvais-mot")), lang = "en")
        assertEquals(HttpStatusCode.Unauthorized, bad.status); assertTrue("Incorrect" in bad.bodyAsText())
        assertEquals(HttpStatusCode.BadRequest, send(HttpMethod.Post, "/auth/register", json.encodeToString(Api.Register(address(), "court", "X"))).status)
    }

    @Test fun `huit echecs bloquent les essais`() = app {
        val mail = address(); join(mail)
        repeat(8) { assertEquals(HttpStatusCode.Unauthorized, send(HttpMethod.Post, "/auth/login", json.encodeToString(Api.Login(mail, "faux-$it-xxxxx"))).status) }
        assertEquals(HttpStatusCode.TooManyRequests, send(HttpMethod.Post, "/auth/login", json.encodeToString(Api.Login(mail, "motdepasse12"))).status)
        clock.now = clock.now.plusSeconds(1000)
        assertEquals(HttpStatusCode.OK, send(HttpMethod.Post, "/auth/login", json.encodeToString(Api.Login(mail, "motdepasse12"))).status)
    }

    @Test fun `la limite par adresse IP s'applique`() = app {
        val codes = (1..32).map { send(HttpMethod.Post, "/auth/refresh", """{"refreshToken":"x"}""") }
        assertEquals(HttpStatusCode.Unauthorized, codes.first().status); assertEquals(HttpStatusCode.TooManyRequests, codes.last().status); assertTrue("limit" in codes.last().bodyAsText())
    }

    @Test fun `un jeton de renouvellement rejoue ferme la session`() = app {
        val a = join()
        suspend fun refresh(t: String) = send(HttpMethod.Post, "/auth/refresh", json.encodeToString(Api.Refresh(t)))
        val b = refresh(a.refreshToken).read<Api.Session>()
        assertEquals(HttpStatusCode.OK, refresh(a.refreshToken).status, "tolérance de trente secondes")
        clock.now = clock.now.plusSeconds(31)
        assertEquals(HttpStatusCode.Unauthorized, refresh(a.refreshToken).status)
        assertEquals(HttpStatusCode.Unauthorized, refresh(b.refreshToken).status, "toute la famille est révoquée")
    }

    @Test fun `sans jeton ou avec un jeton falsifie rien n'est accessible`() = app {
        listOf("/me/export", "/certificates", "/ai/status", "/content", "/admin/users").forEach { assertEquals(HttpStatusCode.Unauthorized, send(HttpMethod.Get, it).status, it) }
        val t = join().accessToken
        assertEquals(HttpStatusCode.Unauthorized, send(HttpMethod.Get, "/ai/status", token = t.dropLast(6) + "AAAAAA").status)
    }

    @Test fun `mot de passe oublie sans reveler l'existence du compte`() = app {
        val mail = address(); val old = join(mail)
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Post, "/auth/password/forgot", json.encodeToString(Api.Forgot(address()))).status)
        assertEquals(0, this@ServerTest.mail.sent.size)
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Post, "/auth/password/forgot", json.encodeToString(Api.Forgot(mail))).status)
        val code = Regex(": (\\S+)").find(this@ServerTest.mail.sent.single().third)!!.groupValues[1]
        val body = json.encodeToString(Api.Reset(code, "nouveau-motdepasse"))
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Post, "/auth/password/reset", body).status)
        assertEquals(HttpStatusCode.BadRequest, send(HttpMethod.Post, "/auth/password/reset", body).status, "usage unique")
        assertEquals(HttpStatusCode.Unauthorized, send(HttpMethod.Post, "/auth/refresh", json.encodeToString(Api.Refresh(old.refreshToken))).status)
        send(HttpMethod.Post, "/auth/login", json.encodeToString(Api.Login(mail, "nouveau-motdepasse"))).read<Api.Session>()
    }

    @Test fun `deux appareils convergent et rien ne traverse les comptes`() = app {
        val s = join(); val other = join()
        val e1 = event(EventType.EXERCISE, "x1", 1.0); val e2 = event(EventType.EXERCISE, "x2", 0.0)
        val old = Api.Card("mot", 2.5, 1, 1, 0, 0, 1000); val recent = old.copy(intervalDays = 6, updatedAt = 2000)
        val a = sync(s.accessToken, Api.SyncRequest(0, listOf(e1), listOf(recent)))
        val b = sync(s.accessToken, Api.SyncRequest(0, listOf(e2, e1), listOf(old)))
        assertEquals(setOf(e1.id, e2.id), b.events.map { it.id }.toSet()); assertEquals(6, b.cards.single().intervalDays)
        val a2 = sync(s.accessToken, Api.SyncRequest(a.cursor, emptyList(), emptyList()))
        assertEquals(listOf(e2.id), a2.events.map { it.id }); assertTrue(a2.cards.isEmpty())
        assertTrue(sync(other.accessToken, Api.SyncRequest(0, listOf(e1), emptyList())).events.single().id == e1.id)
        assertTrue(sync(other.accessToken, Api.SyncRequest(0, emptyList(), emptyList())).cards.isEmpty())
    }

    @Test fun `grande synchronisation paginee sans perte`() = app { s ->
        val u = join(); val sent = mutableSetOf<String>()
        repeat(3) { k -> val ev = (1..450).map { event(EventType.EXERCISE, "x$it", 1.0) }; sent += ev.map { it.id }; sync(u.accessToken, Api.SyncRequest(0, ev, (1..450).map { Api.Card("w$k-$it", 2.5, 1, 1, 0, 0, 5) })) }
        var cursor = 0L; val got = mutableSetOf<String>(); val cards = mutableSetOf<String>(); var rounds = 0
        do { val r = sync(u.accessToken, Api.SyncRequest(cursor, emptyList(), emptyList())); got += r.events.map { it.id }; cards += r.cards.map { it.wordId }; cursor = r.cursor; rounds++ } while (r.more && rounds < 20)
        assertEquals(sent, got); assertEquals(1350, cards.size)
    }

    @Test fun `donnees aberrantes refusees et horloge avancee ramenee`() = app {
        val t = join().accessToken
        assertEquals(HttpStatusCode.BadRequest, send(HttpMethod.Post, "/sync", json.encodeToString(Api.SyncRequest(0, listOf(event(EventType.EXAM, "B2", 7.0)), emptyList())), t).status)
        assertEquals(HttpStatusCode.BadRequest, send(HttpMethod.Post, "/sync", "{", t).status)
        val r = sync(t, Api.SyncRequest(0, listOf(event(EventType.EXERCISE, "x", 1.0).copy(at = Long.MAX_VALUE)), listOf(Api.Card("m", 2.5, 1, 1, 0, 0, Long.MAX_VALUE))))
        assertTrue(r.events.single().at <= clock.millis()); assertTrue(r.cards.single().updatedAt <= clock.millis())
    }

    @Test fun `limite quotidienne respectee meme en parallele et rendue en cas d'echec`() = app(free = 5) {
        val t = join().accessToken; val body = json.encodeToString(Api.TutorRequest(true, Cefr.B1, listOf(Api.ChatMessage(true, "Hi"))))
        model.answer = { _, _, _ -> throw ModelFailure("http_529") }
        assertEquals(HttpStatusCode.ServiceUnavailable, send(HttpMethod.Post, "/ai/tutor", body, t).status)
        assertEquals(5, send(HttpMethod.Get, "/ai/status", token = t).read<Api.AiStatus>().remainingToday)
        model.answer = { _, _, _ -> "Hello." }
        val codes = coroutineScope { (1..9).map { async { send(HttpMethod.Post, "/ai/tutor", body, t).status } }.awaitAll() }
        assertEquals(5, codes.count { it == HttpStatusCode.OK }); assertEquals(4, codes.count { it == HttpStatusCode.TooManyRequests })
    }

    @Test fun `sans cle l'assistant est annonce indisponible`() = app(ai = null, mailer = null) {
        val t = join().accessToken
        val st = send(HttpMethod.Get, "/ai/status", token = t).read<Api.AiStatus>(); assertFalse(st.available); assertFalse(st.pronunciation)
        assertEquals(HttpStatusCode.ServiceUnavailable, send(HttpMethod.Post, "/ai/tutor", json.encodeToString(Api.TutorRequest(true, Cefr.B1, listOf(Api.ChatMessage(true, "Hi")))), t).status)
        assertEquals(HttpStatusCode.ServiceUnavailable, send(HttpMethod.Post, "/auth/password/forgot", """{"email":"a@example.org"}""").status)
    }

    private val evaluation = Api.Evaluation("Bien.", 140, 60, 60, 60, "B1", emptyList(), emptyList(), emptyList(), emptyList())

    @Test fun `le certificat exige des simulations evaluees par le serveur`() = app(free = 50) { s ->
        val u = join(); val t = u.accessToken
        val lessons = s.content.lessons.filter { it.level == Cefr.B1 || it.level == Cefr.B2 }.map { event(EventType.LESSON, it.id, 0.9) }
        val forged = (1..5).map { event(EventType.CONVERSATION, "x", 1.0, "Professionnel") }
        sync(t, Api.SyncRequest(0, lessons + forged, emptyList()))
        val ask = json.encodeToString(Api.CertificateRequest("PROFESSIONAL", "Awa <b>Exemple</b>"))
        assertEquals(HttpStatusCode.UnprocessableEntity, send(HttpMethod.Post, "/certificates", ask, t).status)
        val scenario = s.content.scenarios.values.first { it.category == "Professionnel" }
        model.answer = { _, m, schema -> assertNotNull(schema); assertTrue("LEARNER: b" in m.single().text); json.encodeToString(evaluation) }
        val talk = json.encodeToString(Api.ReplyRequest(scenario.id, Cefr.B1, "GB", listOf("a", "b", "c", "d").map { Api.ChatMessage(true, it) }))
        repeat(5) { assertEquals(100, send(HttpMethod.Post, "/ai/conversation/evaluate", talk, t).read<Api.Evaluation>().fluency) }
        val c = send(HttpMethod.Post, "/certificates", ask, t).read<Api.Certificate>()
        assertEquals(c.number, send(HttpMethod.Post, "/certificates", ask, t).read<Api.Certificate>().number, "un seul certificat par parcours")
        val page = client.get("/verify/${c.number}").bodyAsText()
        assertTrue("Certificat authentique" in page && "&lt;b&gt;" in page && "<b>" !in page)
        assertTrue("introuvable" in client.get("/verify/HBH-0000-NOPE").bodyAsText())
        s.db.tx { exec("UPDATE users SET role = 'admin' WHERE id = ?", UUID.fromString(u.userId)) }
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Post, "/admin/certificates/${c.number}/revoke", "{}", t).status)
        assertTrue("révoqué" in client.get("/verify/${c.number}").bodyAsText())
        assertEquals(HttpStatusCode.Forbidden, send(HttpMethod.Post, "/certificates", ask, t).status)
    }

    @Test fun `roles appliques et retrait immediat`() = app { s ->
        val boss = join(); val editor = join(); val simple = join()
        suspend fun role(u: Api.Session, r: String) = s.db.tx { exec("UPDATE users SET role = ? WHERE id = ?", r, UUID.fromString(u.userId)) }
        role(boss, "admin"); role(editor, "editor")
        assertEquals(HttpStatusCode.Forbidden, send(HttpMethod.Get, "/admin/overview", token = simple.accessToken).status)
        assertEquals(HttpStatusCode.OK, send(HttpMethod.Get, "/admin/lessons", token = editor.accessToken).status)
        assertEquals(HttpStatusCode.Forbidden, send(HttpMethod.Get, "/admin/users", token = editor.accessToken).status)
        assertEquals(HttpStatusCode.OK, send(HttpMethod.Get, "/admin/overview", token = boss.accessToken).status)
        assertEquals(HttpStatusCode.BadRequest, send(HttpMethod.Patch, "/admin/users/${boss.userId}", """{"role":"learner"}""", boss.accessToken).status)
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Patch, "/admin/users/${simple.userId}", """{"plan":"premium"}""", boss.accessToken).status)
        assertEquals("premium", send(HttpMethod.Get, "/ai/status", token = simple.accessToken).read<Api.AiStatus>().plan)
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Patch, "/admin/users/${editor.userId}", """{"disabled":true}""", boss.accessToken).status)
        assertEquals(HttpStatusCode.Unauthorized, send(HttpMethod.Get, "/admin/lessons", token = editor.accessToken).status)
        assertEquals(HttpStatusCode.Unauthorized, send(HttpMethod.Post, "/auth/refresh", json.encodeToString(Api.Refresh(editor.refreshToken))).status)
    }

    @Test fun `une lecon modifiee parvient aux applications et une lecon invalide est refusee`() = app { s ->
        val u = join(); s.db.tx { exec("UPDATE users SET role = 'editor' WHERE id = ?", UUID.fromString(u.userId)) }
        val before = send(HttpMethod.Get, "/content?since=0", token = u.accessToken).read<Api.ContentUpdate>().revision
        val l = send(HttpMethod.Get, "/admin/lessons/a1-02", token = u.accessToken).read<LessonSave>().lesson
        val broken = l.copy(exercises = l.exercises.map { if (it.options.isEmpty()) it else it.copy(answers = listOf("absent")) })
        assertEquals(HttpStatusCode.BadRequest, send(HttpMethod.Put, "/admin/lessons/a1-02", json.encodeToString(LessonSave(broken, true)), u.accessToken).status)
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Put, "/admin/lessons/a1-02", json.encodeToString(LessonSave(l.copy(goal = "Nouvel objectif"), true)), u.accessToken).status)
        val up = send(HttpMethod.Get, "/content?since=$before", token = u.accessToken).read<Api.ContentUpdate>()
        assertEquals("Nouvel objectif", up.lessons.single().goal); assertTrue(up.revision > before)
        send(HttpMethod.Put, "/admin/lessons/a1-02", json.encodeToString(LessonSave(l, true)), u.accessToken)
    }

    @Test fun `export puis suppression complete`() = app { s ->
        val u = join(); sync(u.accessToken, Api.SyncRequest(0, listOf(event(EventType.LESSON, "a1-01", 0.8)), emptyList(), LearnerProfile(name = "Awa", objectives = listOf("Parler"), updatedAt = 5)))
        val x = send(HttpMethod.Get, "/me/export", token = u.accessToken).read<JsonObject>()
        assertEquals(1, x["events"]!!.jsonArray.size); assertFalse("password" in x.toString())
        assertEquals(HttpStatusCode.BadRequest, send(HttpMethod.Delete, "/me", """{"password":"faux"}""", u.accessToken).status)
        assertEquals(HttpStatusCode.NoContent, send(HttpMethod.Delete, "/me", """{"password":"motdepasse12"}""", u.accessToken).status)
        val id = UUID.fromString(u.userId)
        s.db.tx { listOf("learning_events", "user_profiles", "learning_objectives", "refresh_tokens", "learning_progress", "subscriptions").forEach { t -> assertEquals(0, one("SELECT count(*) FROM $t WHERE user_id = ?", id) { it.getInt(1) }, t) } }
    }

    @Test fun `contenu charge et en-tetes de securite`() = app { s ->
        s.db.tx { assertEquals(87, one("SELECT count(*) FROM lessons") { it.getInt(1) }); assertEquals(469, one("SELECT count(*) FROM vocabulary") { it.getInt(1) }); assertTrue(one("SELECT count(*) FROM exercises") { it.getInt(1) }!! > 450) }
        val r = client.get("/admin/index.html"); assertEquals(HttpStatusCode.OK, r.status); assertTrue("default-src 'none'" in r.headers["Content-Security-Policy"]!!)
        assertEquals("ok", json.parseToJsonElement(client.get("/health").bodyAsText()).jsonObject["status"]!!.jsonPrimitive.content)
    }
}
