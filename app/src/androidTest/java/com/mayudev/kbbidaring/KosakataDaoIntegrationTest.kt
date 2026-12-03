package com.mayudev.kbbidaring

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mayudev.kbbidaring.room.Kosakata
import com.mayudev.kbbidaring.room.KosakataDB
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

/**
 * Menguji integrasi Room DAO pada database in-memory dan database berkas versi 1 di Android.
 */
@RunWith(AndroidJUnit4::class)
class KosakataDaoIntegrationTest {
    private lateinit var database: KosakataDB

    /**
     * Membuat Room database in-memory menggunakan Application context sebelum setiap test.
     */
    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, KosakataDB::class.java).build()
    }

    /**
     * Menutup database in-memory setelah test untuk melepas koneksi SQLite.
     */
    @After
    fun tearDown() {
        database.close()
    }

    /**
     * DAO menyisipkan, mengamati, mengurutkan, membaca, dan menghapus record beserta arti berurutan.
     *
     * Arrange: Buat dua record dan kolektor Flow yang menunggu dua baris.
     * Act: Insert lalu hapus kedua record sambil membaca emisi Flow.
     * Assert: Urutan baris, lema, daftar arti, dan keadaan kosong sesuai harapan dalam batas waktu.
     */
    @Test
    fun insertRetrieveDeleteAndObservableRowsPreserveDefinitionOrder() = runBlocking {
        val dao = database.kosakataDB()
        val firstRecord = Kosakata(0, "apotik", "apotek", listOf("makna satu", "makna dua"))
        val secondRecord = Kosakata(0, "buku", "buku", listOf("makna buku"))
        val insertedRows = async { dao.getKosakata().first { it.size == 2 } }

        dao.addKosakata(firstRecord)
        dao.addKosakata(secondRecord)
        val inserted = withTimeout(5_000) { insertedRows.await() }
        assertEquals(listOf("apotik", "buku"), inserted.map { it.vocab })
        val savedRecord = inserted.first()
        assertEquals("apotek", savedRecord.lema)
        assertEquals(listOf("makna satu", "makna dua"), savedRecord.arti)

        val emptyRows = async { dao.getKosakata().first { it.isEmpty() } }
        inserted.forEach { dao.deleteKosakata(it) }
        assertTrue(withTimeout(5_000) { emptyRows.await() }.isEmpty())
    }

    /**
     * Database berkas versi 1 membuka record lama dan JSON arti tanpa perubahan schema.
     *
     * Arrange: Buat database berkas, lalu tulis row legacy langsung melalui SQLite.
     * Act: Buka ulang memakai Room dan baca record, lalu tutup serta hapus berkas test.
     * Assert: ID, query, lema, dan daftar arti lama dipulihkan persis.
     */
    @Test
    fun fileBackedVersionOneDatabaseReopensLegacyArchiveJsonWithoutMigration() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "legacy-archive-${UUID.randomUUID()}.db"
        val fileDatabase = Room.databaseBuilder(context, KosakataDB::class.java, databaseName).build()
        try {
            fileDatabase.kosakataDB().getKosakata().first()
            fileDatabase.close()

            val path = context.getDatabasePath(databaseName)
            SQLiteDatabase.openDatabase(path.path, null, SQLiteDatabase.OPEN_READWRITE).use { sqlite ->
                sqlite.execSQL(
                    "INSERT INTO kosakata (id, vocab, lema, arti) VALUES (?, ?, ?, ?)",
                    arrayOf<Any>(42, "legacy", "lemma-lama", "[\"arti lama satu\",\"arti lama dua\"]")
                )
            }

            val reopened = Room.databaseBuilder(context, KosakataDB::class.java, databaseName).build()
            try {
                val saved = reopened.kosakataDB().getKosakata().first().single()
                assertEquals(42, saved.id)
                assertEquals("legacy", saved.vocab)
                assertEquals("lemma-lama", saved.lema)
                assertEquals(listOf("arti lama satu", "arti lama dua"), saved.arti)
            } finally {
                reopened.close()
            }
        } finally {
            fileDatabase.close()
            File(context.getDatabasePath(databaseName).path).delete()
        }
    }
}
