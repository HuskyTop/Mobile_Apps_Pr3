package com.example.task19.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.task19.viewmodel.BannerState
import com.example.task19.viewmodel.InventoryViewModel

// Root screen connecting InventoryViewModel state with adaptive components
@Composable
fun InventoryScreen(
    modifier: Modifier = Modifier,
    viewModel: InventoryViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val bannerState by viewModel.bannerState.collectAsState()

    AdaptiveInventoryLayout(
        modifier = modifier,
        leftPane = {
            InventoryHeader()

            StockSummaryCard(summary = state.summary)

            RepositoryStatusBanner(state = bannerState)

            StockActionForm(
                categories = viewModel.availableCategories,
                isLoading = bannerState is BannerState.Loading,
                onAddItem = viewModel::addItem,
                onSmartSync = { viewModel.syncWithRepository(forceRefresh = false) },
                onForceSync = { viewModel.syncWithRepository(forceRefresh = true) },
                onTestFallback = { viewModel.syncWithRepository(forceRefresh = true, simulateError = true) }
            )
        },
        rightPane = {
            InventoryFilterBar(
                searchQuery = state.searchQuery,
                categories = viewModel.availableCategories,
                selectedCategory = state.selectedCategory,
                onlyLowStock = state.onlyLowStock,
                sortOrder = state.sortOrder,
                onSearchChange = viewModel::onSearchChanged,
                onCategorySelect = viewModel::onCategorySelected,
                onToggleLowStock = viewModel::onToggleLowStock,
                onSortSelect = viewModel::onSortSelected
            )

            if (state.items.isEmpty()) {
                Text(
                    text = "No inventory items match current filters",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                state.items.forEach { item ->
                    InventoryItemCard(
                        item = item,
                        onAdjustQty = viewModel::changeQuantity,
                        onDelete = viewModel::deleteItem
                    )
                }
            }
        }
    )
}