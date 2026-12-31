package com.alquran.data.user

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RawQuery
import androidx.room.RoomDatabase
import androidx.room.RoomRawQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Serializable @Entity(tableName = "bookmark") data class Bookmark(@PrimaryKey val ayah: Int, val note: String, val createdAt: Long)
/** type : surah, ayah, dhikr, topic. */
@Serializable @Entity(tableName = "favorite", primaryKeys = ["type", "ref"]) data class Favorite(val type: String, val ref: String, val createdAt: Long)
@Serializable @Entity(tableName = "reading", indices = [Index("at")]) data class Reading(@PrimaryKey(autoGenerate = true) val id: Long = 0, val surah: Int, val fromAyah: Int, val toAyah: Int, val at: Long)
/** Versets distincts lus par jour (epochDay). */
@Serializable @Entity(tableName = "ayah_read", primaryKeys = ["day", "ayah"]) data class AyahRead(val day: Long, val ayah: Int)
@Serializable @Entity(tableName = "tasbih", indices = [Index("at")]) data class TasbihSession(@PrimaryKey(autoGenerate = true) val id: Long = 0, val label: String, val dhikr: Int, val goal: Int, val count: Int, val day: Long, val at: Long)
@Serializable @Entity(tableName = "dhikr_progress", primaryKeys = ["day", "category", "dhikr"]) data class DhikrProgress(val day: Long, val category: String, val dhikr: Int, val count: Int, val goal: Int)
@Serializable @Entity(tableName = "memo", indices = [Index("dueDay")]) data class Memo(@PrimaryKey val ayah: Int, val step: Int, val ease: Double, val intervalDays: Int, val dueDay: Long, val reviews: Int, val lapses: Int, val addedDay: Long)
@Serializable @Entity(tableName = "vocab_state") data class VocabState(@PrimaryKey val vocab: Int, val step: Int, val ease: Double, val intervalDays: Int, val dueDay: Long)
@Serializable @Entity(tableName = "quiz_result", indices = [Index("at")]) data class QuizResult(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: String, val correct: Int, val total: Int, val day: Long, val at: Long)
@Serializable @Entity(tableName = "lesson_done") data class LessonDone(@PrimaryKey val lesson: String, val at: Long)
/** Cache des tafsirs téléchargés, vérifiés avant enregistrement. Reconstituable : absent de la sauvegarde. */
@Entity(tableName = "tafsir_cache", primaryKeys = ["source", "ayah"]) data class TafsirCache(val source: String, val ayah: Int, val text: String)

/** Guide pratique. [item] : rang de l'action cochée, ou -1 lorsque l'étape entière est validée. */
@Serializable @Entity(tableName = "guide_progress", primaryKeys = ["step", "item"]) data class GuideProgress(val step: String, val item: Int, val at: Long)
/** kind : lesson (étape), order (remise en ordre) ou exam (évaluation du module). */
@Serializable @Entity(tableName = "guide_result", indices = [Index("module")]) data class GuideResult(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: String, val module: String, val step: String, val correct: Int, val total: Int, val at: Long)
/** Calcul de zakat conservé. kind : mal ou fitr. Les montants gardent leur écriture décimale exacte. [detail] : saisies et règles, en JSON. */
@Serializable @Entity(tableName = "zakat_record", indices = [Index("at")]) data class ZakatRecord(@PrimaryKey(autoGenerate = true) val id: Long = 0, val kind: String, val status: String, val currency: String, val base: String, val nisab: String, val due: String, val detail: String, val at: Long)
/** Dernier prix connu du gramme de métal pur. Reconstituable : absent de la sauvegarde. */
@Entity(tableName = "metal_price", primaryKeys = ["metal", "currency"]) data class MetalPrice(val metal: String, val currency: String, val perGram: Double, val date: String, val fetchedAt: Long)

data class DayCount(val day: Long, val count: Int)
data class LabelTotal(val label: String, val total: Int, val sessions: Int)

@Dao
interface UserDao {
    @Query("SELECT * FROM bookmark ORDER BY createdAt DESC") fun bookmarks(): Flow<List<Bookmark>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(b: Bookmark)
    @Query("DELETE FROM bookmark WHERE ayah = :ayah") suspend fun removeBookmark(ayah: Int)
    @Query("SELECT * FROM favorite ORDER BY createdAt DESC") fun favorites(): Flow<List<Favorite>>
    @Query("SELECT COUNT(*) FROM favorite WHERE type = :type AND ref = :ref") suspend fun isFavorite(type: String, ref: String): Int
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(f: Favorite)
    @Query("DELETE FROM favorite WHERE type = :type AND ref = :ref") suspend fun removeFavorite(type: String, ref: String)

