package com.mayudev.kbbidaring.dictionary

import java.util.Locale

data class SearchInput(val originalQuery: String, val normalizedQuery: String)

enum class QueryValidationError { BLANK, TOO_LONG, BAD_REQUEST }

sealed class InputValidation {
    data class Valid(val input: SearchInput) : InputValidation()
    data class Invalid(val reason: QueryValidationError) : InputValidation()
}

object DictionaryInput {
    const val MAX_LENGTH = 64

    fun validate(input: String): InputValidation {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return InputValidation.Invalid(QueryValidationError.BLANK)

        val normalized = trimmed.lowercase(Locale.ROOT)
        if (normalized.codePointCount(0, normalized.length) > MAX_LENGTH) {
            return InputValidation.Invalid(QueryValidationError.TOO_LONG)
        }
        return InputValidation.Valid(SearchInput(trimmed, normalized))
    }

    /** Slugs returned by the API are validated before being used as path parameters. */
    fun normalizeSlug(slug: String): String? {
        val normalized = slug.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length) > MAX_LENGTH) return null
        return normalized
    }
}
