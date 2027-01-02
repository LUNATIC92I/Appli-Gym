package com.banaye.data

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

@Module @InstallIn(SingletonComponent::class) object DataModule {
    @Provides @Singleton fun database(@ApplicationContext c: Context): GymDatabase = Room.databaseBuilder(c, GymDatabase::class.java, "banaye.db").build()
    @Provides fun dao(d: GymDatabase): GymDao = d.dao
    @Provides fun clock(): Clock = Clock.systemDefaultZone()
}
