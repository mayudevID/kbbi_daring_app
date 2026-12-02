package com.mayudev.kbbidaring.archive

import androidx.lifecycle.LiveData
import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.room.Kosakata
import kotlinx.coroutines.flow.Flow

interface ArchiveRepository {
    fun observeAll(): LiveData<List<Kosakata>>

    fun observeRecord(id: Int): Flow<Kosakata?>

    suspend fun save(result: MainModel)

    suspend fun delete(record: Kosakata)
}
