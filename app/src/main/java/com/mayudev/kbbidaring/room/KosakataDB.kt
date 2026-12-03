package com.mayudev.kbbidaring.room

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Definisi database Room lokal aplikasi pada schema versi 1.
 *
 * Room menghasilkan implementasi kelas abstrak ini saat compile. Hilt membuat
 * instance menggunakan nama berkas `kosakata542.db`, lalu memaparkan DAO yang
 * dihasilkan dari [kosakataDB]. Schema JSON hasil export merekam bentuk tabel
 * untuk pemeriksaan kompatibilitas dan rencana migrasi di masa depan.
 */
@Database(
    entities = [Kosakata::class],
    version = 1
)
@TypeConverters(Converters::class)
abstract class KosakataDB : RoomDatabase(){
    /** Mengambil DAO yang dibuat Room untuk entity arsip [Kosakata]. */
    abstract fun kosakataDB() : KosakataDao
}
