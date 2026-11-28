package com.example.task112.data.repository

import com.example.task112.data.error.CentralErrorHandler
import com.example.task112.data.error.OfflineDeviceException
import com.example.task112.data.logging.FileErrorLogger
import com.example.task112.data.model.AppError
import com.example.task112.data.model.ArticleDto
import com.example.task112.data.model.ErrorLogEntry
import com.example.task112.data.model.SimulationScenario
import com.example.task112.data.network.NetworkConnectivityMonitor
import com.example.task112.data.remote.DiagnosticApiService
import com.example.task112.data.remote.ResilientApiClient
import kotlinx.coroutines.delay
import retrofit2.HttpException
import java.io.IOException

// Sealed outcome preserving both success payload and structured AppError diagnostics
sealed interface RepositoryOutcome<out T> {
    data class Success<T>(val data: T, val attemptsUsed: Int) : RepositoryOutcome<T>
    data class Failure(val error: AppError) : RepositoryOutcome<Nothing>
}

// Repository implementing pre-flight connectivity checks, selective retries, and error routing
class ResilientRepository(
    private val connectivityMonitor: NetworkConnectivityMonitor,
    private val fileLogger: FileErrorLogger,
    private val errorHandler: CentralErrorHandler = CentralErrorHandler(fileLogger),
    private val api: DiagnosticApiService = ResilientApiClient.service
) {
    // Executes request with input validation, connectivity check, and transient retry backoff
    suspend fun fetchArticleWithRetry(
        rawIdInput: String,
        scenario: SimulationScenario,
        forceOffline: Boolean,
        maxRetries: Int = 3,
        onRetryProgress: (attempt: Int, maxAttempts: Int) -> Unit
    ): RepositoryOutcome<ArticleDto> {
        val endpoint = "GET /posts/${rawIdInput.trim()}"

        // Step 1: Validate input locally before touching network
        val parsedId = rawIdInput.trim().toIntOrNull()
        if (parsedId == null || parsedId !in 1..100) {
            val validationError = errorHandler.process(
                throwable = IllegalArgumentException("Resource ID must be an integer between 1 and 100"),
                endpoint = endpoint,
                attemptsMade = 0
            )
            return RepositoryOutcome.Failure(validationError)
        }

        // Step 2: Check device internet connectivity
        if (!connectivityMonitor.isConnected(forceOfflineSimulation = forceOffline)) {
            val offlineError = errorHandler.process(
                throwable = OfflineDeviceException(),
                endpoint = endpoint,
                attemptsMade = 0
            )
            return RepositoryOutcome.Failure(offlineError)
        }

        // Step 3: Execute Retrofit call with automatic retry only for transient failures
        var attempt = 0
        var lastException: Throwable? = null

        while (attempt < maxRetries) {
            attempt++
            try {
                if (attempt > 1) {
                    onRetryProgress(attempt, maxRetries)
                    delay(650L * attempt)
                }

                val article = api.getArticle(id = parsedId, scenarioTag = scenario.codeTag)
                return RepositoryOutcome.Success(data = article, attemptsUsed = attempt)
            } catch (throwable: Throwable) {
                lastException = throwable
                if (!isTransientFailure(throwable)) {
                    // Fail fast for permanent client errors (e.g., 400, 401, 404)
                    break
                }
            }
        }

        val handled = errorHandler.process(
            throwable = lastException ?: IOException("Unknown network failure"),
            endpoint = endpoint,
            attemptsMade = attempt
        )
        return RepositoryOutcome.Failure(handled)
    }

    // Determines whether an error is temporary and worth retrying automatically
    private fun isTransientFailure(throwable: Throwable): Boolean {
        return when (throwable) {
            is HttpException -> throwable.code() == 429 || throwable.code() in 500..599
            is IOException -> true
            else -> false
        }
    }

    fun getLoggedErrors(): List<ErrorLogEntry> = fileLogger.readAllEntries()

    fun getLogFilePath(): String = fileLogger.getFilePath()

    fun clearErrorJournal() = fileLogger.clearLogs()
}