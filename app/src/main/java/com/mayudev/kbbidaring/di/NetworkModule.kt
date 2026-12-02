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

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    @Provides
    @Singleton
    fun provideOkHttpClient(@ApplicationContext context: Context): OkHttpClient {
        val cache = Cache(
            ApiConfiguration.cacheDirectory(context),
            ApiConfiguration.CACHE_SIZE_BYTES
        )
        return ApiConfiguration.createHttpClient(cache)
    }

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient): Retrofit =
        ApiConfiguration.createRetrofit(ApiConfiguration.BASE_URL, client)

    @Provides
    @Singleton
    fun provideApiEndpoint(retrofit: Retrofit): ApiEndpoint =
        retrofit.create(ApiEndpoint::class.java)

    @Provides
    @Singleton
    fun provideRateLimitCooldown(): RateLimitCooldown = RateLimitCooldown()
}
