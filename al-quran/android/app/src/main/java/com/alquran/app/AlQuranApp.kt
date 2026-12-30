package com.alquran.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.alquran.app.reminders.Reminders
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class AlQuranApp : Application(), Configuration.Provider {
    @Inject lateinit var workers: HiltWorkerFactory
    override val workManagerConfiguration get() = Configuration.Builder().setWorkerFactory(workers).build()

    override fun onCreate() {
        super.onCreate()
        createChannels(this)
    }
    companion object {
        fun createChannels(c: android.content.Context) {
            c.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
                NotificationChannel(Reminders.PRAYER, c.getString(R.string.channel_prayer), NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(Reminders.PRACTICE, c.getString(R.string.channel_practice), NotificationManager.IMPORTANCE_DEFAULT),
            ))
        }
    }
}
