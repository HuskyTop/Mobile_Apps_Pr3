package com.example.task19.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// Data Access Object providing CRUD, search, and transactional cache updates
@Dao
interface InventoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: InventoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<InventoryEntity>)

    @Update
    suspend fun updateItem(item: InventoryEntity)

    @Query("DELETE FROM inventory_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM inventory_items WHERE source = 'REMOTE'")
    suspend fun clearRemoteItems()

    @Query("SELECT COUNT(*) FROM inventory_items")
    suspend fun getTotalCount(): Int

    // Reactive stream ordered by last modification time
    @Query("SELECT * FROM inventory_items ORDER BY updatedAt DESC")
    fun getAllItemsFlow(): Flow<List<InventoryEntity>>

    // Reactive search query matching item name, category, or data source
    @Query(
        "SELECT * FROM inventory_items " +
                "WHERE name LIKE '%' || :query || '%' " +
                "OR category LIKE '%' || :query || '%' " +
                "OR source LIKE '%' || :query || '%' " +
                "ORDER BY updatedAt DESC"
    )
    fun searchItemsFlow(query: String): Flow<List<InventoryEntity>>

    // Atomic replacement of cached remote supplier items
    @Transaction
    suspend fun replaceRemoteCache(remoteItems: List<InventoryEntity>) {
        clearRemoteItems()
        insertItems(remoteItems)
    }

    // Seeds default local inventory records on first launch
    @Transaction
    suspend fun seedIfEmpty() {
        if (getTotalCount() == 0) {
            val now = System.currentTimeMillis()
            insertItems(
                listOf(
                    InventoryEntity(
                        name = "Lithium Battery Pack",
                        category = "Power",
                        quantity = 18,
                        unitPrice = 145.0,
                        source = "LOCAL",
                        updatedAt = now - 40_000L
                    ),
                    InventoryEntity(
                        name = "MPPT Charge Controller",
                        category = "Electronics",
                        quantity = 6,
                        unitPrice = 89.5,
                        source = "LOCAL",
                        updatedAt = now - 20_000L
                    )
                )
            )
        }
    }
}