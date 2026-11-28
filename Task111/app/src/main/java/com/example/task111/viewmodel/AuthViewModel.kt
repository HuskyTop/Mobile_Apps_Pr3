package com.example.task111.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.task111.data.model.TokenClaims
import com.example.task111.data.repository.AuthRepository
import com.example.task111.data.storage.TokenStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Reactive UI state representing auth session, role claims, and protected API feedback
data class AuthDashboardState(
    val loginInput: String = "",
    val passwordInput: String = "",
    val isLoading: Boolean = false,
    val activeClaims: TokenClaims? = null,
    val rawTokenPreview: String? = null,
    val isTokenExpired: Boolean = false,
    val authFeedback: String? = null,
    val authError: String? = null,
    val protectedDataResult: String? = null,
    val protectedDataError: String? = null,
    val adminDataResult: String? = null
)

// ViewModel decoupling token/role logic from Jetpack Compose UI
class AuthViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AuthRepository(TokenStorage(application))

    private val _uiState = MutableStateFlow(AuthDashboardState())
    val uiState: StateFlow<AuthDashboardState> = _uiState.asStateFlow()

    init {
        restoreSession()
    }

    private fun restoreSession() {
        val claims = repository.getCurrentClaims()
        val token = repository.getSavedToken()
        val expired = claims != null && repository.isSessionExpired()

        _uiState.update {
            it.copy(
                activeClaims = claims,
                rawTokenPreview = token,
                isTokenExpired = expired,
                authError = if (expired) "Saved token expired. Please re-login." else null
            )
        }
    }

    fun onLoginChanged(value: String) {
        _uiState.update { it.copy(loginInput = value, authError = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(passwordInput = value, authError = null) }
    }

    fun fillPresetCredentials(username: String, password: String) {
        _uiState.update {
            it.copy(
                loginInput = username,
                passwordInput = password,
                authError = null
            )
        }
    }

    fun signIn() {
        val current = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, authError = null, authFeedback = null) }
            val result = repository.login(current.loginInput, current.passwordInput)

            result.fold(
                onSuccess = { claims ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            activeClaims = claims,
                            rawTokenPreview = repository.getSavedToken(),
                            isTokenExpired = false,
                            authFeedback = "Authorized as ${claims.fullName} [${claims.role.name}]",
                            protectedDataResult = null,
                            protectedDataError = null,
                            adminDataResult = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authError = err.message ?: "Authentication failed"
                        )
                    }
                }
            )
        }
    }

    // Calls protected /api/profile endpoint via Retrofit Interceptor
    fun loadProtectedResource() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, protectedDataError = null) }
            val result = repository.fetchProtectedProfile()

            result.fold(
                onSuccess = { dto ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            protectedDataResult = "${dto.status}: ${dto.secretData}",
                            protectedDataError = null
                        )
                    }
                },
                onFailure = { err ->
                    val expiredNow = repository.isSessionExpired()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isTokenExpired = expiredNow,
                            protectedDataResult = null,
                            protectedDataError = err.message ?: "Protected request failed"
                        )
                    }
                }
            )
        }
    }

    // Calls ADMIN-only /api/admin/audit endpoint
    fun loadAdminAuditResource() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, protectedDataError = null) }
            val result = repository.fetchAdminAudit()

            result.fold(
                onSuccess = { dto ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            adminDataResult = "${dto.auditLevel} (${dto.activeNodes} nodes): ${dto.securitySummary}",
                            protectedDataError = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            adminDataResult = null,
                            protectedDataError = err.message ?: "Admin request denied"
                        )
                    }
                }
            )
        }
    }

    fun expireTokenForTest() {
        repository.simulateExpiredToken()
        _uiState.update {
            it.copy(
                activeClaims = repository.getCurrentClaims(),
                rawTokenPreview = repository.getSavedToken(),
                isTokenExpired = true,
                authFeedback = null,
                authError = "Token marked as expired. Re-login required for protected API."
            )
        }
    }

    fun corruptTokenForTest() {
        repository.injectCorruptedToken()
        _uiState.update {
            it.copy(
                rawTokenPreview = repository.getSavedToken(),
                authFeedback = null,
                authError = "Token corrupted in storage. Protected requests will fail."
            )
        }
    }

    fun logout() {
        repository.logout()
        _uiState.update {
            AuthDashboardState(authFeedback = "Logged out. Token removed from storage.")
        }
    }
}