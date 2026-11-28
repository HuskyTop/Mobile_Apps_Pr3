package com.example.task110.data.remote

import com.example.task110.data.model.PostDto
import com.example.task110.data.model.UserDto
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET

// Retrofit service interface declaring multiple REST endpoints
interface JsonPlaceholderApi {

    @GET("users")
    suspend fun getUsers(): List<UserDto>

    @GET("posts")
    suspend fun getPosts(): List<PostDto>
}

// Singleton Retrofit provider configured with Gson converter
object RetrofitClient {
    private const val BASE_URL = "https://jsonplaceholder.typicode.com/"

    val api: JsonPlaceholderApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(JsonPlaceholderApi::class.java)
    }
}