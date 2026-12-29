package com.hbh.server

import com.hbh.domain.*
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import org.slf4j.LoggerFactory
import java.time.Clock
import java.time.ZoneOffset
import java.util.UUID

/** Contrat neutre : changer de fournisseur revient à écrire une autre implémentation. */
interface LanguageModel {
    /** Renvoie du texte, ou du JSON conforme à [schema] s'il est fourni. Lève [ModelFailure] si aucune réponse exploitable n'est obtenue. */
    suspend fun complete(system: String, messages: List<Api.ChatMessage>, schema: JsonObject? = null): String
}

class ModelFailure(val kind: String) : RuntimeException(kind)

/** Contrat d'un service d'évaluation de la prononciation. Aucun n'est branché : l'application l'annonce comme non mesurée. */
interface PronunciationAssessor { val name: String; suspend fun assess(audio: ByteArray, mime: String, text: String, accent: String): Assessment; data class Assessment(val accuracy: Int, val weakWords: List<String>) }

class Tutor(private val db: Db, private val model: LanguageModel?, private val pronunciation: PronunciationAssessor?, private val content: Content, private val c: Config, private val clock: Clock) {
    private val log = LoggerFactory.getLogger("hbh.ai")
    private val today get() = clock.instant().atZone(ZoneOffset.UTC).toLocalDate()

    suspend fun status(user: UUID): Api.AiStatus {
        val plan = plan(user)
        val used = db.tx { one("SELECT calls FROM ai_usage WHERE user_id = ? AND day = ?", user, today) { it.getInt(1) } } ?: 0
        return Api.AiStatus(model != null, pronunciation != null, (limit(plan) - used).coerceAtLeast(0), plan)
    }

    private suspend fun plan(user: UUID) = db.tx { one("SELECT ${Accounts.PLAN} FROM subscriptions s WHERE s.user_id = ?", user) { it.getString(1) } } ?: unauthorized()
    private fun limit(plan: String) = if (plan == "premium") c.premiumDaily else c.freeDaily

    /** Réserve l'appel avant de le faire, pour que des demandes simultanées ne dépassent pas la limite, et le rend en cas d'échec. */
    private suspend fun ask(user: UUID, system: String, messages: List<Api.ChatMessage>, schema: JsonObject? = null): String {
        val m = model ?: unavailable()
        val max = limit(plan(user))
        val day = today
        val taken = db.tx { exec("INSERT INTO ai_usage VALUES (?, ?, 1) ON CONFLICT (user_id, day) DO UPDATE SET calls = ai_usage.calls + 1 WHERE ai_usage.calls < ?", user, day, max) }
        if (taken == 0 || max == 0) throw Fail(HttpStatusCode.TooManyRequests, "limit", "Vous avez utilisé vos $max échanges du jour.", "You have used your $max exchanges for today.")
        try { return m.complete(system, messages, schema) } catch (e: Exception) {
            db.tx { exec("UPDATE ai_usage SET calls = calls - 1 WHERE user_id = ? AND day = ?", user, day) }
            if (e !is ModelFailure) throw e
            // Le contenu échangé n'est jamais écrit dans les journaux.
            log.warn("Réponse inexploitable du modèle : {}", e.kind)
            if (e.kind == "refusal") invalid("L'assistant ne peut pas répondre à cette demande. Reformulez-la.", "The assistant cannot answer this request. Please rephrase it.")
            unavailable()
        }
    }

    private fun check(messages: List<Api.ChatMessage>) {
        if (messages.isEmpty() || messages.size > 80 || messages.any { it.text.isBlank() || it.text.length > 6000 } || messages.sumOf { it.text.length } > 60_000) invalid("Conversation trop longue ou vide.", "Conversation too long or empty.")
    }

    suspend fun tutor(user: UUID, r: Api.TutorRequest): Api.Reply {
        check(r.messages)
        if (!r.messages.last().fromLearner) invalid("Écrivez d'abord un message.", "Write a message first.")
        return Api.Reply(ask(user, Prompts.tutor(r), r.messages))
    }

    suspend fun reply(user: UUID, r: Api.ReplyRequest): Api.Reply {
        check(r.messages)
        if (!r.messages.last().fromLearner) invalid("Écrivez d'abord un message.", "Write a message first.")
        return Api.Reply(ask(user, Prompts.scenario(content.scenarios[r.scenarioId] ?: notFound(), r), r.messages))
    }

    suspend fun evaluate(user: UUID, r: Api.ReplyRequest): Api.Evaluation {
        check(r.messages)
        val mine = r.messages.count { it.fromLearner }
        if (mine < 3) invalid("Échangez au moins trois messages avant l'évaluation.", "Exchange at least three messages before the evaluation.")
        val s = content.scenarios[r.scenarioId] ?: notFound()
        val transcript = r.messages.joinToString("\n") { (if (it.fromLearner) "LEARNER: " else "PARTNER: ") + it.text }
        val e = decode<Api.Evaluation>(ask(user, Prompts.evaluation(s, r.level), listOf(Api.ChatMessage(true, "<transcript>\n$transcript\n</transcript>")), Prompts.evaluationSchema))
            .let { it.copy(fluency = score(it.fluency), coherence = score(it.coherence), vocabulary = score(it.vocabulary), grammar = score(it.grammar)) }
        val id = UUID.randomUUID()
        db.tx {
            exec("INSERT INTO conversation_sessions(id, user_id, scenario_id, category, learner_messages) VALUES (?, ?, ?, ?, ?)", id, user, s.id, s.category, mine)
            exec("INSERT INTO conversation_evaluations VALUES (?, ?, ?, ?, ?)", id, e.fluency, e.coherence, e.vocabulary, e.grammar)
        }
        return e
    }

    suspend fun writing(user: UUID, r: Api.WritingRequest): Api.WritingFeedback {
        if (r.text.length !in 5..6000 || r.documentType.length > 80 || r.tone !in TONES) invalid("Le texte doit contenir de 5 à 6000 caractères.", "The text must contain 5 to 6000 characters.")
        val f = decode<Api.WritingFeedback>(ask(user, Prompts.writing(r), listOf(Api.ChatMessage(true, "<text>\n${r.text}\n</text>")), Prompts.writingSchema))
            .let { it.copy(grammar = score(it.grammar), vocabulary = score(it.vocabulary), structure = score(it.structure), clarity = score(it.clarity), tone = score(it.tone)) }
        val id = UUID.randomUUID()
        db.tx {
            exec("INSERT INTO writing_submissions(id, user_id, document_type, tone, characters) VALUES (?, ?, ?, ?, ?)", id, user, r.documentType, r.tone, r.text.length)
            batch("INSERT INTO writing_corrections VALUES (?, ?, ?)", f.corrections.groupingBy { it.category.take(40) }.eachCount().map { (k, v) -> arrayOf(id, k, v) })
        }
        return f
    }

    private fun score(v: Int) = v.coerceIn(0, 100)
    private inline fun <reified T> decode(s: String): T = try { json.decodeFromString(s) } catch (_: SerializationException) { log.warn("JSON non conforme"); unavailable() }
    private companion object { val TONES = setOf("Formal", "Neutral", "Diplomatic", "Executive", "Technical", "Concise") }
}
