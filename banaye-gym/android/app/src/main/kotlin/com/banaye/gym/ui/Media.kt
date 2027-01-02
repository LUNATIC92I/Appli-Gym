package com.banaye.gym.ui

import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.C as M
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.banaye.domain.Exercise

private fun poster(id: String) = "file:///android_asset/mouvements/$id.webp"
@Composable fun ExercisePoster(e: Exercise, modifier: Modifier = Modifier) = AsyncImage(poster(e.id), null, modifier.background(C.black), contentScale = ContentScale.Crop)
@Composable fun GroupImage(id: String, modifier: Modifier = Modifier) = AsyncImage("file:///android_asset/groupes/$id.webp", null, modifier.background(C.black), contentScale = ContentScale.Crop)

/** Animation du mouvement en boucle, avec pause et ralenti. L'image fixe reste visible tant que la première image n'est pas prête. */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable fun ExerciseVideo(e: Exercise, modifier: Modifier = Modifier, playing: Boolean = true, controls: Boolean = true) {
    val context = LocalContext.current; val motion = LocalMotion.current; var on by remember(e.id) { mutableStateOf(motion) }; var slow by remember { mutableStateOf(false) }; var ready by remember(e.id) { mutableStateOf(false) }; var failed by remember(e.id) { mutableStateOf(false) }
    val player = remember { ExoPlayer.Builder(context, DefaultRenderersFactory(context).setEnableDecoderFallback(true)).build().apply { repeatMode = Player.REPEAT_MODE_ONE; volume = 0f; trackSelectionParameters = trackSelectionParameters.buildUpon().setTrackTypeDisabled(M.TRACK_TYPE_AUDIO, true).build() } }
    DisposableEffect(player) { val l = object : Player.Listener { override fun onRenderedFirstFrame() { ready = true }; override fun onPlayerError(error: androidx.media3.common.PlaybackException) { failed = true } }; player.addListener(l); onDispose { player.removeListener(l); player.release() } }
    LaunchedEffect(e.id) { player.setMediaItem(MediaItem.fromUri("asset:///mouvements/${e.id}.mp4")); player.prepare() }
    LaunchedEffect(on, playing) { player.playWhenReady = on && playing }; LaunchedEffect(slow) { player.setPlaybackSpeed(if (slow) .5f else 1f) }
    LifecycleStartEffect(player) { player.playWhenReady = on && playing; onStopOrDispose { player.playWhenReady = false } }
    Box(modifier.background(C.black).semantics { contentDescription = "Animation : ${e.name}" }) {
        AndroidView({ TextureView(it).also(player::setVideoTextureView) }, Modifier.matchParentSize())
        androidx.compose.animation.AnimatedVisibility(!ready || failed, Modifier.matchParentSize(), enter = fadeIn(), exit = fadeOut()) { ExercisePoster(e, Modifier.fillMaxSize()) }
        if (controls && !failed) Row(Modifier.align(Alignment.BottomEnd).padding(10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Box(Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(if (slow) C.orange else Color(0xB3101010)).press({ slow = !slow }, "Ralenti").padding(horizontal = 16.dp), Alignment.Center) { Text("Ralenti", style = T.label, color = if (slow) C.black else C.white) }
            IconBtn(if (on) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (on) "Mettre l'animation en pause" else "Lire l'animation", bg = Color(0xB3101010)) { on = !on }
        }
    }
}
