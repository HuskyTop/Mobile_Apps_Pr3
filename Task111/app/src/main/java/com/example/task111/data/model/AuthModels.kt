package com.example.task111.data.model

import com.google.gson.annotations.SerializedName

// Application roles encoded inside token payload
enum class UserRole {
    ADMIN,
    USER
}

// Mocked credential record for local authentication
data class MockUserAccount(
    val username: String,
    val password: String,
    val fullName: String,
    val role: UserRole
)

// Decoded JWT-like claims extracted from token string
data class TokenClaims(
    @SerializedName("sub") val username: String,
    @SerializedName("name") val fullName: String,
    @SerializedName("role") val role: UserRole,
    @SerializedName("exp") val expiresAtMillis: Long
)

// Protected endpoint response available to any authenticated role
data class ProtectedProfileDto(
    @SerializedName("status") val status: String,
    @SerializedName("owner") val owner: String,
    @SerializedName("role") val role: String,
    @SerializedName("secretData") val secretData: String
)

// Restricted endpoint response accessible only to ADMIN role
data class AdminAuditDto(
    @SerializedName("auditLevel") val auditLevel: String,
    @SerializedName("activeNodes") val activeNodes: Int,
    @SerializedName("securitySummary") val securitySummary: String
)