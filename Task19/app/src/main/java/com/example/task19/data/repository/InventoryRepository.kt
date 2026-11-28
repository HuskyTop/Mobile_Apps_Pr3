package com.example.task19.data.repository

import com.example.task19.data.local.EnrichedInventoryItem
import com.example.task19.data.local.InventoryDao
import com.example.task19.data.local.InventoryEntity
import com.example.task19.data.remote.RemoteCatalogService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Aggregated stock metrics computed by the Repository layer
data class InventorySummary(
    val skuCount: Int = 0,
    val totalUnits: Int = 0,
    val totalValuation: Double = 0.0,
    val lowStockCount: Int = 0
)

// Result wrapper describing cache usage, network sync, or fallback behavior
sealed interface SyncOutcome {
    data class FreshFromNetwork(val count: Int) : SyncOutcome
    data class ServedFromCache(val remainingSeconds: Long) : SyncOutcome
    data class FallbackToLocal(val reason: String) : SyncOutcome
}

// Repository unifying local Room persistence, remote API, TTL caching, and domain calculations
class InventoryRepository(
    private val dao: InventoryDao,
    private val remoteService: RemoteCatalogService = RemoteCatalogService()
) {
    private var lastRemoteSyncMillis: Long = 0L
    private val cacheTtlMillis: Long = 25_000L
    private val lowStockThreshold: Int = 10

    // Observes local DB with search filtering and enriches records with business metrics
    fun observeInventory(query: String): Flow<List<EnrichedInventoryItem>> {
        val sourceFlow = if (query.isBlank()) {
            dao.getAllItemsFlow()
        } else {
            dao.searchItemsFlow(query.trim())
        }

        return sourceFlow.map { entities ->
            entities.map { entity ->
                EnrichedInventoryItem(
                    entity = entity,
                    totalValue = entity.quantity * entity.unitPrice,
                    isLowStock = entity.quantity < lowStockThreshold
                )
            }
        }
    }

    suspend fun ensureInitialized() {
        dao.seedIfEmpty()
    }

    // Chooses optimal data source: returns fresh cache or syncs remote with local fallback
    suspend fun synchronizeCatalog(
        forceRefresh: Boolean = false,
        simulateError: Boolean = false
    ): SyncOutcome {
        dao.seedIfEmpty()
        val elapsed = System.currentTimeMillis() - lastRemoteSyncMillis

        if (!forceRefresh && !simulateError && lastRemoteSyncMillis > 0L && elapsed < cacheTtlMillis) {
            val remainingSec = ((cacheTtlMillis - elapsed) / 1000L).coerceAtLeast(1L)
            return SyncOutcome.ServedFromCache(remainingSec)
        }

        return try {
            val remoteItems = remoteService.fetchSupplierItems(simulateFailure = simulateError)
            dao.replaceRemoteCache(remoteItems)
            lastRemoteSyncMillis = System.currentTimeMillis()
            SyncOutcome.FreshFromNetwork(remoteItems.size)
        } catch (e: Exception) {
            SyncOutcome.FallbackToLocal(e.message ?: "Network error; using local cache")
        }
    }

    // Validates input parameters before persisting to Room
    fun validateInput(name: String, quantityText: String, priceText: String): String? {
        val cleanName = name.trim()
        val qty = quantityText.toIntOrNull()
        val price = priceText.toDoubleOrNull()

        return when {
            cleanName.length < 2 -> "Item name must be at least 2 characters"
            qty == null || qty <= 0 -> "Quantity must be a positive integer"
            price == null || price <= 0.0 -> "Unit price must be greater than 0"
            else -> null
        }
    }

    suspend fun addLocalItem(name: String, category: String, quantity: Int, unitPrice: Double) {
        dao.seedIfEmpty()
        dao.insertItem(
            InventoryEntity(
                name = name.trim(),
                category = category,
                quantity = quantity,
                unitPrice = unitPrice,
                source = "LOCAL",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun adjustQuantity(entity: InventoryEntity, delta: Int) {
        val nextQty = (entity.quantity + delta).coerceAtLeast(1)
        dao.updateItem(
            entity.copy(
                quantity = nextQty,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeItem(itemId: Long) {
        dao.deleteItemById(itemId)
    }

    // Computes aggregate warehouse valuation and stock statistics
    fun calculateSummary(items: List<EnrichedInventoryItem>): InventorySummary {
        if (items.isEmpty()) return InventorySummary()
        return InventorySummary(
            skuCount = items.size,
            totalUnits = items.sumOf { it.entity.quantity },
            totalValuation = items.sumOf { it.totalValue },
            lowStockCount = items.count { it.isLowStock }
        )
    }
}