package com.hbh.academy.speech

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class Take(val durationMs: Long, val pauses: Int, val silenceMs: Long, val file: File)

sealed interface Recording {
    data object Idle : Recording
    data class Running(val elapsedMs: Long) : Recording
    data class Done(val take: Take, val playing: Boolean = false) : Recording
    data object Failed : Recording
}

/** Compte les silences d'au moins 700 ms entre deux prises de parole, à partir du niveau sonore relevé toutes les 100 ms. */
class PauseMeter(private val threshold: Int = 900, private val minMs: Long = 700) {
    var pauses = 0; private set
    var silenceMs = 0L; private set
    private var started = false
    private var run = 0L
    fun sample(amplitude: Int, stepMs: Long) {
        if (amplitude >= threshold) {
            if (started && run >= minMs) { pauses++; silenceMs += run }
            started = true
            run = 0
        } else if (started) run += stepMs
    }
}

/** L'enregistrement reste sur l'appareil et le précédent est remplacé. */
@Singleton
class Recorder @Inject constructor(@ApplicationContext private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow<Recording>(Recording.Idle)
    val state: StateFlow<Recording> = _state
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var job: Job? = null
    private var meter = PauseMeter()
    private var startedAt = 0L
    private val file get() = File(File(context.filesDir, "recordings").apply { mkdirs() }, "take.m4a")

    fun start() {
        reset()
        meter = PauseMeter()
        try {
            @Suppress("DEPRECATION")
            recorder = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC); setOutputFormat(MediaRecorder.OutputFormat.MPEG_4); setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44_100); setAudioEncodingBitRate(96_000); setOutputFile(file.path); prepare(); start()
            }
        } catch (_: Exception) { release(); _state.value = Recording.Failed; return }
        startedAt = SystemClock.elapsedRealtime()
        _state.value = Recording.Running(0)
        job = scope.launch {
            while (isActive) {
                delay(100)
                meter.sample(runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0), 100)
                _state.value = Recording.Running(SystemClock.elapsedRealtime() - startedAt)
            }
        }
    }

    fun stop() {
        val r = recorder ?: return
        job?.cancel()
        val ok = runCatching { r.stop() }.isSuccess
        release()
        _state.value = if (ok) Recording.Done(Take(SystemClock.elapsedRealtime() - startedAt, meter.pauses, meter.silenceMs, file)) else Recording.Failed
    }

    fun togglePlay() {
        val d = _state.value as? Recording.Done ?: return
        player?.let { it.release(); player = null; _state.value = d.copy(playing = false); return }
        player = runCatching { MediaPlayer().apply { setDataSource(d.take.file.path); prepare(); setOnCompletionListener { release(); player = null; _state.value = d.copy(playing = false) }; start() } }.getOrNull()
        _state.value = if (player != null) d.copy(playing = true) else Recording.Failed
    }

    fun reset() { job?.cancel(); release(); player?.release(); player = null; _state.value = Recording.Idle }
    fun erase() { reset(); File(context.filesDir, "recordings").deleteRecursively() }
    private fun release() { runCatching { recorder?.release() }; recorder = null }
}
