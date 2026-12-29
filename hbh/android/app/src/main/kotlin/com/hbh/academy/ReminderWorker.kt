package com.hbh.academy

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.*
import com.hbh.academy.common.LearnerStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Un rappel par jour au plus, et aucun si l'objectif du jour est déjà atteint. */
@HiltWorker
class ReminderWorker @AssistedInject constructor(@Assisted private val context: Context, @Assisted params: WorkerParameters, private val store: LearnerStore) : CoroutineWorker(context, params) {
    @SuppressLint("MissingPermission")
    override suspend fun doWork(): Result {
        val l = store.state.filterNotNull().first()
        if (l.todayMinutes >= l.profile.minutesPerDay) return Result.success()
        val allowed = android.os.Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return Result.success()
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("daily", context.getString(R.string.daily_reminder), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val text = if (l.dueCount > 0) context.getString(R.string.why_due, l.dueCount.toString()) else context.getString(R.string.reminder_text)
        NotificationManagerCompat.from(context).notify(1, NotificationCompat.Builder(context, "daily").setSmallIcon(com.hbh.design.R.drawable.ic_learn).setContentTitle(context.getString(R.string.reminder_title)).setContentText(text).setContentIntent(open).setAutoCancel(true).build())
        return Result.success()
    }

    companion object {
        fun schedule(context: Context, on: Boolean, hour: Int) {
            val wm = WorkManager.getInstance(context)
            if (!on) { wm.cancelUniqueWork("hbh-reminder"); return }
            val now = LocalDateTime.now()
            var next = now.toLocalDate().atTime(hour, 0)
            if (!next.isAfter(now)) next = next.plusDays(1)
            wm.enqueueUniquePeriodicWork("hbh-reminder", ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS).setInitialDelay(Duration.between(now, next).toMinutes(), TimeUnit.MINUTES).build())
        }
    }
}
