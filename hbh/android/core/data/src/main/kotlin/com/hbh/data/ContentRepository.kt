package com.hbh.data

import android.content.Context
import com.hbh.domain.*
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import javax.inject.Inject
import javax.inject.Singleton

/** Contenu pédagogique livré avec l'application : il reste disponible sans connexion. */
@Singleton
class ContentRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private inline fun <reified T> load(name: String): Lazy<Deferred<List<T>>> = lazy {
        scope.async { context.assets.open("content/$name.json").use { @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class) json.decodeFromStream<List<T>>(it) } }
    }

    private val lessonsD = lazy { scope.async { merge(load<Lesson>("lessons").value.await(), updates?.lessons.orEmpty()) { it.id } } }
    private val vocabularyD = lazy { scope.async { merge(load<VocabularyItem>("vocabulary").value.await(), updates?.vocabulary.orEmpty()) { it.id } } }
    private val placementD = load<PlacementItem>("placement")
    private val listeningD = load<ListeningUnit>("listening")
    private val readingD = load<ReadingUnit>("reading")
    private val grammarD = load<GrammarTopic>("grammar")
    private val scenariosD = load<Scenario>("scenarios")
    private val interviewsD = load<InterviewQuestion>("interviews")
    private val templatesD = load<DocumentTemplate>("templates")

    suspend fun lessons() = lessonsD.value.await()
    suspend fun vocabulary() = vocabularyD.value.await()

    private val file = java.io.File(context.filesDir, "content-updates.json")
    private val updates: Api.ContentUpdate? by lazy { runCatching { json.decodeFromString<Api.ContentUpdate>(file.readText()) }.getOrNull() }

    /** Enregistre les corrections de la rédaction. Elles s'appliquent au prochain démarrage, jamais au milieu d'une séance. */
    fun store(u: Api.ContentUpdate) {
        if (u.lessons.isEmpty() && u.vocabulary.isEmpty()) return
        val old = runCatching { json.decodeFromString<Api.ContentUpdate>(file.readText()) }.getOrNull()
        val merged = Api.ContentUpdate(u.revision, merge(old?.lessons.orEmpty(), u.lessons) { it.id }, merge(old?.vocabulary.orEmpty(), u.vocabulary) { it.id })
        val tmp = java.io.File(file.path + ".tmp").apply { writeText(json.encodeToString(merged)) }
        if (!tmp.renameTo(file)) tmp.delete()
    }

    private fun <T> merge(base: List<T>, changes: List<T>, id: (T) -> String): List<T> {
        val m = changes.associateBy(id)
        val known = base.map(id).toSet()
        return base.map { m[id(it)] ?: it } + changes.filter { id(it) !in known }
    }
    suspend fun placement() = placementD.value.await()
    suspend fun listening() = listeningD.value.await()
    suspend fun reading() = readingD.value.await()
    suspend fun grammar() = grammarD.value.await()
    suspend fun scenarios() = scenariosD.value.await()
    suspend fun interviews() = interviewsD.value.await()
    suspend fun templates() = templatesD.value.await()
}
