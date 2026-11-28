package com.example.task110.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.task110.data.cache.LocalJsonCache
import com.example.task110.data.model.GlobalNetworkStats
import com.example.task110.data.model.UserAnalyticsCard
import com.example.task110.data.repository.NetworkRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Sorting modes for user analytics list
enum class UserSortMode(val title: String) {
    ACTIVITY_DESC("Activity Score"),
    POSTS_DESC("Posts Count"),
    NAME_ASC("Name A-Z")
}

// Network request lifecycle state
sealed interface NetworkRequestState {
    data object Idle : NetworkRequestState
    data class Loading(val statusText: String) : NetworkRequestState
    data class Ready(val sourceBanner: String, val isFallback: Boolean) : NetworkRequestState
    data class Error(val errorText: String) : NetworkRequestState
}

// Reactive UI state combining filtered/sorted cards and global stats
data class NetworkUiState(
    val cards: List<UserAnalyticsCard> = emptyList(),
    val stats: GlobalNetworkStats = GlobalNetworkStats(),
    val searchQuery: String = "",
    val selectedCity: String = "All",
    val availableCities: List<String> = listOf("All"),
    val sortMode: UserSortMode = UserSortMode.ACTIVITY_DESC
)

// ViewModel decoupling Retrofit/Gson data layer from Jetpack Compose UI
class NetworkViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = NetworkRepository(
        cache = LocalJsonCache(application)
    )

    private val _rawCards = MutableStateFlow<List<UserAnalyticsCard>>(emptyList())
    private val _searchQuery = MutableStateFlow("")
    private val _selectedCity = MutableStateFlow("All")
    private val _sortMode = MutableStateFlow(UserSortMode.ACTIVITY_DESC)

    private val _requestState = MutableStateFlow<NetworkRequestState>(NetworkRequestState.Idle)
    val requestState: StateFlow<NetworkRequestState> = _requestState.asStateFlow()

    init {
        fetchData(forceRefresh = false)
    }

    // Reactive pipeline applying search, nested city filter, sorting, and global stats
    val uiState: StateFlow<NetworkUiState> = combine(
        _rawCards,
        _searchQuery,
        _selectedCity,
        _sortMode
    ) { cards, query, city, sort ->
        val cities = listOf("All") + cards.map { it.user.address.city }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val filtered = cards.filter { card ->
            val matchesCity = city == "All" || card.user.address.city == city
            val matchesQuery = query.isBlank() ||
                    card.user.name.contains(query, ignoreCase = true) ||
                    card.user.company.name.contains(query, ignoreCase = true) ||
                    card.user.address.city.contains(query, ignoreCase = true)
            matchesCity && matchesQuery
        }

        val sorted = when (sort) {
            UserSortMode.ACTIVITY_DESC -> filtered.sortedByDescending { it.activityScore }
            UserSortMode.POSTS_DESC -> filtered.sortedByDescending { it.postsCount }
            UserSortMode.NAME_ASC -> filtered.sortedBy { it.user.name }
        }

        NetworkUiState(
            cards = sorted,
            stats = repository.computeGlobalStats(sorted),
            searchQuery = query,
            selectedCity = city,
            availableCities = cities,
            sortMode = sort
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = NetworkUiState()
    )

    fun onSearchQueryChanged(value: String) {
        _searchQuery.value = value
    }

    fun onCitySelected(city: String) {
        _selectedCity.value = city
    }

    fun onSortModeSelected(mode: UserSortMode) {
        _sortMode.value = mode
    }

    // Triggers Repository load with retry progress callbacks
    fun fetchData(forceRefresh: Boolean, simulateError: Boolean = false) {
        viewModelScope.launch {
            _requestState.value = NetworkRequestState.Loading("Fetching REST endpoints...")
            val result = repository.loadMergedData(
                forceRefresh = forceRefresh,
                simulateNetworkError = simulateError,
                onRetryAttempt = { attempt, max ->
                    _requestState.value = NetworkRequestState.Loading(
                        "Connection issue. Retrying ($attempt/$max)..."
                    )
                }
            )

            result.fold(
                onSuccess = { fetchResult ->
                    _rawCards.value = fetchResult.items
                    _requestState.value = NetworkRequestState.Ready(
                        sourceBanner = fetchResult.sourceInfo,
                        isFallback = fetchResult.isOfflineFallback
                    )
                },
                onFailure = { err ->
                    _requestState.value = NetworkRequestState.Error(
                        err.message ?: "Unknown network failure"
                    )
                }
            )
        }
    }

    fun clearOfflineCache() {
        repository.clearCache()
        _rawCards.value = emptyList()
        _selectedCity.value = "All"
        _requestState.value = NetworkRequestState.Error("Offline cache cleared. Tap Force API to reload.")
    }
}