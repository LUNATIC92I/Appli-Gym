package com.banaye.gym.reminders

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.banaye.data.*
import com.banaye.domain.*
import com.banaye.gym.MainActivity
import com.banaye.gym.R
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.time.*
import javax.inject.Inject
import javax.inject.Singleton

data class Notice(val title: String, val text: String, val screen: String)

/** Contenu des rappels, calculé au moment de l'envoi à partir des données réelles. Renvoie null s'il n'y a rien d'utile à dire. */
@Singleton class Messages @Inject constructor(private val dao: GymDao, private val accounts: Accounts, private val workouts: Workouts, private val catalog: Catalog, private val clock: Clock) {
    suspend fun of(r: Reminder): Notice? {
        val a = accounts.current.first() ?: return null; val today = LocalDate.now(clock); val zone = clock.zone; fun from(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
        return when (r) {
            Reminder.TRAINING -> { if (dao.countSince(a.id, from(today)) > 0) return null; val p = workouts.plan(dao.enrollmentNow(a.id), today); if (p != null && !p.finished && p.day == null) return null; val day = p?.day; if (day != null) Notice("${day.name} au programme", "${day.focus}. Environ ${Programs.minutes(day, catalog.byId)} minutes.", "accueil") else Notice("C'est l'heure de votre séance", "Choisissez une séance et commencez par un échauffement.", "accueil") }
            Reminder.RECOVERY -> { val n = dao.countSince(a.id, from(today.minusDays(1))) - dao.countSince(a.id, from(today)); if (n <= 0) null else Notice("Journée de récupération", "Vous vous êtes entraîné hier. Buvez, étirez-vous quelques minutes et visez une bonne nuit.", "accueil") }
            Reminder.DAILY -> { val log = dao.food(a.id, today.toEpochDay()).first(); val k = log.mapNotNull { catalog.foodById[it.foodId]?.nutrients(it.grams) }.total(); val w = dao.lastWeight(a.id) ?: return null; val plan = Energy.plan(a.sex, w, a.heightCm, a.age(today), a.activity, a.goal, a.customKcal); if (log.isEmpty()) Notice("Vos repas du jour", "Aucun repas noté aujourd'hui. Objectif : ${fr(plan.target.toDouble())} kcal.", "nutrition") else Notice("Point du jour", "${fr(k.kcal, 0)} kcal notées sur ${fr(plan.target.toDouble())}, dont ${fr(k.protein, 0)} g de protéines sur ${plan.protein}.", "nutrition") }
            Reminder.WEIGHT -> { val last = dao.lastWeighDay(a.id); val n = last?.let { today.toEpochDay() - it }; if (n == 0L) null else Notice("Pesée de la semaine", if (n == null) "Notez votre poids pour suivre votre évolution." else "Dernière pesée il y a $n jour${if (n > 1) "s" else ""}.", "suivi") }
            Reminder.MOTIVATION -> Notice("BUILD YOUR BODY. BUILD YOUR MIND.", phrases[(today.toEpochDay() % phrases.size).toInt()], "accueil")
        }
    }
    companion object { val phrases = listOf("Une séance courte vaut mieux qu'une séance annulée.", "La technique d'abord, la charge ensuite.", "Le repos fait partie de l'entraînement.", "Notez vos charges : ce que l'on mesure progresse.", "Échauffez-vous, même quand le temps manque.", "La régularité compte plus que l'intensité d'un seul jour.", "Une répétition propre vaut deux répétitions bâclées.") }
}

@Singleton class Scheduler @Inject constructor(@ApplicationContext private val context: Context, private val settings: SettingsRepository, private val dao: GymDao, private val clock: Clock) {
    private val alarms get() = context.getSystemService<AlarmManager>()!!
    fun createChannels() {
        val m = NotificationManagerCompat.from(context)
        fun ch(id: String, name: String, desc: String, importance: Int) = m.createNotificationChannel(NotificationChannel(id, name, importance).apply { description = desc })
        ch(REMINDERS, "Rappels", "Séances, récupération, objectifs, poids et encouragements", NotificationManager.IMPORTANCE_DEFAULT); ch(REST, "Fin de repos", "Signale la fin du temps de récupération", NotificationManager.IMPORTANCE_HIGH)
    }
    fun exact() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
    private fun set(at: Long, pi: PendingIntent) { try { if (exact()) { alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi); return } } catch (_: SecurityException) { }; alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
    private fun pending(action: String, code: Int) = PendingIntent.getBroadcast(context, code, Intent(context, ReminderReceiver::class.java).setAction(action), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    suspend fun replan() {
        val s = settings.get(); val days = s.accountId?.let { dao.enrollmentNow(it)?.days?.toSet() }?.takeIf { it.isNotEmpty() }
        for (r in Reminder.entries) { val a = s.alerts.getValue(r); val pi = pending(r.name, r.ordinal); val at = if (s.accountId == null || !a.enabled) null else next(a.copy(days = if (r == Reminder.TRAINING && days != null) days else a.days), ZonedDateTime.now(clock)); if (at == null) alarms.cancel(pi) else set(at.toInstant().toEpochMilli(), pi) }
    }
    fun rest(until: Long?) { val pi = pending(REST, 50); if (until == null) alarms.cancel(pi) else set(until, pi) }
    fun allowed() = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    fun post(id: Int, channel: String, n: Notice) {
        if (!allowed()) return
        val open = PendingIntent.getActivity(context, id, Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA, n.screen).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try { NotificationManagerCompat.from(context).notify(id, NotificationCompat.Builder(context, channel).setSmallIcon(R.drawable.ic_notification).setColor(0xFFFF6B00.toInt()).setContentTitle(n.title).setContentText(n.text).setStyle(NotificationCompat.BigTextStyle().bigText(n.text)).setContentIntent(open).setAutoCancel(true).build()) } catch (_: SecurityException) { }
    }
    companion object {
        const val REMINDERS = "rappels"; const val REST = "repos"
        fun next(a: Alert, now: ZonedDateTime): ZonedDateTime? = (0L..7L).map { now.toLocalDate().plusDays(it).atTime(a.hour, a.minute).atZone(now.zone) }.firstOrNull { it.dayOfWeek.value in a.days && it > now }
    }
}

/** Signal de fin de repos dans l'application : deux bips et une vibration, selon les réglages. */
@Singleton class Signal @Inject constructor(@ApplicationContext private val context: Context) {
    fun end(sound: Boolean, vibration: Boolean) {
        if (vibration) runCatching { val v = if (Build.VERSION.SDK_INT >= 31) context.getSystemService<VibratorManager>()!!.defaultVibrator else @Suppress("DEPRECATION") context.getSystemService<Vibrator>()!!; v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 260), -1)) }
        if (sound) runCatching { val t = ToneGenerator(AudioManager.STREAM_MUSIC, 80); t.startTone(ToneGenerator.TONE_PROP_BEEP2, 350); Handler(Looper.getMainLooper()).postDelayed({ t.release() }, 600) }
    }
}

