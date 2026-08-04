package com.codexbar.android.core.domain.model

/**
 * Failures this app can actually produce.
 *
 * There are no per-provider auth errors any more: provider credentials live on the CodexBar host,
 * so a provider that fails to authenticate comes back as a row-level [ProviderUsage.error] inside
 * an otherwise successful snapshot. What can fail here is reaching and parsing the host.
 */
sealed class AppError {
    /** Host unreachable — usually the tailnet being down or the machine asleep. */
    data class NetworkError(val message: String, val cause: Throwable? = null) : AppError()

    /** Reached the host but it refused or failed. */
    data class HttpError(val code: Int, val message: String) : AppError()

    /** Reached the host but the body wasn't a snapshot we understand. */
    data class ParseError(val message: String, val cause: Throwable? = null) : AppError()

    /** No server URL configured yet — first run. */
    data object ServerNotConfigured : AppError()

    val userMessage: String
        get() = when (this) {
            is NetworkError -> "Can't reach CodexBar. Is Tailscale connected and the host awake?"
            is HttpError -> when (code) {
                401 -> "Unauthorized — check the dashboard token."
                404 -> "Snapshot endpoint not found — check the server URL."
                else -> "Server error $code."
            }
            is ParseError -> "Unexpected response from the server."
            ServerNotConfigured -> "Set your CodexBar server URL in Settings."
        }
}
