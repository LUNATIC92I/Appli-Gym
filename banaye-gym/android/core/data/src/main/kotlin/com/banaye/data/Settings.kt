package com.banaye.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

enum class Reminder(val label: String, val description: String, val default: Alert) {
    TRAINING("Rappel d'entraînement", "Les jours prévus par votre programme, ou les jours choisis ci-dessous.", Alert(false, 18, 0, setOf(1, 3, 5))),
    RECOVERY("Rappel de récupération", "Le lendemain d'une séance : étirements, eau, sommeil.", Alert(false, 21, 0, (1..7).toSet())),
    DAILY("Objectifs quotidiens", "Point du soir sur les repas et l'activité du jour.", Alert(false, 20, 0, (1..7).toSet())),
    WEIGHT("Suivi du poids", "Une pesée régulière, le matin à jeun.", Alert(false, 8, 0, setOf(1))),
    MOTIVATION("Encouragement", "Une phrase courte pour rester régulier.", Alert(false, 12, 30, setOf(2, 5)))
}
@Serializable data class Alert(val enabled: Boolean, val hour: Int, val minute: Int, val days: Set<Int>)
data class Settings(
    val accountId: Long? = null, val onboarded: Boolean = false, val alerts: Map<Reminder, Alert> = Reminder.entries.associateWith { it.default },
    val restSound: Boolean = true, val restVibration: Boolean = true, val keepAwake: Boolean = true, val animations: Boolean = true, val barWeight: Double = 20.0
)

private val Context.store by preferencesDataStore("reglages")

@Singleton class SettingsRepository(private val store: DataStore<Preferences>) {
    @Inject constructor(@ApplicationContext c: Context) : this(c.store)
    private object K { val account = longPreferencesKey("compte"); val onboarded = booleanPreferencesKey("accueil"); val sound = booleanPreferencesKey("son"); val vibration = booleanPreferencesKey("vibration"); val awake = booleanPreferencesKey("ecran"); val anim = booleanPreferencesKey("animations"); val bar = doublePreferencesKey("barre"); fun alert(r: Reminder) = stringPreferencesKey("rappel_${r.name}") }
    val flow: Flow<Settings> = store.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it }.map { p ->
        Settings(p[K.account], p[K.onboarded] ?: false, Reminder.entries.associateWith { r -> p[K.alert(r)]?.let { runCatching { Json.decodeFromString<Alert>(it) }.getOrNull() } ?: r.default }, p[K.sound] ?: true, p[K.vibration] ?: true, p[K.awake] ?: true, p[K.anim] ?: true, p[K.bar] ?: 20.0)
    }
    suspend fun get() = flow.first()
    suspend fun update(f: (Settings) -> Settings) { val n = f(get()); store.edit { p -> if (n.accountId == null) p.remove(K.account) else p[K.account] = n.accountId; p[K.onboarded] = n.onboarded; p[K.sound] = n.restSound; p[K.vibration] = n.restVibration; p[K.awake] = n.keepAwake; p[K.anim] = n.animations; p[K.bar] = n.barWeight; n.alerts.forEach { (r, a) -> p[K.alert(r)] = Json.encodeToString(Alert.serializer(), a) } } }
}
