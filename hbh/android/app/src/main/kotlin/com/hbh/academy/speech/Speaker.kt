package com.hbh.academy.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.hbh.data.PreferencesRepository
import com.hbh.domain.Turn
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class SpeakerState { IDLE, SPEAKING, UNAVAILABLE }

/** Lecture par la synthèse vocale de l'appareil. Les voix dépendent du moteur installé. */
@Singleton
class Speaker @Inject constructor(@ApplicationContext private val context: Context, private val prefs: PreferencesRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(SpeakerState.IDLE)
    val state: StateFlow<SpeakerState> = _state
    private var engine: TextToSpeech? = null
    private var ready: CompletableDeferred<Boolean>? = null
    private var last = ""

    private suspend fun engine(): TextToSpeech? {
        val r = ready ?: CompletableDeferred<Boolean>().also { d ->
            ready = d
            engine = TextToSpeech(context) { d.complete(it == TextToSpeech.SUCCESS) }.apply {
                setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String) { _state.value = SpeakerState.SPEAKING }
                    override fun onDone(id: String) { if (id == last) _state.value = SpeakerState.IDLE }
                    @Deprecated("Remplacé par onError(String, Int)") override fun onError(id: String) { _state.value = SpeakerState.IDLE }
                    override fun onStop(id: String, interrupted: Boolean) { if (id == last) _state.value = SpeakerState.IDLE }
                })
            }
        }
        val ok = withTimeoutOrNull(5_000) { r.await() } ?: false
        if (!ok) { _state.value = SpeakerState.UNAVAILABLE; ready = null; engine?.shutdown(); engine = null }
        return engine
    }

    fun say(text: String, accent: String? = null, rate: Float? = null) = play(listOf(Turn("A", text)), accent, rate)

    /** Les interlocuteurs d'un dialogue sont distingués par la voix si l'appareil en propose plusieurs, sinon par la hauteur. */
    fun play(turns: List<Turn>, accent: String? = null, rate: Float? = null) {
        scope.launch {
            val tts = engine() ?: return@launch
            val locale = locale(accent ?: prefs.profile.first().accent)
            if (tts.setLanguage(locale) < TextToSpeech.LANG_AVAILABLE && tts.setLanguage(Locale.UK) < TextToSpeech.LANG_AVAILABLE) { _state.value = SpeakerState.UNAVAILABLE; return@launch }
            tts.setSpeechRate(rate ?: prefs.settings.first().speechRate)
            val voices = runCatching { tts.voices.orEmpty() }.getOrDefault(emptySet()).filter { it.locale == locale && !it.isNetworkConnectionRequired }.sortedBy { it.name }
            val speakers = turns.map { it.speaker }.distinct()
            tts.stop()
            turns.forEachIndexed { i, turn ->
                val k = speakers.indexOf(turn.speaker)
                if (speakers.size > 1 && voices.size > 1) tts.voice = voices[k * (voices.size / speakers.size).coerceAtLeast(1) % voices.size]
                tts.setPitch(if (speakers.size > 1 && voices.size <= 1) 1f - 0.15f * k else 1f)
                last = "u-${System.nanoTime()}"
                tts.speak(turn.text, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, last)
                if (i < turns.lastIndex) { last = "p-${System.nanoTime()}"; tts.playSilentUtterance(350, TextToSpeech.QUEUE_ADD, last) }
            }
        }
    }

    fun stop() { engine?.stop(); if (_state.value == SpeakerState.SPEAKING) _state.value = SpeakerState.IDLE }

    companion object {
        fun locale(accent: String): Locale = when (accent) { "US" -> Locale.US; "AU" -> Locale("en", "AU"); "IN" -> Locale("en", "IN"); else -> Locale.UK }
    }
}
