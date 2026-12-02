package com.mayudev.kbbidaring.room

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KosakataDao {
    @Insert
    suspend fun addKosakata(kosakata: Kosakata)

    @Delete
    suspend fun deleteKosakata(kosakata: Kosakata)

    @Query("SELECT * FROM kosakata ORDER BY id ASC")
    fun getKosakata(): Flow<List<Kosakata>>

    @Query("SELECT * FROM kosakata WHERE id = :id LIMIT 1")
    fun observeKosakata(id: Int): Flow<Kosakata?>
}
