package com.mayudev.kbbidaring.di

import com.mayudev.kbbidaring.archive.ArchiveRepository
import com.mayudev.kbbidaring.archive.RoomArchiveRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Menghubungkan abstraksi repository arsip dengan implementasi Room.
 *
 * [Binds] meminta Hilt menggunakan [RoomArchiveRepository] setiap konsumen
 * meminta [ArchiveRepository]. Scope Singleton diterapkan pada binding ini,
 * sehingga konsumen berbagi implementasi repository dalam SingletonComponent.
 * Hilt/Dagger tetap membuat wiring saat kompilasi; modul ini tidak membuat
 * objek secara manual.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    /**
     * Mengikat interface arsip ke implementasi yang didelegasikan ke Room.
     *
     * @param repository Implementasi konkret yang constructor-nya dapat
     *                   dipenuhi oleh graph Hilt.
     * @return Abstraksi repository untuk digunakan ViewModel.
     */
    @Binds
    @Singleton
    abstract fun bindArchiveRepository(repository: RoomArchiveRepository): ArchiveRepository
}
