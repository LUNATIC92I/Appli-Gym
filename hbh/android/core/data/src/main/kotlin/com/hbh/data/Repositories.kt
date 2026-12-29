package com.hbh.data

import com.hbh.domain.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LearningRepository @Inject constructor(private val dao: LearningDao, private val clock: Clock) {
    val events: Flow<List<LearningEvent>> = dao.events().map { l -> l.map { it.toDomain() } }.distinctUntilChanged()
    val cards: Flow<Map<String, CardState>> = dao.cards().map { l -> l.associate { it.wordId to it.toDomain() } }
    val saved: Flow<List<SavedWordRow>> = dao.saved()

    suspend fun record(type: EventType, ref: String, skill: Skill? = null, score: Double? = null, durationMs: Long = 0, topic: String? = null) {
        // Une pause de plus de dix minutes sur un même exercice n'est pas du temps d'étude.
        val e = LearningEvent(UUID.randomUUID().toString(), type, ref, skill, score, durationMs.coerceIn(0, 10 * 60_000), clock.millis(), topic)
        dao.addEvents(listOf(e.toRow(false)))
    }

    suspend fun review(wordId: String, recall: Recall, durationMs: Long) {
        val card = dao.card(wordId)?.toDomain() ?: CardState(wordId)
        dao.putCards(listOf(SpacedRepetition.review(card, recall, clock.millis()).toRow(false)))
        record(EventType.REVIEW, wordId, Skill.VOCABULARY, if (recall == Recall.AGAIN) 0.0 else 1.0, durationMs)
    }

    suspend fun setSaved(wordId: String, collection: String, on: Boolean) =
        if (on) dao.save(SavedWordRow(wordId, collection, clock.millis())) else dao.unsave(wordId, collection)

    /** Cartes dues d'abord, puis nouveaux mots du niveau courant et inférieur, dans la limite quotidienne. */
    fun queue(words: List<VocabularyItem>, cards: Map<String, CardState>, events: List<LearningEvent>, level: Cefr, dailyNew: Int, startOfDay: Long): List<VocabularyItem> {
        val now = clock.millis()
        val due = words.filter { w -> cards[w.id]?.let { it.dueAt <= now } == true }.sortedBy { cards.getValue(it.id).dueAt }
        val firstSeen = events.filter { it.type == EventType.REVIEW }.groupBy { it.ref }.mapValues { (_, l) -> l.minOf { it.at } }
        val newToday = firstSeen.count { it.value >= startOfDay }
        val fresh = words.filter { it.id !in cards && it.level <= level }.sortedWith(compareByDescending<VocabularyItem> { it.level }.thenBy { it.id.hashCode() })
        return due + fresh.take((dailyNew - newToday).coerceAtLeast(0))
    }
}

@Singleton
class AccountRepository @Inject constructor(private val api: HbhApi, private val prefs: PreferencesRepository, private val server: ServerConfig, private val db: HbhDatabase) {
    val session = prefs.session
    val configured get() = server.configured

    suspend fun register(name: String, email: String, password: String) = open { api.register(Api.Register(email.trim(), password, name.trim())) }
    suspend fun login(email: String, password: String) = open { api.login(Api.Login(email.trim(), password)) }
    suspend fun forgot(email: String) = guarded { api.forgot(Api.Forgot(email.trim())) }
    suspend fun reset(token: String, password: String) = guarded { api.reset(Api.Reset(token.trim(), password)) }

    suspend fun logout() {
        session.first()?.let { s -> guarded { api.logout(Api.Refresh(s.refreshToken)) } }
        prefs.saveSession(null)
    }

    suspend fun deleteAccount(password: String): Outcome<Unit> = guarded { api.deleteAccount(Api.DeleteAccount(password)) }.also { if (it is Outcome.Ok) eraseDevice() }

    suspend fun eraseDevice() { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { db.clearAllTables() }; prefs.clear() }

