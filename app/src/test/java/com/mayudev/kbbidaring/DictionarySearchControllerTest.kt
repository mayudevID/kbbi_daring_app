package com.mayudev.kbbidaring

import com.mayudev.kbbidaring.dictionary.DictionaryRepository
import com.mayudev.kbbidaring.dictionary.DictionarySearchController
import com.mayudev.kbbidaring.dictionary.DictionarySearchState
import com.mayudev.kbbidaring.dictionary.RateLimitCooldown
import com.mayudev.kbbidaring.retrofit.ApiService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
import org.junit.Test
import java.util.concurrent.TimeUnit

class DictionarySearchControllerTest {
    private lateinit var server: MockWebServer
    private lateinit var scope: CoroutineScope
    private lateinit var controller: DictionarySearchController

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val endpoint = ApiService.createEndpoint(server.url("/v1/").toString(), OkHttpClient.Builder().build())
        controller = DictionarySearchController(
            DictionaryRepository(endpoint, RateLimitCooldown()),
            scope
        )
    }

    @After
    fun tearDown() {
        controller.close()
        scope.cancel()
        server.shutdown()
    }

    @Test
    fun transitionsFromIdleThroughLoadingToSuccessAndSuppressesDuplicateInFlightSearch() = runBlocking {
        server.enqueue(jsonResponse(DictionaryTestFixtures.apotekWord).setBodyDelay(150, TimeUnit.MILLISECONDS))
        assertTrue(controller.state.value is DictionarySearchState.Idle)

        controller.search("apotek")
        assertTrue(controller.state.value is DictionarySearchState.Loading)
        controller.search(" APOTEK ")

        assertTrue(controller.state.first { it is DictionarySearchState.Success } is DictionarySearchState.Success)
        assertEquals("/v1/words/apotek", withContext(Dispatchers.IO) {
            server.takeRequest(1, TimeUnit.SECONDS)?.path
        })
        delay(200)
        assertNull(withContext(Dispatchers.IO) { server.takeRequest(100, TimeUnit.MILLISECONDS) })
    }

    @Test
    fun blankInputTransitionsToValidationErrorWithoutNetworkRequest() = runBlocking {
        controller.search("   ")

        val state = controller.state.value as DictionarySearchState.ValidationError
        assertEquals(com.mayudev.kbbidaring.dictionary.QueryValidationError.BLANK, state.reason)
        assertNull(withContext(Dispatchers.IO) { server.takeRequest(100, TimeUnit.MILLISECONDS) })
    }

    @Test
    fun clearingPendingSearchInvalidatesLateResponse() = runBlocking {
        server.enqueue(jsonResponse(DictionaryTestFixtures.apotekWord).setBodyDelay(250, TimeUnit.MILLISECONDS))
        controller.search("apotek")
        withContext(Dispatchers.IO) { server.takeRequest(1, TimeUnit.SECONDS) }

        controller.clear()
        assertTrue(controller.state.value is DictionarySearchState.Idle)
        delay(350)
        assertTrue(controller.state.value is DictionarySearchState.Idle)
    }

    @Test
    fun latestSearchWinsWhenAnOlderRequestCompletesLater() = runBlocking {
        server.enqueue(jsonResponse(DictionaryTestFixtures.word("apotek", "apotek"))
            .setBodyDelay(300, TimeUnit.MILLISECONDS))
        server.enqueue(jsonResponse(DictionaryTestFixtures.word("buku", "buku")))

        controller.search("apotek")
        withContext(Dispatchers.IO) { server.takeRequest(1, TimeUnit.SECONDS) }
        controller.search("buku")
        withContext(Dispatchers.IO) { server.takeRequest(1, TimeUnit.SECONDS) }

        val latest = withTimeout(2_000) {
            controller.state.first { it is DictionarySearchState.Success }
        } as DictionarySearchState.Success
        assertEquals("buku", latest.result.lema)
        delay(350)
        val finalState = controller.state.value as DictionarySearchState.Success
        assertEquals("buku", finalState.result.lema)
    }

    @Test
    fun loadingTerminatesWithServerError() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setBody("{}"))
        controller.search("apotek")

        val state = withTimeout(2_000) {
            controller.state.first { it !is DictionarySearchState.Loading && it !is DictionarySearchState.Idle }
        }
        assertTrue(state is DictionarySearchState.ServerError)
    }

    private fun jsonResponse(body: String) = MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(body)
}
