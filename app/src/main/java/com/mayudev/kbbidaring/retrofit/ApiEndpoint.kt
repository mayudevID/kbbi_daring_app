package com.mayudev.kbbidaring.retrofit

import com.mayudev.kbbidaring.retrofit.dto.SearchResponseDto
import com.mayudev.kbbidaring.retrofit.dto.WordResponseDto
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** Deklarasi endpoint HTTP yang implementasi runtime-nya dibuat oleh Retrofit. */
interface ApiEndpoint {
    /**
     * Meminta detail kata berdasarkan slug pada path `words/{slug}`.
     *
     * @param slug Slug kata yang sudah dinormalisasi dan divalidasi.
     * @return Call Retrofit untuk respons DTO kata.
     */
    @GET("words/{slug}")
    fun getWord(@Path("slug") slug: String): Call<WordResponseDto>

    /**
     * Meminta kandidat kata menggunakan query dan batas hasil API.
     *
     * @param query Query yang sudah dinormalisasi.
     * @param limit Jumlah maksimum kandidat yang diminta.
     * @param cursor Kursor opsional untuk halaman berikutnya; repository saat ini mengirim null.
     * @return Call Retrofit untuk respons pencarian.
     */
    @GET("search")
    fun searchWords(
        @Query("q") query: String,
        @Query("limit") limit: Int,
        @Query("cursor") cursor: String? = null
    ): Call<SearchResponseDto>
}
