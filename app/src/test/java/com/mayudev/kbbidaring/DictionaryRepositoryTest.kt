package com.mayudev.kbbidaring

import com.mayudev.kbbidaring.dictionary.DictionaryInput
import com.mayudev.kbbidaring.dictionary.DictionaryRepository
import com.mayudev.kbbidaring.dictionary.DictionarySearchState
import com.mayudev.kbbidaring.dictionary.InputValidation
import com.mayudev.kbbidaring.dictionary.QueryValidationError
import com.mayudev.kbbidaring.dictionary.RateLimitCooldown
import com.mayudev.kbbidaring.retrofit.ApiConfiguration
import com.mayudev.kbbidaring.retrofit.ApiEndpoint
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.TimeUnit

class DictionaryRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun successfulLookupUsesDocumentedWordPathAndDoesNotSearch() = runBlocking {
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotekWord))
        val state = repository().search(validInput("apotek"))

        assertTrue(state is DictionarySearchState.Success)
        assertEquals("a·po·tek", (state as DictionarySearchState.Success).result.lema)
        assertEquals("apotek", state.result.canonicalHeadword)
        assertEquals("/v1/words/apotek", server.takeRequest(1, TimeUnit.SECONDS)?.path)
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    @Test
    fun notFoundUsesOneBoundedSearchAndLeavesAmbiguousSuggestionsUnselected() = runBlocking {
        server.enqueue(jsonResponse(404, DictionaryTestFixtures.error("not_found")))
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotikSearch))

        val state = repository().search(validInput("apotik")) as DictionarySearchState.Suggestions

        assertEquals(5, state.results.size)
        assertEquals("apotek", state.results.first().slug)
        assertTrue(state.results.first().preview.orEmpty().contains("toko tempat"))
        assertEquals("/v1/words/apotik", server.takeRequest(1, TimeUnit.SECONDS)?.path)
        val search = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("/v1/search", search.requestUrl?.encodedPath())
        assertEquals("apotik", search.requestUrl?.queryParameter("q"))
        assertEquals("5", search.requestUrl?.queryParameter("limit"))
        assertNull(search.requestUrl?.queryParameter("cursor"))
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    @Test
    fun selectedSuggestionSlugIsLookedUpAndOriginalQueryIsPreserved() = runBlocking {
        val input = validInput("apotik")
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotikWord))

        val result = repository().lookupSuggestion(input, "apotek") as DictionarySearchState.Success

        assertEquals("apotik", result.result.originalQuery)
        assertEquals("a·po·tek", result.result.lema)
        assertEquals("apotek", result.result.canonicalHeadword)
        assertEquals("/v1/words/apotek", server.takeRequest(1, TimeUnit.SECONDS)?.path)
    }

    @Test
    fun emptySearchResultsBecomeNotFound() = runBlocking {
        server.enqueue(jsonResponse(404, DictionaryTestFixtures.error("not_found")))
        server.enqueue(jsonResponse(200, """{"data":[],"pagination":{"limit":5,"returned":0,"hasMore":false,"nextCursor":null}}"""))

        assertTrue(repository().search(validInput("tiada")) is DictionarySearchState.NotFound)
    }

    @Test
    fun malformedNotFoundErrorDoesNotTriggerFallback() = runBlocking {
        server.enqueue(jsonResponse(404, "not json"))

        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.InvalidResponse)
        assertEquals("/v1/words/kata", server.takeRequest(1, TimeUnit.SECONDS)?.path)
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    @Test
    fun http400IsAnInputErrorEvenWhenItsBodyIsMalformed() = runBlocking {
        server.enqueue(jsonResponse(400, "bad request"))

        val state = repository().search(validInput("kata")) as DictionarySearchState.ValidationError

        assertEquals(QueryValidationError.BAD_REQUEST, state.reason)
    }

    @Test
    fun rateLimitHonorsRetryAfterAndBlocksImmediateRepeat() = runBlocking {
        val clock = FakeClock()
        val repository = repository(cooldown = clock.cooldown())
        server.enqueue(jsonResponse(429, "bad body").addHeader("Retry-After", "12"))

        val first = repository.search(validInput("kata")) as DictionarySearchState.RateLimited
        val second = repository.search(validInput("lain")) as DictionarySearchState.RateLimited

        assertEquals(12L, first.retryAfterSeconds)
        assertEquals(12L, second.retryAfterSeconds)
        assertEquals("/v1/words/kata", server.takeRequest(1, TimeUnit.SECONDS)?.path)
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    @Test
    fun rateLimitWithoutRetryAfterUsesOneMinuteCooldownAndDoesNotFallback() = runBlocking {
        val clock = FakeClock()
        val repository = repository(cooldown = clock.cooldown())
        server.enqueue(jsonResponse(429, DictionaryTestFixtures.error("rate_limited")))

        val state = repository.search(validInput("kata")) as DictionarySearchState.RateLimited

        assertEquals(60L, state.retryAfterSeconds)
        assertEquals("/v1/words/kata", server.takeRequest(1, TimeUnit.SECONDS)?.path)
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    @Test
    fun retryAfterHttpDateIsParsedAndMalformedHeaderUsesSafeDefault() {
        assertEquals(
            10L,
            RateLimitCooldown.parseRetryAfterSeconds("Thu, 01 Jan 1970 00:00:10 GMT", 0L)
        )
        assertNull(RateLimitCooldown.parseRetryAfterSeconds("later", 0L))
    }

    @Test
    fun serverErrorsAreDistinctFromNotFound() = runBlocking {
        listOf(500, 503).forEach { status ->
            server.enqueue(jsonResponse(status, "{}"))
            val state = repository().search(validInput("kata")) as DictionarySearchState.ServerError
            assertEquals(status, state.statusCode)
        }
    }

    @Test
    fun unexpectedHttpStatusHasGenericHttpState() = runBlocking {
        server.enqueue(jsonResponse(403, "{}"))
        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.HttpError)
    }

    @Test
    fun malformedJsonAndEmptySuccessfulBodyAreInvalidResponses() = runBlocking {
        server.enqueue(jsonResponse(200, "{bad json"))
        server.enqueue(jsonResponse(200, ""))

        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.InvalidResponse)
        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.InvalidResponse)
    }

    @Test
    fun unpaired304IsNeverAnEmptySuccess() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(304))
        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.InvalidResponse)
    }

    @Test
    fun disconnectBecomesNetworkErrorWithoutSearchFallback() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()

        assertTrue(repository(client).search(validInput("kata")) is DictionarySearchState.NetworkError)
        assertEquals("/v1/words/kata", server.takeRequest(1, TimeUnit.SECONDS)?.path)
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    @Test
    fun responseTimeoutBecomesNetworkError() = runBlocking {
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotekWord)
            .setBodyDelay(250, TimeUnit.MILLISECONDS))
        val client = OkHttpClient.Builder()
            .readTimeout(40, TimeUnit.MILLISECONDS)
            .callTimeout(200, TimeUnit.MILLISECONDS)
            .build()

        assertTrue(repository(client).search(validInput("apotek")) is DictionarySearchState.NetworkError)
    }

    @Test
    fun cancellingLookupCancelsTheInFlightRetrofitCall() = runBlocking {
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotekWord)
            .setBodyDelay(2, TimeUnit.SECONDS))
        val lookup = launch { repository().search(validInput("apotek")) }
        server.takeRequest(1, TimeUnit.SECONDS)

        lookup.cancelAndJoin()

        assertTrue(lookup.isCancelled)
    }

    @Test
    fun configuredHttpClientPreservesUserAgentAndTimeouts() {
        val client = ApiConfiguration.createHttpClient()
        assertEquals(10_000, client.connectTimeoutMillis())
        assertEquals(15_000, client.readTimeoutMillis())
        assertEquals(20_000, client.callTimeoutMillis())

        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotekWord))
        val response = endpoint(client).getWord("apotek").execute()
        assertTrue(response.isSuccessful)

        assertEquals("KBBI-Daring-Android", server.takeRequest(1, TimeUnit.SECONDS)?.getHeader("User-Agent"))
    }

    @Test
    fun pathAndQueryParametersAreEncodedExactlyOnce() {
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotekWord))
        server.enqueue(jsonResponse(200, """{"data":[],"pagination":{}}"""))
        val endpoint = endpoint()
        val special = "kata/khusus & é?"

        endpoint.getWord(special).execute()
        val pathRequest = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertTrue(pathRequest.path.orEmpty().contains("kata%2Fkhusus%20&%20%C3%A9%3F"))
        assertFalse(pathRequest.path.orEmpty().contains("%2520"))

        endpoint.searchWords(special, 5, null).execute()
        val queryRequest = server.takeRequest(1, TimeUnit.SECONDS)!!
        assertEquals("kata/khusus & é?", queryRequest.requestUrl?.queryParameter("q"))
        assertTrue(queryRequest.path.orEmpty().contains("%26"))
        assertFalse(queryRequest.path.orEmpty().contains("%2520"))
    }

    @Test
    fun okHttpRevalidatesEtagAndKeepsCacheBoundToTheRequest() {
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotekWord)
            .addHeader("Cache-Control", "public, max-age=0")
            .addHeader("ETag", "\"entry-v1\""))
        server.enqueue(MockResponse().setResponseCode(304)
            .addHeader("Cache-Control", "public, max-age=60")
            .addHeader("ETag", "\"entry-v1\""))
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.word("buku", "buku"))
            .addHeader("Cache-Control", "public, max-age=60"))
        val cache = Cache(temporaryFolder.newFolder("http-cache"), 1024L * 1024L)
        val endpoint = endpoint(ApiConfiguration.createHttpClient(cache))

        val first = endpoint.getWord("apotek").execute()
        assertEquals(200, first.code())
        assertNull(server.takeRequest(1, TimeUnit.SECONDS)?.getHeader("If-None-Match"))

        val revalidated = endpoint.getWord("apotek").execute()
        val conditionalRequest = server.takeRequest(1, TimeUnit.SECONDS)
        assertEquals(200, revalidated.code())
        assertEquals("apotek", revalidated.body()?.data?.slug)
        assertEquals("\"entry-v1\"", conditionalRequest?.getHeader("If-None-Match"))
        assertEquals(304, revalidated.raw().networkResponse()?.code())

        val separateEntry = endpoint.getWord("buku").execute()
        assertEquals("buku", separateEntry.body()?.data?.slug)
        assertEquals("/v1/words/buku", server.takeRequest(1, TimeUnit.SECONDS)?.path)
    }

    private fun repository(
        client: OkHttpClient = OkHttpClient.Builder().build(),
        cooldown: RateLimitCooldown = FakeClock().cooldown()
    ) = DictionaryRepository(endpoint(client), cooldown)

    private fun endpoint(client: OkHttpClient = OkHttpClient.Builder().build()) =
        ApiConfiguration.createRetrofit(server.url("/v1/").toString(), client)
            .create(ApiEndpoint::class.java)

    private fun validInput(raw: String) = (DictionaryInput.validate(raw) as InputValidation.Valid).input

    private fun jsonResponse(code: Int, body: String) = MockResponse()
        .setResponseCode(code)
        .setHeader("Content-Type", "application/json; charset=utf-8")
        .setBody(body)

    private class FakeClock {
        private var elapsedMillis = 1_000L
        private val wallMillis = 1_700_000_000_000L

        fun cooldown() = RateLimitCooldown({ elapsedMillis }, { wallMillis })
    }
}
