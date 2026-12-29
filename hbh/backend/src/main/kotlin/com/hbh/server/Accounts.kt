package com.hbh.server

import at.favre.lib.crypto.bcrypt.BCrypt
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.hbh.domain.Api
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.sql.Connection
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

private val random = SecureRandom()
fun newToken(bytes: Int = 32): String = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(bytes).also(random::nextBytes))
fun sha256(s: String): String = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

/** Limite les essais par adresse, en plus de la limite par IP. En mémoire : à remplacer par Redis si plusieurs instances tournent. */
class Attempts(private val max: Int, private val window: Duration, private val clock: Clock) {
    private val seen = ConcurrentHashMap<String, Pair<Instant, Int>>()
    fun check(key: String) { val s = seen[key]; if (s != null && s.second >= max && s.first.plus(window) > clock.instant()) throw Fail(HttpStatusCode.TooManyRequests, "limit", "Trop d'essais. Réessayez dans quelques minutes.", "Too many attempts. Try again in a few minutes.") }
    fun failed(key: String) {
        if (seen.size > 50_000) seen.values.removeIf { it.first.plus(window) < clock.instant() }
        seen.compute(key) { _, s -> if (s == null || s.first.plus(window) < clock.instant()) clock.instant() to 1 else s.first to s.second + 1 }
    }
    fun clear(key: String) { seen.remove(key) }
}

class Tokens(secret: String, private val issuer: String, private val clock: Clock) {
    private val algorithm = Algorithm.HMAC256(secret)
    val verifier = JWT.require(algorithm).withIssuer(issuer).acceptLeeway(5).build()
    fun access(id: UUID): String = JWT.create().withIssuer(issuer).withSubject(id.toString()).withExpiresAt(clock.instant().plus(Duration.ofMinutes(15))).sign(algorithm)
}

class Accounts(private val db: Db, private val tokens: Tokens, private val mail: Mailer, private val clock: Clock) {
    private val logins = Attempts(8, Duration.ofMinutes(15), clock)
    private val resets = Attempts(5, Duration.ofHours(1), clock)
    private val hasher = BCrypt.withDefaults()
    // Même durée de réponse pour une adresse inconnue : l'existence d'un compte ne se devine pas au chronomètre.
    private val decoy = hasher.hashToString(COST, newToken().toCharArray())

    private fun email(raw: String) = raw.trim().lowercase().also { if (it.length > 254 || !EMAIL.matches(it)) invalid("Adresse électronique non valide.", "Invalid email address.") }
    private fun password(p: String) = p.also { if (it.length < 10 || it.toByteArray().size > 72) invalid("Le mot de passe doit contenir de 10 à 72 caractères.", "The password must contain 10 to 72 characters.") }
    private suspend fun hash(p: String) = withContext(Dispatchers.Default) { hasher.hashToString(COST, p.toCharArray()) }
    private suspend fun matches(p: String, h: String) = withContext(Dispatchers.Default) { BCrypt.verifyer().verify(p.toCharArray(), h).verified }

    suspend fun register(r: Api.Register): Api.Session {
        val mail = email(r.email)
        val h = hash(password(r.password))
        val id = UUID.randomUUID()
        return db.tx {
            if (exec("INSERT INTO users(id, email, password_hash) VALUES (?, ?, ?) ON CONFLICT DO NOTHING", id, mail, h) == 0)
                throw Fail(HttpStatusCode.Conflict, "exists", "Un compte existe déjà pour cette adresse.", "An account already exists for this address.")
            exec("INSERT INTO subscriptions(user_id) VALUES (?)", id)
            exec("INSERT INTO user_settings(user_id) VALUES (?)", id)
            open(id, UUID.randomUUID())
        }
    }

    suspend fun login(r: Api.Login): Api.Session {
        val mail = r.email.trim().lowercase()
        logins.check(mail)
        val row = db.tx { one("SELECT id, password_hash, disabled FROM users WHERE lower(email) = ?", mail) { Triple(it.getObject("id", UUID::class.java), it.getString("password_hash"), it.getBoolean("disabled")) } }
        val ok = matches(r.password.take(72), row?.second ?: decoy)
        if (row == null || !ok || row.third) { logins.failed(mail); throw Fail(HttpStatusCode.Unauthorized, "credentials", "Adresse ou mot de passe incorrect.", "Incorrect email address or password.") }
        logins.clear(mail)
        return db.tx { exec("DELETE FROM refresh_tokens WHERE user_id = ? AND expires_at < now()", row.first); open(row.first, UUID.randomUUID()) }
    }

