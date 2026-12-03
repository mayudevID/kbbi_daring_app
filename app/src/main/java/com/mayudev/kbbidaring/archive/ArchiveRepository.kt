package com.mayudev.kbbidaring.archive

import androidx.lifecycle.LiveData
import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.room.Kosakata
import kotlinx.coroutines.flow.Flow

/**
 * Kontrak akses arsip yang memisahkan ViewModel dari penyimpanan Room.
 * Implementasi saat ini adalah [RoomArchiveRepository]; abstraksi ini juga
 * memungkinkan test mengganti penyimpanan dengan Mock tanpa membuka database.
 */
interface ArchiveRepository {
    /** Mengamati seluruh record dalam urutan yang ditentukan DAO. */
    fun observeAll(): LiveData<List<Kosakata>>

    /**
     * Mengamati satu record berdasarkan ID yang stabil.
     *
     * @param id Primary key record yang diminta.
     * @return Flow yang menghasilkan entity atau `null` bila baris tidak ada.
     */
    fun observeRecord(id: Int): Flow<Kosakata?>

    /**
     * Membuat snapshot dari hasil kamus dan menyimpannya secara asinkron.
     *
     * @param result Hasil domain yang akan dijadikan record arsip.
     */
    suspend fun save(result: MainModel)

    /**
     * Menghapus record yang dipilih secara asinkron.
     *
     * @param record Entity arsip dengan primary key yang akan dihapus.
     */
    suspend fun delete(record: Kosakata)
}
