package com.example.task112.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.task112.data.model.AppError
import com.example.task112.data.model.ErrorLogEntry
import com.example.task112.data.model.SimulationScenario
import com.example.task112.viewmodel.ResilientUiState
import com.example.task112.viewmodel.ResilientViewModel

// Main screen hosting SnackbarHost, AlertDialog, request simulator, and file error journal
@Composable
fun ErrorHandlingScreen(
    modifier: Modifier = Modifier,
    viewModel: ResilientViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Displays Snackbar notifications with optional Retry action
    LaunchedEffect(state.snackbarNotice?.id) {
        val notice = state.snackbarNotice ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = notice.message,
            actionLabel = notice.actionLabel,
            duration = SnackbarDuration.Long
        )
        viewModel.clearSnackbar()
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.executeRequest()
        }
    }

    // Displays modal AlertDialog for critical/persistent failures (401, 503, Timeout)
    val dialogError = state.activeDialogError
    if (dialogError != null) {
        CriticalErrorDialog(
            error = dialogError,
            onDismiss = viewModel::dismissErrorDialog,
            onRetry = {
                viewModel.dismissErrorDialog()
                viewModel.executeRequest()
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            val isWide = maxWidth >= 600.dp

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        HeaderSection()
                        ControlPanelCard(
                            state = state,
                            onIdChange = viewModel::onResourceIdChanged,
                            onScenarioSelect = viewModel::onScenarioSelected,
                            onOfflineToggle = viewModel::onSimulateOfflineChanged,
                            onSendRequest = viewModel::executeRequest
                        )
                        ResponsePreviewCard(state = state)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1.1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ErrorJournalCard(
                            entries = state.errorJournal,
                            logFilePath = state.logFilePath,
                            onClearLogs = viewModel::clearErrorJournal
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HeaderSection()
                    ControlPanelCard(
                        state = state,
                        onIdChange = viewModel::onResourceIdChanged,
                        onScenarioSelect = viewModel::onScenarioSelected,
                        onOfflineToggle = viewModel::onSimulateOfflineChanged,
                        onSendRequest = viewModel::executeRequest
                    )
                    ResponsePreviewCard(state = state)
                    ErrorJournalCard(
                        entries = state.errorJournal,
                        logFilePath = state.logFilePath,
                        onClearLogs = viewModel::clearErrorJournal
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderSection() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Resilient Network & Errors",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "Central Error Handler, Auto-Retry, Snackbar/Dialog & File Log",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// Form allowing user to test input validation, offline check, HTTP codes, and retries
@Composable
private fun ControlPanelCard(
    state: ResilientUiState,
    onIdChange: (String) -> Unit,
    onScenarioSelect: (SimulationScenario) -> Unit,
    onOfflineToggle: (Boolean) -> Unit,
    onSendRequest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Request & Fault Simulator",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = state.resourceIdInput,
                onValueChange = onIdChange,
                label = { Text("Article ID (1..100)") },
                singleLine = true,
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Simulate Offline Mode",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = state.simulateOffline,
                    onCheckedChange = onOfflineToggle,
                    enabled = !state.isLoading
                )
            }

            Text(
                text = "Select Response Scenario:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SimulationScenario.entries.forEach { scenario ->
                    FilterChip(
                        selected = state.selectedScenario == scenario,
                        onClick = { onScenarioSelect(scenario) },
                        label = { Text(scenario.label) }
                    )
                }
            }

            if (state.isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Text(
                        text = state.loadingStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Button(
                onClick = onSendRequest,
                enabled = !state.isLoading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Execute Request")
            }
        }
    }
}

// Displays successful REST response payload
@Composable
private fun ResponsePreviewCard(state: ResilientUiState) {
    val article = state.loadedArticle ?: return

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (state.successBanner != null) {
                Text(
                    text = state.successBanner,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = article.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

// Displays persisted error entries read directly from the internal log file
@Composable
private fun ErrorJournalCard(
    entries: List<ErrorLogEntry>,
    logFilePath: String,
    onClearLogs: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Error File Journal (${entries.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (entries.isNotEmpty()) {
                    OutlinedButton(onClick = onClearLogs) {
                        Text("Clear File")
                    }
                }
            }

            Text(
                text = "Path: $logFilePath",
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )

            HorizontalDivider()

            if (entries.isEmpty()) {
                Text(
                    text = "No errors logged yet. Trigger a scenario to test file logging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            } else {
                entries.take(8).forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "[${entry.timestamp}] ${entry.category} (HTTP: ${entry.httpCode ?: "-"}, tries: ${entry.attempts})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "${entry.endpoint} -> ${entry.details}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

// Modal dialog displayed for critical/persistent failures
@Composable
private fun CriticalErrorDialog(
    error: AppError,
    onDismiss: () -> Unit,
    onRetry: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = error.title,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(text = error.userMessage)
        },
        confirmButton = {
            if (error.canRetry) {
                TextButton(onClick = onRetry) {
                    Text("Retry Now")
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("OK")
                }
            }
        },
        dismissButton = {
            if (error.canRetry) {
                TextButton(onClick = onDismiss) {
                    Text("Dismiss")
                }
            }
        }
    )
}