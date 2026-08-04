package com.codexbar.android.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codexbar.android.core.domain.model.ProviderUsage

/**
 * One provider tile.
 *
 * Leads with the reserve — how much is left — because the question this app answers is "can I
 * start that long task", not "how much have I burnt".
 */
@Composable
fun ProviderCard(
    provider: ProviderUsage,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .size(10.dp)
                        .background(Color(provider.accentColor), CircleShape)
                ) {}
                Text(
                    text = provider.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Column(modifier = Modifier.weight(1f)) {}
                provider.badgeText()?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            provider.windows.forEach { window ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = window.label, style = MaterialTheme.typography.labelMedium)
                        // Headroom first, consumption second — see the class doc.
                        Text(
                            text = if (window.isExhausted) "exhausted"
                            else "${window.remainingPercent}% left · ${window.usedPercent}% used",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    QuotaGaugeBar(
                        utilization = window.utilization,
                        showPercentage = false,
                        resetsAt = window.resetsAt
                    )
                }
            }

            if (provider.windows.isEmpty() && provider.error == null) {
                Text(
                    text = "No usage window reported.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            provider.error?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            provider.footerText()?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Plan and account domain, e.g. "Pro 20x · gmail.com". The local part never leaves the host. */
private fun ProviderUsage.badgeText(): String? =
    listOfNotNull(plan, accountDomain).takeIf { it.isNotEmpty() }?.joinToString(" · ")

private fun ProviderUsage.footerText(): String? {
    val parts = buildList {
        credits?.let { add("${trimNumber(it.remaining)} ${it.unit ?: "credits"} left") }
        cost?.todayUSD?.let { add("today ${money(it)}") }
        cost?.last30DaysUSD?.let { add("30d ${money(it)}") }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString("   ")
}

private fun money(value: Double): String =
    if (value >= 100) "$${value.toInt()}" else "$${"%.2f".format(value)}"

private fun trimNumber(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else "%.1f".format(value)
