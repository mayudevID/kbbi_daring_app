package com.mayudev.kbbidaring.dictionary

import com.mayudev.kbbidaring.model.MainModel

sealed class DictionarySearchState {
    object Idle : DictionarySearchState()
    data class Loading(val originalQuery: String) : DictionarySearchState()
    data class Success(val result: MainModel) : DictionarySearchState()
    data class Suggestions(
        val originalQuery: String,
        val results: List<DictionarySuggestion>
    ) : DictionarySearchState()
    data class NotFound(val originalQuery: String) : DictionarySearchState()
    data class ValidationError(val reason: QueryValidationError) : DictionarySearchState()
    data class NetworkError(val originalQuery: String) : DictionarySearchState()
    data class RateLimited(val originalQuery: String, val retryAfterSeconds: Long) : DictionarySearchState()
    data class ServerError(val originalQuery: String, val statusCode: Int) : DictionarySearchState()
    data class InvalidResponse(val originalQuery: String) : DictionarySearchState()
    data class HttpError(val originalQuery: String) : DictionarySearchState()
}

data class DictionarySuggestion(
    val slug: String,
    val headword: String,
    val match: String?,
    val note: String?,
    val preview: String?
)
