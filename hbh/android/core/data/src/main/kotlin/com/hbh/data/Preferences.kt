package com.hbh.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.hbh.domain.Api
import com.hbh.domain.LearnerProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

private val Context.store: DataStore<Preferences> by preferencesDataStore("hbh")

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

data class Settings(
    val theme: ThemeChoice = ThemeChoice.SYSTEM, val onboarded: Boolean = false, val reminders: Boolean = false,
    val reminderHour: Int = 19, val speechRate: Float = 0.9f, val autoSync: Boolean = true, val lastSync: Long = 0,
)

/** Chiffre les jetons de session avec une clé AES-GCM non exportable de l'Android Keystore. */
interface TokenCipher { fun encrypt(plain: String): String; fun decrypt(sealed: String): String? }

class KeystoreCipher @Inject constructor() : TokenCipher {
    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
            )
            generateKey()
        }
    }

    override fun encrypt(plain: String): String {
        val c = Cipher.getInstance(MODE).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray()), Base64.NO_WRAP)
    }

    override fun decrypt(sealed: String): String? = runCatching {
        val b = Base64.decode(sealed, Base64.NO_WRAP)
        val c = Cipher.getInstance(MODE).apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, b, 0, 12)) }
        String(c.doFinal(b, 12, b.size - 12))
    }.getOrNull()

    private companion object { const val ALIAS = "hbh_session"; const val MODE = "AES/GCM/NoPadding" }
}

@Singleton
class PreferencesRepository @Inject constructor(@ApplicationContext context: Context, private val cipher: TokenCipher) {
    private val store = context.store
    private val json = Json { ignoreUnknownKeys = true }

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            theme = p[THEME]?.let { runCatching { ThemeChoice.valueOf(it) }.getOrNull() } ?: ThemeChoice.SYSTEM,
            onboarded = p[ONBOARDED] ?: false, reminders = p[REMINDERS] ?: false, reminderHour = p[HOUR] ?: 19,
            speechRate = p[RATE] ?: 0.9f, autoSync = p[AUTO_SYNC] ?: true, lastSync = p[LAST_SYNC] ?: 0,
        )
    }

    suspend fun update(s: Settings) = store.edit {
        it[THEME] = s.theme.name; it[ONBOARDED] = s.onboarded; it[REMINDERS] = s.reminders; it[HOUR] = s.reminderHour
        it[RATE] = s.speechRate; it[AUTO_SYNC] = s.autoSync; it[LAST_SYNC] = s.lastSync
    }

    suspend fun edit(block: (Settings) -> Settings) { update(block(settings.first())) }

    val profile: Flow<LearnerProfile> = store.data.map { p -> p[PROFILE]?.let { runCatching { json.decodeFromString<LearnerProfile>(it) }.getOrNull() } ?: LearnerProfile() }

    suspend fun saveProfile(p: LearnerProfile) { store.edit { it[PROFILE] = json.encodeToString(p) } }

    val session: Flow<Api.Session?> = store.data.map { p -> p[SESSION]?.let(cipher::decrypt)?.let { runCatching { json.decodeFromString<Api.Session>(it) }.getOrNull() } }

    suspend fun saveSession(s: Api.Session?) { store.edit { if (s == null) { it.remove(SESSION); it.remove(CURSOR) } else { it[SESSION] = cipher.encrypt(json.encodeToString(s)); it[LAST_USER] = s.userId } } }

    suspend fun lastUser(): String? = store.data.first()[LAST_USER]

    suspend fun cursor(): Long = store.data.first()[CURSOR] ?: 0
    suspend fun saveCursor(c: Long) { store.edit { it[CURSOR] = c } }

    suspend fun contentRevision(): Long = store.data.first()[CONTENT] ?: 0
    suspend fun saveContentRevision(r: Long) { store.edit { it[CONTENT] = r } }

    suspend fun clear() { store.edit { it.clear() } }

    private companion object {
        val THEME = stringPreferencesKey("theme"); val ONBOARDED = booleanPreferencesKey("onboarded")
        val REMINDERS = booleanPreferencesKey("reminders"); val HOUR = intPreferencesKey("hour"); val RATE = floatPreferencesKey("rate")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync"); val LAST_SYNC = longPreferencesKey("last_sync")
        val PROFILE = stringPreferencesKey("profile"); val SESSION = stringPreferencesKey("session"); val LAST_USER = stringPreferencesKey("last_user"); val CONTENT = longPreferencesKey("content"); val CURSOR = longPreferencesKey("cursor")
    }
}
