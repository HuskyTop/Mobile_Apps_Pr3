package com.example.task111.data.storage

import android.content.Context
import android.util.Base64
import com.example.task111.data.model.TokenClaims
import com.example.task111.data.model.UserRole
import com.google.gson.Gson
import java.nio.charset.StandardCharsets

// Local SharedPreferences storage managing mocked JWT lifecycle and claim decoding
class TokenStorage(context: Context) {

    private val prefs = context.getSharedPreferences("auth_token_prefs", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val tokenKey = "access_token"

    // Generates Base64-encoded mocked JWT with role and expiration timestamp
    fun issueAndSaveToken(
        username: String,
        fullName: String,
        role: UserRole,
        ttlMillis: Long = 60_000L
    ): String {
        val header = encodeBase64("""{"alg":"HS256","typ":"JWT"}""")
        val claims = TokenClaims(
            username = username,
            fullName = fullName,
            role = role,
            expiresAtMillis = System.currentTimeMillis() + ttlMillis
        )
        val payload = encodeBase64(gson.toJson(claims))
        val signature = encodeBase64("mock_sig_${username}_${role.name}")
        val token = "$header.$payload.$signature"

        saveRawToken(token)
        return token
    }

    fun saveRawToken(token: String) {
        prefs.edit().putString(tokenKey, token).apply()
    }

    fun getToken(): String? {
        return prefs.getString(tokenKey, null)
    }

    fun clearToken() {
        prefs.edit().remove(tokenKey).apply()
    }

    // Parses payload section of mocked JWT into structured claims
    fun decodeClaims(token: String? = getToken()): TokenClaims? {
        if (token.isNullOrBlank()) return null
        val parts = token.split(".")
        if (parts.size != 3) return null

        return try {
            val json = String(
                Base64.decode(parts[1], Base64.NO_WRAP),
                StandardCharsets.UTF_8
            )
            gson.fromJson(json, TokenClaims::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun isTokenExpired(claims: TokenClaims): Boolean {
        return System.currentTimeMillis() >= claims.expiresAtMillis
    }

    // Overwrites current token with an already expired timestamp for testing
    fun forceExpireCurrentToken() {
        val current = decodeClaims() ?: return
        issueAndSaveToken(
            username = current.username,
            fullName = current.fullName,
            role = current.role,
            ttlMillis = -5_000L
        )
    }

    private fun encodeBase64(raw: String): String {
        return Base64.encodeToString(
            raw.toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP
        )
    }
}