    /**
     * Rotation : un jeton déjà utilisé qui réapparaît après trente secondes révoque toute sa famille.
     * Le délai évite de déconnecter un appareil dont la réponse précédente s'est perdue sur le réseau.
     */
    suspend fun refresh(token: String): Api.Session = db.tx {
        val row = one("SELECT t.user_id, t.family, t.used_at, u.disabled FROM refresh_tokens t JOIN users u ON u.id = t.user_id WHERE t.hash = ? AND t.expires_at > now() FOR UPDATE OF t", sha256(token)) {
            Row(it.getObject("user_id", UUID::class.java), it.getObject("family", UUID::class.java), it.instant("used_at"), it.getBoolean("disabled"))
        }
        when {
            row == null || row.disabled -> null
            row.usedAt != null && row.usedAt < clock.instant().minusSeconds(30) -> { exec("DELETE FROM refresh_tokens WHERE family = ?", row.family); null }
            else -> { exec("UPDATE refresh_tokens SET used_at = coalesce(used_at, ?) WHERE hash = ?", clock.instant(), sha256(token)); open(row.user, row.family) }
        }
    } ?: unauthorized()

    private data class Row(val user: UUID, val family: UUID, val usedAt: Instant?, val disabled: Boolean)

    private fun Connection.open(id: UUID, family: UUID): Api.Session {
        val t = newToken()
        exec("INSERT INTO refresh_tokens(hash, user_id, family, expires_at) VALUES (?, ?, ?, ?)", sha256(t), id, family, clock.instant().plus(Duration.ofDays(60)))
        exec("UPDATE users SET last_seen_at = now() WHERE id = ?", id)
        val (role, plan) = one("SELECT u.role, $PLAN AS plan FROM users u JOIN subscriptions s ON s.user_id = u.id WHERE u.id = ?", id) { it.getString("role") to it.getString("plan") }!!
        return Api.Session(tokens.access(id), t, id.toString(), role, plan)
    }

    suspend fun logout(token: String) { db.tx { exec("DELETE FROM refresh_tokens WHERE family = (SELECT family FROM refresh_tokens WHERE hash = ?)", sha256(token)) } }

    /** Réponse identique que le compte existe ou non. */
    suspend fun forgot(raw: String, french: Boolean) {
        if (!mail.configured) unavailable()
        val address = raw.trim().lowercase()
        resets.check(address); resets.failed(address)
        val id = db.tx { one("SELECT id FROM users WHERE lower(email) = ? AND NOT disabled", address) { it.getObject("id", UUID::class.java) } } ?: return
        val code = newToken(12)
        db.tx { exec("DELETE FROM password_resets WHERE user_id = ?", id); exec("INSERT INTO password_resets VALUES (?, ?, ?)", sha256(code), id, clock.instant().plus(Duration.ofMinutes(30))) }
        mail.send(address, if (french) "Votre code HBH English Academy" else "Your HBH English Academy code", if (french) "Code de réinitialisation : $code\n\nIl est valable trente minutes. Si vous n'êtes pas à l'origine de cette demande, ignorez ce message." else "Reset code: $code\n\nIt is valid for thirty minutes. If you did not request it, ignore this message.")
    }

    suspend fun reset(r: Api.Reset) {
        val h = hash(password(r.password))
        val ok = db.tx {
            val id = one("DELETE FROM password_resets WHERE hash = ? AND expires_at > ? RETURNING user_id", sha256(r.token.trim()), clock.instant()) { it.getObject(1, UUID::class.java) }
            if (id != null) { exec("UPDATE users SET password_hash = ? WHERE id = ?", h, id); exec("DELETE FROM refresh_tokens WHERE user_id = ?", id) }
            id != null
        }
        if (!ok) invalid("Code incorrect ou expiré.", "Incorrect or expired code.")
    }

    suspend fun delete(id: UUID, password: String) {
        val h = db.tx { one("SELECT password_hash FROM users WHERE id = ?", id) { it.getString(1) } } ?: unauthorized()
        if (!matches(password.take(72), h)) invalid("Mot de passe incorrect.", "Incorrect password.")
        db.tx { exec("DELETE FROM users WHERE id = ?", id) }
    }

    companion object {
        private const val COST = 12
        private val EMAIL = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
        const val PLAN = "(CASE WHEN s.plan = 'premium' AND (s.expires_at IS NULL OR s.expires_at > now()) THEN 'premium' ELSE 'free' END)"
    }
}
