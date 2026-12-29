package com.hbh.server

import com.hbh.domain.Lesson
import com.hbh.domain.VocabularyItem
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.sql.Connection
import java.time.Instant
import java.util.UUID

@Serializable data class UserPatch(val role: String? = null, val plan: String? = null, val disabled: Boolean? = null)
@Serializable data class LessonSave(val lesson: Lesson, val published: Boolean)

class Admin(private val db: Db, private val content: Content) {
    enum class Right(vararg val roles: String) { USERS_READ("support", "admin"), USERS_WRITE("admin"), CONTENT("editor", "admin"), CERTIFICATES("support", "admin"), OVERVIEW("support", "editor", "admin") }

    /** Le rôle est relu en base à chaque appel : un retrait de droits prend effet immédiatement. */
    suspend fun require(user: UUID, right: Right): String {
        val role = db.tx { one("SELECT role FROM users WHERE id = ? AND NOT disabled", user) { it.getString(1) } } ?: unauthorized()
        return if (role in right.roles) role else forbidden()
    }

    private fun Connection.audit(actor: UUID, action: String, target: String) { exec("INSERT INTO audit_log(actor, action, target) VALUES (?, ?, ?)", actor, action, target.take(100)) }
    private fun Connection.rows(sql: String, vararg a: Any?) = JsonArray(query("SELECT to_jsonb(x) FROM ($sql) x", *a) { Json.parseToJsonElement(it.getString(1)) })

    suspend fun overview(): JsonObject = db.tx {
        buildJsonObject {
            put("counts", rows("""SELECT (SELECT count(*) FROM users) AS users, (SELECT count(*) FROM users WHERE last_seen_at > now() - interval '7 days') AS active_week,
                (SELECT count(*) FROM subscriptions s WHERE ${Accounts.PLAN} = 'premium') AS premium, (SELECT count(*) FROM learning_events WHERE type = 'LESSON') AS lessons_done,
                (SELECT count(*) FROM certificates WHERE revoked_at IS NULL) AS certificates, (SELECT coalesce(sum(calls), 0) FROM ai_usage WHERE day = current_date) AS ai_today""")[0])
            put("activity", rows("SELECT d::date AS day, (SELECT count(DISTINCT user_id) FROM learning_events WHERE at_ms >= extract(epoch FROM d) * 1000 AND at_ms < extract(epoch FROM d + interval '1 day') * 1000) AS learners FROM generate_series(current_date - 13, current_date, interval '1 day') d"))
            put("levels", rows("SELECT level, count(*) AS learners FROM (SELECT DISTINCT ON (user_id) level FROM user_assessments ORDER BY user_id, taken_ms DESC) a GROUP BY level ORDER BY level"))
            put("hardest", rows("SELECT topic, count(*) AS answers, round((avg(score) * 100)::numeric) AS success FROM learning_events WHERE type = 'EXERCISE' AND topic IS NOT NULL GROUP BY topic HAVING count(*) >= 20 ORDER BY avg(score) LIMIT 10"))
        }
    }

    suspend fun users(q: String, page: Int): JsonObject = db.tx {
        val like = "%" + q.trim().lowercase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        buildJsonObject {
            put("total", one("SELECT count(*) FROM users WHERE lower(email) LIKE ?", like) { it.getInt(1) }!!)
            put("rows", rows("SELECT u.id, u.email, u.role, u.disabled, u.created_at, u.last_seen_at, ${Accounts.PLAN} AS plan FROM users u JOIN subscriptions s ON s.user_id = u.id WHERE lower(u.email) LIKE ? ORDER BY u.created_at DESC LIMIT 25 OFFSET ?", like, page.coerceIn(0, 100_000) * 25))
        }
    }

    suspend fun patch(actor: UUID, id: UUID, p: UserPatch) {
        if (id == actor && (p.role != null || p.disabled == true)) invalid("Vous ne pouvez pas retirer vos propres droits.", "You cannot remove your own rights.")
        db.tx {
            one("SELECT id FROM users WHERE id = ? FOR UPDATE", id) { } ?: notFound()
            p.role?.let { if (it !in setOf("learner", "support", "editor", "admin")) invalid("Rôle inconnu.", "Unknown role."); exec("UPDATE users SET role = ? WHERE id = ?", it, id); audit(actor, "role:$it", id.toString()) }
            p.plan?.let { if (it !in setOf("free", "premium")) invalid("Formule inconnue.", "Unknown plan."); exec("UPDATE subscriptions SET plan = ?, source = 'admin', expires_at = NULL, updated_at = now() WHERE user_id = ?", it, id); audit(actor, "plan:$it", id.toString()) }
            p.disabled?.let { exec("UPDATE users SET disabled = ? WHERE id = ?", it, id); if (it) exec("DELETE FROM refresh_tokens WHERE user_id = ?", id); audit(actor, "disabled:$it", id.toString()) }
        }
    }

    suspend fun lessons() = db.tx { rows("SELECT l.id, c.level, m.position, l.title, l.title_fr, l.published, l.updated_at FROM lessons l JOIN course_modules m ON m.id = l.id JOIN courses c ON c.id = m.course_id ORDER BY c.level, m.position") }
    suspend fun lesson(id: String): LessonSave = db.tx { one("SELECT c.data, l.published FROM lessons l JOIN lesson_content c ON c.lesson_id = l.id WHERE l.id = ?", id) { LessonSave(json.decodeFromString(it.getString(1)), it.getBoolean(2)) } } ?: notFound()
    suspend fun save(actor: UUID, id: String, s: LessonSave) { if (s.lesson.id != id) invalid("Identifiant différent.", "Different identifier."); db.tx { with(content) { saveLesson(s.lesson, s.published) }; audit(actor, "lesson", id) } }
    suspend fun words(q: String) = db.tx { JsonArray(query("SELECT data FROM vocabulary WHERE word ILIKE ? ORDER BY word LIMIT 50", "%" + q.trim().replace("%", "").replace("_", "") + "%") { Json.parseToJsonElement(it.getString(1)) }) }
    suspend fun save(actor: UUID, id: String, w: VocabularyItem) { if (w.id != id) invalid("Identifiant différent.", "Different identifier."); db.tx { with(content) { saveWord(w) }; audit(actor, "vocabulary", id) } }
    suspend fun certificates() = db.tx { rows("SELECT number, holder, title, level, issued_at, revoked_at FROM certificates ORDER BY issued_at DESC LIMIT 100") }
    suspend fun revoke(actor: UUID, number: String) { db.tx { if (exec("UPDATE certificates SET revoked_at = ? WHERE number = ? AND revoked_at IS NULL", Instant.now(), number) == 0) notFound(); audit(actor, "revoke", number) } }
    suspend fun audit() = db.tx { rows("SELECT a.action, a.target, a.at, u.email AS actor FROM audit_log a LEFT JOIN users u ON u.id = a.actor ORDER BY a.id DESC LIMIT 100") }
    suspend fun promote(email: String): Boolean = db.tx { (exec("UPDATE users SET role = 'admin' WHERE lower(email) = ?", email.trim().lowercase()) == 1).also { if (it) exec("INSERT INTO audit_log(action, target) VALUES ('bootstrap-admin', 'console')") } }
}
