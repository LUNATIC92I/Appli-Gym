package com.banaye.gym

import android.app.Application
import com.banaye.data.Catalog
import com.banaye.gym.reminders.Scheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.*
import javax.inject.Inject

@HiltAndroidApp class BanayeApp : Application() {
    @Inject lateinit var scheduler: Scheduler
    @Inject lateinit var catalog: Catalog
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    override fun onCreate() { super.onCreate(); scheduler.createChannels(); scope.launch { catalog.preload(); scheduler.replan() } }
}
