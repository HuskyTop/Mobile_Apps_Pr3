package com.example.task110.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.task110.viewmodel.NetworkRequestState
import com.example.task110.viewmodel.NetworkViewModel

// Main screen adapting between single LazyColumn and two-pane layout
@Composable
fun NetworkDashboardScreen(
    modifier: Modifier = Modifier,
    viewModel: NetworkViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val requestState by viewModel.requestState.collectAsState()
    val isLoading = requestState is NetworkRequestState.Loading

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        val isWide = maxWidth >= 600.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    NetworkHeader()
                    GlobalStatsCard(stats = state.stats)
                    NetworkStatusCard(
                        state = requestState,
                        onRetryClick = { viewModel.fetchData(forceRefresh = true) }
                    )
                    NetworkActionPanel(
                        isLoading = isLoading,
                        onCacheLoad = { viewModel.fetchData(forceRefresh = false) },
                        onForceRefresh = { viewModel.fetchData(forceRefresh = true) },
                        onSimulateFailure = { viewModel.fetchData(forceRefresh = true, simulateError = true) },
                        onClearCache = viewModel::clearOfflineCache
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1.15f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        UserFilterSection(
                            searchQuery = state.searchQuery,
                            cities = state.availableCities,
                            selectedCity = state.selectedCity,
                            sortMode = state.sortMode,
                            onSearchChange = viewModel::onSearchQueryChanged,
                            onCitySelect = viewModel::onCitySelected,
                            onSortSelect = viewModel::onSortModeSelected
                        )
                    }
                    items(state.cards, key = { it.user.id }) { card ->
                        UserAnalyticsItemCard(item = card)
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { NetworkHeader() }
                item { GlobalStatsCard(stats = state.stats) }
                item {
                    NetworkStatusCard(
                        state = requestState,
                        onRetryClick = { viewModel.fetchData(forceRefresh = true) }
                    )
                }
                item {
                    NetworkActionPanel(
                        isLoading = isLoading,
                        onCacheLoad = { viewModel.fetchData(forceRefresh = false) },
                        onForceRefresh = { viewModel.fetchData(forceRefresh = true) },
                        onSimulateFailure = { viewModel.fetchData(forceRefresh = true, simulateError = true) },
                        onClearCache = viewModel::clearOfflineCache
                    )
                }
                item {
                    UserFilterSection(
                        searchQuery = state.searchQuery,
                        cities = state.availableCities,
                        selectedCity = state.selectedCity,
                        sortMode = state.sortMode,
                        onSearchChange = viewModel::onSearchQueryChanged,
                        onCitySelect = viewModel::onCitySelected,
                        onSortSelect = viewModel::onSortModeSelected
                    )
                }
                if (state.cards.isEmpty() && !isLoading) {
                    item {
                        Text(
                            text = "No records match current filter",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(state.cards, key = { it.user.id }) { card ->
                        UserAnalyticsItemCard(item = card)
                    }
                }
            }
        }
    }
}