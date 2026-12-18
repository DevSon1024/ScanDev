package com.devson.scandev.ui.history

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devson.scandev.data.local.ScanDevDatabase
import com.devson.scandev.data.local.ScanHistoryEntity
import com.devson.scandev.data.local.ScanHistoryRepository
import com.devson.scandev.data.local.toScannedPayload
import com.devson.scandev.scanner.model.ScannedPayload
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class HistoryFilter(val label: String, val payloadType: String?) {
    ALL("All", null),
    FAVORITES("Favorites", null),
    UPI("UPI", "UPI"),
    WIFI("Wi-Fi", "WIFI"),
    URL("URL", "URL"),
    PRODUCT("Product", "PRODUCT"),
    TEXT("Text", "TEXT")
}

@Immutable
data class HistoryUiState(
    val items: List<ScanHistoryEntity> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: HistoryFilter = HistoryFilter.ALL,
    val selectedPayload: ScannedPayload? = null,
    val snackbarMessage: String? = null
)

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ScanHistoryRepository(
        ScanDevDatabase.getInstance(application).scanHistoryDao()
    )

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(HistoryFilter.ALL)
    private val selectedPayload = MutableStateFlow<ScannedPayload?>(null)
    private val snackbarMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.observeAll(),
        searchQuery,
        selectedFilter,
        selectedPayload,
        snackbarMessage
    ) { allItems, query, filter, payload, snackbar ->
        val trimmedQuery = query.trim()
        val filtered = allItems.filter { item ->
            val matchesFilter = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.FAVORITES -> item.isFavorite
                else -> item.payloadType == filter.payloadType
            }
            val matchesQuery = trimmedQuery.isEmpty() ||
                item.displayTitle.contains(trimmedQuery, ignoreCase = true) ||
                item.rawValue.contains(trimmedQuery, ignoreCase = true) ||
                item.formatName.contains(trimmedQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }

        HistoryUiState(
            items = filtered,
            searchQuery = query,
            selectedFilter = filter,
            selectedPayload = payload,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = HistoryUiState()
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onFilterSelected(filter: HistoryFilter) {
        selectedFilter.value = filter
    }

    fun toggleFavorite(item: ScanHistoryEntity) {
        viewModelScope.launch {
            repository.updateFavorite(item.id, !item.isFavorite)
        }
    }

    fun deleteItem(id: Long) {
        viewModelScope.launch {
            repository.deleteById(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            repository.clearAll()
            snackbarMessage.update { "Scan history cleared" }
        }
    }

    fun openItem(item: ScanHistoryEntity) {
        selectedPayload.value = item.toScannedPayload()
    }

    fun dismissDetailSheet() {
        selectedPayload.value = null
    }

    fun showSnackbar(message: String) {
        snackbarMessage.value = message
    }

    fun consumeSnackbar() {
        snackbarMessage.value = null
    }
}
