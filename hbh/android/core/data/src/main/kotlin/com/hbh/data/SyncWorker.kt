package com.hbh.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.*
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class SyncWorker @AssistedInject constructor(@Assisted context: Context, @Assisted params: WorkerParameters, private val sync: SyncRepository) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = when (val o = sync.sync()) {
        is Outcome.Ok -> Result.success()
        is Outcome.Failed -> if (o.reason in setOf(Reason.OFFLINE, Reason.SERVER, Reason.UNAVAILABLE, Reason.LIMIT) && runAttemptCount < 5) Result.retry() else Result.failure()
    }

    companion object {
        private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) { wm.cancelUniqueWork("hbh-sync"); return }
            wm.enqueueUniquePeriodicWork(
                "hbh-sync", ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(online).setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES).build(),
            )
        }

        fun now(context: Context) = WorkManager.getInstance(context).enqueueUniqueWork(
            "hbh-sync-now", ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).build(),
        )
    }
}
