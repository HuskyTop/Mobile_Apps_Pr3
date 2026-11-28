package com.example.task112.data.remote

import com.example.task112.data.model.ArticleDto
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import java.net.SocketTimeoutException

// Retrofit interface supporting live endpoint calls and scenario fault injection
interface DiagnosticApiService {

    @GET("posts/{id}")
    suspend fun getArticle(
        @Path("id") id: Int,
        @Header("X-Simulate-Scenario") scenarioTag: String
    ): ArticleDto
}

// OkHttp Interceptor allowing deterministic testing of HTTP status codes and timeouts
class FaultInjectionInterceptor : Interceptor {

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val scenario = original.header("X-Simulate-Scenario") ?: "LIVE"

        val cleanRequest = original.newBuilder()
            .removeHeader("X-Simulate-Scenario")
            .build()

        return when (scenario) {
            "LIVE" -> chain.proceed(cleanRequest)
            "400" -> buildErrorResponse(cleanRequest, 400, "Bad Request", """{"error":"Invalid ID"}""")
            "401" -> buildErrorResponse(cleanRequest, 401, "Unauthorized", """{"error":"Token expired"}""")
            "404" -> buildErrorResponse(cleanRequest, 404, "Not Found", """{"error":"Post missing"}""")
            "429" -> buildErrorResponse(cleanRequest, 429, "Too Many Requests", """{"error":"Rate limited"}""")
            "503" -> buildErrorResponse(cleanRequest, 503, "Service Unavailable", """{"error":"Overloaded"}""")
            "TIMEOUT" -> throw SocketTimeoutException("Simulated read timeout after 3000ms")
            else -> chain.proceed(cleanRequest)
        }
    }

    private fun buildErrorResponse(
        request: okhttp3.Request,
        code: Int,
        message: String,
        body: String
    ): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(message)
            .body(body.toResponseBody(jsonType))
            .build()
    }
}

// Singleton Retrofit client configured with FaultInjectionInterceptor and Gson
object ResilientApiClient {
    private const val BASE_URL = "https://jsonplaceholder.typicode.com/"

    val service: DiagnosticApiService by lazy {
        val client = OkHttpClient.Builder()
            .addInterceptor(FaultInjectionInterceptor())
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(DiagnosticApiService::class.java)
    }
}