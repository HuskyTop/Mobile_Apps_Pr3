package com.example.task111.data.remote

import com.example.task111.data.storage.TokenStorage
import okhttp3.Interceptor
import okhttp3.Response

// OkHttp Interceptor injecting stored Bearer token into outgoing Retrofit headers
class AuthInterceptor(
    private val tokenStorage: TokenStorage
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val token = tokenStorage.getToken()

        val authorizedRequest = if (!token.isNullOrBlank()) {
            originalRequest.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            originalRequest
        }

        return chain.proceed(authorizedRequest)
    }
}