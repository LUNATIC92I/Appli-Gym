package com.alquran.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.alquran.domain.Method
import com.alquran.domain.Prayer
import com.alquran.domain.School
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
data class Place(val name: String, val country: String, val lat: Double, val lon: Double, val tz: String, val fromDevice: Boolean = false)

@Serializable
data class Settings(
    val onboarded: Boolean = false, val language: String = "", val name: String = "", val theme: ThemeMode = ThemeMode.SYSTEM,
    val arabicSize: Int = 30, val showTranslation: Boolean = true, val showTranslit: Boolean = false, val translation: String = "rashid",
    val reciter: String = "alafasy", val speed: Float = 1f, val verseRepeat: Int = 1, val loop: Boolean = false,
    val goalVerses: Int = 20, val goalDhikr: Int = 100, val lastAyah: Int = 0,
    val place: Place? = null, val method: Method = Method.MWL, val hanafi: Boolean = false, val offsets: Map<Prayer, Int> = emptyMap(), val hijriAdjust: Int = 0,
    // Tous les rappels sont désactivés tant que la personne ne les choisit pas.
    val prayerAlerts: Set<Prayer> = emptySet(), val preMinutes: Int = 0, val readingAt: Int? = null, val morningAt: Int? = null, val eveningAt: Int? = null,
    val vibrate: Boolean = true,
    /** Guide pratique. [school] : null affiche les quatre écoles sans préférence. [currency] : vide tant que rien n'est choisi. */
    val school: School? = null, val currency: String = "",
)

private val Context.store: DataStore<Preferences> by preferencesDataStore("settings")

class SettingsRepository(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.store)
    private val key = stringPreferencesKey("settings")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private fun read(p: Preferences) = p[key]?.let { runCatching { json.decodeFromString<Settings>(it) }.getOrNull() } ?: Settings()
    val flow: Flow<Settings> = store.data.map(::read).distinctUntilChanged()
    suspend fun get(): Settings = flow.first()
    suspend fun update(f: (Settings) -> Settings) { store.edit { p -> p[key] = json.encodeToString(Settings.serializer(), f(read(p))) } }
}
