package com.mayudev.kbbidaring.retrofit

import android.content.Context
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

/** Konfigurasi dasar Retrofit dan OkHttp yang digunakan [NetworkModule]. */
object ApiConfiguration {
    /** URL root API kamus; semua path endpoint relatif terhadap URL ini. */
    const val BASE_URL = "https://kamusdaring.web.id/v1/"
    /** Batas cache HTTP lokal sebesar 10 MiB. */
    const val CACHE_SIZE_BYTES = 10L * 1024L * 1024L

    /**
     * Menghasilkan direktori cache di cache aplikasi, bukan direktori Activity.
     *
     * @param context Context pemanggil; fungsi memakai applicationContext.
     * @return Direktori cache HTTP bernama `kamus-daring-http`.
     */
    fun cacheDirectory(context: Context): File =
        File(context.applicationContext.cacheDir, "kamus-daring-http")

    /**
     * Membuat Retrofit dengan base URL, OkHttpClient, dan converter Gson.
     *
     * @param baseUrl URL root API yang harus diakhiri slash.
     * @param client OkHttpClient untuk timeout, cache, dan interceptor.
     * @return Instance Retrofit yang siap membuat ApiEndpoint.
     */
    internal fun createRetrofit(baseUrl: String, client: OkHttpClient): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

    /**
     * Membuat OkHttpClient dengan timeout 10/15/20 detik, cache opsional,
     * serta User-Agent tetap untuk request API.
     *
     * @param cache Cache HTTP yang dikelola pemanggil, atau null bila tidak dipakai.
     */
    internal fun createHttpClient(cache: Cache? = null): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .cache(cache)
            .addInterceptor { chain ->
                // Satu interceptor menambahkan header yang konsisten pada setiap request.
                chain.proceed(
                    chain.request().newBuilder()
                        .header("User-Agent", "KBBI-Daring-Android")
                        .build()
                )
            }
            .build()
}
