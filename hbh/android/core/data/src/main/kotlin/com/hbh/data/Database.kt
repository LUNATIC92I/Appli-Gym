package com.hbh.data

import androidx.room.*
import com.hbh.domain.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "events", indices = [Index("at"), Index("synced")])
data class EventRow(
    @PrimaryKey val id: String, val type: EventType, val ref: String, val skill: Skill?, val score: Double?,
    val durationMs: Long, val at: Long, val topic: String?, val synced: Boolean = false,
)

@Entity(tableName = "cards", indices = [Index("dueAt")])
data class CardRow(
    @PrimaryKey val wordId: String, val ease: Double, val intervalDays: Int, val repetitions: Int, val lapses: Int,
    val dueAt: Long, val updatedAt: Long, val synced: Boolean = false,
)

@Entity(tableName = "saved_words", primaryKeys = ["wordId", "collection"])
data class SavedWordRow(val wordId: String, val collection: String, val addedAt: Long)

@Entity(tableName = "conversations", indices = [Index("startedAt")])
data class ConversationRow(@PrimaryKey val id: String, val kind: String, val ref: String, val title: String, val startedAt: Long, val evaluationJson: String? = null)

@Entity(
    tableName = "messages", indices = [Index("conversationId")],
    foreignKeys = [ForeignKey(entity = ConversationRow::class, parentColumns = ["id"], childColumns = ["conversationId"], onDelete = ForeignKey.CASCADE)],
)
data class MessageRow(@PrimaryKey(autoGenerate = true) val id: Long = 0, val conversationId: String, val fromLearner: Boolean, val text: String, val at: Long)

@Entity(tableName = "writings", indices = [Index("at")])
data class WritingRow(@PrimaryKey val id: String, val documentType: String, val tone: String, val text: String, val feedbackJson: String?, val at: Long)

@Entity(tableName = "certificates")
data class CertificateRow(@PrimaryKey val number: String, val path: String, val title: String, val level: String, val holder: String, val issuedAt: Long, val verifyUrl: String)

@Dao
interface LearningDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun addEvents(rows: List<EventRow>)
    @Query("SELECT * FROM events ORDER BY at") fun events(): Flow<List<EventRow>>
    @Query("SELECT * FROM events WHERE synced = 0 ORDER BY at LIMIT :limit") suspend fun unsyncedEvents(limit: Int): List<EventRow>
    @Query("UPDATE events SET synced = 1 WHERE id IN (:ids)") suspend fun markEvents(ids: List<String>)

    @Upsert suspend fun putCards(rows: List<CardRow>)
    @Query("SELECT * FROM cards") fun cards(): Flow<List<CardRow>>
    @Query("SELECT * FROM cards WHERE wordId = :id") suspend fun card(id: String): CardRow?
    @Query("SELECT * FROM cards WHERE synced = 0 LIMIT :limit") suspend fun unsyncedCards(limit: Int): List<CardRow>
    @Query("UPDATE cards SET synced = 1 WHERE wordId = :id AND updatedAt = :updatedAt") suspend fun markCard(id: String, updatedAt: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun save(row: SavedWordRow)
    @Query("DELETE FROM saved_words WHERE wordId = :wordId AND collection = :collection") suspend fun unsave(wordId: String, collection: String)
    @Query("SELECT * FROM saved_words ORDER BY addedAt DESC") fun saved(): Flow<List<SavedWordRow>>
}

@Dao
interface ProductionDao {
    @Upsert suspend fun putConversation(row: ConversationRow)
    @Insert suspend fun addMessage(row: MessageRow)
    @Query("SELECT * FROM conversations ORDER BY startedAt DESC") fun conversations(): Flow<List<ConversationRow>>
    @Query("SELECT * FROM conversations WHERE id = :id") suspend fun conversation(id: String): ConversationRow?
    @Query("SELECT * FROM messages WHERE conversationId = :id ORDER BY id") fun messages(id: String): Flow<List<MessageRow>>
    @Query("DELETE FROM conversations WHERE id = :id") suspend fun deleteConversation(id: String)
    @Upsert suspend fun putWriting(row: WritingRow)
    @Query("SELECT * FROM writings ORDER BY at DESC") fun writings(): Flow<List<WritingRow>>
    @Upsert suspend fun putCertificates(rows: List<CertificateRow>)
    @Query("SELECT * FROM certificates ORDER BY issuedAt DESC") fun certificates(): Flow<List<CertificateRow>>
}

@Database(
    entities = [EventRow::class, CardRow::class, SavedWordRow::class, ConversationRow::class, MessageRow::class, WritingRow::class, CertificateRow::class],
    version = 1,
)
abstract class HbhDatabase : RoomDatabase() {
    abstract fun learning(): LearningDao
    abstract fun production(): ProductionDao
}

fun EventRow.toDomain() = LearningEvent(id, type, ref, skill, score, durationMs, at, topic)
fun LearningEvent.toRow(synced: Boolean) = EventRow(id, type, ref, skill, score, durationMs, at, topic, synced)
fun CardRow.toDomain() = CardState(wordId, ease, intervalDays, repetitions, lapses, dueAt, updatedAt)
fun CardState.toRow(synced: Boolean) = CardRow(wordId, ease, intervalDays, repetitions, lapses, dueAt, updatedAt, synced)
fun CardRow.toApi() = Api.Card(wordId, ease, intervalDays, repetitions, lapses, dueAt, updatedAt)
fun Api.Card.toDomain() = CardState(wordId, ease, intervalDays, repetitions, lapses, dueAt, updatedAt)
