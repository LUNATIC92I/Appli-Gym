package com.banaye.data

import androidx.room.*
import com.banaye.domain.*
import kotlinx.coroutines.flow.Flow

@Entity(indices = [Index("email", unique = true)])
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val email: String, val passwordHash: String, val salt: String, val firstName: String, val lastName: String,
    /** Jour de naissance, en jours depuis 1970. */
    val birthDay: Long, val sex: Sex, val heightCm: Double, val level: Level, val goal: Goal, val activity: Activity, val targetWeight: Double?, val weeklyGoal: Int,
    val customKcal: Int? = null, val photo: String? = null, val demo: Boolean = false, val createdAt: Long
)
@Entity(foreignKeys = [ForeignKey(Account::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)], indices = [Index("accountId", "day", unique = true)])
data class BodyEntry(@PrimaryKey(autoGenerate = true) val id: Long = 0, val accountId: Long, val day: Long, val weight: Double? = null, val chest: Double? = null, val waist: Double? = null, val arm: Double? = null, val thigh: Double? = null)
@Entity(foreignKeys = [ForeignKey(Account::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)], indices = [Index("accountId")])
data class ProgressPhoto(@PrimaryKey(autoGenerate = true) val id: Long = 0, val accountId: Long, val day: Long, val file: String, val pose: String)
@Entity(foreignKeys = [ForeignKey(Account::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)], indices = [Index("accountId", "startedAt")])
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val accountId: Long, val title: String, val programId: String? = null, val dayIndex: Int? = null, val startedAt: Long, val finishedAt: Long? = null,
    val seconds: Long = 0, val calories: Int = 0, val volume: Double = 0.0, val note: String = "", val feeling: Int = 0,
    /** Fin du repos en cours, en millisecondes : le compte à rebours survit à la fermeture de l'application. */
    val restUntil: Long? = null, val position: Int = 0
)
@Entity(foreignKeys = [ForeignKey(Session::class, ["id"], ["sessionId"], onDelete = ForeignKey.CASCADE)], indices = [Index("sessionId"), Index("exerciseId")])
data class SetLog(@PrimaryKey(autoGenerate = true) val id: Long = 0, val sessionId: Long, val exerciseId: String, val rank: Int, val number: Int, val min: Int, val max: Int, val rest: Int, val weight: Double = 0.0, val reps: Int = 0, val seconds: Int = 0, val done: Boolean = false, val doneAt: Long? = null)
@Entity(foreignKeys = [ForeignKey(Account::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)])
data class Enrollment(@PrimaryKey val accountId: Long, val programId: String, val startDay: Long, /** Jours de la semaine, 1 = lundi. */ val weekdays: String) { val days get() = weekdays.split(",").mapNotNull { it.toIntOrNull() } }
@Entity(foreignKeys = [ForeignKey(Account::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)], indices = [Index("accountId")])
data class CustomWorkout(@PrimaryKey(autoGenerate = true) val id: Long = 0, val accountId: Long, val name: String, val items: String)
@Entity(foreignKeys = [ForeignKey(Account::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)], indices = [Index("accountId", "day")])
data class FoodLog(@PrimaryKey(autoGenerate = true) val id: Long = 0, val accountId: Long, val day: Long, val meal: Meal, val foodId: String, val grams: Double)
@Entity(foreignKeys = [ForeignKey(Account::class, ["id"], ["accountId"], onDelete = ForeignKey.CASCADE)], indices = [Index("accountId", "day")])
data class JournalNote(@PrimaryKey(autoGenerate = true) val id: Long = 0, val accountId: Long, val day: Long, val text: String, val energy: Int, val createdAt: Long)

data class SessionWithSets(@Embedded val session: Session, @Relation(parentColumn = "id", entityColumn = "sessionId") val sets: List<SetLog>)
data class ExerciseSet(val startedAt: Long, val sessionId: Long, val exerciseId: String, val weight: Double, val reps: Int, val seconds: Int)

@Dao interface GymDao {
    @Query("SELECT * FROM Account WHERE id = :id") fun account(id: Long): Flow<Account?>
    @Query("SELECT * FROM Account WHERE id = :id") suspend fun accountNow(id: Long): Account?
    @Query("SELECT * FROM Account WHERE email = :email") suspend fun accountBy(email: String): Account?
    @Query("SELECT * FROM Account WHERE demo = 1 LIMIT 1") suspend fun demo(): Account?
    @Insert suspend fun insert(a: Account): Long
    @Update suspend fun update(a: Account)
    @Delete suspend fun delete(a: Account)

    @Query("SELECT * FROM BodyEntry WHERE accountId = :id ORDER BY day") fun body(id: Long): Flow<List<BodyEntry>>
    @Query("SELECT * FROM BodyEntry WHERE accountId = :id AND day = :day") suspend fun bodyOn(id: Long, day: Long): BodyEntry?
    @Query("SELECT weight FROM BodyEntry WHERE accountId = :id AND weight IS NOT NULL ORDER BY day DESC LIMIT 1") suspend fun lastWeight(id: Long): Double?
    @Query("SELECT MAX(day) FROM BodyEntry WHERE accountId = :id AND weight IS NOT NULL") suspend fun lastWeighDay(id: Long): Long?
    @Upsert suspend fun put(b: BodyEntry)
    @Delete suspend fun delete(b: BodyEntry)

