package com.codexbar.android.di

import com.codexbar.android.BuildConfig
import com.codexbar.android.core.network.RetryInterceptor
import com.codexbar.android.core.network.dashboard.DashboardApiService
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

/**
 * One client, one endpoint.
 *
 * There is no per-provider client or token-refresh authenticator any more — the CodexBar host owns
 * every provider credential and hands back a single already-authenticated snapshot.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    /** Placeholder: every call supplies a full URL via `@Url`, since the host is user-configured. */
    private const val PLACEHOLDER_BASE_URL = "http://localhost/"

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true // the contract may gain fields without breaking older builds
        coerceInputValues = true
        explicitNulls = false
    }

    /** Has constructor defaults rather than an @Inject constructor, so bind it explicitly. */
    @Provides
    @Singleton
    fun provideRetryInterceptor(): RetryInterceptor = RetryInterceptor()

    @Provides
    @Singleton
    fun provideOkHttpClient(retryInterceptor: RetryInterceptor): OkHttpClient =
        OkHttpClient.Builder()
            .addInterceptor(retryInterceptor)
            .apply {
                if (BuildConfig.IS_DEBUG) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
                    )
                }
            }
            // The host fans out to every enabled provider before answering, so the read timeout
            // has to sit above the CodexBar server's own request timeout.
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(PLACEHOLDER_BASE_URL)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideDashboardApiService(retrofit: Retrofit): DashboardApiService =
        retrofit.create(DashboardApiService::class.java)
}
