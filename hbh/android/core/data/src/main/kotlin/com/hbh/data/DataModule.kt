package com.hbh.data

import android.content.Context
import androidx.room.Room
import dagger.Binds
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
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton fun database(@ApplicationContext c: Context): HbhDatabase = Room.databaseBuilder(c, HbhDatabase::class.java, "hbh.db").build()
    @Provides fun learning(db: HbhDatabase) = db.learning()
    @Provides fun production(db: HbhDatabase) = db.production()
    @Provides fun clock(): Clock = Clock.systemDefaultZone()

    @Provides @Singleton
    fun api(prefs: PreferencesRepository, server: ServerConfig): HbhApi {
        val base = server.baseUrl.ifBlank { "https://localhost/" }.let { if (it.endsWith("/")) it else "$it/" }
        val auth = SessionAuth(prefs, base)
        // Aucun intercepteur de journalisation : les échanges contiennent des données personnelles.
        val http = OkHttpClient.Builder().addInterceptor(auth).authenticator(auth)
            .connectTimeout(15, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).callTimeout(100, TimeUnit.SECONDS).build()
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        return Retrofit.Builder().baseUrl(base).client(http).addConverterFactory(json.asConverterFactory("application/json".toMediaType())).build().create(HbhApi::class.java)
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface CipherModule { @Binds fun cipher(c: KeystoreCipher): TokenCipher }
