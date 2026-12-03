package com.mayudev.kbbidaring.dictionary

import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import com.mayudev.kbbidaring.retrofit.ApiEndpoint
import com.mayudev.kbbidaring.retrofit.dto.ApiErrorResponseDto
import com.mayudev.kbbidaring.retrofit.dto.SearchResponseDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import javax.inject.Inject
import java.io.EOFException
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Mengorkestrasi lookup API, fallback saran, parsing respons, dan klasifikasi error.
 *
 * Retrofit endpoint serta cooldown disuntikkan melalui constructor. Repository
 * mengembalikan [DictionarySearchState] sehingga ViewModel tidak bergantung pada
 * bentuk HTTP/DTO. Permintaan API masih berupa `Call`; adapter suspend di bawah
 * menghubungkan callback Retrofit ke Coroutine dan membatalkan Call ketika
 * Coroutine dibatalkan.
 *
 * @property endpoint Endpoint Retrofit untuk lookup kata dan pencarian saran.
 * @property cooldown Pengendali jeda setelah status HTTP 429.
 */
class DictionaryRepository @Inject constructor(
    private val endpoint: ApiEndpoint,
    private val cooldown: RateLimitCooldown
) {
    /**
     * Mencari query tervalidasi melalui endpoint kata; 404 `not_found` dapat
     * beralih ke pencarian saran kecuali cooldown sedang aktif.
     *
     * @param input Query asli dan bentuk ternormalisasi.
     * @return State domain yang mewakili sukses, saran, atau jenis kegagalan.
     */
    suspend fun search(input: SearchInput): DictionarySearchState {
        cooldown.remainingSeconds().takeIf { it > 0L }?.let {
            return DictionarySearchState.RateLimited(input.originalQuery, it)
        }
        return lookup(input, input.normalizedQuery, allowFallback = true)
    }

    /** Melakukan lookup langsung pada slug saran tervalidasi tanpa fallback saran kedua. */
    suspend fun lookupSuggestion(input: SearchInput, returnedSlug: String): DictionarySearchState {
        cooldown.remainingSeconds().takeIf { it > 0L }?.let {
            return DictionarySearchState.RateLimited(input.originalQuery, it)
        }
        val slug = DictionaryInput.normalizeSlug(returnedSlug)
            ?: return DictionarySearchState.InvalidResponse(input.originalQuery)
        return lookup(input, slug, allowFallback = false)
    }

    /**
     * Memanggil endpoint kata dan mengklasifikasikan sukses, status HTTP,
     * respons invalid, rate limit, serta kegagalan I/O. Pembatalan Coroutine
     * dilempar kembali agar tidak berubah menjadi state error.
     *
     * @param input Query asli untuk label state dan model domain.
     * @param slug Path kata yang diminta ke endpoint.
     * @param allowFallback Menentukan apakah 404 yang valid boleh memulai pencarian saran.
     * @return State hasil lookup atau kegagalan yang diklasifikasikan.
     */
    private suspend fun lookup(
        input: SearchInput,
        slug: String,
        allowFallback: Boolean
    ): DictionarySearchState {
        return try {
            val response = endpoint.getWord(slug).awaitResponse()
            when {
                response.isSuccessful -> {
                    val body = response.body() ?: return DictionarySearchState.InvalidResponse(input.originalQuery)
                    val result = DictionaryMapper.map(body, input.originalQuery)
                        ?: return DictionarySearchState.InvalidResponse(input.originalQuery)
                    DictionarySearchState.Success(result)
                }
                response.code() == 304 -> DictionarySearchState.InvalidResponse(input.originalQuery)
                response.code() == 400 -> DictionarySearchState.ValidationError(QueryValidationError.BAD_REQUEST)
                response.code() == 404 -> {
                    // Fallback hanya berlaku untuk error API yang secara eksplisit
                    // menandai kata tidak ditemukan; body error lain dianggap invalid.
                    val errorCode = response.errorCodeOrNull()
                    if (errorCode != "not_found") {
                        DictionarySearchState.InvalidResponse(input.originalQuery)
                    } else if (allowFallback) {
                        searchSuggestions(input)
                    } else {
                        DictionarySearchState.NotFound(input.originalQuery)
                    }
                }
                response.code() == 429 -> rateLimited(input, response.headers()["Retry-After"])
                response.code() in 500..599 ->
                    DictionarySearchState.ServerError(input.originalQuery, response.code())
                else -> DictionarySearchState.HttpError(input.originalQuery)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            failure.toSearchFailure(input.originalQuery)
        }
    }

    /**
     * Meminta daftar kandidat setelah 404 yang dikenali pada lookup tepat.
     *
     * @param input Query yang dipakai pada parameter q endpoint pencarian.
     * @return State Suggestions, NotFound, atau error hasil endpoint.
     */
    private suspend fun searchSuggestions(input: SearchInput): DictionarySearchState {
        return try {
            val response = endpoint.searchWords(
                query = input.normalizedQuery,
                limit = SUGGESTION_LIMIT,
                cursor = null
            ).awaitResponse()
            when {
                response.isSuccessful -> {
                    val body = response.body() ?: return DictionarySearchState.InvalidResponse(input.originalQuery)
                    mapSuggestions(body, input.originalQuery)
                }
                response.code() == 400 -> DictionarySearchState.ValidationError(QueryValidationError.BAD_REQUEST)
                response.code() == 429 -> rateLimited(input, response.headers()["Retry-After"])
                response.code() in 500..599 ->
                    DictionarySearchState.ServerError(input.originalQuery, response.code())
                else -> DictionarySearchState.HttpError(input.originalQuery)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            failure.toSearchFailure(input.originalQuery)
        }
    }

    /**
     * Membersihkan dan memvalidasi setiap kandidat sebelum dipaparkan ke UI.
     *
     * @param response DTO hasil pencarian API.
     * @param originalQuery Query awal yang ditampilkan bersama kandidat.
     * @return State Suggestions, NotFound, atau InvalidResponse.
     */
    private fun mapSuggestions(
        response: SearchResponseDto,
        originalQuery: String
    ): DictionarySearchState {
        val apiResults = response.data ?: return DictionarySearchState.InvalidResponse(originalQuery)
        if (apiResults.isEmpty()) return DictionarySearchState.NotFound(originalQuery)

        val suggestions = apiResults.mapNotNull { item ->
            val slug = item?.slug?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val headword = item.headword?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            if (DictionaryInput.normalizeSlug(slug) == null) return@mapNotNull null
            DictionarySuggestion(
                slug = slug,
                headword = headword,
                match = item.match?.trim()?.takeIf { it.isNotEmpty() },
                note = item.note?.trim()?.takeIf { it.isNotEmpty() },
                preview = item.preview?.trim()?.takeIf { it.isNotEmpty() }
            )
        }
        if (suggestions.isEmpty()) return DictionarySearchState.InvalidResponse(originalQuery)
        return DictionarySearchState.Suggestions(originalQuery, suggestions.toList())
    }

    /**
     * Merekam cooldown dan menghasilkan state rate limit dengan sisa detik aktual.
     *
     * @param input Query yang sedang dibatasi.
     * @param retryAfter Nilai header HTTP bila tersedia.
     * @return State RateLimited dengan perkiraan jeda.
     */
    private fun rateLimited(input: SearchInput, retryAfter: String?): DictionarySearchState {
        cooldown.record(retryAfter)
        return DictionarySearchState.RateLimited(input.originalQuery, cooldown.remainingSeconds())
    }

    /**
     * Membaca kode error JSON dari body HTTP bila body tersedia dan valid.
     *
     * @return Kode error API, atau null bila body tidak dapat dibaca/diparsing.
     */
    private fun Response<*>.errorCodeOrNull(): String? {
        val body = try {
            errorBody()?.string()?.takeIf { it.isNotBlank() } ?: return null
        } catch (_: Exception) {
            return null
        }
        return try {
            Gson().fromJson(body, ApiErrorResponseDto::class.java)?.error?.code
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Mengubah error parsing dan I/O menjadi state domain tanpa menelan pembatalan.
     *
     * @param originalQuery Query untuk mengisi state error.
     * @return NetworkError untuk IOException dan InvalidResponse untuk error lain.
     */
    private fun Exception.toSearchFailure(originalQuery: String): DictionarySearchState = when (this) {
        is JsonParseException, is MalformedJsonException, is EOFException ->
            DictionarySearchState.InvalidResponse(originalQuery)
        is IOException -> DictionarySearchState.NetworkError(originalQuery)
        else -> DictionarySearchState.InvalidResponse(originalQuery)
    }

    /** Namespace konstanta tetap untuk operasi pencarian repository. */
    companion object {
        /** Jumlah kandidat maksimum yang diminta endpoint saran dalam satu pencarian. */
        const val SUGGESTION_LIMIT = 5
    }
}

/**
 * Menjembatani Retrofit [Call] berbasis callback dengan pemanggil suspend.
 * Pembatalan continuation membatalkan Call; callback hanya melanjutkan
 * continuation yang masih aktif. Error callback diteruskan kepada pemanggil
 * untuk diklasifikasikan repository.
 *
 * @receiver Call Retrofit yang belum dieksekusi.
 * @return Respons HTTP, termasuk status non-2xx untuk diklasifikasikan pemanggil.
 */
private suspend fun <T : Any> Call<T>.awaitResponse(): Response<T> =
    suspendCancellableCoroutine { continuation ->
        // Propagasikan pembatalan Coroutine ke permintaan OkHttp yang sedang berjalan.
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback<T> {
            /**
             * Melanjutkan continuation bila respons datang sebelum pembatalan.
             *
             * @param call Call Retrofit yang menyelesaikan request.
             * @param response Hasil HTTP termasuk body atau status error.
             */
            override fun onResponse(call: Call<T>, response: Response<T>) {
                if (continuation.isActive) continuation.resume(response)
            }

            /**
             * Mengirim kegagalan jaringan ke coroutine pemanggil bila masih aktif.
             *
             * @param call Call yang mengalami kegagalan.
             * @param throwable Penyebab kegagalan callback.
             */
            override fun onFailure(call: Call<T>, throwable: Throwable) {
                if (continuation.isActive) continuation.resumeWithException(throwable)
            }
        })
    }
