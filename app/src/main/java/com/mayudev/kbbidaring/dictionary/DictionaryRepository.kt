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

class DictionaryRepository @Inject constructor(
    private val endpoint: ApiEndpoint,
    private val cooldown: RateLimitCooldown
) {
    suspend fun search(input: SearchInput): DictionarySearchState {
        cooldown.remainingSeconds().takeIf { it > 0L }?.let {
            return DictionarySearchState.RateLimited(input.originalQuery, it)
        }
        return lookup(input, input.normalizedQuery, allowFallback = true)
    }

    suspend fun lookupSuggestion(input: SearchInput, returnedSlug: String): DictionarySearchState {
        cooldown.remainingSeconds().takeIf { it > 0L }?.let {
            return DictionarySearchState.RateLimited(input.originalQuery, it)
        }
        val slug = DictionaryInput.normalizeSlug(returnedSlug)
            ?: return DictionarySearchState.InvalidResponse(input.originalQuery)
        return lookup(input, slug, allowFallback = false)
    }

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

    private fun rateLimited(input: SearchInput, retryAfter: String?): DictionarySearchState {
        cooldown.record(retryAfter)
        return DictionarySearchState.RateLimited(input.originalQuery, cooldown.remainingSeconds())
    }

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

    private fun Exception.toSearchFailure(originalQuery: String): DictionarySearchState = when (this) {
        is JsonParseException, is MalformedJsonException, is EOFException ->
            DictionarySearchState.InvalidResponse(originalQuery)
        is IOException -> DictionarySearchState.NetworkError(originalQuery)
        else -> DictionarySearchState.InvalidResponse(originalQuery)
    }

    companion object {
        const val SUGGESTION_LIMIT = 5
    }
}

private suspend fun <T : Any> Call<T>.awaitResponse(): Response<T> =
    suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback<T> {
            override fun onResponse(call: Call<T>, response: Response<T>) {
                if (continuation.isActive) continuation.resume(response)
            }

            override fun onFailure(call: Call<T>, throwable: Throwable) {
                if (continuation.isActive) continuation.resumeWithException(throwable)
            }
        })
    }
