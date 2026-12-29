package com.hbh.server

import com.hbh.domain.*
import kotlinx.serialization.json.*
import java.sql.Connection
import java.sql.ResultSet
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID

class Learning(private val db: Db, private val content: Content, private val clock: Clock) {
    private fun event(r: ResultSet) = LearningEvent(
        r.getString("id"), EventType.valueOf(r.getString("type")), r.getString("ref"), r.getString("skill")?.let(Skill::valueOf),
        r.getDouble("score").takeUnless { r.wasNull() }, r.getLong("duration_ms"), r.getLong("at_ms"), r.getString("topic"),
    )

    private fun card(r: ResultSet) = Api.Card(r.getString("word_id"), r.getDouble("ease"), r.getInt("interval_days"), r.getInt("repetitions"), r.getInt("lapses"), r.getLong("due_ms"), r.getLong("updated_ms"))

    suspend fun sync(user: UUID, r: Api.SyncRequest): Api.SyncResponse {
        val now = clock.millis()
        if (r.events.size > MAX_IN || r.cards.size > MAX_IN) invalid("Trop d'éléments dans un seul envoi.", "Too many items in one request.")
        r.events.forEach { e -> if (e.id.length !in 1..40 || e.ref.length > 80 || (e.topic?.length ?: 0) > 80 || (e.score != null && e.score !in 0.0..1.0) || e.durationMs < 0) invalid("Événement non valide.", "Invalid event.") }
        r.cards.forEach { c -> if (c.wordId.length !in 1..80 || c.ease !in 1.0..5.0 || c.intervalDays !in 0..36_500 || c.repetitions < 0 || c.lapses < 0) invalid("Carte non valide.", "Invalid card.") }
        return db.tx {
            // Une seule synchronisation à la fois par compte : l'ordre des numéros suit l'ordre des validations.
            one("SELECT id FROM users WHERE id = ? FOR UPDATE", user) { } ?: unauthorized()
            batch(
                "INSERT INTO learning_events(user_id, id, seq, type, ref, skill, score, duration_ms, at_ms, topic) VALUES (?, ?, nextval('sync_seq'), ?, ?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING",
                r.events.map { arrayOf(user, it.id, it.type.name, it.ref, it.skill?.name, it.score, it.durationMs.coerceAtMost(MAX_DURATION), it.at.coerceIn(0, now), it.topic) },
            )
            batch(
                """INSERT INTO vocabulary_reviews VALUES (?, ?, nextval('sync_seq'), ?, ?, ?, ?, ?, ?) ON CONFLICT (user_id, word_id) DO UPDATE SET seq = excluded.seq, ease = excluded.ease,
                   interval_days = excluded.interval_days, repetitions = excluded.repetitions, lapses = excluded.lapses, due_ms = excluded.due_ms, updated_ms = excluded.updated_ms WHERE vocabulary_reviews.updated_ms < excluded.updated_ms""",
                r.cards.map { arrayOf(user, it.wordId, it.ease, it.intervalDays, it.repetitions, it.lapses, it.dueAt, it.updatedAt.coerceIn(0, now)) },
            )
            r.profile?.let { profile(user, it.copy(updatedAt = it.updatedAt.coerceIn(0, now))) }
            if (r.events.isNotEmpty()) derive(user)
            page(user, r.cursor)
        }
    }

    private fun Connection.page(user: UUID, cursor: Long): Api.SyncResponse {
        val events = query("SELECT * FROM learning_events WHERE user_id = ? AND seq > ? ORDER BY seq LIMIT $PAGE", user, cursor) { it.getLong("seq") to event(it) }
        val cards = query("SELECT * FROM vocabulary_reviews WHERE user_id = ? AND seq > ? ORDER BY seq LIMIT $PAGE", user, cursor) { it.getLong("seq") to card(it) }
        // Si une des listes est pleine, le curseur s'arrête à sa dernière ligne : rien n'est sauté dans l'autre.
        val stops = listOfNotNull(events.takeIf { it.size == PAGE }?.last()?.first, cards.takeIf { it.size == PAGE }?.last()?.first)
        val end = stops.minOrNull() ?: maxOf(cursor, events.lastOrNull()?.first ?: 0, cards.lastOrNull()?.first ?: 0)
        val p = one("SELECT data FROM user_profiles WHERE user_id = ?", user) { json.decodeFromString<LearnerProfile>(it.getString(1)) }
        return Api.SyncResponse(end, events.filter { it.first <= end }.map { it.second }, cards.filter { it.first <= end }.map { it.second }, p, stops.isNotEmpty())
    }

