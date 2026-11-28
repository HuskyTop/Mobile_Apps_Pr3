package com.example.task19.data.remote

import com.example.task19.data.local.InventoryEntity
import kotlinx.coroutines.delay
import kotlin.random.Random

// Simulated remote supplier API providing external stock updates
class RemoteCatalogService {

    suspend fun fetchSupplierItems(simulateFailure: Boolean = false): List<InventoryEntity> {
        delay(850)
        if (simulateFailure) {
            throw IllegalStateException("Supplier API unreachable (timeout)")
        }

        val now = System.currentTimeMillis()
        return listOf(
            InventoryEntity(
                name = "Solar Panel 450W",
                category = "Power",
                quantity = Random.nextInt(5, 30),
                unitPrice = 210.0,
                source = "REMOTE",
                updatedAt = now
            ),
            InventoryEntity(
                name = "Copper Busbar 10mm",
                category = "Hardware",
                quantity = Random.nextInt(4, 25),
                unitPrice = 34.0,
                source = "REMOTE",
                updatedAt = now - 5_000L
            ),
            InventoryEntity(
                name = "Smart Energy Meter",
                category = "Electronics",
                quantity = Random.nextInt(3, 15),
                unitPrice = 62.0,
                source = "REMOTE",
                updatedAt = now - 10_000L
            )
        )
    }
}