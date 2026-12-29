package com.hbh.server

import com.hbh.domain.Api
import com.hbh.domain.VocabularyItem
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.auth.*
import io.ktor.server.auth.jwt.*
import io.ktor.server.engine.embeddedServer
import io.ktor.server.http.content.staticResources
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.ContentTransformationException
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.defaultheaders.DefaultHeaders
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.*
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import java.time.Clock
import java.util.UUID
import kotlin.time.Duration.Companion.minutes

class Services(val c: Config, val clock: Clock = Clock.systemUTC(), mailer: Mailer? = null, model: LanguageModel? = c.aiKey?.let { AnthropicModel(c) }, pronunciation: PronunciationAssessor? = null) {
    val db = Db(c).apply { migrate() }
    val content = Content(db).apply { seed() }
    val tokens = Tokens(c.jwtSecret, c.publicUrl, clock)
    val accounts = Accounts(db, tokens, mailer ?: c.smtp?.let(::SmtpMailer) ?: NoMail, clock)
    val learning = Learning(db, content, clock)
    val certificates = Certificates(db, content, learning, c.publicUrl, clock)
    val tutor = Tutor(db, model, pronunciation, content, c, clock)
    val admin = Admin(db, content)
}

fun main(args: Array<String>) {
    val s = Services(Config.fromEnv())
    if (args.firstOrNull() == "make-admin") { println(if (runBlocking { s.admin.promote(args[1]) }) "Droits accordés." else "Aucun compte pour cette adresse."); s.db.close(); return }
    embeddedServer(Netty, port = s.c.port) { hbh(s) }.start(wait = true)
}

private val ApplicationCall.french get() = request.acceptLanguageItems().firstOrNull()?.value?.startsWith("en") != true
private val ApplicationCall.user: UUID get() = UUID.fromString(principal<JWTPrincipal>()!!.payload.subject)
private suspend inline fun <reified T : Any> ApplicationCall.body(max: Long = 100_000): T {
    if ((request.contentLength() ?: throw Fail(HttpStatusCode.LengthRequired, "length", "Taille de la requête absente.", "Missing request length.")) > max) throw Fail(HttpStatusCode.PayloadTooLarge, "too_large", "Requête trop volumineuse.", "Request too large.")
    return receive()
}