    private fun Connection.profile(user: UUID, p: LearnerProfile) {
        val data = json.encodeToString(p)
        if (data.length > 20_000) invalid("Profil trop volumineux.", "Profile too large.")
        val n = exec("INSERT INTO user_profiles VALUES (?, ?::jsonb, ?, nextval('sync_seq')) ON CONFLICT (user_id) DO UPDATE SET data = excluded.data, updated_ms = excluded.updated_ms, seq = excluded.seq WHERE user_profiles.updated_ms < excluded.updated_ms", user, data, p.updatedAt)
        if (n == 0) return
        exec("DELETE FROM learning_objectives WHERE user_id = ?", user)
        batch("INSERT INTO learning_objectives VALUES (?, ?) ON CONFLICT DO NOTHING", p.objectives.take(20).map { arrayOf(user, it.take(120)) })
        p.placement?.let { exec("INSERT INTO user_assessments(user_id, level, report, taken_ms) VALUES (?, ?, ?::jsonb, ?) ON CONFLICT DO NOTHING", user, it.level.name, json.encodeToString(it), it.takenAt) }
    }

    fun Connection.events(user: UUID) = query("SELECT * FROM learning_events WHERE user_id = ? ORDER BY at_ms", user) { event(it) }
    fun Connection.cards(user: UUID) = query("SELECT * FROM vocabulary_reviews WHERE user_id = ?", user) { card(it) }
    fun retained(cards: List<Api.Card>) = cards.filter { CardState(it.wordId, it.ease, it.intervalDays, it.repetitions, it.lapses, it.dueAt, it.updatedAt).retained }

    private fun Connection.derive(user: UUID) {
        val events = events(user)
        batch(
            "INSERT INTO learning_progress VALUES (?, ?, ?, ?) ON CONFLICT (user_id, lesson_id) DO UPDATE SET best_score = excluded.best_score, attempts = excluded.attempts",
            events.filter { it.type == EventType.LESSON && it.score != null && it.ref.length <= 40 }.groupBy { it.ref }.map { (k, v) -> arrayOf(user, k, v.maxOf { it.score!! }, v.size) },
        )
        val streak = Analytics.streak(events, clock.instant().atZone(ZoneOffset.UTC).toLocalDate(), ZoneOffset.UTC)
        batch("INSERT INTO achievements(user_id, badge) VALUES (?, ?) ON CONFLICT DO NOTHING", Achievements.earned(events, retained(cards(user)).size, streak, content.lessons).map { arrayOf(user, it.name) })
    }

    /** Droit d'accès : tout ce que le serveur conserve sur la personne, dans un format lisible par une machine. */
    suspend fun export(user: UUID): JsonObject = db.tx {
        fun rows(sql: String): JsonArray = JsonArray(query("SELECT to_jsonb(x) FROM ($sql) x", user) { Json.parseToJsonElement(it.getString(1)) })
        buildJsonObject {
            put("account", rows("SELECT id, email, role, created_at, last_seen_at FROM users WHERE id = ?"))
            put("subscription", rows("SELECT plan, source, expires_at FROM subscriptions WHERE user_id = ?"))
            put("profile", rows("SELECT data FROM user_profiles WHERE user_id = ?"))
            put("assessments", rows("SELECT level, report, taken_ms FROM user_assessments WHERE user_id = ?"))
            put("events", rows("SELECT id, type, ref, skill, score, duration_ms, at_ms, topic FROM learning_events WHERE user_id = ?"))
            put("cards", rows("SELECT word_id, ease, interval_days, repetitions, lapses, due_ms, updated_ms FROM vocabulary_reviews WHERE user_id = ?"))
            put("achievements", rows("SELECT badge, earned_at FROM achievements WHERE user_id = ?"))
            put("conversations", rows("SELECT s.scenario_id, s.learner_messages, s.created_at, e.fluency, e.coherence, e.vocabulary, e.grammar FROM conversation_sessions s LEFT JOIN conversation_evaluations e ON e.session_id = s.id WHERE s.user_id = ?"))
            put("writings", rows("SELECT document_type, tone, characters, created_at FROM writing_submissions WHERE user_id = ?"))
            put("certificates", rows("SELECT number, path, title, level, holder, issued_at, revoked_at FROM certificates WHERE user_id = ?"))
            put("aiUsage", rows("SELECT day, calls FROM ai_usage WHERE user_id = ?"))
        }
    }

    private companion object { const val PAGE = 500; const val MAX_IN = 500; const val MAX_DURATION = 4 * 3_600_000L }
}
