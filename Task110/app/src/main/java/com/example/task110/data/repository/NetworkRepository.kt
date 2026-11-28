package com.example.task110.data.repository

import com.example.task110.data.cache.LocalJsonCache
import com.example.task110.data.model.GlobalNetworkStats
import com.example.task110.data.model.PostDto
import com.example.task110.data.model.UserAnalyticsCard
import com.example.task110.data.model.UserDto
import com.example.task110.data.remote.JsonPlaceholderApi
import com.example.task110.data.remote.RetrofitClient
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.io.IOException
import kotlin.math.roundToInt

// Data source resolution outcome
data class FetchResult(
    val items: List<UserAnalyticsCard>,
    val sourceInfo: String,
    val isOfflineFallback: Boolean
)

// Repository coordinating Retrofit calls, retries, JSON validation, caching, and analytics
class NetworkRepository(
    private val cache: LocalJsonCache,
    private val api: JsonPlaceholderApi = RetrofitClient.api
) {
    private val cacheTtlMillis = 60_000L

    // Fetches data from cache or parallel REST endpoints with retry and offline fallback
    suspend fun loadMergedData(
        forceRefresh: Boolean = false,
        simulateNetworkError: Boolean = false,
        onRetryAttempt: (attempt: Int, maxAttempts: Int) -> Unit = { _, _ -> }
    ): Result<FetchResult> {
        val cached = cache.loadBundle()
        val now = System.currentTimeMillis()

        if (!forceRefresh && !simulateNetworkError && cached != null && (now - cached.savedAtMillis) < cacheTtlMillis) {
            val cards = mergeAndAnalyze(cached.users, cached.posts)
            val ageSec = ((now - cached.savedAtMillis) / 1000L).coerceAtLeast(1L)
            return Result.success(
                FetchResult(
                    items = cards,
                    sourceInfo = "Served from local cache (${ageSec}s old)",
                    isOfflineFallback = false
                )
            )
        }

        val maxAttempts = 3
        var lastError: Exception? = null

        for (attempt in 1..maxAttempts) {
            try {
                if (attempt > 1) {
                    onRetryAttempt(attempt, maxAttempts)
                    delay(700L * attempt)
                }

                if (simulateNetworkError) {
                    throw IOException("Simulated HTTP 503 Service Unavailable")
                }

                // Parallel execution of two Retrofit endpoints
                val (users, posts) = coroutineScope {
                    val usersDeferred = async { api.getUsers() }
                    val postsDeferred = async { api.getPosts() }
                    usersDeferred.await() to postsDeferred.await()
                }

                validatePayloads(users, posts)
                cache.saveBundle(users, posts)

                val cards = mergeAndAnalyze(users, posts)
                return Result.success(
                    FetchResult(
                        items = cards,
                        sourceInfo = "Loaded from REST API (${users.size} users, ${posts.size} posts)",
                        isOfflineFallback = false
                    )
                )
            } catch (e: Exception) {
                lastError = e
            }
        }

        // Offline fallback when all retry attempts fail
        if (cached != null) {
            val cards = mergeAndAnalyze(cached.users, cached.posts)
            return Result.success(
                FetchResult(
                    items = cards,
                    sourceInfo = "Offline cache fallback (${lastError?.message ?: "Network error"})",
                    isOfflineFallback = true
                )
            )
        }

        return Result.failure(lastError ?: IOException("Unable to reach server and no cache exists"))
    }

    // Validates non-empty responses and mandatory JSON fields
    private fun validatePayloads(users: List<UserDto>, posts: List<PostDto>) {
        if (users.isEmpty()) throw IllegalStateException("Validation failed: empty users list")
        if (posts.isEmpty()) throw IllegalStateException("Validation failed: empty posts list")
        if (users.any { it.email.isBlank() || !it.email.contains("@") }) {
            throw IllegalStateException("Validation failed: malformed user email in JSON")
        }
    }

    // Joins /users and /posts by userId and calculates activity forecasts
    private fun mergeAndAnalyze(
        users: List<UserDto>,
        posts: List<PostDto>
    ): List<UserAnalyticsCard> {
        val postsByUser = posts.groupBy { it.userId }

        return users.map { user ->
            val userPosts = postsByUser[user.id].orEmpty()
            val count = userPosts.size
            val avgLength = if (count > 0) {
                userPosts.map { it.body.length }.average().roundToInt()
            } else {
                0
            }
            val score = ((count * 6) + (avgLength / 15)).coerceIn(10, 100)
            val forecast = (count * 1.25f).roundToInt()
            val latestTitle = userPosts.lastOrNull()?.title ?: "No publications"

            UserAnalyticsCard(
                user = user,
                postsCount = count,
                avgPostLength = avgLength,
                activityScore = score,
                projectedNextMonthPosts = forecast,
                latestPostTitle = latestTitle
            )
        }
    }

    fun computeGlobalStats(cards: List<UserAnalyticsCard>): GlobalNetworkStats {
        if (cards.isEmpty()) return GlobalNetworkStats()
        return GlobalNetworkStats(
            totalUsers = cards.size,
            totalPosts = cards.sumOf { it.postsCount },
            avgActivityScore = cards.map { it.activityScore }.average().roundToInt(),
            totalProjectedPosts = cards.sumOf { it.projectedNextMonthPosts }
        )
    }

    fun clearCache() {
        cache.clear()
    }
}