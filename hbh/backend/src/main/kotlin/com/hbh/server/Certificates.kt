package com.hbh.server

import com.hbh.domain.*
import io.ktor.http.HttpStatusCode
import java.security.SecureRandom
import java.sql.ResultSet
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID

class Certificates(private val db: Db, private val content: Content, private val learning: Learning, private val publicUrl: String, private val clock: Clock) {
    private val random = SecureRandom()
    private fun number() = "HBH-${clock.instant().atZone(ZoneOffset.UTC).year}-" + (1..10).map { "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"[random.nextInt(32)] }.joinToString("")
    private fun map(r: ResultSet) = Api.Certificate(r.getString("number"), r.getString("path"), r.getString("title"), r.getString("level"), r.getString("holder"), r.instant("issued_at")!!.toEpochMilli(), "$publicUrl/verify/${r.getString("number")}")

    suspend fun list(user: UUID) = db.tx { query("SELECT * FROM certificates WHERE user_id = ? AND revoked_at IS NULL ORDER BY issued_at DESC", user, map = ::map) }

    /** Conditions recalculées ici. Les simulations comptées sont celles que le serveur a lui-même évaluées. */
    suspend fun issue(user: UUID, r: Api.CertificateRequest): Api.Certificate {
        val path = CertificatePath.entries.firstOrNull { it.name == r.path } ?: invalid("Parcours inconnu.", "Unknown path.")
        val holder = r.holder.trim()
        if (holder.length !in 2..120) invalid("Indiquez votre nom complet.", "Enter your full name.")
        return db.tx {
            one("SELECT id FROM users WHERE id = ? FOR UPDATE", user) { } ?: unauthorized()
            one("SELECT * FROM certificates WHERE user_id = ? AND path = ?", user, path.name) { map(it) to (it.instant("revoked_at") != null) }?.let { (c, revoked) -> if (revoked) forbidden() else return@tx c }
            val events = with(learning) { events(user) }.filter { it.type != EventType.CONVERSATION } +
                query("SELECT s.id, s.scenario_id, s.category, s.created_at FROM conversation_sessions s JOIN conversation_evaluations e ON e.session_id = s.id WHERE s.user_id = ?", user) {
                    LearningEvent(it.getString("id"), EventType.CONVERSATION, it.getString("scenario_id"), Skill.SPEAKING, null, 0, it.instant("created_at")!!.toEpochMilli(), it.getString("category"))
                }
            val domains = content.vocabulary.associate { it.id to it.domain }
            val retained = learning.retained(with(learning) { cards(user) }).mapNotNull { domains[it.wordId] }.groupingBy { it }.eachCount()
            if (Achievements.requirements(path, events, content.lessons, retained).any { !it.met })
                throw Fail(HttpStatusCode.UnprocessableEntity, "requirements", "Les conditions de ce certificat ne sont pas encore remplies.", "The requirements for this certificate are not met yet.")
            query("INSERT INTO certificates(number, user_id, path, title, level, holder) VALUES (?, ?, ?, ?, ?, ?) RETURNING *", number(), user, path.name, path.title, path.level, holder, map = ::map).single()
        }
    }

    data class Public(val certificate: Api.Certificate, val revoked: Boolean)
    suspend fun find(number: String): Public? = db.tx { one("SELECT * FROM certificates WHERE number = ?", number.uppercase()) { Public(map(it), it.instant("revoked_at") != null) } }
}
