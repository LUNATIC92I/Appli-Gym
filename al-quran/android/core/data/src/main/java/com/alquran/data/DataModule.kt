package com.alquran.data

import android.content.Context
import androidx.work.WorkManager
import com.alquran.data.content.ContentDatabase
import com.alquran.data.user.UserDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/** Séparé pour que les tests puissent fixer la date. Le fuseau est relu à chaque appel. */
@Module @InstallIn(SingletonComponent::class)
object ClockModule {
    @Provides @Singleton fun clock(): Clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.systemDefault()
        override fun withZone(z: ZoneId): Clock = system(z)
        override fun instant(): Instant = Instant.ofEpochMilli(System.currentTimeMillis())
    }
}

@Module @InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton fun contentDb(@ApplicationContext c: Context) = ContentDatabase.open(c)
    @Provides @Singleton fun userDb(@ApplicationContext c: Context) = UserDatabase.open(c)
    @Provides @Singleton fun settings(@ApplicationContext c: Context) = SettingsRepository(c)
    @Provides @Singleton fun content(db: ContentDatabase) = ContentRepository(db.dao())
    @Provides @Singleton fun user(db: UserDatabase, s: SettingsRepository, clock: Clock) = UserRepository(db, s, clock)
    @Provides @Singleton fun http(): OkHttpClient = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { it.proceed(it.request().newBuilder().header("User-Agent", "AL-QURAN-Android").build()) }.build()
    @Provides @Singleton fun api(http: OkHttpClient): TafsirApi = Retrofit.Builder().baseUrl(TafsirRepository.HOSTS.first()).client(http)
        .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType())).build().create(TafsirApi::class.java)
    @Provides @Singleton fun tafsir(c: ContentDatabase, u: UserDatabase, api: TafsirApi) = TafsirRepository(c.dao(), u.dao(), api)
    @Provides @Singleton fun metals(http: OkHttpClient, u: UserDatabase, clock: Clock) = MetalRepository(u.dao(), http, clock)
    @Provides @Singleton fun audio(@ApplicationContext c: Context, http: OkHttpClient) = AudioStore(File(c.filesDir, "audio"), http)
    @Provides @Singleton fun downloads(@ApplicationContext c: Context) = Downloads(WorkManager.getInstance(c))
}
