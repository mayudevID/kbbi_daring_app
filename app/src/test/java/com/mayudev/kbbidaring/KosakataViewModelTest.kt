package com.mayudev.kbbidaring

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelStore
import com.mayudev.kbbidaring.archive.ArchiveRepository
import com.mayudev.kbbidaring.room.Kosakata
import com.mayudev.kbbidaring.viewmodel.ArchiveEvent
import com.mayudev.kbbidaring.viewmodel.KosakataViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Memverifikasi LiveData arsip dan event hapus dengan Mockito serta executor LiveData deterministik.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KosakataViewModelTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository: ArchiveRepository = mock()
    private val store = ViewModelStore()

    /**
     * Mengosongkan ViewModelStore untuk membatalkan scope ViewModel setelah skenario.
     */
    @After
    fun tearDown() {
        store.clear()
    }

    /**
     * LiveData repository meneruskan daftar dan keadaan kosong tanpa state duplikat.
     *
     * Arrange: Stub LiveData sumber dan pasang observer test.
     * Act: Terbitkan list kosong lalu satu record.
     * Assert: Observer menerima kedua nilai berurutan dan observeAll dipanggil.
     */
    @Test
    fun publishesArchiveAndEmptyUpdatesFromRepositoryLiveData() =
        runTest(mainDispatcherRule.dispatcher) {
            val source = MutableLiveData<List<Kosakata>>()
            whenever(repository.observeAll()).thenReturn(source)
            val viewModel = KosakataViewModel(repository)
            store.put("archive", viewModel)
            val observed = mutableListOf<List<Kosakata>>()
            val observer = Observer<List<Kosakata>> { observed += it }
            viewModel.allKosakata.observeForever(observer)

            source.value = emptyList()
            source.value = listOf(record)

            assertEquals(listOf(emptyList(), listOf(record)), observed)
            verify(repository).observeAll()
            viewModel.allKosakata.removeObserver(observer)
        }

    /**
     * Event sukses hapus muncul setelah operasi repository selesai.
     *
     * Arrange: Stub delete berhasil dan mulai koleksi event.
     * Act: Hapus record lalu jalankan dispatcher virtual.
     * Assert: Deleted memuat vocab dan repository menerima record.
     */
    @Test
    fun deleteSuccessEmitsSuccessAfterRepositoryCompletes() = runTest(mainDispatcherRule.dispatcher) {
        whenever(repository.delete(record)).thenReturn(Unit)
        val viewModel = KosakataViewModel(repository)
        store.put("archive", viewModel)
        val event = async { viewModel.events.first() }

        viewModel.deleteData(record)
        advanceUntilIdle()

        assertEquals(ArchiveEvent.Deleted(record.vocab), event.await())
        verify(repository).delete(record)
    }

    /**
     * Kegagalan delete menghasilkan event gagal, bukan sukses.
     *
     * Arrange: Stub repository melempar IllegalStateException.
     * Act: Hapus record sambil mengamati event.
     * Assert: DeleteFailed diterima dan pemanggilan diverifikasi.
     */
    @Test
    fun deleteFailureEmitsErrorWithoutFalseSuccess() = runTest(mainDispatcherRule.dispatcher) {
        whenever(repository.delete(record)).thenThrow(IllegalStateException("database unavailable"))
        val viewModel = KosakataViewModel(repository)
        store.put("archive", viewModel)
        val event = async { viewModel.events.first() }

        viewModel.deleteData(record)
        advanceUntilIdle()

        assertEquals(ArchiveEvent.DeleteFailed, event.await())
        verify(repository).delete(record)
    }

    /** Data arsip tetap yang dipakai ulang pada skenario LiveData dan penghapusan. */
    private companion object {
        /** Record contoh dengan ID stabil agar assertion dan mock menggunakan nilai sama. */
        val record = Kosakata(1, "kata", "kata", listOf("makna"))
    }
}