@EntryPoint @InstallIn(SingletonComponent::class) interface ReminderEntry { fun messages(): Messages; fun scheduler(): Scheduler }
private fun BroadcastReceiver.work(c: Context, block: suspend (ReminderEntry) -> Unit) { val r: BroadcastReceiver.PendingResult? = goAsync(); val e = EntryPointAccessors.fromApplication(c.applicationContext, ReminderEntry::class.java); CoroutineScope(Dispatchers.Default).launch { try { withTimeoutOrNull(9_000) { block(e) } } finally { r?.finish() } } }

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val action = i.action ?: return
        work(c) { e -> if (action == Scheduler.REST) { if (!Foreground.active) e.scheduler().post(50, Scheduler.REST, Notice("Repos terminé", "La série suivante vous attend.", "seance")) } else { Reminder.entries.firstOrNull { it.name == action }?.let { r -> e.messages().of(r)?.let { e.scheduler().post(10 + r.ordinal, Scheduler.REMINDERS, it) } }; e.scheduler().replan() } }
    }
}
class ReplanReceiver : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { if (i.action in setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED)) work(c) { it.scheduler().replan() } } }
/** Vrai lorsque l'application est à l'écran : la fin de repos est alors signalée sur place. */
object Foreground { @Volatile var active = false }
