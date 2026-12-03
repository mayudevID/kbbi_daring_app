package com.mayudev.kbbidaring.di

import android.content.Context
import com.mayudev.kbbidaring.dictionary.RateLimitCooldown
import com.mayudev.kbbidaring.retrofit.ApiConfiguration
import com.mayudev.kbbidaring.retrofit.ApiEndpoint
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.Cache
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import javax.inject.Singleton

/**
 * Penyedia dependency jaringan yang digunakan bersama selama proses aplikasi.
 *
 * Provider membentuk rantai cache dan OkHttpClient, Retrofit, lalu
 * [ApiEndpoint]. [RateLimitCooldown] juga berumur SingletonComponent agar
 * penolakan sementara setelah HTTP 429 dipakai bersama oleh repository.
 * Hilt menggunakan parameter provider sebagai edge dependency graph; objek
 * konkret dibuat sesuai scope yang tertera, bukan seluruh dependency otomatis
 * menjadi singleton.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    /**
     * Membuat cache HTTP pada direktori cache aplikasi dan membangun client.
     *
     * @param context Context aplikasi dari qualifier Hilt, bukan Context Activity.
     * @return OkHttpClient dengan cache dan pengaturan jaringan aplikasi.
     */
    @Provides
    @Singleton
    fun provideOkHttpClient(@ApplicationContext context: Context): OkHttpClient {
        val cache = Cache(
            ApiConfiguration.cacheDirectory(context),
            ApiConfiguration.CACHE_SIZE_BYTES
        )
        return ApiConfiguration.createHttpClient(cache)
    }

    /**
     * Membuat Retrofit memakai URL tetap dan OkHttpClient dari graph Hilt.
     *
     * @param client Client HTTP yang telah disediakan.
     * @return Retrofit dengan base URL dan converter Gson.
     */
    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient): Retrofit =
        ApiConfiguration.createRetrofit(ApiConfiguration.BASE_URL, client)

    /**
     * Meminta Retrofit membuat implementasi runtime dari interface API.
     *
     * @param retrofit Retrofit yang telah dikonfigurasi.
     * @return Proxy runtime untuk memanggil endpoint API.
     */
    @Provides
    @Singleton
    fun provideApiEndpoint(retrofit: Retrofit): ApiEndpoint =
        retrofit.create(ApiEndpoint::class.java)

    /** Membuat penghitung cooldown bersama untuk respons pembatasan laju. */
    @Provides
    @Singleton
    fun provideRateLimitCooldown(): RateLimitCooldown = RateLimitCooldown()
}
