package com.codexbar.android.core.network.dashboard

import com.codexbar.android.core.domain.model.Cost
import com.codexbar.android.core.domain.model.Credits
import com.codexbar.android.core.domain.model.ProviderStatus
import com.codexbar.android.core.domain.model.ProviderUsage
import com.codexbar.android.core.domain.model.Snapshot
import com.codexbar.android.core.domain.model.StatusLevel
import com.codexbar.android.core.domain.model.UsageWindow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * Wire types for `GET /dashboard/v1/snapshot`.
 *
 * Every field beyond `schemaVersion` is optional on purpose: the contract lets a provider row carry
 * an error with no windows, or windows with no reset, and new fields may appear in later hosts.
 * Decoding is lenient so an unknown key never blanks the whole dashboard.
 */
@Serializable
data class SnapshotDto(
    val schemaVersion: Int = 1,
    val generatedAt: String? = null,
    val staleAfterSeconds: Long = 180,
    val host: HostDto? = null,
    val providers: List<ProviderDto> = emptyList()
)

@Serializable
data class HostDto(
    val codexBarVersion: String? = null,
    val refreshIntervalSeconds: Long = 0
)

@Serializable
data class ProviderDto(
    val id: String,
    val name: String? = null,
    val enabled: Boolean = true,
    val source: String? = null,
    val status: StatusDto? = null,
    val identity: IdentityDto? = null,
    val windows: List<WindowDto> = emptyList(),
    val credits: CreditsDto? = null,
    val cost: CostDto? = null,
    val display: DisplayDto? = null,
    val error: ErrorDto? = null,
    val updatedAt: String? = null
)

@Serializable
data class StatusDto(val level: String? = null, val label: String? = null, val updatedAt: String? = null)

@Serializable
data class IdentityDto(val accountEmail: String? = null, val plan: String? = null)

@Serializable
data class WindowDto(
    val kind: String? = null,
    val label: String? = null,
    val usedPercent: Double? = null,
    val remainingPercent: Double? = null,
    val resetAt: String? = null
)

@Serializable
data class CreditsDto(val remaining: Double? = null, val unit: String? = null)

@Serializable
data class CostDto(val todayUSD: Double? = null, val last30DaysUSD: Double? = null)

@Serializable
data class DisplayDto(
    val accentColor: String? = null,
    val sortKey: Int = 0,
    val priority: String? = null
)

@Serializable
data class ErrorDto(
    val message: String? = null,
    val code: Int? = null,
    @SerialName("kind") val kind: String? = null
)

private const val FALLBACK_ACCENT = 0xFF6E5AFFL

/** `#RRGGBB` (or `#AARRGGBB`) to an opaque ARGB long; falls back rather than throwing. */
internal fun parseAccent(raw: String?): Long {
    val hex = raw?.trim()?.removePrefix("#") ?: return FALLBACK_ACCENT
    val value = hex.toLongOrNull(16) ?: return FALLBACK_ACCENT
    return when (hex.length) {
        6 -> 0xFF000000L or value
        8 -> value
        else -> FALLBACK_ACCENT
    }
}

/** Instants are ISO-8601 from the host; a malformed one degrades to null, never a crash. */
internal fun parseInstant(raw: String?): Instant? =
    raw?.let { runCatching { Instant.parse(it) }.getOrNull() }

fun SnapshotDto.toDomain(): Snapshot = Snapshot(
    generatedAt = parseInstant(generatedAt) ?: Instant.now(),
    staleAfterSeconds = staleAfterSeconds.coerceAtLeast(1),
    codexBarVersion = host?.codexBarVersion,
    providers = providers.map { it.toDomain() }.sortedBy { it.sortKey }
)

fun ProviderDto.toDomain(): ProviderUsage = ProviderUsage(
    id = id,
    name = name ?: id,
    accentColor = parseAccent(display?.accentColor),
    sortKey = display?.sortKey ?: 0,
    plan = identity?.plan,
    accountDomain = identity?.accountEmail?.substringAfter('@', "")?.ifBlank { null },
    source = source,
    status = status?.level?.let { ProviderStatus(StatusLevel.from(it), status.label) },
    // A window without a percentage can't be drawn as a bar, so it isn't a window here.
    windows = windows.mapNotNull { it.toDomain() },
    credits = credits?.remaining?.let { Credits(it, credits.unit) },
    cost = cost?.let { Cost(it.todayUSD, it.last30DaysUSD) },
    error = error?.message,
    updatedAt = parseInstant(updatedAt)
)

fun WindowDto.toDomain(): UsageWindow? {
    val percent = usedPercent ?: return null
    val used = (percent / 100.0).coerceIn(0.0, 1.0)
    return UsageWindow(
        kind = kind,
        label = label ?: kind?.replaceFirstChar { it.uppercase() } ?: "Usage",
        utilization = used,
        // Prefer the host's own figure; the two are rounded independently, so deriving it
        // would occasionally show "60% used / 41% left".
        remaining = remainingPercent?.let { (it / 100.0).coerceIn(0.0, 1.0) } ?: (1.0 - used),
        resetsAt = parseInstant(resetAt)
    )
}
