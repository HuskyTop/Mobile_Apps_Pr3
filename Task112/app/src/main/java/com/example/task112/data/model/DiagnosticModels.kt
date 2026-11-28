package com.example.task112.data.model

import com.google.gson.annotations.SerializedName

// Scenarios used to test real REST calls, transient retries, and specific HTTP error codes
enum class SimulationScenario(val label: String, val codeTag: String) {
    SUCCESS_LIVE("Live API (200 OK)", "LIVE"),
    HTTP_400("400 Bad Request", "400"),
    HTTP_401("401 Unauthorized", "401"),
    HTTP_404("404 Not Found", "404"),
    HTTP_429("429 Rate Limit (Retry)", "429"),
    HTTP_503("503 Server Error (Retry)", "503"),
    TIMEOUT_IO("Network Timeout (Retry)", "TIMEOUT")
}

// REST DTO returned by JSONPlaceholder /posts/{id}
data class ArticleDto(
    @SerializedName("id") val id: Int,
    @SerializedName("userId") val userId: Int,
    @SerializedName("title") val title: String,
    @SerializedName("body") val body: String
)

// Structured entry persisted inside local error log file
data class ErrorLogEntry(
    val timestamp: String,
    val category: String,
    val httpCode: Int?,
    val endpoint: String,
    val attempts: Int,
    val details: String
)

// Domain error hierarchy classified by CentralErrorHandler
sealed class AppError(
    open val title: String,
    open val userMessage: String,
    open val showDialog: Boolean,
    open val canRetry: Boolean
) {
    data class NoInternet(
        override val title: String = "No Internet Connection",
        override val userMessage: String = "Device is offline. Check Wi-Fi or mobile data and try again."
    ) : AppError(title, userMessage, showDialog = false, canRetry = true)

    data class Validation(
        override val userMessage: String
    ) : AppError(
        title = "Invalid Input",
        userMessage = userMessage,
        showDialog = false,
        canRetry = false
    )

    data class HttpClient(
        val code: Int,
        override val title: String,
        override val userMessage: String,
        override val showDialog: Boolean,
        override val canRetry: Boolean
    ) : AppError(title, userMessage, showDialog, canRetry)

    data class HttpServerTransient(
        val code: Int,
        val attempts: Int,
        override val userMessage: String
    ) : AppError(
        title = "Server Unavailable (HTTP $code)",
        userMessage = userMessage,
        showDialog = true,
        canRetry = true
    )

    data class NetworkTimeout(
        val attempts: Int,
        override val userMessage: String
    ) : AppError(
        title = "Connection Timed Out",
        userMessage = userMessage,
        showDialog = true,
        canRetry = true
    )

    data class Unexpected(
        override val userMessage: String
    ) : AppError(
        title = "Unexpected Error",
        userMessage = userMessage,
        showDialog = false,
        canRetry = false
    )
}