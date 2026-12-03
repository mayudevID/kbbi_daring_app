package com.mayudev.kbbidaring

import androidx.lifecycle.ViewModelStore
import com.mayudev.kbbidaring.archive.ArchiveRepository
import com.mayudev.kbbidaring.dictionary.DictionaryRepository
import com.mayudev.kbbidaring.dictionary.DictionarySearchState
import com.mayudev.kbbidaring.dictionary.QueryValidationError
import com.mayudev.kbbidaring.dictionary.SearchInput
import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.viewmodel.DictionaryEvent
import com.mayudev.kbbidaring.viewmodel.DictionaryViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/**
 * Menguji state, deduplikasi, pembatalan, serta event arsip menggunakan repository Mockito dan dispatcher virtual.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DictionaryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dictionaryRepository: DictionaryRepository = mock()
    private val archiveRepository: ArchiveRepository = mock()
    private val viewModelStore = ViewModelStore()
    private lateinit var viewModel: DictionaryViewModel

    /**
     * Membuat ViewModel dan mendaftarkannya ke ViewModelStore untuk mengelola coroutine.
     */
    @Before
    fun setUp() {
        viewModel = DictionaryViewModel(dictionaryRepository, archiveRepository)
        viewModelStore.put("dictionary", viewModel)
    }

    /**
     * Mengosongkan ViewModelStore agar Job ViewModel dibatalkan setelah test.
     */
    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    /**
     * State awal Idle berpindah ke Loading lalu Success dari repository.
     *
     * Arrange: Stub hasil Success untuk query kata.
     * Act: Periksa state, panggil search, dan jalankan dispatcher hingga idle.
     * Assert: State akhir sama dengan hasil dan repository dipanggil dengan SearchInput.
     */
    @Test
    fun startsIdleAndExposesSuccessfulLoadingTransition() = runTest(mainDispatcherRule.dispatcher) {
        val input = SearchInput("kata", "kata")
        val result = success("kata")
        whenever(dictionaryRepository.search(input)).thenReturn(result)

        assertTrue(viewModel.state.value is DictionarySearchState.Idle)
        viewModel.search("kata")
        assertTrue(viewModel.state.value is DictionarySearchState.Loading)

        advanceUntilIdle()

        assertEquals(result, viewModel.state.value)
        verify(dictionaryRepository).search(input)
    }

    /**
     * Query kosong menjadi ValidationError tanpa interaksi repository.
     *
     * Arrange: Gunakan mock repository tanpa stub.
     * Act: Panggil search dengan whitespace.
     * Assert: Alasan BLANK diterbitkan dan mock tidak menerima panggilan.
     */
    @Test
    fun invalidInputUpdatesStateWithoutCallingRepository() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.search("  ")

        val state = viewModel.state.value as DictionarySearchState.ValidationError
        assertEquals(QueryValidationError.BLANK, state.reason)
        verifyNoInteractions(dictionaryRepository)
    }

    /**
     * Query ternormalisasi setara disupresi ketika aktif dan setelah hasil tertentu selesai.
     *
     * Arrange: Stub hasil sukses.
     * Act: Kirim variasi spasi/kapital sebelum dan sesudah selesai.
     * Assert: Repository hanya dipanggil sekali.
     */
    @Test
    fun suppressesDuplicateInFlightAndCompletedRequests() = runTest(mainDispatcherRule.dispatcher) {
        val input = SearchInput("kata", "kata")
        whenever(dictionaryRepository.search(input)).thenReturn(success("kata"))

        viewModel.search("kata")
        viewModel.search(" KATA ")
        advanceUntilIdle()
        viewModel.search("kata")
        advanceUntilIdle()

        verify(dictionaryRepository).search(input)
    }

    /**
     * ViewModel meneruskan klasifikasi state kegagalan repository.
     *
     * Arrange: Siapkan NotFound, NetworkError, RateLimited, ServerError, dan HttpError.
     * Act: Jalankan tiap query dan selesaikan coroutine virtual.
     * Assert: Tiap state sama dengan nilai stub.
     */
    @Test
    fun preservesNotFoundNetworkRateLimitAndHttpErrorRepositoryStates() =
        runTest(mainDispatcherRule.dispatcher) {
            val cases = listOf(
                "missing" to DictionarySearchState.NotFound("missing"),
                "offline" to DictionarySearchState.NetworkError("offline"),
                "limited" to DictionarySearchState.RateLimited("limited", 12),
                "server" to DictionarySearchState.ServerError("server", 503),
                "http" to DictionarySearchState.HttpError("http")
            )

            cases.forEach { (query, expected) ->
                val input = SearchInput(query, query)
                whenever(dictionaryRepository.search(input)).thenReturn(expected)
                viewModel.search(query)
                advanceUntilIdle()
                assertEquals(expected, viewModel.state.value)
                viewModel.clear()
            }
        }

    /**
     * Pilihan saran mengirim query asal dan slug ke repository.
     *
     * Arrange: Stub lookupSuggestion untuk apotik/apotek.
     * Act: Pilih saran dan jalankan dispatcher.
     * Assert: State hasil terbit dan argumen repository sesuai.
     */
    @Test
    fun selectsSuggestionUsingItsValidatedSlug() = runTest(mainDispatcherRule.dispatcher) {
        val input = SearchInput("apotik", "apotik")
        val result = success("apotik", "apotek")
        whenever(dictionaryRepository.lookupSuggestion(input, "apotek")).thenReturn(result)

        viewModel.selectSuggestion("apotik", "apotek")
        advanceUntilIdle()

        assertEquals(result, viewModel.state.value)
        verify(dictionaryRepository).lookupSuggestion(input, "apotek")
    }

    /**
     * Clear membatalkan lookup dan mereset state menjadi Idle.
     *
     * Arrange: Stub hasil NotFound.
     * Act: Mulai query lalu panggil clear.
     * Assert: Setelah dispatcher idle, state tetap Idle.
     */
    @Test
    fun clearCancelsSearchAndResetsState() = runTest(mainDispatcherRule.dispatcher) {
        val input = SearchInput("kata", "kata")
        whenever(dictionaryRepository.search(input)).thenReturn(DictionarySearchState.NotFound("kata"))

        viewModel.search("kata")
        viewModel.clear()
        advanceUntilIdle()

        assertTrue(viewModel.state.value is DictionarySearchState.Idle)
    }

    /**
     * Konfirmasi arsip dikirim setelah repository menyelesaikan penyimpanan sukses.
     *
     * Arrange: Stub pencarian sukses, save berhasil, dan kolektor event.
     * Act: Cari kata lalu simpan hasil.
     * Assert: Archived membawa query dan repository menerima model hasil.
     */
    @Test
    fun successfulArchiveSaveEmitsConfirmationAfterRepositoryCompletes() =
        runTest(mainDispatcherRule.dispatcher) {
            val result = success("kata").result
            whenever(dictionaryRepository.search(SearchInput("kata", "kata")))
                .thenReturn(DictionarySearchState.Success(result))
            viewModel.search("kata")
            advanceUntilIdle()
            whenever(archiveRepository.save(result)).thenReturn(Unit)
            val event = async { viewModel.events.first() }

            viewModel.saveCurrentResult()
            advanceUntilIdle()

            assertEquals(DictionaryEvent.Archived("kata"), event.await())
            verify(archiveRepository).save(result)
        }

    /**
     * Kegagalan penyimpanan mengirim ArchiveFailed tanpa konfirmasi sukses palsu.
     *
     * Arrange: Siapkan hasil sukses dan stub save melempar exception.
     * Act: Panggil save sambil menunggu event.
     * Assert: Event gagal diterima dan operasi save diverifikasi.
     */
    @Test
    fun databaseFailureDoesNotEmitArchiveSuccess() = runTest(mainDispatcherRule.dispatcher) {
        val result = success("kata").result
        whenever(dictionaryRepository.search(SearchInput("kata", "kata")))
            .thenReturn(DictionarySearchState.Success(result))
        viewModel.search("kata")
        advanceUntilIdle()
        whenever(archiveRepository.save(result)).thenThrow(IllegalStateException("database unavailable"))
        val event = async { viewModel.events.first() }

        viewModel.saveCurrentResult()
        advanceUntilIdle()

        assertEquals(DictionaryEvent.ArchiveFailed, event.await())
        verify(archiveRepository).save(result)
    }

/**
 * Membuat DictionarySearchState.Success dengan model ringkas untuk skenario ViewModel.
 */
    private fun success(query: String, headword: String = query) =
        DictionarySearchState.Success(
            MainModel(query, headword, headword, listOf("makna"))
        )
}
