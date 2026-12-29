package com.hbh.academy

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.hbh.data.PreferencesRepository
import com.hbh.data.ServerConfig
import com.hbh.data.SyncWorker
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class HbhApp : Application(), Configuration.Provider {
    @Inject lateinit var workers: HiltWorkerFactory
    @Inject lateinit var prefs: PreferencesRepository
    @Inject lateinit var server: ServerConfig

    override val workManagerConfiguration: Configuration get() = Configuration.Builder().setWorkerFactory(workers).build()

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            combine(prefs.settings, prefs.session) { s, account -> s.autoSync && account != null && server.configured }
                .distinctUntilChanged().collect { SyncWorker.schedule(this@HbhApp, it) }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule { @Provides fun server() = ServerConfig(BuildConfig.API_URL) }
