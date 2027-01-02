package com.banaye.data

import android.util.Base64
import com.banaye.domain.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Clock
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/** Mots de passe : jamais conservés, seule une empreinte PBKDF2 salée l'est. */
internal object Passwords {
    private const val ROUNDS = 120_000
    fun salt(): String = ByteArray(16).also { SecureRandom().nextBytes(it) }.let { Base64.encodeToString(it, Base64.NO_WRAP) }
    fun hash(password: String, salt: String): String { val spec = PBEKeySpec(password.toCharArray(), Base64.decode(salt, Base64.NO_WRAP), ROUNDS, 256); try { return Base64.encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, Base64.NO_WRAP) } finally { spec.clearPassword() } }
    fun matches(password: String, salt: String, hash: String) = MessageDigest.isEqual(hash(password, salt).toByteArray(), hash.toByteArray())
}

data class Registration(val email: String, val password: String, val firstName: String, val lastName: String, val birth: LocalDate, val sex: Sex, val heightCm: Double, val weightKg: Double, val level: Level, val goal: Goal, val activity: Activity, val targetWeight: Double?)
sealed interface AuthResult { data class Ok(val id: Long) : AuthResult; data class Refused(val message: String) : AuthResult }

val Account.birth: LocalDate get() = LocalDate.ofEpochDay(birthDay)
fun Account.age(today: LocalDate) = ChronoUnit.YEARS.between(birth, today).toInt()

@Singleton class Accounts @Inject constructor(private val dao: GymDao, private val settings: SettingsRepository, private val photos: PhotoStore, private val clock: Clock) {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val current: Flow<Account?> = settings.flow.map { it.accountId }.distinctUntilChanged().flatMapLatest { if (it == null) flowOf(null) else dao.account(it) }.distinctUntilChanged()
    private var failures = 0; private var blockedUntil = 0L

    suspend fun register(r: Registration): AuthResult = withContext(Dispatchers.Default) {
        val mail = r.email.trim().lowercase()
        (Validation.email(mail) ?: Validation.password(r.password) ?: Validation.name(r.firstName) ?: Validation.name(r.lastName))?.let { return@withContext AuthResult.Refused(it) }
        if (dao.accountBy(mail) != null) return@withContext AuthResult.Refused("Un profil existe déjà avec cette adresse sur ce téléphone.")
        val salt = Passwords.salt(); val id = dao.insert(Account(0, mail, Passwords.hash(r.password, salt), salt, r.firstName.trim(), r.lastName.trim(), r.birth.toEpochDay(), r.sex, r.heightCm, r.level, r.goal, r.activity, r.targetWeight, r.level.days, createdAt = clock.millis()))
        dao.put(BodyEntry(accountId = id, day = LocalDate.now(clock).toEpochDay(), weight = r.weightKg)); settings.update { it.copy(accountId = id, onboarded = true) }; AuthResult.Ok(id)
    }
    suspend fun login(email: String, password: String): AuthResult = withContext(Dispatchers.Default) {
        val wait = blockedUntil - clock.millis(); if (wait > 0) return@withContext AuthResult.Refused("Trop d'essais. Réessayez dans ${wait / 1000 + 1} secondes.")
        val a = dao.accountBy(email.trim().lowercase())?.takeIf { !it.demo }
        if (a == null || !Passwords.matches(password, a.salt, a.passwordHash)) { if (++failures >= 5) { blockedUntil = clock.millis() + 30_000; failures = 0 }; return@withContext AuthResult.Refused("Adresse ou mot de passe incorrect.") }
        failures = 0; settings.update { it.copy(accountId = a.id, onboarded = true) }; AuthResult.Ok(a.id)
    }
    suspend fun changePassword(a: Account, old: String, new: String): AuthResult = withContext(Dispatchers.Default) {
        if (!Passwords.matches(old, a.salt, a.passwordHash)) return@withContext AuthResult.Refused("Mot de passe actuel incorrect."); Validation.password(new)?.let { return@withContext AuthResult.Refused(it) }
        val salt = Passwords.salt(); dao.update(a.copy(salt = salt, passwordHash = Passwords.hash(new, salt))); AuthResult.Ok(a.id)
    }
    suspend fun logout() = settings.update { it.copy(accountId = null) }
    suspend fun update(a: Account) = dao.update(a)
    suspend fun delete(a: Account) { dao.photosNow(a.id).forEach { photos.delete(it.file) }; a.photo?.let { photos.delete(it) }; settings.update { it.copy(accountId = null) }; dao.delete(a) }
    /** Ouvre le profil de démonstration, créé à la demande avec un historique fictif. */
    suspend fun openDemo(catalog: Catalog): Long = withContext(Dispatchers.Default) { val id = dao.demo()?.id ?: Demo(dao, catalog, clock).create(); settings.update { it.copy(accountId = id, onboarded = true) }; id }
}
