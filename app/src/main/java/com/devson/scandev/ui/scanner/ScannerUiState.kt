package com.devson.scandev.ui.scanner

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import com.devson.scandev.data.preferences.ScannerSettings
import com.devson.scandev.scanner.model.DetectedBarcode
import com.devson.scandev.scanner.model.ScanMode
import com.devson.scandev.scanner.model.ScannedPayload

@Immutable
data class ScannerUiState(
    val isCameraBound: Boolean = false,
    val isTorchAvailable: Boolean = false,
    val isTorchEnabled: Boolean = false,
    val isAutoZoomEnabled: Boolean = true,
    val currentZoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 1f,
    val focusPoint: Offset? = null,
    val isGalleryDecoding: Boolean = false,
    val scanMode: ScanMode = ScanMode.SINGLE,
    val latestScan: DetectedBarcode? = null,
    val activePayload: ScannedPayload? = null,
    val isScanningPaused: Boolean = false,
    val liveDetectedBarcodes: List<DetectedBarcode> = emptyList(),
    val capturedMultiPayloads: List<ScannedPayload> = emptyList(),
    val isMultiSheetVisible: Boolean = false,
    val batchItems: List<ScannedPayload> = emptyList(),
    val isBatchSheetVisible: Boolean = false,
    val settings: ScannerSettings = ScannerSettings(),
    val autoOpenUrlEvent: ScannedPayload.WebUrl? = null,
    val snackbarMessage: String? = null,
    val errorMessage: String? = null
)
