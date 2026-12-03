package com.mayudev.kbbidaring.room

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Akses terstruktur ke tabel arsip yang implementasi konkretnya dibuat Room. */
@Dao
interface KosakataDao {
    /**
     * Menyisipkan entity baru secara suspend agar query tidak dijalankan sinkron di UI.
     *
     * @param kosakata Snapshot yang akan menjadi baris baru.
     */
    @Insert
    suspend fun addKosakata(kosakata: Kosakata)

    /**
     * Menghapus baris yang cocok dengan primary key entity secara suspend.
     *
     * @param kosakata Entity dengan primary key yang hendak dihapus.
     */
    @Delete
    suspend fun deleteKosakata(kosakata: Kosakata)

    /** Mengamati seluruh arsip dalam urutan naik berdasarkan ID. */
    @Query("SELECT * FROM kosakata ORDER BY id ASC")
    fun getKosakata(): Flow<List<Kosakata>>

    /**
     * Mengamati satu baris agar perubahan atau penghapusan ID terlihat sebagai emisi baru.
     *
     * @param id Primary key yang dicari.
     * @return Flow record, atau null ketika baris belum ada atau telah dihapus.
     */
    @Query("SELECT * FROM kosakata WHERE id = :id LIMIT 1")
    fun observeKosakata(id: Int): Flow<Kosakata?>
}
