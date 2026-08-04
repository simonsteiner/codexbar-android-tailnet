package com.codexbar.android.core.network.dashboard

import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Url

/**
 * The app's entire remote surface: one snapshot document.
 *
 * The URL is supplied per call because the host is user-configured, so Retrofit's base URL is only
 * a placeholder. [authorization] is sent only when the user pointed the app straight at
 * `codexbar serve`; against the tailnet proxy no credential is needed or stored.
 */
interface DashboardApiService {

    @GET
    suspend fun snapshot(
        @Url url: String,
        @Header("Authorization") authorization: String? = null
    ): SnapshotDto
}
