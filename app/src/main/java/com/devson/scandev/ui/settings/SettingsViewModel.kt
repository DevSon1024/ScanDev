package com.devson.scandev.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.devson.scandev.data.local.ScanDevDatabase
import com.devson.scandev.data.local.ScanHistoryRepository
import com.devson.scandev.data.preferences.ScannerSettings
import com.devson.scandev.data.preferences.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val historyRepository = ScanHistoryRepository(
        ScanDevDatabase.getInstance(application).scanHistoryDao()
    )

    private val _snackbarMessage = MutableStateFlow<String?>(null)

    val settings: StateFlow<ScannerSettings> = settingsRepository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ScannerSettings()
    )

    val snackbarMessage: StateFlow<String?> = combine(_snackbarMessage, settings) { msg, _ ->
        msg
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null
    )

    fun setAutoZoomEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoZoomEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHapticsEnabled(enabled) }
    }

    fun setBeepEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBeepEnabled(enabled) }
    }

    fun setAutoOpenUrls(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoOpenUrls(enabled) }
    }

    fun setSaveHistoryEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setSaveHistoryEnabled(enabled) }
    }

    fun clearScanHistory() {
        viewModelScope.launch {
            historyRepository.clearAll()
            _snackbarMessage.value = "Scan history cleared"
        }
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }
}
