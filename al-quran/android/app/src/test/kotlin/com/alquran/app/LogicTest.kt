package com.alquran.app

import androidx.media3.common.Player
import androidx.media3.test.utils.FakeClock
import androidx.media3.test.utils.FakeMediaSourceFactory
import androidx.media3.test.utils.TestExoPlayerBuilder
import com.alquran.app.audio.AudioController
import com.alquran.app.audio.Track
import com.alquran.app.reminders.*
import com.alquran.app.ui.MemorizeViewModel
import com.alquran.app.ui.readNBytesCompat
import com.alquran.app.ui.smooth
import com.alquran.data.Place
import com.alquran.data.Settings
import com.alquran.domain.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class)
class LogicTest {
    private val r = Reciters.all.first(); private val ikhlas = Surah(112, "الإخلاص", "Al-Ikhlas", "Le monothéisme pur", true, 22, 4, 6222, 604, 30)
    private val ndjamena = Place("N'Djamena", "TD", 12.11, 15.05, "Africa/Ndjamena")

    @Test fun liste_de_lecture() {
        val p = Track.playlist(r, ikhlas, 1, 4, 3); assertEquals(1 + 12, p.size); assertEquals(1 to 1, p[0].file); assertEquals(112 to 1, p[1].file); assertEquals(p, p.map { Track.parse(it.id) })
        assertEquals(listOf(3), Track.playlist(r, ikhlas, 3, 3, 1).map { it.ayah })
        assertEquals(7, Track.playlist(r, ikhlas.copy(id = 1, ayahCount = 7), 1, 7, 1).size)
        for (bad in listOf("", "x/1/1/0", "alafasy/115/1/0", "alafasy/1/999/0", "https://exemple.org/a.mp3")) assertNull(Track.parse(bad))
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private val tick = FakeClock(false)
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun player(): Player = TestExoPlayerBuilder(RuntimeEnvironment.getApplication()).setClock(tick).setMediaSourceFactory(FakeMediaSourceFactory()).build()

    @Test fun lecteur_pilote_par_l_interface() {
        val p = player(); val a = AudioController(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)) { p }
        a.play(ikhlas, r, repeat = 2, speed = 1.25f); assertEquals(9, p.mediaItemCount); assertTrue(p.playWhenReady); assertEquals(1.25f, p.playbackParameters.speed)
        fun ayah() = Track.parse(p.currentMediaItem!!.mediaId)!!.ayah
        fun idle() { repeat(5) { ShadowLooper.idleMainLooper(); tick.advanceTime(1); Thread.sleep(5) }; ShadowLooper.idleMainLooper() }
        idle(); assertEquals(0, a.state.value.ayah)
        a.next(); idle(); assertEquals(1, ayah())
        a.next(); idle(); assertEquals(2, ayah())
        assertEquals(2, a.state.value.ayah)
        a.previous(); idle(); assertEquals(1, ayah())
        a.next(); a.next(); idle(); val at = ayah(); a.reload(repeat = 1); idle(); assertEquals(5, p.mediaItemCount); assertEquals(at, ayah())
        a.reload(reciter = Reciters.of("husary")); idle(); assertEquals("husary", Track.parse(p.currentMediaItem!!.mediaId)!!.reciter.id); assertEquals(at, ayah())
        a.setLoop(true); idle(); assertEquals(Player.REPEAT_MODE_ALL, p.repeatMode); a.pause(); idle(); assertFalse(p.playWhenReady); a.toggle(); idle(); assertTrue(p.playWhenReady)
        a.stop(); idle(); assertFalse(a.state.value.active); assertEquals(0, p.mediaItemCount); p.release()
    }
    @Test fun echec_de_connexion_signale() { val a = AudioController(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)) { error("service absent") }; a.play(ikhlas, r); ShadowLooper.idleMainLooper(); assertTrue(a.state.value.failed) }

    private val now = Instant.parse("2027-01-10T09:00:00Z"); private val utc = ZoneOffset.UTC
    @Test fun aucun_rappel_sans_choix() = assertTrue(ReminderPlan.compute(Settings(place = ndjamena), now, utc).isEmpty())
    @Test fun rappels_de_priere() {
        val s = Settings(place = ndjamena, prayerAlerts = setOf(Prayer.DHUHR, Prayer.FAJR), preMinutes = 10); val p = ReminderPlan.compute(s, now, utc)
        assertEquals(8, p.size); assertEquals(p.size, p.map { it.id }.toSet().size); assertTrue(p.all { it.at > now && it.id < ReminderPlan.MAX_ID })
        val d = p.first { it.kind == ReminderKind.PRAYER }; assertEquals(Prayer.DHUHR, d.prayer); assertEquals(PrayerCalculator.day(12.11, 15.05, LocalDate.of(2027, 1, 10), Method.MWL, false).times[Prayer.DHUHR], d.at)
        assertEquals(d.at.minusSeconds(600), p.first { it.kind == ReminderKind.BEFORE }.at)
        assertTrue("sans lieu, aucun horaire", ReminderPlan.compute(s.copy(place = null), now, utc).isEmpty())
    }
    @Test fun rappels_quotidiens_a_l_heure_locale() {
        val paris = ZoneId.of("Europe/Paris"); val p = ReminderPlan.compute(Settings(readingAt = 20 * 60 + 15, morningAt = 7 * 60), Instant.parse("2027-03-27T12:00:00Z"), paris)
        assertEquals(4, p.size); p.filter { it.kind == ReminderKind.READING }.forEach { assertEquals(LocalTime.of(20, 15), it.at.atZone(paris).toLocalTime()) }; p.filter { it.kind == ReminderKind.MORNING }.forEach { assertEquals("changement d'heure compris", LocalTime.of(7, 0), it.at.atZone(paris).toLocalTime()) }
    }
    @Test fun boussole_sans_saut_au_nord() { assertTrue(smooth(359f, 1f).let { it > 359f || it < 1f }); var x = 350f; repeat(60) { x = smooth(x, 10f) }; assertEquals(10f, x, .5f) }
    @Test fun passages_de_memorisation() {
        val v = (1..12).map { n -> Verse(Ayah(n, 78, n, "كلمة ".repeat(if (n == 6) 70 else 4).trim(), "", 1, 30, 1, 0), "", "") }; val p = MemorizeViewModel.split(v)
        assertEquals(v, p.flatten()); assertTrue(p.all { it.size <= 5 }); assertEquals(1, p.first { x -> x.any { it.ayah.number == 6 } }.size)
    }
    @Test fun fichier_trop_gros_refuse() { assertEquals(10, ByteArray(10).inputStream().readNBytesCompat(10).size); assertThrows(IllegalArgumentException::class.java) { ByteArray(20000).inputStream().readNBytesCompat(100) } }
    @Test fun adresse_audio_calculee_par_le_service() {
        val dir = java.nio.file.Files.createTempDirectory("son").toFile(); val store = com.alquran.data.AudioStore(dir, okhttp3.OkHttpClient())
        fun item(id: String, uri: String? = null) = androidx.media3.common.MediaItem.Builder().setMediaId(id).setUri(uri).build()
        assertEquals("https://everyayah.com/data/Alafasy_128kbps/112003.mp3", com.alquran.app.audio.PlayerService.resolve(item("alafasy/112/3/0", "https://exemple.org/autre.mp3"), store)!!.localConfiguration!!.uri.toString())
        assertEquals("https://everyayah.com/data/Alafasy_128kbps/001001.mp3", com.alquran.app.audio.PlayerService.resolve(item("alafasy/112/0/0"), store)!!.localConfiguration!!.uri.toString())
        assertNull(com.alquran.app.audio.PlayerService.resolve(item("inconnu", "https://exemple.org/autre.mp3"), store)); dir.deleteRecursively()
    }
    @Test fun commandes_sans_lecture_en_cours() { var opened = 0; val a = AudioController(CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)) { opened++; error("inattendu") }; a.stop(); a.pause(); a.next(); a.setSpeed(2f); ShadowLooper.idleMainLooper(); assertEquals(0, opened); assertFalse(a.state.value.failed) }
}
