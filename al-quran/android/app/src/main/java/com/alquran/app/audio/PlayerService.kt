package com.alquran.app.audio

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.alquran.app.MainActivity
import com.alquran.data.AudioStore
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject

/** Lecture en arrière-plan, avec commandes sur l'écran verrouillé. */
@AndroidEntryPoint
@OptIn(UnstableApi::class)
class PlayerService : MediaSessionService() {
    @Inject lateinit var store: AudioStore
    private var session: MediaSession? = null
    private var cache: SimpleCache? = null

    override fun onCreate() {
        super.onCreate()
        // Cache d'écoute en ligne : un verset répété n'est téléchargé qu'une fois.
        val c = SimpleCache(File(cacheDir, "ecoute"), LeastRecentlyUsedCacheEvictor(150L * 1024 * 1024), StandaloneDatabaseProvider(this)).also { cache = it }
        val source = DefaultDataSource.Factory(this, CacheDataSource.Factory().setCache(c).setUpstreamDataSourceFactory(androidx.media3.datasource.DefaultHttpDataSource.Factory().setUserAgent("AL-QURAN-Android")).setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR))
        val player = ExoPlayer.Builder(this).setMediaSourceFactory(DefaultMediaSourceFactory(source))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            .setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_NETWORK).build()
        session = MediaSession.Builder(this, player).setCallback(Resolver(store))
            .setSessionActivity(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build()
    }
    override fun onGetSession(info: MediaSession.ControllerInfo) = session
    override fun onTaskRemoved(rootIntent: Intent?) { session?.player?.let { if (!it.playWhenReady || it.mediaItemCount == 0) stopSelf() } }
    override fun onDestroy() {
        session?.run { player.release(); release() }; session = null; cache?.release(); cache = null
        super.onDestroy()
    }

    /** L'adresse du fichier est calculée ici, jamais acceptée d'un autre programme. */
    class Resolver(private val store: AudioStore) : MediaSession.Callback {
        override fun onAddMediaItems(s: MediaSession, c: MediaSession.ControllerInfo, items: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> =
            Futures.immediateFuture(items.mapNotNull { resolve(it, store) }.toMutableList())
    }
    companion object {
        fun resolve(item: MediaItem, store: AudioStore): MediaItem? = Track.parse(item.mediaId)?.let { t ->
            val (s, a) = t.file
            item.buildUpon().setUri(store.local(t.reciter, s, a)?.let { android.net.Uri.fromFile(it) } ?: android.net.Uri.parse(t.reciter.url(s, a))).build()
        }
    }
}
