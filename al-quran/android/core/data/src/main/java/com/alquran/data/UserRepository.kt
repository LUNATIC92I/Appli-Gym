package com.alquran.data

import androidx.room.withTransaction
import com.alquran.data.user.AyahRead
import com.alquran.data.user.Bookmark
import com.alquran.data.user.DhikrProgress
import com.alquran.data.user.Favorite
import com.alquran.data.user.GuideProgress
import com.alquran.data.user.GuideResult
import com.alquran.data.user.LessonDone
import com.alquran.data.user.Memo
import com.alquran.data.user.QuizResult
import com.alquran.data.user.Reading
import com.alquran.data.user.TasbihSession
import com.alquran.data.user.UserDatabase
import com.alquran.data.user.VocabState
import com.alquran.data.user.ZakatRecord
import com.alquran.domain.GuideRules
import com.alquran.domain.Recall
import com.alquran.domain.ReviewState
import com.alquran.domain.Spacing
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Clock
import java.time.LocalDate

@Serializable
data class Backup(
    val format: Int = 1, val app: String = "AL-QURAN", val settings: Settings, val bookmarks: List<Bookmark>, val favorites: List<Favorite>, val readings: List<Reading>, val ayahRead: List<AyahRead>,
    val tasbih: List<TasbihSession>, val dhikrProgress: List<DhikrProgress>, val memos: List<Memo>, val vocab: List<VocabState>, val quiz: List<QuizResult>, val lessons: List<LessonDone>,
    // Absents des sauvegardes de la version 1.0 : une liste vide permet de les relire.
    val guideProgress: List<GuideProgress> = emptyList(), val guideResults: List<GuideResult> = emptyList(), val zakat: List<ZakatRecord> = emptyList(),
)

/** Données personnelles : elles restent sur l'appareil. */
class UserRepository(private val db: UserDatabase, private val settings: SettingsRepository, private val clock: Clock) {
    val dao = db.dao()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun today(): Long = LocalDate.now(clock).toEpochDay()
    fun now(): Long = clock.millis()

    suspend fun toggleFavorite(type: String, ref: String): Boolean =
        if (dao.isFavorite(type, ref) > 0) { dao.removeFavorite(type, ref); false } else { dao.put(Favorite(type, ref, now())); true }
    suspend fun bookmark(ayah: Int, note: String = "") = dao.put(Bookmark(ayah, note, now()))

    /** Enregistre une lecture. Une même sourate reprise en moins de 30 minutes prolonge la séance en cours. */
    suspend fun recordReading(surah: Int, ayahs: Collection<Int>) {
        if (ayahs.isEmpty()) return
        val from = ayahs.min(); val to = ayahs.max(); val last = dao.lastReading()
        if (last != null && last.surah == surah && now() - last.at < 30 * 60_000) dao.extend(last.id, minOf(last.fromAyah, from), maxOf(last.toAyah, to), now())
        else dao.add(Reading(surah = surah, fromAyah = from, toAyah = to, at = now()))
        dao.read(ayahs.map { AyahRead(today(), it) })
        settings.update { it.copy(lastAyah = to) }
    }

    suspend fun saveTasbih(label: String, dhikr: Int, goal: Int, count: Int) { if (count > 0) dao.add(TasbihSession(label = label, dhikr = dhikr, goal = goal, count = count, day = today(), at = now())) }
    suspend fun saveProgress(category: String, dhikr: Int, count: Int, goal: Int) = dao.put(DhikrProgress(today(), category, dhikr, count, goal))

    suspend fun memorize(ayahs: List<Int>) = dao.addMemo(ayahs.map { Spacing.start(today()).let { s -> Memo(it, s.step, s.ease, s.intervalDays, s.dueDay, 0, 0, today()) } })
    suspend fun review(m: Memo, r: Recall) {
        val n = Spacing.next(ReviewState(m.step, m.ease, m.intervalDays, m.dueDay), r, today())
        dao.put(m.copy(step = n.step, ease = n.ease, intervalDays = n.intervalDays, dueDay = n.dueDay, reviews = m.reviews + 1, lapses = m.lapses + if (r == Recall.FORGOT) 1 else 0))
    }
    suspend fun reviewVocab(id: Int, s: VocabState?, r: Recall) {
        val n = Spacing.next(s?.let { ReviewState(it.step, it.ease, it.intervalDays, it.dueDay) } ?: Spacing.start(today()), r, today())
        dao.put(VocabState(id, n.step, n.ease, n.intervalDays, n.dueDay))
    }
    suspend fun saveQuiz(kind: String, correct: Int, total: Int) { dao.add(QuizResult(kind = kind, correct = correct, total = total, day = today(), at = now())) }
    suspend fun lessonDone(id: String) = dao.put(LessonDone(id, now()))

    suspend fun checkGuide(step: String, item: Int, done: Boolean) = if (done) dao.putGuide(listOf(GuideProgress(step, item, now()))) else { dao.removeGuide(step, item) }
    /** Valide l'étape et toutes ses actions. */
    suspend fun validateGuide(step: String, actions: Int) = dao.putGuide(((0 until actions) + GuideRules.STEP).map { GuideProgress(step, it, now()) })
    suspend fun saveGuideResult(kind: String, module: String, step: String, correct: Int, total: Int) { dao.add(GuideResult(kind = kind, module = module, step = step, correct = correct, total = total, at = now())) }
    suspend fun saveZakat(kind: String, status: String, currency: String, base: String, nisab: String, due: String, detail: String): Long = dao.add(ZakatRecord(kind = kind, status = status, currency = currency, base = base, nisab = nisab, due = due, detail = detail, at = now()))

    suspend fun export(): String = json.encodeToString(Backup.serializer(), Backup(settings = settings.get(), bookmarks = dao.allBookmarks(), favorites = dao.allFavorites(), readings = dao.allReadings(), ayahRead = dao.allRead(),
        tasbih = dao.allTasbih(), dhikrProgress = dao.allProgress(), memos = dao.allMemos(), vocab = dao.allVocab(), quiz = dao.allQuiz(), lessons = dao.allLessons(),
        guideProgress = dao.allGuideProgress(), guideResults = dao.allGuideResults(), zakat = dao.allZakat()))

    /** Remplace les données actuelles par celles du fichier. Le fichier est entièrement validé avant toute écriture. */
    suspend fun import(text: String) {
        val b = json.decodeFromString(Backup.serializer(), text)
        require(b.app == "AL-QURAN" && b.format == 1) { "Fichier non reconnu" }
        val valid = 1..6236
        require(b.bookmarks.all { it.ayah in valid } && b.memos.all { it.ayah in valid } && b.ayahRead.all { it.ayah in valid } && b.readings.all { it.surah in 1..114 && it.fromAyah in valid && it.toAyah in valid }) { "Références invalides" }
        db.withTransaction {
            db.clearPersonal()
            dao.putBookmarks(b.bookmarks); dao.putFavorites(b.favorites); dao.putReadings(b.readings); b.ayahRead.chunked(500).forEach { dao.read(it) }
            dao.putTasbih(b.tasbih); dao.putProgress(b.dhikrProgress); dao.putMemos(b.memos); dao.putVocab(b.vocab); dao.putQuiz(b.quiz); dao.putLessons(b.lessons)
            dao.putGuide(b.guideProgress); dao.putGuideResults(b.guideResults); dao.putZakat(b.zakat)
        }
        settings.update { b.settings.copy(onboarded = true) }
    }
    suspend fun eraseAll() { db.withTransaction { db.clearPersonal() }; dao.clearTafsirCache(); settings.update { Settings(onboarded = true, language = it.language, theme = it.theme) } }
}
