package com.alquran.app.audio

import android.content.ComponentName
import android.content.Context
import androidx.concurrent.futures.await
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.alquran.domain.Reciter
import com.alquran.domain.Reciters
import com.alquran.domain.Surah
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Un élément de lecture. Le verset 0 désigne la basmala récitée avant la sourate : c'est l'enregistrement du verset 1:1. */
data class Track(val reciter: Reciter, val surah: Int, val ayah: Int, val rep: Int) {
    val id get() = "${reciter.id}/$surah/$ayah/$rep"
    val file get() = if (ayah == 0) 1 to 1 else surah to ayah
    companion object {
        fun parse(id: String): Track? {
            val p = id.split('/'); if (p.size != 4) return null
            val r = Reciters.all.firstOrNull { it.id == p[0] } ?: return null
            val s = p[1].toIntOrNull()?.takeIf { it in 1..114 } ?: return null
            val a = p[2].toIntOrNull()?.takeIf { it in 0..286 } ?: return null
            return Track(r, s, a, p[3].toIntOrNull() ?: 0)
        }
        /** Liste de lecture d'un passage. [repeat] : nombre d'écoutes de chaque verset. */
        fun playlist(r: Reciter, s: Surah, from: Int, to: Int, repeat: Int): List<Track> = buildList {
            if (from == 1 && s.id != 1 && s.id != 9) add(Track(r, s.id, 0, 0))
            for (a in from..to) for (k in 0 until repeat.coerceIn(1, 20)) add(Track(r, s.id, a, k))
        }
    }
}

data class AudioState(
    val surah: Surah? = null, val reciter: Reciter = Reciters.all.first(), val from: Int = 1, val to: Int = 1, val ayah: Int = 0, val rep: Int = 0, val repeat: Int = 1,
    val playing: Boolean = false, val loading: Boolean = false, val failed: Boolean = false, val loop: Boolean = false, val speed: Float = 1f,
) { val active get() = surah != null }

/** Point d'accès unique à la lecture audio. [connect] fournit le lecteur : session en arrière-plan dans l'application, lecteur local dans les tests. */
class AudioController(private val scope: CoroutineScope, private val connect: suspend () -> Player) {
    constructor(context: Context) : this(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate), {
        MediaController.Builder(context, SessionToken(context, ComponentName(context, PlayerService::class.java))).buildAsync().await()
    })
    private val _state = MutableStateFlow(AudioState())
    val state: StateFlow<AudioState> = _state.asStateFlow()
    private val lock = Mutex()
    private var player: Player? = null

    private val listener = object : Player.Listener {
        override fun onEvents(p: Player, events: Player.Events) {
            val t = p.currentMediaItem?.let { Track.parse(it.mediaId) }
            _state.update {
                it.copy(ayah = t?.ayah ?: it.ayah, rep = t?.rep ?: 0, playing = p.isPlaying, loading = p.playWhenReady && p.playbackState == Player.STATE_BUFFERING, failed = p.playerError != null)
            }
        }
        override fun onPlayerError(error: PlaybackException) { _state.update { it.copy(failed = true, playing = false, loading = false) } }
    }
    private suspend fun player(): Player = lock.withLock {
        player?.takeIf { it !is MediaController || it.isConnected } ?: connect().also { it.addListener(listener); player = it }
    }
    /** Les commandes n'ouvrent jamais le service : seul [play] établit la connexion. */
    private fun with(connect: Boolean = false, f: suspend (Player) -> Unit) { if (!connect && player == null) return; scope.launch { try { f(player()) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { _state.update { it.copy(failed = true, loading = false) } } } }

    fun play(s: Surah, reciter: Reciter, from: Int = 1, to: Int = s.ayahCount, repeat: Int = 1, loop: Boolean = false, speed: Float = 1f) {
        _state.value = AudioState(s, reciter, from, to, from, 0, repeat, playing = false, loading = true, loop = loop, speed = speed)
        with(connect = true) { p ->
            p.setMediaItems(Track.playlist(reciter, s, from, to, repeat).map { item(it, s) })
            p.repeatMode = if (loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
            p.playbackParameters = PlaybackParameters(speed)
            p.prepare(); p.play()
        }
    }
    private fun item(t: Track, s: Surah) = MediaItem.Builder().setMediaId(t.id).setMediaMetadata(MediaMetadata.Builder().setTitle(if (t.ayah == 0) s.nameTr else "${s.nameTr} ${s.id}:${t.ayah}").setArtist(t.reciter.nameFr).setAlbumTitle(s.nameAr).build()).build()

    fun toggle() = with { p -> when { p.isPlaying -> p.pause(); p.playerError != null || p.playbackState == Player.STATE_IDLE -> { p.prepare(); p.play() }; p.playbackState == Player.STATE_ENDED -> { p.seekTo(0, 0); p.play() }; else -> p.play() } }
    fun pause() = with { it.pause() }
    fun stop() { _state.update { it.copy(surah = null, playing = false, loading = false, failed = false) }; with { it.stop(); it.clearMediaItems() } }
    fun next() = jump(1)
    fun previous() = jump(-1)
    /** Va au verset suivant ou précédent, en sautant les répétitions restantes. */
    private fun jump(d: Int) {
        val s = _state.value
        // La position vient du lecteur : l'état affiché peut avoir un temps de retard lors d'appuis rapprochés.
        with { p -> val now = p.currentMediaItem?.let { Track.parse(it.mediaId) }?.ayah ?: return@with; val target = (now + d).coerceIn(s.from, s.to); if (target != now) index(p, target)?.let { p.seekTo(it, 0); if (p.playerError != null) p.prepare(); p.play() } }
    }
    private fun index(p: Player, ayah: Int) = (0 until p.mediaItemCount).firstOrNull { Track.parse(p.getMediaItemAt(it).mediaId)?.ayah == ayah }

    fun setSpeed(v: Float) { _state.update { it.copy(speed = v) }; if (_state.value.active) with { it.playbackParameters = PlaybackParameters(v) } }
    fun setLoop(v: Boolean) { _state.update { it.copy(loop = v) }; if (_state.value.active) with { it.repeatMode = if (v) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF } }
    /** Applique un nouveau récitateur ou un nouveau nombre de répétitions à partir du verset en cours. */
    fun reload(reciter: Reciter = _state.value.reciter, repeat: Int = _state.value.repeat) {
        val s = _state.value; val surah = s.surah ?: return
        if (reciter == s.reciter && repeat == s.repeat) return
        _state.update { it.copy(reciter = reciter, repeat = repeat) }
        with { p ->
            val play = p.playWhenReady; val at = p.currentMediaItem?.let { Track.parse(it.mediaId) }?.ayah ?: s.ayah
            p.setMediaItems(Track.playlist(reciter, surah, s.from, s.to, repeat).map { item(it, surah) })
            index(p, at)?.let { p.seekTo(it, 0) }
            p.prepare(); p.playWhenReady = play
        }
    }
}