    @Insert suspend fun add(r: Reading): Long
    @Query("SELECT * FROM reading ORDER BY at DESC LIMIT :limit") fun readings(limit: Int): Flow<List<Reading>>
    @Query("SELECT * FROM reading ORDER BY at DESC LIMIT 1") suspend fun lastReading(): Reading?
    @Query("UPDATE reading SET toAyah = :to, fromAyah = :from, at = :at WHERE id = :id") suspend fun extend(id: Long, from: Int, to: Int, at: Long)
    @Query("DELETE FROM reading") suspend fun clearReadings()
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun read(rows: List<AyahRead>)
    @Query("SELECT COUNT(*) FROM ayah_read WHERE day = :day") fun readOn(day: Long): Flow<Int>
    @Query("SELECT day, COUNT(*) AS count FROM ayah_read WHERE day >= :since GROUP BY day ORDER BY day") fun readDays(since: Long): Flow<List<DayCount>>
    @Query("SELECT COUNT(DISTINCT ayah) FROM ayah_read") fun distinctRead(): Flow<Int>

    @Insert suspend fun add(s: TasbihSession): Long
    @Query("SELECT * FROM tasbih ORDER BY at DESC LIMIT :limit") fun tasbih(limit: Int): Flow<List<TasbihSession>>
    @Query("SELECT label, SUM(count) AS total, COUNT(*) AS sessions FROM tasbih GROUP BY label ORDER BY total DESC") fun tasbihTotals(): Flow<List<LabelTotal>>
    @Query("SELECT day, SUM(count) AS count FROM (SELECT day, count FROM tasbih UNION ALL SELECT day, count FROM dhikr_progress) WHERE day >= :since GROUP BY day ORDER BY day") fun dhikrDays(since: Long): Flow<List<DayCount>>
    @Query("DELETE FROM tasbih WHERE id = :id") suspend fun removeTasbih(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(p: DhikrProgress)
    @Query("SELECT * FROM dhikr_progress WHERE day = :day AND category = :category") fun progress(day: Long, category: String): Flow<List<DhikrProgress>>
    @Query("SELECT * FROM dhikr_progress WHERE day = :day") fun progressOn(day: Long): Flow<List<DhikrProgress>>
    @Query("DELETE FROM dhikr_progress WHERE day = :day AND category = :category") suspend fun resetProgress(day: Long, category: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addMemo(m: List<Memo>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(m: Memo)
    @Query("SELECT * FROM memo ORDER BY ayah") fun memos(): Flow<List<Memo>>
    @Query("SELECT * FROM memo WHERE dueDay <= :day ORDER BY dueDay, ayah") suspend fun due(day: Long): List<Memo>
    @Query("DELETE FROM memo WHERE ayah BETWEEN :from AND :to") suspend fun removeMemo(from: Int, to: Int)
    @Query("SELECT * FROM vocab_state") fun vocabStates(): Flow<List<VocabState>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(v: VocabState)
    @Insert suspend fun add(q: QuizResult): Long
    @Query("SELECT * FROM quiz_result ORDER BY at DESC LIMIT :limit") fun quizResults(limit: Int): Flow<List<QuizResult>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun put(l: LessonDone)
    @Query("SELECT * FROM lesson_done") fun lessonsDone(): Flow<List<LessonDone>>

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun cache(rows: List<TafsirCache>)
    @Query("SELECT * FROM tafsir_cache WHERE source = :source AND ayah = :ayah") suspend fun cached(source: String, ayah: Int): TafsirCache?
    @Query("SELECT COUNT(*) FROM tafsir_cache WHERE source = :source AND ayah BETWEEN :from AND :to") fun cachedCount(source: String, from: Int, to: Int): Flow<Int>
    @Query("SELECT COUNT(*) FROM tafsir_cache") fun cacheSize(): Flow<Int>
    @Query("DELETE FROM tafsir_cache") suspend fun clearTafsirCache()

    @Query("SELECT * FROM guide_progress") fun guideProgress(): Flow<List<GuideProgress>>
    @Query("SELECT * FROM guide_progress WHERE step = :step") fun guideProgressOf(step: String): Flow<List<GuideProgress>>
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun putGuide(l: List<GuideProgress>)
    @Query("DELETE FROM guide_progress WHERE step = :step AND item = :item") suspend fun removeGuide(step: String, item: Int)
    @Query("DELETE FROM guide_progress WHERE step LIKE :module || '\\_%' ESCAPE '\\'") suspend fun resetGuide(module: String)
    @Insert suspend fun add(r: GuideResult): Long
    @Query("SELECT * FROM guide_result ORDER BY at DESC, id DESC") fun guideResults(): Flow<List<GuideResult>>
    @Insert suspend fun add(z: ZakatRecord): Long
    @Query("SELECT * FROM zakat_record ORDER BY at DESC, id DESC") fun zakatRecords(): Flow<List<ZakatRecord>>
    @Query("SELECT * FROM zakat_record WHERE id = :id") suspend fun zakatRecord(id: Long): ZakatRecord?
    @Query("DELETE FROM zakat_record WHERE id = :id") suspend fun removeZakat(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putPrices(l: List<MetalPrice>)
    @Query("SELECT * FROM metal_price WHERE currency = :currency") fun metalPrices(currency: String): Flow<List<MetalPrice>>

    @RawQuery suspend fun raw(q: RoomRawQuery): Int

    // Sauvegarde et restauration
    @Query("SELECT * FROM bookmark") suspend fun allBookmarks(): List<Bookmark>
    @Query("SELECT * FROM favorite") suspend fun allFavorites(): List<Favorite>
    @Query("SELECT * FROM reading") suspend fun allReadings(): List<Reading>
    @Query("SELECT * FROM ayah_read") suspend fun allRead(): List<AyahRead>
    @Query("SELECT * FROM tasbih") suspend fun allTasbih(): List<TasbihSession>
    @Query("SELECT * FROM dhikr_progress") suspend fun allProgress(): List<DhikrProgress>
    @Query("SELECT * FROM memo") suspend fun allMemos(): List<Memo>
    @Query("SELECT * FROM vocab_state") suspend fun allVocab(): List<VocabState>
    @Query("SELECT * FROM quiz_result") suspend fun allQuiz(): List<QuizResult>
    @Query("SELECT * FROM lesson_done") suspend fun allLessons(): List<LessonDone>
    @Query("SELECT * FROM guide_progress ORDER BY step, item") suspend fun allGuideProgress(): List<GuideProgress>
    @Query("SELECT * FROM guide_result") suspend fun allGuideResults(): List<GuideResult>
    @Query("SELECT * FROM zakat_record") suspend fun allZakat(): List<ZakatRecord>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putGuideResults(l: List<GuideResult>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putZakat(l: List<ZakatRecord>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putBookmarks(l: List<Bookmark>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putFavorites(l: List<Favorite>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putReadings(l: List<Reading>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putTasbih(l: List<TasbihSession>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putProgress(l: List<DhikrProgress>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putMemos(l: List<Memo>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putVocab(l: List<VocabState>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putQuiz(l: List<QuizResult>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun putLessons(l: List<LessonDone>)
}

@Database(
    entities = [Bookmark::class, Favorite::class, Reading::class, AyahRead::class, TasbihSession::class, DhikrProgress::class, Memo::class,
        VocabState::class, QuizResult::class, LessonDone::class, TafsirCache::class,
        GuideProgress::class, GuideResult::class, ZakatRecord::class, MetalPrice::class],
    // 1 vers 2 : quatre tables ajoutées, aucune table existante modifiée.
    version = 2, exportSchema = true, autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun dao(): UserDao

    /** Vide les données personnelles sans toucher au cache des tafsirs. À appeler dans une transaction. */
    suspend fun clearPersonal() = PERSONAL.forEach { t -> dao().raw(RoomRawQuery("DELETE FROM $t")) }

    companion object {
        private val PERSONAL = listOf("bookmark", "favorite", "reading", "ayah_read", "tasbih", "dhikr_progress", "memo", "vocab_state", "quiz_result", "lesson_done",
            "guide_progress", "guide_result", "zakat_record")
        /** Aucune migration destructive : les données personnelles exigent une migration écrite et testée. */
        fun open(context: Context): UserDatabase = Room.databaseBuilder(context, UserDatabase::class.java, "user.db").build()
    }
}
