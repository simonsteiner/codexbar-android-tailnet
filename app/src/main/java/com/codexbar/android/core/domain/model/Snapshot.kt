package com.codexbar.android.core.domain.model

import java.time.Instant

/**
 * A CodexBar `dashboard-v1` snapshot.
 *
 * Providers are whatever the host reports — CodexBar supports 60+ of them and the set changes with
 * the user's config, so nothing here is a fixed enum. The host has already redacted identity and
 * resolved display hints, so this is a display contract rather than raw provider data.
 *
 * See docs/dashboard-api.md in steipete/CodexBar.
 */
data class Snapshot(
    val generatedAt: Instant,
    val staleAfterSeconds: Long,
    val codexBarVersion: String?,
    val providers: List<ProviderUsage>
) {
    /** The host's own hint for when this snapshot should stop being trusted. */
    fun isStaleAt(now: Instant): Boolean =
        now.isAfter(generatedAt.plusSeconds(staleAfterSeconds))

    /** Windows across all providers, soonest reset first. Drives the widget and tile. */
    fun windowsByUrgency(): List<Pair<ProviderUsage, UsageWindow>> =
        providers.flatMap { provider -> provider.windows.map { provider to it } }
            .sortedBy { it.second.resetsAt ?: Instant.MAX }

    /** The single most-consumed window, which is what a one-line surface should show. */
    fun mostConsumedWindow(): Pair<ProviderUsage, UsageWindow>? =
        providers.flatMap { provider -> provider.windows.map { provider to it } }
            .maxByOrNull { it.second.utilization }
}

data class ProviderUsage(
    val id: String,
    val name: String,
    /** ARGB from `display.accentColor`, already opaque. */
    val accentColor: Long,
    val sortKey: Int,
    val plan: String?,
    /** Domain half of the redacted account email; the local part never leaves the host. */
    val accountDomain: String?,
    val source: String?,
    val status: ProviderStatus?,
    val windows: List<UsageWindow>,
    val credits: Credits?,
    val cost: Cost?,
    /** Row-level failure. A provider can fail and still carry usable cost data. */
    val error: String?,
    val updatedAt: Instant?
) {
    val hasUsage: Boolean get() = windows.isNotEmpty()
}

data class UsageWindow(
    val kind: String?,
    val label: String,
    /** 0.0..1.0, converted from the payload's integer percent. */
    val utilization: Double,
    /**
     * Headroom left, 0.0..1.0. Taken from the payload's own `remainingPercent` where present
     * rather than derived, since the host rounds the two independently. This is what the UI
     * leads with — "what can I still spend" is the question the app exists to answer.
     */
    val remaining: Double,
    val resetsAt: Instant?
) {
    val usedPercent: Int get() = (utilization * 100).toInt()
    val remainingPercent: Int get() = (remaining * 100).toInt()
    val isExhausted: Boolean get() = remaining <= 0.0
}

data class ProviderStatus(
    val level: StatusLevel,
    val label: String?
)

enum class StatusLevel {
    OK, WARNING, CRITICAL, UNKNOWN;

    companion object {
        fun from(raw: String?): StatusLevel = when (raw?.lowercase()) {
            "ok" -> OK
            "warning" -> WARNING
            "critical" -> CRITICAL
            else -> UNKNOWN
        }
    }
}

data class Credits(
    val remaining: Double,
    val unit: String?
)

data class Cost(
    val todayUSD: Double?,
    val last30DaysUSD: Double?
)
