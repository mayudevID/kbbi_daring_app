package com.mayudev.kbbidaring.retrofit

import com.mayudev.kbbidaring.retrofit.dto.SearchResponseDto
import com.mayudev.kbbidaring.retrofit.dto.WordResponseDto
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiEndpoint {
    @GET("words/{slug}")
    fun getWord(@Path("slug") slug: String): Call<WordResponseDto>

    @GET("search")
    fun searchWords(
        @Query("q") query: String,
        @Query("limit") limit: Int,
        @Query("cursor") cursor: String? = null
    ): Call<SearchResponseDto>
}
