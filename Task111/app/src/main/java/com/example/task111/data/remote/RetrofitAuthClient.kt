package com.example.task111.data.remote

import com.example.task111.data.model.AdminAuditDto
import com.example.task111.data.model.ProtectedProfileDto
import com.example.task111.data.storage.TokenStorage
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

// Retrofit interface defining protected REST resources
interface ProtectedApiService {

    @GET("api/profile")
    suspend fun getProtectedProfile(): ProtectedProfileDto

    @GET("api/admin/audit")
    suspend fun getAdminAudit(): AdminAuditDto
}

// Builds Retrofit instance wired with AuthInterceptor and MockBackendInterceptor
object RetrofitAuthClient {
    private const val BASE_URL = "https://auth.mock.local/"

    fun create(tokenStorage: TokenStorage): ProtectedApiService {
        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenStorage))
            .addInterceptor(MockBackendInterceptor(tokenStorage))
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ProtectedApiService::class.java)
    }
}