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

@OptIn(ExperimentalCoroutinesApi::class)
class DictionaryViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dictionaryRepository: DictionaryRepository = mock()
    private val archiveRepository: ArchiveRepository = mock()
    private val viewModelStore = ViewModelStore()
    private lateinit var viewModel: DictionaryViewModel

    @Before
    fun setUp() {
        viewModel = DictionaryViewModel(dictionaryRepository, archiveRepository)
        viewModelStore.put("dictionary", viewModel)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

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

    @Test
    fun invalidInputUpdatesStateWithoutCallingRepository() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.search("  ")

        val state = viewModel.state.value as DictionarySearchState.ValidationError
        assertEquals(QueryValidationError.BLANK, state.reason)
        verifyNoInteractions(dictionaryRepository)
    }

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

    @Test
    fun clearCancelsSearchAndResetsState() = runTest(mainDispatcherRule.dispatcher) {
        val input = SearchInput("kata", "kata")
        whenever(dictionaryRepository.search(input)).thenReturn(DictionarySearchState.NotFound("kata"))

        viewModel.search("kata")
        viewModel.clear()
        advanceUntilIdle()

        assertTrue(viewModel.state.value is DictionarySearchState.Idle)
    }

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

    private fun success(query: String, headword: String = query) =
        DictionarySearchState.Success(
            MainModel(query, headword, headword, listOf("makna"))
        )
}
