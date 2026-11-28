package com.example.task110.data.cache

import android.content.Context
import com.example.task110.data.model.PostDto
import com.example.task110.data.model.UserDto
import com.google.gson.Gson

// Serializable cache container persisted via Gson for offline access
data class CachedNetworkBundle(
    val users: List<UserDto>,
    val posts: List<PostDto>,
    val savedAtMillis: Long
)

// Local key-value JSON storage supporting TTL validation and offline fallback
class LocalJsonCache(context: Context) {

    private val prefs = context.getSharedPreferences("retrofit_offline_cache", Context.MODE_PRIVATE)
    private val gson = Gson()
    private val cacheKey = "cached_bundle_v1"

    fun saveBundle(users: List<UserDto>, posts: List<PostDto>) {
        val bundle = CachedNetworkBundle(
            users = users,
            posts = posts,
            savedAtMillis = System.currentTimeMillis()
        )
        prefs.edit().putString(cacheKey, gson.toJson(bundle)).apply()
    }

    fun loadBundle(): CachedNetworkBundle? {
        val rawJson = prefs.getString(cacheKey, null) ?: return null
        return try {
            gson.fromJson(rawJson, CachedNetworkBundle::class.java)
        } catch (_: Exception) {
            null
        }
    }

    fun clear() {
        prefs.edit().remove(cacheKey).apply()
    }
}