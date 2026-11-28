package com.example.task19.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

// Local database table storing warehouse inventory records
@Entity(tableName = "inventory_items")
data class InventoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val quantity: Int,
    val unitPrice: Double,
    val source: String,
    val updatedAt: Long = System.currentTimeMillis()
)

// Domain wrapper containing computed business metrics per item
data class EnrichedInventoryItem(
    val entity: InventoryEntity,
    val totalValue: Double,
    val isLowStock: Boolean
)