package com.example.task111.data.repository

import com.example.task111.data.model.AdminAuditDto
import com.example.task111.data.model.MockUserAccount
import com.example.task111.data.model.ProtectedProfileDto
import com.example.task111.data.model.TokenClaims
import com.example.task111.data.model.UserRole
import com.example.task111.data.remote.ProtectedApiService
import com.example.task111.data.remote.RetrofitAuthClient
import com.example.task111.data.storage.TokenStorage
import kotlinx.coroutines.delay
import retrofit2.HttpException

// Repository coordinating authentication, token persistence, and protected API calls
class AuthRepository(
    private val tokenStorage: TokenStorage,
    private val apiService: ProtectedApiService = RetrofitAuthClient.create(tokenStorage)
) {
    // Predefined mocked users with distinct roles
    val availableAccounts = listOf(
        MockUserAccount("admin", "admin123", "System Administrator", UserRole.ADMIN),
        MockUserAccount("user", "user123", "Regular Operator", UserRole.USER)
    )

    suspend fun login(username: String, password: String): Result<TokenClaims> {
        val cleanLogin = username.trim()
        if (cleanLogin.isEmpty() || password.isEmpty()) {
            return Result.failure(IllegalArgumentException("Login and password must not be empty"))
        }

        delay(500)
        val matched = availableAccounts.find {
            it.username.equals(cleanLogin, ignoreCase = true) && it.password == password
        } ?: return Result.failure(IllegalArgumentException("Invalid credentials"))

        tokenStorage.issueAndSaveToken(
            username = matched.username,
            fullName = matched.fullName,
            role = matched.role,
            ttlMillis = 60_000L
        )
        val claims = tokenStorage.decodeClaims()
            ?: return Result.failure(IllegalStateException("Failed to decode issued token"))

        return Result.success(claims)
    }

    fun getSavedToken(): String? = tokenStorage.getToken()

    fun getCurrentClaims(): TokenClaims? = tokenStorage.decodeClaims()

    fun isSessionExpired(): Boolean {
        val claims = tokenStorage.decodeClaims() ?: return true
        return tokenStorage.isTokenExpired(claims)
    }

    fun simulateExpiredToken() {
        tokenStorage.forceExpireCurrentToken()
    }

    fun injectCorruptedToken() {
        tokenStorage.saveRawToken("invalid.corrupted.token")
    }

    fun logout() {
        tokenStorage.clearToken()
    }

    // Requests protected user resource through Retrofit AuthInterceptor
    suspend fun fetchProtectedProfile(): Result<ProtectedProfileDto> {
        return executeProtectedCall { apiService.getProtectedProfile() }
    }

    // Requests admin-restricted resource through Retrofit AuthInterceptor
    suspend fun fetchAdminAudit(): Result<AdminAuditDto> {
        return executeProtectedCall { apiService.getAdminAudit() }
    }

    private suspend fun <T> executeProtectedCall(block: suspend () -> T): Result<T> {
        return try {
            delay(350)
            Result.success(block())
        } catch (e: HttpException) {
            val reason = when (e.code()) {
                401 -> "HTTP 401: Token missing, invalid, or expired. Re-login required."
                403 -> "HTTP 403: Access denied for your current role."
                else -> "HTTP ${e.code()}: Request rejected"
            }
            Result.failure(IllegalStateException(reason))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}