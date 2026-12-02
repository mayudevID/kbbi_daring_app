package com.mayudev.kbbidaring

import androidx.lifecycle.ViewModelStore
import com.mayudev.kbbidaring.archive.ArchiveRepository
import com.mayudev.kbbidaring.dictionary.DictionaryRepository
import com.mayudev.kbbidaring.dictionary.DictionarySearchState
import com.mayudev.kbbidaring.dictionary.RateLimitCooldown
import com.mayudev.kbbidaring.retrofit.ApiConfiguration
import com.mayudev.kbbidaring.retrofit.ApiEndpoint
import com.mayudev.kbbidaring.viewmodel.DictionaryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.mock
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class DictionaryViewModelNetworkTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(UnconfinedTestDispatcher())

    private lateinit var server: MockWebServer
    private lateinit var viewModel: DictionaryViewModel
    private val viewModelStore = ViewModelStore()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val endpoint = ApiConfiguration.createRetrofit(
            server.url("/v1/").toString(),
            OkHttpClient.Builder().build()
        ).create(ApiEndpoint::class.java)
        viewModel = DictionaryViewModel(
            DictionaryRepository(endpoint, RateLimitCooldown()),
            mock<ArchiveRepository>()
        )
        viewModelStore.put("dictionary", viewModel)
    }

    @After
    fun tearDown() {
        viewModelStore.clear()
        server.shutdown()
    }

    @Test
    fun emitsLoadingThenSuccessAndSuppressesDuplicateInFlightSearch() = runBlocking {
        server.enqueue(jsonResponse(DictionaryTestFixtures.apotekWord).setBodyDelay(150, TimeUnit.MILLISECONDS))
        assertTrue(viewModel.state.value is DictionarySearchState.Idle)

        viewModel.search("apotek")
        assertTrue(viewModel.state.value is DictionarySearchState.Loading)
        viewModel.search(" APOTEK ")

        assertTrue(viewModel.state.first { it is DictionarySearchState.Success } is DictionarySearchState.Success)
        assertEquals("/v1/words/apotek", withContext(Dispatchers.IO) {
            server.takeRequest(1, TimeUnit.SECONDS)?.path
        })
        assertNull(withContext(Dispatchers.IO) { server.takeRequest(100, TimeUnit.MILLISECONDS) })
    }

    @Test
    fun blankInputProducesValidationErrorWithoutNetworkRequest() = runBlocking {
        viewModel.search("   ")

        val state = viewModel.state.value as DictionarySearchState.ValidationError
        assertEquals(com.mayudev.kbbidaring.dictionary.QueryValidationError.BLANK, state.reason)
        assertNull(withContext(Dispatchers.IO) { server.takeRequest(100, TimeUnit.MILLISECONDS) })
    }

    @Test
    fun clearingPendingSearchInvalidatesItsLateResponse() = runBlocking {
        server.enqueue(jsonResponse(DictionaryTestFixtures.apotekWord).setBodyDelay(250, TimeUnit.MILLISECONDS))
        viewModel.search("apotek")
        withContext(Dispatchers.IO) { server.takeRequest(1, TimeUnit.SECONDS) }

        viewModel.clear()

        assertTrue(viewModel.state.value is DictionarySearchState.Idle)
        assertNull(withTimeoutOrNull(500) {
            viewModel.state.first { it is DictionarySearchState.Success }
        })
        assertTrue(viewModel.state.value is DictionarySearchState.Idle)
    }

    @Test
    fun newestSearchRemainsAuthoritativeWhenOlderCallIsCancelled() = runBlocking {
        server.enqueue(jsonResponse(DictionaryTestFixtures.word("apotek", "apotek"))
            .setBodyDelay(300, TimeUnit.MILLISECONDS))
        server.enqueue(jsonResponse(DictionaryTestFixtures.word("buku", "buku")))

        viewModel.search("apotek")
        withContext(Dispatchers.IO) { server.takeRequest(1, TimeUnit.SECONDS) }
        viewModel.search("buku")
        withContext(Dispatchers.IO) { server.takeRequest(1, TimeUnit.SECONDS) }

        val latest = withTimeout(2_000) {
            viewModel.state.first { it is DictionarySearchState.Success }
        } as DictionarySearchState.Success
        assertEquals("buku", latest.result.lema)
        assertEquals("buku", (viewModel.state.value as DictionarySearchState.Success).result.lema)
    }

    @Test
    fun loadingTerminatesWithServerError() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("{}"))
        viewModel.search("apotek")

        val state = withTimeout(2_000) {
            viewModel.state.first { it !is DictionarySearchState.Loading && it !is DictionarySearchState.Idle }
        }
        assertTrue(state is DictionarySearchState.ServerError)
    }

    private fun jsonResponse(body: String) = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)
}
