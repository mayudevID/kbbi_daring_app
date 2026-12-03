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

/**
 * Menguji klasifikasi HTTP, fallback saran, pembatalan, dan cache melalui Retrofit serta MockWebServer.
 */
class DictionaryRepositoryTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    /**
     * Menjalankan MockWebServer sebelum skenario sehingga Retrofit mempunyai endpoint lokal.
     */
    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    /**
     * Mematikan MockWebServer setelah skenario untuk melepas server dan socket.
     */
    @After
    fun tearDown() {
        server.shutdown()
    }

    /**
     * Lookup sukses memakai path kata dan tidak mengirim pencarian saran.
     *
     * Arrange: Antrikan payload kata baku.
     * Act: Cari apotek dengan repository.
     * Assert: State Success memuat model benar, path tepat, dan tidak ada request kedua.
     */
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

    /**
     * 404 not_found memicu satu pencarian kandidat dengan batas lima tanpa memilih otomatis.
     *
     * Arrange: Antrikan 404 yang dikenali dan respons kandidat.
     * Act: Cari apotik.
     * Assert: Saran berjumlah lima dan path, query, limit, serta cursor sesuai kontrak.
     */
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

    /**
     * Slug saran dipakai untuk lookup, sementara query asli dipertahankan pada model.
     *
     * Arrange: Siapkan input apotik dan respons apotek.
     * Act: Panggil lookupSuggestion dengan slug apotek.
     * Assert: Path menggunakan apotek dan originalQuery tetap apotik.
     */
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

    /**
     * Daftar kandidat kosong setelah 404 menghasilkan NotFound.
     *
     * Arrange: Antrikan 404 not_found diikuti data kosong.
     * Act: Jalankan pencarian.
     * Assert: State akhirnya NotFound.
     */
    @Test
    fun emptySearchResultsBecomeNotFound() = runBlocking {
        server.enqueue(jsonResponse(404, DictionaryTestFixtures.error("not_found")))
        server.enqueue(jsonResponse(200, """{"data":[],"pagination":{"limit":5,"returned":0,"hasMore":false,"nextCursor":null}}"""))

        assertTrue(repository().search(validInput("tiada")) is DictionarySearchState.NotFound)
    }

    /**
     * Body 404 yang rusak tidak memicu fallback pencarian.
     *
     * Arrange: Antrikan 404 dengan body bukan JSON.
     * Act: Cari kata.
     * Assert: Hasil InvalidResponse dan hanya endpoint kata yang diminta.
     */
    @Test
    fun malformedNotFoundErrorDoesNotTriggerFallback() = runBlocking {
        server.enqueue(jsonResponse(404, "not json"))

        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.InvalidResponse)
        assertEquals("/v1/words/kata", server.takeRequest(1, TimeUnit.SECONDS)?.path)
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    /**
     * Status 400 tetap menjadi kesalahan input meski body malformed.
     *
     * Arrange: Antrikan 400 dengan teks biasa.
     * Act: Jalankan pencarian.
     * Assert: ValidationError membawa BAD_REQUEST.
     */
    @Test
    fun http400IsAnInputErrorEvenWhenItsBodyIsMalformed() = runBlocking {
        server.enqueue(jsonResponse(400, "bad request"))

        val state = repository().search(validInput("kata")) as DictionarySearchState.ValidationError

        assertEquals(QueryValidationError.BAD_REQUEST, state.reason)
    }

    /**
     * Retry-After numerik menentukan cooldown dan mencegah request berikutnya.
     *
     * Arrange: Gunakan jam palsu dan respons 429 Retry-After 12.
     * Act: Cari dua query berturutan.
     * Assert: Keduanya melaporkan 12 detik, tetapi hanya satu request sampai server.
     */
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

    /**
     * 429 tanpa Retry-After menggunakan satu menit dan tidak mencoba saran.
     *
     * Arrange: Antrikan 429 tanpa header jeda.
     * Act: Cari kata.
     * Assert: State menunjukkan 60 detik dan hanya satu request.
     */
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

    /**
     * Tanggal HTTP Retry-After diterjemahkan ke durasi dan header rusak ditolak.
     *
     * Arrange: Gunakan tanggal GMT sepuluh detik setelah epoch nol serta teks invalid.
     * Act: Panggil parser.
     * Assert: Durasi 10 detik dan teks invalid menghasilkan null.
     */
    @Test
    fun retryAfterHttpDateIsParsedAndMalformedHeaderUsesSafeDefault() {
        assertEquals(
            10L,
            RateLimitCooldown.parseRetryAfterSeconds("Thu, 01 Jan 1970 00:00:10 GMT", 0L)
        )
        assertNull(RateLimitCooldown.parseRetryAfterSeconds("later", 0L))
    }

    /**
     * Respons 500 dan 503 dibedakan sebagai error server dengan kode masing-masing.
     *
     * Arrange: Antrikan kedua status 5xx.
     * Act: Jalankan lookup untuk masing-masing.
     * Assert: ServerError menyimpan status yang diterima.
     */
    @Test
    fun serverErrorsAreDistinctFromNotFound() = runBlocking {
        listOf(500, 503).forEach { status ->
            server.enqueue(jsonResponse(status, "{}"))
            val state = repository().search(validInput("kata")) as DictionarySearchState.ServerError
            assertEquals(status, state.statusCode)
        }
    }

    /**
     * Status 403 yang tidak memiliki cabang khusus menghasilkan HttpError.
     *
     * Arrange: Antrikan respons 403.
     * Act: Cari kata.
     * Assert: State menjadi HttpError.
     */
    @Test
    fun unexpectedHttpStatusHasGenericHttpState() = runBlocking {
        server.enqueue(jsonResponse(403, "{}"))
        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.HttpError)
    }

    /**
     * JSON rusak dan body kosong pada 2xx menghasilkan respons invalid.
     *
     * Arrange: Antrikan JSON cacat lalu body kosong dengan status sukses.
     * Act: Jalankan dua lookup.
     * Assert: Keduanya menjadi InvalidResponse.
     */
    @Test
    fun malformedJsonAndEmptySuccessfulBodyAreInvalidResponses() = runBlocking {
        server.enqueue(jsonResponse(200, "{bad json"))
        server.enqueue(jsonResponse(200, ""))

        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.InvalidResponse)
        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.InvalidResponse)
    }

    /**
     * 304 tanpa cache hasil sebelumnya tidak diperlakukan sebagai sukses kosong.
     *
     * Arrange: Antrikan 304 tanpa respons cache pendahulu.
     * Act: Cari kata.
     * Assert: State adalah InvalidResponse.
     */
    @Test
    fun unpaired304IsNeverAnEmptySuccess() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(304))
        assertTrue(repository().search(validInput("kata")) is DictionarySearchState.InvalidResponse)
    }

    /**
     * Socket terputus menjadi NetworkError tanpa fallback pencarian.
     *
     * Arrange: Atur server memutus socket dan nonaktifkan retry koneksi.
     * Act: Cari kata.
     * Assert: State NetworkError dan hanya satu request terkirim.
     */
    @Test
    fun disconnectBecomesNetworkErrorWithoutSearchFallback() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        val client = OkHttpClient.Builder().retryOnConnectionFailure(false).build()

        assertTrue(repository(client).search(validInput("kata")) is DictionarySearchState.NetworkError)
        assertEquals("/v1/words/kata", server.takeRequest(1, TimeUnit.SECONDS)?.path)
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    /**
     * Respons yang melewati read timeout diklasifikasikan sebagai NetworkError.
     *
     * Arrange: Tunda body lebih lama daripada timeout client.
     * Act: Cari kata.
     * Assert: Repository mengembalikan NetworkError.
     */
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

    /**
     * Pembatalan coroutine lookup membatalkan request Retrofit yang masih aktif.
     *
     * Arrange: Tunda body, mulai lookup, dan tunggu request diterima.
     * Act: Batalkan lalu gabungkan coroutine lookup.
     * Assert: Job lookup berstatus cancelled.
     */
    @Test
    fun cancellingLookupCancelsTheInFlightRetrofitCall() = runBlocking {
        server.enqueue(jsonResponse(200, DictionaryTestFixtures.apotekWord)
            .setBodyDelay(2, TimeUnit.SECONDS))
        val lookup = launch { repository().search(validInput("apotek")) }
        server.takeRequest(1, TimeUnit.SECONDS)

        lookup.cancelAndJoin()

        assertTrue(lookup.isCancelled)
    }

    /**
     * Client mempertahankan timeout konfigurasi dan header User-Agent.
     *
     * Arrange: Buat client ApiConfiguration dan antrikan sukses.
     * Act: Lakukan request endpoint kata.
     * Assert: Timeout 10/15/20 detik dan header sesuai nilai aplikasi.
     */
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

    /**
     * Karakter khusus pada path dan query di-encode satu kali oleh Retrofit.
     *
     * Arrange: Siapkan input dengan slash, spasi, ampersand, aksen, dan tanda tanya.
     * Act: Kirim request path dan query.
     * Assert: URL ter-encode sesuai konteks dan tidak double-encoded.
     */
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

    /**
     * Cache memvalidasi ulang ETag dan menjaga respons tetap terkait dengan kata yang diminta.
     *
     * Arrange: Antrikan 200 ber-ETag, 304, lalu entry kata berbeda.
     * Act: Minta apotek dua kali lalu buku.
     * Assert: Request ulang kondisional memakai body cache dan entry buku tidak tercampur.
     */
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

