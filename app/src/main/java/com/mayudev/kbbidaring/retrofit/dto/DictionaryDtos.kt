package com.mayudev.kbbidaring.retrofit.dto

import com.google.gson.annotations.SerializedName

/** Nullable DTO properties are intentional: Gson does not enforce Kotlin nullability. */
data class WordResponseDto(
    @SerializedName("data") val data: WordDataDto? = null,
    @SerializedName("links") val links: Map<String, Any?>? = null,
    @SerializedName("meta") val meta: Map<String, Any?>? = null
)

data class WordDataDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("headword") val headword: String? = null,
    @SerializedName("syllables") val syllables: String? = null,
    @SerializedName("pronunciation") val pronunciation: String? = null,
    @SerializedName("etymology") val etymology: String? = null,
    @SerializedName("root") val root: RootDto? = null,
    @SerializedName("wordClasses") val wordClasses: List<String?>? = null,
    @SerializedName("domains") val domains: List<String?>? = null,
    @SerializedName("registers") val registers: List<String?>? = null,
    @SerializedName("originLanguages") val originLanguages: List<String?>? = null,
    @SerializedName("senses") val senses: List<SenseDto?>? = null,
    @SerializedName("relations") val relations: List<RelationDto?>? = null,
    @SerializedName("rhymes") val rhymes: List<RhymeDto?>? = null,
    @SerializedName("correction") val correction: CorrectionDto? = null
)

data class RootDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("word") val word: String? = null
)

data class SenseDto(
    @SerializedName("number") val number: Int? = null,
    @SerializedName("wordClass") val wordClass: String? = null,
    @SerializedName("domain") val domain: String? = null,
    @SerializedName("definition") val definition: String? = null,
    @SerializedName("examples") val examples: List<String?>? = null
)

data class RelationDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("word") val word: String? = null,
    @SerializedName("relation") val relation: String? = null
)

data class RhymeDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("headword") val headword: String? = null,
    @SerializedName("syllables") val syllables: String? = null
)

data class CorrectionDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("input") val input: String? = null,
    @SerializedName("canonical") val canonical: String? = null
)

data class SearchResponseDto(
    @SerializedName("data") val data: List<SearchResultDto?>? = null,
    @SerializedName("pagination") val pagination: SearchPaginationDto? = null,
    @SerializedName("meta") val meta: Map<String, Any?>? = null
)

data class SearchResultDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("headword") val headword: String? = null,
    @SerializedName("syllables") val syllables: String? = null,
    @SerializedName("match") val match: String? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("preview") val preview: String? = null
)

data class SearchPaginationDto(
    @SerializedName("limit") val limit: Int? = null,
    @SerializedName("offset") val offset: Int? = null,
    @SerializedName("returned") val returned: Int? = null,
    @SerializedName("hasMore") val hasMore: Boolean? = null,
    @SerializedName("nextCursor") val nextCursor: String? = null,
    @SerializedName("maxDepth") val maxDepth: Int? = null
)

data class ApiErrorResponseDto(
    @SerializedName("error") val error: ApiErrorDto? = null,
    @SerializedName("docs") val docs: String? = null
)

data class ApiErrorDto(
    @SerializedName("code") val code: String? = null,
    @SerializedName("message") val message: String? = null
)
