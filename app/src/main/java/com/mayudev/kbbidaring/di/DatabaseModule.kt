package com.mayudev.kbbidaring.di

import android.content.Context
import androidx.room.Room
import com.mayudev.kbbidaring.room.KosakataDB
import com.mayudev.kbbidaring.room.KosakataDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideKosakataDatabase(@ApplicationContext context: Context): KosakataDB =
        Room.databaseBuilder(
            context,
            KosakataDB::class.java,
            "kosakata542.db"
        ).build()

    @Provides
    fun provideKosakataDao(database: KosakataDB): KosakataDao = database.kosakataDB()
}
