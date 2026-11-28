package com.example.task112.data.error

import com.example.task112.data.logging.FileErrorLogger
import com.example.task112.data.model.AppError
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

// Custom marker exception thrown when pre-flight connectivity check fails
class OfflineDeviceException : IOException("No active internet connection detected")

// Centralized error interceptor mapping exceptions to user-friendly UI states and file logs
class CentralErrorHandler(
    private val fileLogger: FileErrorLogger
) {
    fun process(
        throwable: Throwable,
        endpoint: String,
        attemptsMade: Int
    ): AppError {
        val mappedError = when (throwable) {
            is OfflineDeviceException -> {
                fileLogger.record(
                    category = "NO_INTERNET",
                    httpCode = null,
                    endpoint = endpoint,
                    attempts = attemptsMade,
                    details = "Pre-flight connectivity check failed"
                )
                AppError.NoInternet()
            }

            is IllegalArgumentException -> {
                val msg = throwable.message ?: "Validation check failed"
                fileLogger.record(
                    category = "VALIDATION",
                    httpCode = null,
                    endpoint = endpoint,
                    attempts = 0,
                    details = msg
                )
                AppError.Validation(userMessage = msg)
            }

            is HttpException -> mapHttpException(throwable, endpoint, attemptsMade)

            is SocketTimeoutException -> {
                val msg = "Server did not respond in time after $attemptsMade attempt(s)."
                fileLogger.record(
                    category = "TIMEOUT",
                    httpCode = 408,
                    endpoint = endpoint,
                    attempts = attemptsMade,
                    details = throwable.message ?: msg
                )
                AppError.NetworkTimeout(attempts = attemptsMade, userMessage = msg)
            }

            is IOException -> {
                val msg = "Network connection interrupted after $attemptsMade attempt(s)."
                fileLogger.record(
                    category = "IO_NETWORK",
                    httpCode = null,
                    endpoint = endpoint,
                    attempts = attemptsMade,
                    details = throwable.message ?: msg
                )
                AppError.NetworkTimeout(attempts = attemptsMade, userMessage = msg)
            }

            else -> {
                val msg = throwable.message ?: "Unknown unexpected error"
                fileLogger.record(
                    category = "UNEXPECTED",
                    httpCode = null,
                    endpoint = endpoint,
                    attempts = attemptsMade,
                    details = msg
                )
                AppError.Unexpected(userMessage = msg)
            }
        }

        return mappedError
    }

    // Differentiates HTTP status codes into specific actionable messages
    private fun mapHttpException(
        exception: HttpException,
        endpoint: String,
        attemptsMade: Int
    ): AppError {
        val code = exception.code()
        return when (code) {
            400 -> {
                val msg = "Bad Request (HTTP 400): Check entered Resource ID format."
                fileLogger.record("HTTP_400", code, endpoint, attemptsMade, msg)
                AppError.HttpClient(
                    code = code,
                    title = "Bad Request (400)",
                    userMessage = msg,
                    showDialog = false,
                    canRetry = false
                )
            }

            401, 403 -> {
                val msg = "Access Denied (HTTP $code): Authorization token missing or expired."
                fileLogger.record("HTTP_AUTH", code, endpoint, attemptsMade, msg)
                AppError.HttpClient(
                    code = code,
                    title = "Authorization Required ($code)",
                    userMessage = msg,
                    showDialog = true,
                    canRetry = false
                )
            }

            404 -> {
                val msg = "Not Found (HTTP 404): Requested article does not exist on server."
                fileLogger.record("HTTP_404", code, endpoint, attemptsMade, msg)
                AppError.HttpClient(
                    code = code,
                    title = "Resource Not Found (404)",
                    userMessage = msg,
                    showDialog = false,
                    canRetry = false
                )
            }

            429 -> {
                val msg = "Rate Limit (HTTP 429): Too many requests even after $attemptsMade retries."
                fileLogger.record("HTTP_429", code, endpoint, attemptsMade, msg)
                AppError.HttpClient(
                    code = code,
                    title = "Too Many Requests (429)",
                    userMessage = msg,
                    showDialog = false,
                    canRetry = true
                )
            }

            in 500..599 -> {
                val msg = "Server failure (HTTP $code) persisted after $attemptsMade automatic retries."
                fileLogger.record("HTTP_5XX", code, endpoint, attemptsMade, msg)
                AppError.HttpServerTransient(
                    code = code,
                    attempts = attemptsMade,
                    userMessage = msg
                )
            }

            else -> {
                val msg = "Server returned unhandled status code HTTP $code."
                fileLogger.record("HTTP_OTHER", code, endpoint, attemptsMade, msg)
                AppError.HttpClient(
                    code = code,
                    title = "HTTP Error ($code)",
                    userMessage = msg,
                    showDialog = false,
                    canRetry = true
                )
            }
        }
    }
}