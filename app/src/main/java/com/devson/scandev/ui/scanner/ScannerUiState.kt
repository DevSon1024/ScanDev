package com.devson.scandev.ui.scanner

import androidx.compose.runtime.Immutable
import com.devson.scandev.scanner.model.DetectedBarcode

@Immutable
data class ScannerUiState(
    val isCameraBound: Boolean = false,
    val isTorchAvailable: Boolean = false,
    val isTorchEnabled: Boolean = false,
    val isAutoZoomEnabled: Boolean = true,
    val currentZoomRatio: Float = 1f,
    val latestScan: DetectedBarcode? = null,
    val errorMessage: String? = null
)
