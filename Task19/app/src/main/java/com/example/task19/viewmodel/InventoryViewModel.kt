package com.example.task19.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.task19.data.local.EnrichedInventoryItem
import com.example.task19.data.local.InventoryDatabase
import com.example.task19.data.local.InventoryEntity
import com.example.task19.data.repository.InventoryRepository
import com.example.task19.data.repository.InventorySummary
import com.example.task19.data.repository.SyncOutcome
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Sorting criteria for inventory display
enum class InventorySort(val label: String) {
    RECENT("Recent"),
    VALUE_DESC("Value: High-Low"),
    QTY_ASC("Qty: Low-High")
}

// Asynchronous status banner model
sealed interface BannerState {
    data object Hidden : BannerState
    data object Loading : BannerState
    data class Info(val message: String) : BannerState
    data class Warning(val message: String) : BannerState
    data class Error(val message: String) : BannerState
}

// Complete reactive UI state exposed to Compose
data class InventoryUiState(
    val items: List<EnrichedInventoryItem> = emptyList(),
    val summary: InventorySummary = InventorySummary(),
    val searchQuery: String = "",
    val selectedCategory: String = "All",
    val onlyLowStock: Boolean = false,
    val sortOrder: InventorySort = InventorySort.RECENT
)

// MVVM ViewModel bridging Repository streams with UI controls and filters
@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = InventoryRepository(
        dao = InventoryDatabase.getInstance(application).inventoryDao()
    )

    val availableCategories = listOf("All", "Power", "Electronics", "Hardware")

    private val _searchQuery = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow("All")
    private val _onlyLowStock = MutableStateFlow(false)
    private val _sortOrder = MutableStateFlow(InventorySort.RECENT)

    private val _bannerState = MutableStateFlow<BannerState>(BannerState.Hidden)
    val bannerState: StateFlow<BannerState> = _bannerState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    // Reactive stream applying DAO search, category/stock filters, sorting, and aggregation
    val uiState: StateFlow<InventoryUiState> = combine(
        _searchQuery.flatMapLatest { query -> repository.observeInventory(query) },
        _searchQuery,
        _selectedCategory,
        _onlyLowStock,
        _sortOrder
    ) { queriedItems, query, category, lowStockOnly, sort ->
        val filtered = queriedItems.filter { item ->
            val matchesCategory = category == "All" || item.entity.category == category
            val matchesStock = !lowStockOnly || item.isLowStock
            matchesCategory && matchesStock
        }

        val sorted = when (sort) {
            InventorySort.RECENT -> filtered.sortedByDescending { it.entity.updatedAt }
            InventorySort.VALUE_DESC -> filtered.sortedByDescending { it.totalValue }
            InventorySort.QTY_ASC -> filtered.sortedBy { it.entity.quantity }
        }

        InventoryUiState(
            items = sorted,
            summary = repository.calculateSummary(sorted),
            searchQuery = query,
            selectedCategory = category,
            onlyLowStock = lowStockOnly,
            sortOrder = sort
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = InventoryUiState()
    )

    fun onSearchChanged(value: String) {
        _searchQuery.value = value
    }

    fun onCategorySelected(category: String) {
        _selectedCategory.value = category
    }

    fun onToggleLowStock() {
        _onlyLowStock.value = !_onlyLowStock.value
    }

    fun onSortSelected(sort: InventorySort) {
        _sortOrder.value = sort
    }

    fun addItem(name: String, category: String, quantityText: String, priceText: String): Boolean {
        val validationError = repository.validateInput(name, quantityText, priceText)
        if (validationError != null) {
            _bannerState.value = BannerState.Error(validationError)
            return false
        }

        viewModelScope.launch {
            repository.addLocalItem(
                name = name,
                category = category,
                quantity = quantityText.toInt(),
                unitPrice = priceText.toDouble()
            )
            _bannerState.value = BannerState.Info("Added '${name.trim()}' to local Room DB")
        }
        return true
    }

    fun changeQuantity(entity: InventoryEntity, delta: Int) {
        viewModelScope.launch {
            repository.adjustQuantity(entity, delta)
        }
    }

    fun deleteItem(itemId: Long) {
        viewModelScope.launch {
            repository.removeItem(itemId)
            _bannerState.value = BannerState.Info("Item removed from inventory")
        }
    }

    fun syncWithRepository(forceRefresh: Boolean, simulateError: Boolean = false) {
        viewModelScope.launch {
            _bannerState.value = BannerState.Loading
            when (val outcome = repository.synchronizeCatalog(forceRefresh, simulateError)) {
                is SyncOutcome.FreshFromNetwork -> {
                    _bannerState.value = BannerState.Info(
                        "Synced ${outcome.count} items from remote supplier"
                    )
                }
                is SyncOutcome.ServedFromCache -> {
                    _bannerState.value = BannerState.Info(
                        "Using fresh local cache (TTL: ${outcome.remainingSeconds}s left)"
                    )
                }
                is SyncOutcome.FallbackToLocal -> {
                    _bannerState.value = BannerState.Warning(
                        "Fallback active: ${outcome.reason}"
                    )
                }
            }
        }
    }
}