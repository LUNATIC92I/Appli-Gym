package com.hbh.server

import com.hbh.domain.*
import kotlinx.serialization.json.Json
import java.sql.Connection

val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }

/** Contenu livré avec le serveur, chargé en base au premier démarrage puis modifiable depuis l'administration. */
class Content(private val db: Db) {
    private inline fun <reified T> read(name: String): List<T> = json.decodeFromString(Content::class.java.getResource("/content/$name.json")!!.readText())
    val lessons: List<Lesson> = read("lessons")
    val vocabulary: List<VocabularyItem> = read("vocabulary")
    val scenarios: Map<String, Scenario> = read<Scenario>("scenarios").associateBy { it.id }

    fun seed() = db.blockingTx {
        // Verrou : deux instances démarrées ensemble ne chargent pas le contenu en double.
        query("SELECT pg_advisory_xact_lock(8421)") { }
        if (one("SELECT count(*) FROM lessons") { it.getInt(1) }!! > 0) return@blockingTx
        batch("INSERT INTO courses VALUES (?, ?, ?)", Cefr.entries.map { arrayOf(it.name.lowercase(), it.name, "English ${it.name}") })
        batch("INSERT INTO course_modules VALUES (?, ?, ?)", lessons.map { arrayOf(it.id, it.level.name.lowercase(), it.order) })
        batch("INSERT INTO lessons(id, title, title_fr) VALUES (?, ?, ?)", lessons.map { arrayOf(it.id, it.title, it.titleFr) })
        batch("INSERT INTO lesson_content VALUES (?, ?::jsonb)", lessons.map { arrayOf(it.id, json.encodeToString(it)) })
        lessons.forEach { exercises(it) }
        batch("INSERT INTO vocabulary(id, word, domain, level, data) VALUES (?, ?, ?, ?, ?::jsonb)", vocabulary.map { arrayOf(it.id, it.word, it.domain, it.level.name, json.encodeToString(it)) })
        batch("INSERT INTO grammar_topics VALUES (?, ?, ?::jsonb)", read<GrammarTopic>("grammar").map { arrayOf(it.title, it.level.name, json.encodeToString(it)) })
        batch("INSERT INTO listening_materials VALUES (?, ?, ?::jsonb)", read<ListeningUnit>("listening").map { arrayOf(it.id, it.level.name, json.encodeToString(it)) })
    }

    private fun Connection.exercises(l: Lesson) {
        exec("DELETE FROM exercises WHERE lesson_id = ?", l.id)
        batch("INSERT INTO exercises VALUES (?, ?, ?, ?)", l.exercises.map { arrayOf(it.id, l.id, it.kind.name, it.skill.name) })
        batch("INSERT INTO exercise_questions VALUES (?, ?, ?)", l.exercises.map { arrayOf(it.id, it.prompt, it.explanation) })
        batch("INSERT INTO exercise_answers VALUES (?, ?, ?)", l.exercises.flatMap { x -> x.answers.mapIndexed { i, a -> arrayOf(x.id, i, a) } })
    }

    suspend fun since(revision: Long): Api.ContentUpdate = db.tx {
        val max = one("SELECT greatest((SELECT max(revision) FROM lessons), (SELECT max(revision) FROM vocabulary), 0)") { it.getLong(1) }!!
        Api.ContentUpdate(
            max, query("SELECT c.data FROM lessons l JOIN lesson_content c ON c.lesson_id = l.id WHERE l.revision > ? AND l.published", revision) { json.decodeFromString<Lesson>(it.getString(1)) },
            query("SELECT data FROM vocabulary WHERE revision > ?", revision) { json.decodeFromString<VocabularyItem>(it.getString(1)) },
        )
    }

    /** Une leçon modifiée doit rester utilisable : mêmes identifiants, une réponse exacte présente dans les choix. */
    fun Connection.saveLesson(l: Lesson, published: Boolean) {
        val old = one("SELECT data FROM lesson_content WHERE lesson_id = ? FOR UPDATE", l.id) { json.decodeFromString<Lesson>(it.getString(1)) } ?: notFound()
        if (l.level != old.level || l.order != old.order) invalid("Le niveau et l'ordre d'une leçon ne changent pas.", "The level and order of a lesson cannot change.")
        if (l.title.isBlank() || l.explanationEn.isBlank() || l.explanationFr.isBlank() || l.exercises.isEmpty()) invalid("Titre, explications et exercices sont obligatoires.", "Title, explanations and exercises are required.")
        if (l.exercises.map { it.id }.toSet().size != l.exercises.size) invalid("Deux exercices portent le même identifiant.", "Two exercises share the same identifier.")
        l.exercises.forEach { x -> if (x.answers.isEmpty() || (x.options.isNotEmpty() && x.answers.first() !in x.options)) invalid("Exercice ${x.id} : la bonne réponse doit figurer dans les choix.", "Exercise ${x.id}: the right answer must be among the options.") }
        val rev = one("SELECT nextval('sync_seq')") { it.getLong(1) }
        exec("UPDATE lessons SET title = ?, title_fr = ?, published = ?, revision = ?, updated_at = now() WHERE id = ?", l.title, l.titleFr, published, rev, l.id)
        exec("UPDATE lesson_content SET data = ?::jsonb WHERE lesson_id = ?", json.encodeToString(l), l.id)
        exercises(l)
    }

    fun Connection.saveWord(w: VocabularyItem) {
        if (w.word.isBlank() || w.fr.isBlank()) invalid("Le mot et sa traduction sont obligatoires.", "The word and its translation are required.")
        val rev = one("SELECT nextval('sync_seq')") { it.getLong(1) }
        if (exec("UPDATE vocabulary SET word = ?, domain = ?, level = ?, data = ?::jsonb, revision = ? WHERE id = ?", w.word, w.domain, w.level.name, json.encodeToString(w), rev, w.id) == 0) notFound()
    }
}
