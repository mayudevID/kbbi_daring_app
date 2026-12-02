package com.mayudev.kbbidaring.di

import com.mayudev.kbbidaring.archive.ArchiveRepository
import com.mayudev.kbbidaring.archive.RoomArchiveRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindArchiveRepository(repository: RoomArchiveRepository): ArchiveRepository
}
