package com.mayudev.kbbidaring

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.mayudev.kbbidaring.archive.RoomArchiveRepository
import com.mayudev.kbbidaring.dictionary.ArchivePersistence
import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.room.Kosakata
import com.mayudev.kbbidaring.room.KosakataDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Menguji delegasi repository arsip dan pemetaan domain ke entity menggunakan DAO Mockito.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomArchiveRepositoryTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val dao: KosakataDao = mock()
    private val repository = RoomArchiveRepository(dao, ArchivePersistence())

    /**
     * Save membentuk entity ber-ID otomatis dengan query, lema kanonis, dan definisi terurut.
     *
     * Arrange: Buat model dengan query berbeda dari headword dan dua definisi.
     * Act: Panggil repository.save.
     * Assert: DAO menerima entity yang dipetakan sesuai harapan.
     */
    @Test
    fun saveMapsCanonicalHeadwordAndOrderedDefinitionsBeforeInsert() = runTest {
        val result = MainModel(
            "apotik",
            "apotek",
            "a-po-tek",
            listOf("makna satu", "makna dua"),
            canonicalHeadword = "apotek"
        )
        val expected = Kosakata(0, "apotik", "apotek", listOf("makna satu", "makna dua"))

        repository.save(result)

        verify(dao).addKosakata(expected)
    }

    /**
     * Repository meneruskan record terpilih ke DAO delete.
     *
     * Arrange: Buat entity dengan ID stabil.
     * Act: Panggil repository.delete.
     * Assert: DAO menerima record yang sama.
     */
    @Test
    fun deleteDelegatesTheSelectedRecord() = runTest {
        val record = Kosakata(9, "kata", "kata", listOf("makna"))

        repository.delete(record)

        verify(dao).deleteKosakata(record)
    }

    /**
     * Pengamatan detail menggunakan primary key yang diminta.
     *
     * Arrange: Stub DAO ID 9 dengan Flow berisi record.
     * Act: Ambil emisi pertama dari repository.
     * Assert: Record sama dan DAO dipanggil dengan ID 9.
     */
    @Test
    fun recordObservationDelegatesByStableDatabaseId() = runTest {
        val record = Kosakata(9, "kata", "kata", listOf("makna"))
        val flow = kotlinx.coroutines.flow.flowOf(record)
        whenever(dao.observeKosakata(9)).thenReturn(flow)

        assertEquals(record, repository.observeRecord(9).first())
        verify(dao).observeKosakata(9)
    }

    /**
     * Nilai null DAO tetap null dan tidak diganti data buatan.
     *
     * Arrange: Stub ID yang tidak ada agar mengirim Flow null.
     * Act: Ambil emisi repository.
     * Assert: Nilai tetap null dan DAO menerima ID terkait.
     */
    @Test
    fun missingRecordRemainsMissingInsteadOfCreatingFallbackData() = runTest {
        whenever(dao.observeKosakata(404)).thenReturn(kotlinx.coroutines.flow.flowOf(null))

        assertEquals(null, repository.observeRecord(404).first())
        verify(dao).observeKosakata(404)
    }

    /**
     * Exception database diteruskan agar ViewModel dapat menerbitkan event kegagalan.
     *
     * Arrange: Stub insert melempar IllegalStateException.
     * Act: Panggil save dan tangkap exception pada test.
     * Assert: Pesan exception tetap sama.
     */
    @Test
    fun databaseFailuresPropagateToViewModelForVisibleErrorHandling() = runTest {
        val result = MainModel("kata", "kata", "kata", listOf("makna"))
        whenever(dao.addKosakata(Kosakata(0, "kata", "kata", listOf("makna"))))
            .thenThrow(IllegalStateException("database unavailable"))

        val failure = try {
            repository.save(result)
            null
        } catch (error: IllegalStateException) {
            error
        }
        assertEquals("database unavailable", failure?.message)
    }
}
