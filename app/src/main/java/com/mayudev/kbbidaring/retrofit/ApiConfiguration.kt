package com.mayudev.kbbidaring.retrofit

import android.content.Context
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object ApiConfiguration {
    const val BASE_URL = "https://kamusdaring.web.id/v1/"
    const val CACHE_SIZE_BYTES = 10L * 1024L * 1024L

    fun cacheDirectory(context: Context): File =
        File(context.applicationContext.cacheDir, "kamus-daring-http")

    internal fun createRetrofit(baseUrl: String, client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    internal fun createHttpClient(cache: Cache? = null): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .cache(cache)
            .addInterceptor { chain ->
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", "KBBI-Daring-Android")
                        .build()
                )
            }
            .build()
}
