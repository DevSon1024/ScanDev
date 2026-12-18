package com.devson.scandev.data.preferences

import androidx.compose.runtime.Immutable

@Immutable
data class ScannerSettings(
    val isAutoZoomEnabled: Boolean = true,
    val isHapticsEnabled: Boolean = true,
    val isBeepEnabled: Boolean = false,
    val isAutoOpenUrls: Boolean = false,
    val isSaveHistoryEnabled: Boolean = true
)