/**
 * Membangun DictionaryRepository dengan endpoint lokal dan cooldown jam palsu.
 */
    private fun repository(
        client: OkHttpClient = OkHttpClient.Builder().build(),
        cooldown: RateLimitCooldown = FakeClock().cooldown()
    ) = DictionaryRepository(endpoint(client), cooldown)

/**
 * Membuat ApiEndpoint dari Retrofit yang diarahkan ke MockWebServer.
 */
    private fun endpoint(client: OkHttpClient = OkHttpClient.Builder().build()) =
        ApiConfiguration.createRetrofit(server.url("/v1/").toString(), client)
            .create(ApiEndpoint::class.java)

/**
 * Memvalidasi fixture query agar test repository berfokus pada perilaku HTTP.
 */
    private fun validInput(raw: String) = (DictionaryInput.validate(raw) as InputValidation.Valid).input

/**
 * Membuat MockResponse JSON dengan kode dan payload skenario.
 */
    private fun jsonResponse(code: Int, body: String) = MockResponse()
        .setResponseCode(code)
        .setHeader("Content-Type", "application/json; charset=utf-8")
        .setBody(body)

/**
 * Jam deterministik untuk menguji cooldown tanpa menunggu waktu nyata.
 */
    private class FakeClock {
        private var elapsedMillis = 1_000L
        private val wallMillis = 1_700_000_000_000L

/**
 * Menghubungkan sumber jam palsu ke RateLimitCooldown.
 */
        fun cooldown() = RateLimitCooldown({ elapsedMillis }, { wallMillis })
    }
}
