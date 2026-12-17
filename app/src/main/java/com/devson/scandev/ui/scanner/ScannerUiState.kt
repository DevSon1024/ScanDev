package com.devson.scandev.ui.scanner

import androidx.compose.runtime.Immutable

@Immutable
data class ScannerUiState(
    val isCameraBound: Boolean = false,
    val isTorchAvailable: Boolean = false,
    val isTorchEnabled: Boolean = false,
    val errorMessage: String? = null
)
