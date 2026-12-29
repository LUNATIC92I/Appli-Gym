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

    private val lessonsD = load<Lesson>("lessons")
    private val vocabularyD = load<VocabularyItem>("vocabulary")
    private val placementD = load<PlacementItem>("placement")
    private val listeningD = load<ListeningUnit>("listening")
    private val readingD = load<ReadingUnit>("reading")
    private val grammarD = load<GrammarTopic>("grammar")
    private val scenariosD = load<Scenario>("scenarios")
    private val interviewsD = load<InterviewQuestion>("interviews")
    private val templatesD = load<DocumentTemplate>("templates")

    suspend fun lessons() = lessonsD.value.await()
    suspend fun vocabulary() = vocabularyD.value.await()
    suspend fun placement() = placementD.value.await()
    suspend fun listening() = listeningD.value.await()
    suspend fun reading() = readingD.value.await()
    suspend fun grammar() = grammarD.value.await()
    suspend fun scenarios() = scenariosD.value.await()
    suspend fun interviews() = interviewsD.value.await()
    suspend fun templates() = templatesD.value.await()
}