    private suspend fun open(block: suspend () -> Api.Session): Outcome<Unit> = guarded {
        val s = block()
        // Un autre compte sur le même appareil ne doit ni voir ni recevoir les données du précédent.
        val previous = prefs.lastUser()
        if (previous != null && previous != s.userId) eraseDevice()
        prefs.saveSession(s)
    }
    private suspend fun <T> guarded(block: suspend () -> T): Outcome<T> = if (!configured) Outcome.Failed(Reason.NOT_CONFIGURED) else call(block)
}

data class ServerConfig(val baseUrl: String) { val configured get() = baseUrl.isNotBlank() }

@Singleton
class SyncRepository @Inject constructor(
    private val api: HbhApi, private val dao: LearningDao, private val prefs: PreferencesRepository, private val server: ServerConfig, private val clock: Clock,
    private val content: ContentRepository,
) {
    private val lock = Mutex()

    /** Événements : union par identifiant. Cartes et profil : la version la plus récente l'emporte. */
    suspend fun sync(): Outcome<Unit> = lock.withLock {
        if (!server.configured) return Outcome.Failed(Reason.NOT_CONFIGURED)
        prefs.session.first() ?: return Outcome.Failed(Reason.SIGNED_OUT)
        while (true) {
            val events = dao.unsyncedEvents(BATCH)
            val cards = dao.unsyncedCards(BATCH)
            val profile = prefs.profile.first()
            val r = when (val o = call { api.sync(Api.SyncRequest(prefs.cursor(), events.map { it.toDomain() }, cards.map { it.toApi() }, profile.takeIf { it.updatedAt > 0 })) }) {
                is Outcome.Failed -> return o
                is Outcome.Ok -> o.value
            }
            dao.markEvents(events.map { it.id })
            cards.forEach { dao.markCard(it.wordId, it.updatedAt) }
            dao.addEvents(r.events.map { it.toRow(true) })
            r.cards.forEach { c ->
                val local = dao.card(c.wordId)
                val remote = c.toDomain()
                if (local == null || SpacedRepetition.merge(local.toDomain(), remote) === remote) dao.putCards(listOf(remote.toRow(true)))
            }
            r.profile?.takeIf { it.updatedAt > prefs.profile.first().updatedAt }?.let { prefs.saveProfile(it); if (it.placement != null) prefs.edit { s -> s.copy(onboarded = true) } }
            prefs.saveCursor(r.cursor)
            if (!r.more && events.size < BATCH && cards.size < BATCH) break
        }
        // Un échec ici n'annule pas la synchronisation de la progression.
        (call { api.content(prefs.contentRevision()) } as? Outcome.Ok)?.value?.let { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { content.store(it) }; prefs.saveContentRevision(it.revision) }
        prefs.edit { it.copy(lastSync = clock.millis()) }
        return Outcome.Ok(Unit)
    }

    private companion object { const val BATCH = 200 }
}

/** Accès aux fonctions d'IA, toujours par le serveur : aucune clé de fournisseur n'existe dans l'application. */
@Singleton
class AiRepository @Inject constructor(private val api: HbhApi, private val prefs: PreferencesRepository, private val server: ServerConfig) {
    suspend fun status() = guarded { api.aiStatus() }
    suspend fun tutor(r: Api.TutorRequest) = guarded { api.tutor(r) }
    suspend fun reply(r: Api.ReplyRequest) = guarded { api.reply(r) }
    suspend fun evaluate(r: Api.ReplyRequest) = guarded { api.evaluate(r) }
    suspend fun writing(r: Api.WritingRequest) = guarded { api.writing(r) }
    suspend fun requestCertificate(r: Api.CertificateRequest) = guarded { api.certificate(r) }
    suspend fun certificates() = guarded { api.certificates() }

    private suspend fun <T> guarded(block: suspend () -> T): Outcome<T> = when {
        !server.configured -> Outcome.Failed(Reason.NOT_CONFIGURED)
        prefs.session.first() == null -> Outcome.Failed(Reason.SIGNED_OUT)
        else -> call(block)
    }
}
