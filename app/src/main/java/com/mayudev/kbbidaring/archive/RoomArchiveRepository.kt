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

/**
 * Implementasi [ArchiveRepository] yang mendelegasikan operasi arsip ke Room.
 *
 * DAO dan mapper snapshot diterima melalui constructor injection. Implementasi
 * meneruskan Flow detail, mengubah Flow daftar menjadi LiveData untuk kontrak
 * ViewModel yang ada, serta menjalankan insert dan delete melalui fungsi suspend
 * DAO. Scope singleton berasal dari anotasi kelas dan binding Hilt.
 *
 * @property dao DAO untuk tabel kosakata.
 * @property persistence Pembentuk snapshot dari model kamus ke entity.
 */
@Singleton
class RoomArchiveRepository @Inject constructor(
    private val dao: KosakataDao,
    private val persistence: ArchivePersistence
) : ArchiveRepository {
    /** Meneruskan query Flow DAO sebagai LiveData tanpa membuat salinan daftar. */
    override fun observeAll(): LiveData<List<Kosakata>> = dao.getKosakata().asLiveData()

    /** Meneruskan pengamatan record berdasarkan ID dan mempertahankan nilai null. */
    override fun observeRecord(id: Int): Flow<Kosakata?> = dao.observeKosakata(id)

    /** Memetakan hasil kamus ke snapshot lalu meminta DAO melakukan insert suspend. */
    override suspend fun save(result: MainModel) {
        dao.addKosakata(persistence.snapshot(result))
    }

    /** Meneruskan penghapusan record terpilih ke DAO secara suspend. */
    override suspend fun delete(record: Kosakata) {
        dao.deleteKosakata(record)
    }
}
