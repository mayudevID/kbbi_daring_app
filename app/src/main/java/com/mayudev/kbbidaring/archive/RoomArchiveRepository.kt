package com.mayudev.kbbidaring.archive

import androidx.lifecycle.LiveData
import androidx.lifecycle.asLiveData
import com.mayudev.kbbidaring.dictionary.ArchivePersistence
import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.room.Kosakata
import com.mayudev.kbbidaring.room.KosakataDao
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomArchiveRepository @Inject constructor(
    private val dao: KosakataDao,
    private val persistence: ArchivePersistence
) : ArchiveRepository {
    override fun observeAll(): LiveData<List<Kosakata>> = dao.getKosakata().asLiveData()

    override fun observeRecord(id: Int): Flow<Kosakata?> = dao.observeKosakata(id)

    override suspend fun save(result: MainModel) {
        dao.addKosakata(persistence.snapshot(result))
    }

    override suspend fun delete(record: Kosakata) {
        dao.deleteKosakata(record)
    }
}
