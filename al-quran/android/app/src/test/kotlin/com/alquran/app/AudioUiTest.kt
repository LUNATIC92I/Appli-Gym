package com.alquran.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.test.utils.FakeClock
import androidx.media3.test.utils.FakeMediaSourceFactory
import androidx.media3.test.utils.TestExoPlayerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.alquran.app.audio.AudioController
import com.alquran.app.audio.Track
import com.alquran.data.*
import com.github.takahirom.roborazzi.captureRoboImage
import dagger.hilt.android.testing.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import javax.inject.Inject

/** Commandes d'écoute de l'interface, reliées à un vrai lecteur ExoPlayer alimenté par une source factice. */
@androidx.annotation.OptIn(UnstableApi::class)
@HiltAndroidTest
@UninstallModules(AppModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class, qualifiers = "fr-w392dp-h850dp-420dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AudioUiTest {
    private val tick = FakeClock(false); private lateinit var player: Player
    @BindValue @JvmField val audio = AudioController(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)) { player }
    @get:Rule(order = 0) val hilt = HiltAndroidRule(this)
    @get:Rule(order = 1) val setup = object : ExternalResource() {
        override fun before() {
            hilt.inject(); WorkManagerTestInitHelper.initializeTestWorkManager(RuntimeEnvironment.getApplication())
            player = TestExoPlayerBuilder(RuntimeEnvironment.getApplication()).setClock(tick).setMediaSourceFactory(FakeMediaSourceFactory()).build(); runBlocking { settings.update { Settings(onboarded = true) } }
        }
        override fun after() = player.release()
    }
    @get:Rule(order = 2) val ui = createAndroidComposeRule<MainActivity>()
    @Inject lateinit var settings: SettingsRepository

    private fun until(f: () -> Boolean) = ui.waitUntil(10_000) { tick.advanceTime(1); ui.waitForIdle(); f() }
    private fun click(m: SemanticsMatcher) { until { ui.onAllNodes(m).fetchSemanticsNodes().isNotEmpty() }; ui.onAllNodes(m).onFirst().performSemanticsAction(SemanticsActions.OnClick) }
    private fun icon(s: String) = click(hasContentDescription(s) and hasClickAction())
    private fun track() = player.currentMediaItem?.let { Track.parse(it.mediaId) }

    @Test fun ecoute_depuis_la_lecture() {
        click(hasText("Coran") and hasClickAction()); click(hasTestTag("surah_1")); icon("Écouter la sourate")
        until { track()?.ayah == 1 && ui.onAllNodesWithTag("audio_bar").fetchSemanticsNodes().isNotEmpty() }; assertEquals(7, player.mediaItemCount); assertTrue(player.playWhenReady)
        icon("Verset suivant"); until { audio.state.value.ayah == 2 }; until { ui.onAllNodesWithText("Al-Fatihah, verset 2").fetchSemanticsNodes().isNotEmpty() }
        ui.onRoot().captureRoboImage("build/shots/64-ecoute.png")
        click(hasTestTag("verse_2")); click(hasText("Répéter ce verset")); until { player.mediaItemCount == 1 && track()?.ayah == 2 }; assertEquals(Player.REPEAT_MODE_ALL, player.repeatMode)
        icon("Arrêter"); until { ui.onAllNodesWithTag("audio_bar").fetchSemanticsNodes().isEmpty() }; assertEquals(0, player.mediaItemCount)
    }
}