fun Application.hbh(s: Services) {
    val log = LoggerFactory.getLogger("hbh.http")
    install(ContentNegotiation) { json(json) }
    if (s.c.trustProxy) install(XForwardedHeaders)
    install(DefaultHeaders) {
        header("X-Content-Type-Options", "nosniff"); header("Referrer-Policy", "no-referrer"); header("X-Frame-Options", "DENY")
        header("Content-Security-Policy", "default-src 'none'; script-src 'self'; style-src 'self'; font-src 'self'; img-src 'self' data:; connect-src 'self'; form-action 'none'; base-uri 'none'; frame-ancestors 'none'")
        if (s.c.publicUrl.startsWith("https")) header("Strict-Transport-Security", "max-age=31536000")
    }
    install(StatusPages) {
        exception<Fail> { call, e -> call.respond(e.status, Api.Error(e.code, if (call.french) e.fr else e.en)) }
        exception<BadRequestException> { call, _ -> call.respond(HttpStatusCode.BadRequest, Api.Error("invalid", if (call.french) "Requête non valide." else "Invalid request.")) }
        exception<ContentTransformationException> { call, _ -> call.respond(HttpStatusCode.BadRequest, Api.Error("invalid", if (call.french) "Requête non valide." else "Invalid request.")) }
        // Seuls le type d'erreur et la route sont journalisés, jamais le contenu de la requête.
        exception<Throwable> { call, e ->
            val id = UUID.randomUUID().toString().take(8)
            log.error("Erreur {} sur {} : {} à {}", id, call.request.path().substringBefore("/verify/"), e.javaClass.name, e.stackTrace.firstOrNull { it.className.startsWith("com.hbh") })
            call.respond(HttpStatusCode.InternalServerError, Api.Error("server", if (call.french) "Erreur interne, référence $id." else "Internal error, reference $id."))
        }
        status(HttpStatusCode.TooManyRequests) { call, st -> if (call.response.headers["Content-Type"] == null) call.respond(st, Api.Error("limit", if (call.french) "Demandes trop rapprochées. Réessayez dans un instant." else "Too many requests. Try again shortly.")) }
    }
    install(Authentication) {
        jwt { verifier(s.tokens.verifier); validate { c -> c.payload.subject?.let { JWTPrincipal(c.payload) } }; challenge { _, _ -> call.respond(HttpStatusCode.Unauthorized, Api.Error("unauthorized", if (call.french) "Connexion nécessaire." else "Sign-in required.")) } }
    }
    install(RateLimit) {
        register(RateLimitName("auth")) { rateLimiter(limit = 30, refillPeriod = 1.minutes); requestKey { it.request.origin.remoteHost } }
        register(RateLimitName("public")) { rateLimiter(limit = 60, refillPeriod = 1.minutes); requestKey { it.request.origin.remoteHost } }
        register(RateLimitName("user")) { rateLimiter(limit = 120, refillPeriod = 1.minutes); requestKey { it.principal<JWTPrincipal>()?.payload?.subject ?: it.request.origin.remoteHost } }
        register(RateLimitName("ai")) { rateLimiter(limit = 12, refillPeriod = 1.minutes); requestKey { it.principal<JWTPrincipal>()?.payload?.subject ?: it.request.origin.remoteHost } }
    }
    routing {
        get("/health") {
            val ok = runCatching { s.db.tx { query("SELECT 1") { } } }.isSuccess
            call.respond(if (ok) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable, mapOf("status" to if (ok) "ok" else "database"))
        }
        staticResources("/admin", "admin")
        rateLimit(RateLimitName("public")) { get("/verify/{number}") { call.respondText(VerifyPage.render(s.certificates.find(call.parameters["number"]!!.take(40)), call.french), ContentType.Text.Html) } }
        route("/v1") {
            rateLimit(RateLimitName("auth")) {
                route("/auth") {
                    post("/register") { call.respond(HttpStatusCode.Created, s.accounts.register(call.body())) }
                    post("/login") { call.respond(s.accounts.login(call.body())) }
                    post("/refresh") { call.respond(s.accounts.refresh(call.body<Api.Refresh>().refreshToken)) }
                    post("/logout") { s.accounts.logout(call.body<Api.Refresh>().refreshToken); call.respond(HttpStatusCode.NoContent) }
                    post("/password/forgot") { s.accounts.forgot(call.body<Api.Forgot>().email, call.french); call.respond(HttpStatusCode.NoContent) }
                    post("/password/reset") { s.accounts.reset(call.body()); call.respond(HttpStatusCode.NoContent) }
                }
            }
            authenticate {
                rateLimit(RateLimitName("user")) {
                    post("/sync") { call.respond(s.learning.sync(call.user, call.body(1_000_000))) }
                    get("/content") { call.respond(s.content.since(call.request.queryParameters["since"]?.toLongOrNull() ?: 0)) }
                    get("/me/export") { call.respond(s.learning.export(call.user)) }
                    delete("/me") { s.accounts.delete(call.user, call.body<Api.DeleteAccount>().password); call.respond(HttpStatusCode.NoContent) }
                    get("/certificates") { call.respond(s.certificates.list(call.user)) }
                    post("/certificates") { call.respond(s.certificates.issue(call.user, call.body())) }
                    get("/ai/status") { call.respond(s.tutor.status(call.user)) }
                    route("/admin") { admin(s.admin) }
                }
                rateLimit(RateLimitName("ai")) {
                    post("/ai/tutor") { call.respond(s.tutor.tutor(call.user, call.body())) }
                    post("/ai/conversation/reply") { call.respond(s.tutor.reply(call.user, call.body())) }
                    post("/ai/conversation/evaluate") { call.respond(s.tutor.evaluate(call.user, call.body())) }
                    post("/ai/writing") { call.respond(s.tutor.writing(call.user, call.body())) }
                }
            }
        }
    }
}

private fun Route.admin(a: Admin) {
    suspend fun RoutingContext.with(right: Admin.Right) { a.require(call.user, right) }
    get("/overview") { with(Admin.Right.OVERVIEW); call.respond(a.overview()) }
    get("/users") { with(Admin.Right.USERS_READ); call.respond(a.users(call.request.queryParameters["q"].orEmpty().take(100), call.request.queryParameters["page"]?.toIntOrNull() ?: 0)) }
    patch("/users/{id}") { with(Admin.Right.USERS_WRITE); a.patch(call.user, runCatching { UUID.fromString(call.parameters["id"]) }.getOrNull() ?: notFound(), call.body()); call.respond(HttpStatusCode.NoContent) }
    get("/lessons") { with(Admin.Right.CONTENT); call.respond(a.lessons()) }
    get("/lessons/{id}") { with(Admin.Right.CONTENT); call.respond(a.lesson(call.parameters["id"]!!)) }
    put("/lessons/{id}") { with(Admin.Right.CONTENT); a.save(call.user, call.parameters["id"]!!, call.body<LessonSave>()); call.respond(HttpStatusCode.NoContent) }
    get("/vocabulary") { with(Admin.Right.CONTENT); call.respond(a.words(call.request.queryParameters["q"].orEmpty().take(60))) }
    put("/vocabulary/{id}") { with(Admin.Right.CONTENT); a.save(call.user, call.parameters["id"]!!, call.body<VocabularyItem>()); call.respond(HttpStatusCode.NoContent) }
    get("/certificates") { with(Admin.Right.CERTIFICATES); call.respond(a.certificates()) }
    post("/certificates/{number}/revoke") { with(Admin.Right.USERS_WRITE); a.revoke(call.user, call.parameters["number"]!!); call.respond(HttpStatusCode.NoContent) }
    get("/audit") { with(Admin.Right.USERS_WRITE); call.respond(a.audit()) }
}
