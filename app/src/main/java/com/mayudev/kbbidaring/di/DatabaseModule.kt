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

/**
 * Penyedia objek Room pada komponen Hilt berumur proses aplikasi.
 *
 * [provideKosakataDatabase] memakai Context aplikasi dan nama berkas basis
 * data yang sudah digunakan aplikasi; [provideKosakataDao] mengambil DAO dari
 * instance yang sama. Anotasi [Singleton] hanya membatasi database, sedangkan
 * DAO tidak diberi scope tersendiri. Hilt/Dagger menghasilkan wiring dari
 * deklarasi provider ini saat kompilasi.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    /**
     * Membuat database Room dengan konteks aplikasi agar tidak menahan Activity.
     * Provider ini dipanggil Hilt saat [KosakataDB] diminta dan hasilnya
     * dibagikan sebagai satu instance dalam SingletonComponent.
     *
     * @param context Context proses aplikasi yang disediakan oleh Hilt.
     * @return Database lokal bernama `kosakata542.db`.
     */
    @Provides
    @Singleton
    fun provideKosakataDatabase(@ApplicationContext context: Context): KosakataDB =
        Room.databaseBuilder(
            context,
            KosakataDB::class.java,
            "kosakata542.db"
        ).build()

    /**
     * Menyediakan DAO dari database yang telah dibuat oleh Hilt.
     *
     * @param database Instance [KosakataDB] dalam graph dependency.
     * @return DAO untuk operasi tabel kosakata.
     */
    @Provides
    fun provideKosakataDao(database: KosakataDB): KosakataDao = database.kosakataDB()
}
