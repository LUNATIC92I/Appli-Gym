package com.banaye.data

import android.app.Application
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.banaye.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.*

@RunWith(RobolectricTestRunner::class) @Config(application = Application::class)
class DataTest {
    @get:Rule val tmp = TemporaryFolder()
    private class Tick(var t: Instant) : Clock() { override fun getZone(): ZoneId = ZoneId.of("Africa/Ndjamena"); override fun withZone(z: ZoneId) = this; override fun instant() = t; fun plus(s: Long) { t = t.plusSeconds(s) } }
    private val clock = Tick(Instant.parse("2027-01-06T17:00:00Z")); private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var db: GymDatabase; private lateinit var dao: GymDao; private lateinit var settings: SettingsRepository; private lateinit var accounts: Accounts; private lateinit var catalog: Catalog; private lateinit var workouts: Workouts; private lateinit var photos: PhotoStore
    @Before fun up() { val c = RuntimeEnvironment.getApplication(); db = Room.inMemoryDatabaseBuilder(c, GymDatabase::class.java).build(); dao = db.dao; settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "t.preferences_pb") }); photos = PhotoStore(c); catalog = Catalog(c); accounts = Accounts(dao, settings, photos, clock); workouts = Workouts(dao, catalog, clock) }
    @After fun down() { db.close(); scope.cancel() }
    private val reg = Registration("Mariam.Test@Exemple.org", "muscle2027", "Mariam", "Test", LocalDate.of(1998, 5, 2), Sex.FEMALE, 168.0, 64.0, Level.BEGINNER, Goal.FITNESS, Activity.LIGHT, 62.0)
    private suspend fun user() = (accounts.register(reg) as AuthResult.Ok).id

    @Test fun inscription_connexion_et_mot_de_passe(): Unit = runBlocking {
        val id = user(); val a = dao.accountNow(id)!!; assertEquals("mariam.test@exemple.org", a.email); assertFalse(a.passwordHash.contains("muscle")); assertEquals(64.0, dao.lastWeight(id)!!, .0); assertEquals(id, accounts.current.first()!!.id); assertEquals(28, a.age(LocalDate.of(2027, 1, 6)))
        assertTrue(accounts.register(reg) is AuthResult.Refused); assertTrue(accounts.register(reg.copy(email = "x@y.fr", password = "court")) is AuthResult.Refused)
        accounts.logout(); assertNull(accounts.current.first()); assertTrue(accounts.login("mariam.test@exemple.org", "faux12345") is AuthResult.Refused); assertEquals(AuthResult.Ok(id), accounts.login(" Mariam.Test@exemple.org ", "muscle2027"))
        assertTrue(accounts.changePassword(a, "mauvais1", "nouveau2027") is AuthResult.Refused); assertTrue(accounts.changePassword(a, "muscle2027", "nouveau2027") is AuthResult.Ok); assertTrue(accounts.login(a.email, "muscle2027") is AuthResult.Refused); assertTrue(accounts.login(a.email, "nouveau2027") is AuthResult.Ok)
    }
    @Test fun blocage_apres_cinq_essais() = runBlocking { user(); repeat(5) { accounts.login(reg.email, "faux12345") }; assertTrue((accounts.login(reg.email, reg.password) as AuthResult.Refused).message.startsWith("Trop d'essais")); clock.plus(31); assertTrue(accounts.login(reg.email, reg.password) is AuthResult.Ok) }
    @Test fun seance_complete_bilan_et_progression() = runBlocking {
        val id = user(); val items = listOf(Prescription("developpe_couche", 2, 8, 10, 90), Prescription("gainage", 1, 30, 30, 45))
        val first = workouts.start(id, "Essai", items); var s = dao.sessionNow(first)!!; assertEquals(3, s.sets.size); assertEquals(first, dao.running(id).first()!!.session.id)
        for (x in s.sets) { clock.plus(120); dao.update(x.copy(done = true, doneAt = clock.millis(), weight = if (x.exerciseId == "gainage") 0.0 else 40.0, reps = if (x.exerciseId == "gainage") 0 else 10, seconds = if (x.exerciseId == "gainage") 30 else 0)) }
        assertTrue(workouts.finish(first, 64.0)); s = dao.sessionNow(first)!!; assertEquals(360, s.session.seconds); assertEquals(800.0, s.session.volume, .0); assertTrue(s.session.calories in 20..40); assertNull(dao.running(id).first()); assertTrue(workouts.summary(first)!!.records.isEmpty())
        clock.plus(86_400 * 2); val second = workouts.start(id, "Essai", items); s = dao.sessionNow(second)!!; assertEquals("charge augmentée après deux séries au maximum", 42.5, s.sets.first { it.exerciseId == "developpe_couche" }.weight, .0)
        val x = s.sets.first(); clock.plus(60); dao.update(x.copy(done = true, doneAt = clock.millis(), reps = 8)); workouts.finish(second, 64.0); val b = workouts.summary(second)!!; assertEquals("Charge la plus lourde", b.records.single().kind); assertEquals(800.0, b.previousVolume!!, .0); assertEquals(2, dao.history(id).first().size)
    }
    @Test fun seance_vide_ou_oubliee() = runBlocking { val id = user(); val a = workouts.start(id, "Vide", listOf(Prescription("crunch", 2, 10, 12, 30))); assertFalse(workouts.finish(a, 64.0)); assertNull(dao.sessionNow(a)); val b = workouts.start(id, "Oubliée", listOf(Prescription("crunch", 2, 10, 12, 30))); val x = dao.sessionNow(b)!!.sets.first(); clock.plus(60); dao.update(x.copy(done = true, doneAt = clock.millis(), reps = 10)); clock.plus(40_000); workouts.finish(b, 64.0); assertEquals(660, dao.sessionNow(b)!!.session.seconds) }
    @Test fun calendrier_du_programme() {
        val p = catalog.program("fitness_beginner")!!; val e = Enrollment(1, p.id, LocalDate.of(2027, 1, 4).toEpochDay(), "1,3,5"); val wed = workouts.plan(e, LocalDate.of(2027, 1, 6))!!; assertEquals(1, wed.index); assertEquals("Full body B", wed.day!!.name); assertEquals(LocalDate.of(2027, 1, 8), wed.next); assertEquals(1, wed.week)
        val tue = workouts.plan(e, LocalDate.of(2027, 1, 12))!!; assertNull(tue.day); assertEquals(2, tue.week); val end = workouts.plan(e, LocalDate.of(2027, 3, 2))!!; assertTrue(end.finished && end.day == null && end.next == null); assertNull(workouts.plan(null, LocalDate.of(2027, 1, 6)))
    }
    @Test fun profil_de_demonstration_puis_suppression(): Unit = runBlocking {
        val id = accounts.openDemo(catalog); assertEquals(id, accounts.openDemo(catalog)); val h = dao.history(id).first(); assertTrue("${h.size}", h.size in 28..33); assertEquals(9, dao.body(id).first().size); assertTrue(h.all { it.session.seconds in 1800..7200 && it.session.calories in 150..900 }); assertTrue(accounts.login("demo@exemple.invalid", "") is AuthResult.Refused)
        accounts.delete(accounts.current.first()!!); assertNull(accounts.current.first()); assertTrue(dao.history(id).first().isEmpty()); assertTrue(dao.body(id).first().isEmpty())
    }
    @Test fun reglages_conserves() = runBlocking { settings.update { s -> s.copy(restSound = false, alerts = s.alerts + (Reminder.WEIGHT to Alert(true, 7, 15, setOf(1, 4)))) }; val s = settings.get(); assertFalse(s.restSound); assertEquals(Alert(true, 7, 15, setOf(1, 4)), s.alerts[Reminder.WEIGHT]); assertFalse(s.alerts.getValue(Reminder.TRAINING).enabled) }
    @Test fun chaque_aliment_et_exercice_des_contenus_existe() { for (m in Menus.all) for (p in m.portions) assertTrue(p.foodId, p.foodId in catalog.foodById); for (p in catalog.programs) for (i in p.days.flatMap { it.items }) assertTrue(i.exerciseId in catalog.byId) }
}