    @Query("SELECT * FROM ProgressPhoto WHERE accountId = :id ORDER BY day, id") fun photos(id: Long): Flow<List<ProgressPhoto>>
    @Query("SELECT * FROM ProgressPhoto WHERE accountId = :id") suspend fun photosNow(id: Long): List<ProgressPhoto>
    @Insert suspend fun insert(p: ProgressPhoto): Long
    @Delete suspend fun delete(p: ProgressPhoto)

    @Transaction @Query("SELECT * FROM Session WHERE accountId = :id AND finishedAt IS NOT NULL ORDER BY startedAt DESC") fun history(id: Long): Flow<List<SessionWithSets>>
    @Transaction @Query("SELECT * FROM Session WHERE accountId = :id AND finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1") fun running(id: Long): Flow<SessionWithSets?>
    @Transaction @Query("SELECT * FROM Session WHERE id = :id") fun session(id: Long): Flow<SessionWithSets?>
    @Transaction @Query("SELECT * FROM Session WHERE id = :id") suspend fun sessionNow(id: Long): SessionWithSets?
    @Insert suspend fun insert(s: Session): Long
    @Update suspend fun update(s: Session)
    @Query("DELETE FROM Session WHERE id = :id") suspend fun deleteSession(id: Long)
    @Query("DELETE FROM Session WHERE accountId = :id AND finishedAt IS NULL") suspend fun dropRunning(id: Long)
    @Query("UPDATE Session SET restUntil = :until WHERE id = :id") suspend fun rest(id: Long, until: Long?)
    @Query("UPDATE Session SET position = :p WHERE id = :id") suspend fun position(id: Long, p: Int)
    @Query("UPDATE Session SET note = :note, feeling = :feeling WHERE id = :id") suspend fun note(id: Long, note: String, feeling: Int)
    @Insert suspend fun insertSets(l: List<SetLog>)
    @Update suspend fun update(s: SetLog)
    @Delete suspend fun delete(s: SetLog)
    @Query("SELECT s.startedAt, l.sessionId, l.exerciseId, l.weight, l.reps, l.seconds FROM SetLog l JOIN Session s ON s.id = l.sessionId WHERE s.accountId = :id AND l.exerciseId = :ex AND l.done = 1 AND s.finishedAt IS NOT NULL ORDER BY s.startedAt, l.number") fun setsOf(id: Long, ex: String): Flow<List<ExerciseSet>>
    @Query("SELECT s.startedAt, l.sessionId, l.exerciseId, l.weight, l.reps, l.seconds FROM SetLog l JOIN Session s ON s.id = l.sessionId WHERE s.accountId = :id AND l.done = 1 AND s.finishedAt IS NOT NULL AND s.id != :except ORDER BY s.startedAt, l.number") suspend fun allSets(id: Long, except: Long): List<ExerciseSet>
    @Query("SELECT COUNT(*) FROM Session WHERE accountId = :id AND finishedAt IS NOT NULL AND startedAt >= :from") suspend fun countSince(id: Long, from: Long): Int

    @Query("SELECT * FROM Enrollment WHERE accountId = :id") fun enrollment(id: Long): Flow<Enrollment?>
    @Query("SELECT * FROM Enrollment WHERE accountId = :id") suspend fun enrollmentNow(id: Long): Enrollment?
    @Upsert suspend fun put(e: Enrollment)
    @Query("DELETE FROM Enrollment WHERE accountId = :id") suspend fun quit(id: Long)
    @Query("SELECT * FROM CustomWorkout WHERE accountId = :id ORDER BY name") fun custom(id: Long): Flow<List<CustomWorkout>>
    @Query("SELECT * FROM CustomWorkout WHERE id = :id") suspend fun customNow(id: Long): CustomWorkout?
    @Upsert suspend fun put(c: CustomWorkout): Long
    @Delete suspend fun delete(c: CustomWorkout)

    @Query("SELECT * FROM FoodLog WHERE accountId = :id AND day = :day ORDER BY id") fun food(id: Long, day: Long): Flow<List<FoodLog>>
    @Query("SELECT * FROM FoodLog WHERE accountId = :id AND day BETWEEN :from AND :to ORDER BY day") fun foodBetween(id: Long, from: Long, to: Long): Flow<List<FoodLog>>
    @Insert suspend fun insertFood(l: List<FoodLog>)
    @Update suspend fun update(f: FoodLog)
    @Delete suspend fun delete(f: FoodLog)
    @Query("SELECT * FROM JournalNote WHERE accountId = :id ORDER BY day DESC, createdAt DESC") fun notes(id: Long): Flow<List<JournalNote>>
    @Upsert suspend fun put(n: JournalNote)
    @Delete suspend fun delete(n: JournalNote)
}

@Database(entities = [Account::class, BodyEntry::class, ProgressPhoto::class, Session::class, SetLog::class, Enrollment::class, CustomWorkout::class, FoodLog::class, JournalNote::class], version = 1)
abstract class GymDatabase : RoomDatabase() { abstract val dao: GymDao }
