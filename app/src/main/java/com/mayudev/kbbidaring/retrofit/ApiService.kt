package com.mayudev.kbbidaring.retrofit

import android.content.Context
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object ApiService {
    const val BASE_URL = "https://kamusdaring.web.id/v1/"
    private const val CACHE_SIZE_BYTES = 10L * 1024L * 1024L
    private val lock = Any()

    @Volatile
    private var endpointInstance: ApiEndpoint? = null

    fun endpoint(context: Context): ApiEndpoint {
        endpointInstance?.let { return it }
        return synchronized(lock) {
            endpointInstance ?: createEndpoint(
                baseUrl = BASE_URL,
                client = createHttpClient(
                    cache = Cache(File(context.applicationContext.cacheDir, "kamus-daring-http"), CACHE_SIZE_BYTES)
                )
            ).also { endpointInstance = it }
        }
    }

    internal fun createEndpoint(baseUrl: String, client: OkHttpClient): ApiEndpoint =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiEndpoint::class.java)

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
