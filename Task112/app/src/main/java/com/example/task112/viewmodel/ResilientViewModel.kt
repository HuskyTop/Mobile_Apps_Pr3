package com.example.task112.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.task112.data.logging.FileErrorLogger
import com.example.task112.data.model.AppError
import com.example.task112.data.model.ArticleDto
import com.example.task112.data.model.ErrorLogEntry
import com.example.task112.data.model.SimulationScenario
import com.example.task112.data.network.NetworkConnectivityMonitor
import com.example.task112.data.repository.RepositoryOutcome
import com.example.task112.data.repository.ResilientRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// One-shot Snackbar notification model observed by Compose SnackbarHost
data class SnackbarNotification(
    val id: Long = System.currentTimeMillis(),
    val message: String,
    val actionLabel: String? = null
)

// Complete UI state exposed to Compose
data class ResilientUiState(
    val resourceIdInput: String = "1",
    val selectedScenario: SimulationScenario = SimulationScenario.SUCCESS_LIVE,
    val simulateOffline: Boolean = false,
    val isLoading: Boolean = false,
    val loadingStatus: String = "",
    val loadedArticle: ArticleDto? = null,
    val successBanner: String? = null,
    val activeDialogError: AppError? = null,
    val snackbarNotice: SnackbarNotification? = null,
    val errorJournal: List<ErrorLogEntry> = emptyList(),
    val logFilePath: String = ""
)

// ViewModel coordinating Repository execution, Snackbar/Dialog error UI, and file log updates
class ResilientViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ResilientRepository(
        connectivityMonitor = NetworkConnectivityMonitor(application),
        fileLogger = FileErrorLogger(application)
    )

    private val _uiState = MutableStateFlow(
        ResilientUiState(
            errorJournal = repository.getLoggedErrors(),
            logFilePath = repository.getLogFilePath()
        )
    )
    val uiState: StateFlow<ResilientUiState> = _uiState.asStateFlow()

    fun onResourceIdChanged(value: String) {
        _uiState.update { it.copy(resourceIdInput = value) }
    }

    fun onScenarioSelected(scenario: SimulationScenario) {
        _uiState.update { it.copy(selectedScenario = scenario) }
    }

    fun onSimulateOfflineChanged(enabled: Boolean) {
        _uiState.update { it.copy(simulateOffline = enabled) }
    }

    fun dismissErrorDialog() {
        _uiState.update { it.copy(activeDialogError = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarNotice = null) }
    }

    fun clearErrorJournal() {
        repository.clearErrorJournal()
        _uiState.update {
            it.copy(
                errorJournal = emptyList(),
                snackbarNotice = SnackbarNotification(message = "Error log file cleared")
            )
        }
    }

    // Executes network operation and routes AppError to Snackbar or AlertDialog
    fun executeRequest() {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    loadingStatus = "Checking connectivity & sending request...",
                    successBanner = null,
                    activeDialogError = null
                )
            }

            val outcome = repository.fetchArticleWithRetry(
                rawIdInput = current.resourceIdInput,
                scenario = current.selectedScenario,
                forceOffline = current.simulateOffline,
                onRetryProgress = { attempt, max ->
                    _uiState.update {
                        it.copy(loadingStatus = "Transient error. Auto-retrying ($attempt/$max)...")
                    }
                }
            )

            when (outcome) {
                is RepositoryOutcome.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadingStatus = "",
                            loadedArticle = outcome.data,
                            successBanner = "Loaded post #${outcome.data.id} in ${outcome.attemptsUsed} attempt(s)",
                            errorJournal = repository.getLoggedErrors()
                        )
                    }
                }

                is RepositoryOutcome.Failure -> {
                    val error = outcome.error
                    val updatedLogs = repository.getLoggedErrors()

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadingStatus = "",
                            loadedArticle = null,
                            activeDialogError = if (error.showDialog) error else null,
                            snackbarNotice = SnackbarNotification(
                                message = error.userMessage,
                                actionLabel = if (error.canRetry) "Retry" else null
                            ),
                            errorJournal = updatedLogs
                        )
                    }
                }
            }
        }
    }
}