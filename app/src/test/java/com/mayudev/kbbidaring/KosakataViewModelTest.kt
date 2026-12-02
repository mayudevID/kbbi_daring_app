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

@OptIn(ExperimentalCoroutinesApi::class)
class KosakataViewModelTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository: ArchiveRepository = mock()
    private val store = ViewModelStore()

    @After
    fun tearDown() {
        store.clear()
    }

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

    private companion object {
        val record = Kosakata(1, "kata", "kata", listOf("makna"))
    }
}
