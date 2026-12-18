package com.devson.scandev.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.PrimaryKey

@Immutable
@Entity(tableName = "scan_history")
data class ScanHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val rawValue: String,
    val displayTitle: String,
    val payloadType: String,
    val formatName: String,
    val isFavorite: Boolean = false,
    val scannedAtMs: Long
)
