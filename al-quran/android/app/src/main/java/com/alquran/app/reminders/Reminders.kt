package com.alquran.app.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.alquran.app.MainActivity
import com.alquran.app.R
import com.alquran.app.ui.prayerName
import com.alquran.data.Settings
import com.alquran.data.SettingsRepository
import com.alquran.domain.Prayer
import com.alquran.domain.PrayerCalculator
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class ReminderKind { PRAYER, BEFORE, READING, MORNING, EVENING }
data class Planned(val id: Int, val kind: ReminderKind, val prayer: Prayer?, val at: Instant, val prayerAt: Instant? = null)

object ReminderPlan {
    private const val SLOTS = 16
    const val MAX_ID = 3 * SLOTS
    /** Rappels des prochaines 48 heures. Liste vide tant que rien n'a été choisi. Fonction pure, testée séparément. */
    fun compute(s: Settings, now: Instant, device: ZoneId): List<Planned> {
        val out = mutableListOf<Planned>()
        s.place?.takeIf { s.prayerAlerts.isNotEmpty() }?.let { p ->
            val zone = runCatching { ZoneId.of(p.tz) }.getOrDefault(device); val today = now.atZone(zone).toLocalDate()
            for (d in 0L..2L) {
                val date = today.plusDays(d); val slot = (date.toEpochDay() % 3).toInt() * SLOTS
                val times = PrayerCalculator.day(p.lat, p.lon, date, s.method, s.hanafi, s.offsets).times
                for (pr in s.prayerAlerts) {
                    if (pr == Prayer.SUNRISE) continue
                    val at = times.getValue(pr)
                    out += Planned(slot + pr.ordinal, ReminderKind.PRAYER, pr, at)
                    if (s.preMinutes > 0) out += Planned(slot + 6 + pr.ordinal, ReminderKind.BEFORE, pr, at.minusSeconds(60L * s.preMinutes), at)
                }
            }
        }
        val local = now.atZone(device).toLocalDate()
        listOf(Triple(s.readingAt, ReminderKind.READING, 12), Triple(s.morningAt, ReminderKind.MORNING, 13), Triple(s.eveningAt, ReminderKind.EVENING, 14)).forEach { (minute, kind, n) ->
            if (minute != null) for (d in 0L..2L) local.plusDays(d).let { date -> out += Planned((date.toEpochDay() % 3).toInt() * SLOTS + n, kind, null, ZonedDateTime.of(date, java.time.LocalTime.of(minute / 60, minute % 60), device).toInstant()) }
        }
        return out.filter { it.at > now && it.at <= now.plusSeconds(48 * 3600) }.sortedBy { it.at }
    }
}

@Singleton
class Reminders @Inject constructor(@ApplicationContext private val context: Context, private val settings: SettingsRepository, private val clock: Clock) {
    private val alarms get() = context.getSystemService(AlarmManager::class.java)
    fun exactAllowed() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()

    /** Efface puis replace toutes les alarmes. */
    @SuppressLint("MissingPermission") // la permission est vérifiée par exactAllowed()
    suspend fun replan() {
        val s = settings.get(); val plan = ReminderPlan.compute(s, clock.instant(), ZoneId.systemDefault())
        for (i in 0 until ReminderPlan.MAX_ID) PendingIntent.getBroadcast(context, i, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { alarms.cancel(it); it.cancel() }
        val exact = exactAllowed()
        plan.forEach { p ->
            val pi = PendingIntent.getBroadcast(context, p.id, Intent(context, ReminderReceiver::class.java).putExtra("kind", p.kind.name).putExtra("prayer", p.prayer?.name).putExtra("at", p.at.toEpochMilli()).putExtra("prayerAt", p.prayerAt?.toEpochMilli() ?: 0L).putExtra("tz", s.place?.tz),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.at.toEpochMilli(), pi) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, p.at.toEpochMilli(), pi)
        }
        val work = WorkManager.getInstance(context)
        if (plan.isEmpty()) work.cancelUniqueWork("replan")
        else work.enqueueUniquePeriodicWork("replan", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<ReplanWorker>(12, TimeUnit.HOURS).build())
    }

    companion object {
        const val PRAYER = "prayer"; const val PRACTICE = "practice"
        fun allowed(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }
}

@HiltWorker
class ReplanWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, private val reminders: Reminders) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result { reminders.replan(); return Result.success() }
}

private fun BroadcastReceiver.async(f: suspend () -> Unit) { val r: BroadcastReceiver.PendingResult? = goAsync(); CoroutineScope(Dispatchers.Default).launch { try { f() } finally { r?.finish() } } }

/** Redémarrage, mise à jour, changement d'heure ou de fuseau. */
@AndroidEntryPoint
class ReplanReceiver : BroadcastReceiver() {
    @Inject lateinit var reminders: Reminders
    override fun onReceive(c: Context, i: Intent) { if (i.action in ACTIONS) async { reminders.replan() } }
    private companion object { val ACTIONS = setOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED) }
}

@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var reminders: Reminders
    @Inject lateinit var clock: Clock
    override fun onReceive(context: Context, i: Intent) {
        val kind = runCatching { ReminderKind.valueOf(i.getStringExtra("kind")!!) }.getOrNull() ?: return
        // Un rappel livré très en retard (appareil éteint) n'a plus de sens.
        if (clock.millis() - i.getLongExtra("at", 0) < 30 * 60_000) show(context, kind, i)
        async { reminders.replan() }
    }
    @SuppressLint("MissingPermission")
    private fun show(app: Context, kind: ReminderKind, i: Intent) {
        if (!Reminders.allowed(app)) return
        val c = ContextCompat.getContextForLanguage(app)
        val prayer = i.getStringExtra("prayer")?.let { Prayer.valueOf(it) }
        val zone = i.getStringExtra("tz")?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        fun hour(ms: Long) = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT).format(Instant.ofEpochMilli(ms).atZone(zone))
        val (title, text) = when (kind) {
            ReminderKind.PRAYER -> c.getString(R.string.notif_prayer, c.getString(prayerName(prayer!!))) to c.getString(R.string.notif_prayer_text, hour(i.getLongExtra("at", 0)))
            ReminderKind.BEFORE -> c.getString(R.string.notif_before, c.getString(prayerName(prayer!!))) to c.getString(R.string.notif_prayer_text, hour(i.getLongExtra("prayerAt", 0)))
            ReminderKind.READING -> c.getString(R.string.notif_reading) to c.getString(R.string.notif_reading_text)
            ReminderKind.MORNING -> c.getString(R.string.notif_morning) to c.getString(R.string.notif_dhikr_text)
            ReminderKind.EVENING -> c.getString(R.string.notif_evening) to c.getString(R.string.notif_dhikr_text)
        }
        val open = PendingIntent.getActivity(app, 100 + kind.ordinal, Intent(app, MainActivity::class.java).putExtra("open", kind.name).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        NotificationManagerCompat.from(app).notify(kind.ordinal, NotificationCompat.Builder(app, if (prayer != null) Reminders.PRAYER else Reminders.PRACTICE)
            .setSmallIcon(R.drawable.ic_notification).setColor(app.getColor(R.color.deep_green)).setContentTitle(title).setContentText(text).setContentIntent(open).setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER).setPriority(if (prayer != null) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT).build())
    }
}
