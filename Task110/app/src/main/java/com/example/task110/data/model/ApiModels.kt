package com.example.task110.data.model

import com.google.gson.annotations.SerializedName

// Nested JSON coordinates object
data class GeoDto(
    @SerializedName("lat") val lat: String = "0.0",
    @SerializedName("lng") val lng: String = "0.0"
)

// Nested JSON address object
data class AddressDto(
    @SerializedName("street") val street: String = "",
    @SerializedName("city") val city: String = "",
    @SerializedName("zipcode") val zipcode: String = "",
    @SerializedName("geo") val geo: GeoDto = GeoDto()
)

// Nested JSON company object
data class CompanyDto(
    @SerializedName("name") val name: String = "",
    @SerializedName("catchPhrase") val catchPhrase: String = ""
)

// Primary REST endpoint model (/users) with nested structures
data class UserDto(
    @SerializedName("id") val id: Int,
    @SerializedName("name") val name: String,
    @SerializedName("username") val username: String,
    @SerializedName("email") val email: String,
    @SerializedName("address") val address: AddressDto = AddressDto(),
    @SerializedName("company") val company: CompanyDto = CompanyDto()
)

// Secondary REST endpoint model (/posts)
data class PostDto(
    @SerializedName("id") val id: Int,
    @SerializedName("userId") val userId: Int,
    @SerializedName("title") val title: String,
    @SerializedName("body") val body: String
)

// Domain model merging both endpoints with computed business metrics
data class UserAnalyticsCard(
    val user: UserDto,
    val postsCount: Int,
    val avgPostLength: Int,
    val activityScore: Int,
    val projectedNextMonthPosts: Int,
    val latestPostTitle: String
)

// Aggregated global metrics across all loaded users
data class GlobalNetworkStats(
    val totalUsers: Int = 0,
    val totalPosts: Int = 0,
    val avgActivityScore: Int = 0,
    val totalProjectedPosts: Int = 0
)