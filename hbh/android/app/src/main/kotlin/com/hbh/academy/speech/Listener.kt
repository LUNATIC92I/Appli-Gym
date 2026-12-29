package com.hbh.academy.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

sealed interface Hearing {
    data object Idle : Hearing
    data class Active(val partial: String) : Hearing
    data class Heard(val text: String, val speechMs: Long?) : Hearing
    data class Problem(val kind: HearingProblem) : Hearing
}

enum class HearingProblem { UNAVAILABLE, PERMISSION, NETWORK, NOTHING_HEARD, BUSY, OTHER }

/** Reconnaissance vocale de l'appareil. Elle transcrit ; elle ne juge pas la prononciation. */
@Singleton
class Listener @Inject constructor(@ApplicationContext private val context: Context) {
    private val _state = MutableStateFlow<Hearing>(Hearing.Idle)
    val state: StateFlow<Hearing> = _state
    val available get() = SpeechRecognizer.isRecognitionAvailable(context)
    private var recognizer: SpeechRecognizer? = null

    /** À appeler depuis le fil principal. */
    fun start(accent: String) {
        if (!available) { _state.value = Hearing.Problem(HearingProblem.UNAVAILABLE); return }
        reset()
        _state.value = Hearing.Active("")
        var began = 0L
        var ended = 0L
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) = Unit
                override fun onBeginningOfSpeech() { began = SystemClock.elapsedRealtime() }
                override fun onRmsChanged(v: Float) = Unit
                override fun onBufferReceived(b: ByteArray?) = Unit
                override fun onEndOfSpeech() { ended = SystemClock.elapsedRealtime() }
                override fun onEvent(t: Int, p: Bundle?) = Unit
                override fun onPartialResults(b: Bundle) { text(b)?.let { _state.value = Hearing.Active(it) } }
                override fun onResults(b: Bundle) {
                    val s = text(b)
                    _state.value = if (s.isNullOrBlank()) Hearing.Problem(HearingProblem.NOTHING_HEARD) else Hearing.Heard(s, if (began > 0 && ended > began) ended - began else null)
                }
                override fun onError(e: Int) {
                    _state.value = Hearing.Problem(
                        when (e) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> HearingProblem.PERMISSION
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> HearingProblem.NETWORK
                            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> HearingProblem.NOTHING_HEARD
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> HearingProblem.BUSY
                            else -> HearingProblem.OTHER
                        },
                    )
                }
            })
            startListening(
                Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, Speaker.locale(accent).toLanguageTag())
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true),
            )
        }
    }

    fun stop() { recognizer?.stopListening() }
    fun reset() { recognizer?.destroy(); recognizer = null; _state.value = Hearing.Idle }
    private fun text(b: Bundle) = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
}
