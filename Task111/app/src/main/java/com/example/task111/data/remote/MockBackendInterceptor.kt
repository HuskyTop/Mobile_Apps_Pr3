package com.example.task111.data.remote

import com.example.task111.data.model.AdminAuditDto
import com.example.task111.data.model.ProtectedProfileDto
import com.example.task111.data.model.UserRole
import com.example.task111.data.storage.TokenStorage
import com.google.gson.Gson
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

// Simulated server interceptor validating Authorization header, TTL, and user role
class MockBackendInterceptor(
    private val tokenStorage: TokenStorage
) : Interceptor {

    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val authHeader = request.header("Authorization")

        if (authHeader.isNullOrBlank() || !authHeader.startsWith("Bearer ")) {
            return buildJsonResponse(
                chain = chain,
                code = 401,
                message = "Unauthorized",
                body = """{"error":"Missing Authorization header"}"""
            )
        }

        val rawToken = authHeader.removePrefix("Bearer ").trim()
        val claims = tokenStorage.decodeClaims(rawToken)
            ?: return buildJsonResponse(
                chain = chain,
                code = 401,
                message = "Unauthorized",
                body = """{"error":"Malformed or invalid token signature"}"""
            )

        if (tokenStorage.isTokenExpired(claims)) {
            return buildJsonResponse(
                chain = chain,
                code = 401,
                message = "Token Expired",
                body = """{"error":"Token expired. Please re-login."}"""
            )
        }

        val path = request.url.encodedPath
        return when {
            path.endsWith("/api/profile") -> {
                val payload = ProtectedProfileDto(
                    status = "ACCESS_GRANTED",
                    owner = claims.fullName,
                    role = claims.role.name,
                    secretData = "Token verified via Retrofit Interceptor for @${claims.username}"
                )
                buildJsonResponse(chain, 200, "OK", gson.toJson(payload))
            }
            path.endsWith("/api/admin/audit") -> {
                if (claims.role != UserRole.ADMIN) {
                    buildJsonResponse(
                        chain = chain,
                        code = 403,
                        message = "Forbidden",
                        body = """{"error":"Insufficient privileges: ADMIN role required"}"""
                    )
                } else {
                    val payload = AdminAuditDto(
                        auditLevel = "CRITICAL_SYSTEM_AUDIT",
                        activeNodes = 14,
                        securitySummary = "All subsystems verified by ${claims.fullName}"
                    )
                    buildJsonResponse(chain, 200, "OK", gson.toJson(payload))
                }
            }
            else -> buildJsonResponse(chain, 404, "Not Found", """{"error":"Unknown endpoint"}""")
        }
    }

    private fun buildJsonResponse(
        chain: Interceptor.Chain,
        code: Int,
        message: String,
        body: String
    ): Response {
        return Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(message)
            .body(body.toResponseBody(jsonMediaType))
            .build()
    }
}