package com.codexbar.android.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("CodexBar host", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
                value = state.serverUrl,
                onValueChange = viewModel::onServerUrlChange,
                label = { Text("Server URL") },
                placeholder = { Text("https://host.tailnet.ts.net:8443") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )

            if (state.resolvedUrl.isNotBlank()) {
                Text(
                    text = "Will call ${state.resolvedUrl}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = state.dashboardToken,
                onValueChange = viewModel::onTokenChange,
                label = { Text("Dashboard token (optional)") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Leave the token empty when pointing at the tailnet proxy — it holds the " +
                    "token for you, so nothing secret is stored on this device. Set it only if " +
                    "you point the app directly at codexbar serve.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = viewModel::testConnection,
                    enabled = state.serverUrl.isNotBlank() && state.testState != ConnectionTest.Running
                ) {
                    Text(if (state.testState == ConnectionTest.Running) "Testing…" else "Test connection")
                }
                when (val test = state.testState) {
                    is ConnectionTest.Success -> Text(
                        "OK — ${test.providerCount} providers",
                        style = MaterialTheme.typography.bodySmall
                    )
                    is ConnectionTest.Failure -> Text(
                        test.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    else -> Unit
                }
            }

            HorizontalDivider()

            Text("Background refresh", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Every ${state.refreshIntervalMinutes} minutes",
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = state.refreshIntervalMinutes.toFloat(),
                onValueChange = { viewModel.onRefreshIntervalChange(it.toLong()) },
                valueRange = 15f..180f,
                steps = 10
            )
            Text(
                text = "Android will not run periodic work more often than every 15 minutes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Threshold alerts", style = MaterialTheme.typography.titleMedium)
                Switch(
                    checked = state.notificationsEnabled,
                    onCheckedChange = viewModel::onNotificationsChange
                )
            }

            if (state.notificationsEnabled) {
                Text(
                    text = "Notify when a window passes ${state.notifyThresholdPercent}% used",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = state.notifyThresholdPercent.toFloat(),
                    onValueChange = { viewModel.onThresholdChange(it.toInt()) },
                    valueRange = 50f..100f,
                    steps = 9
                )
            }
        }
    }
}
