package com.devson.scandev.scanner.model

import android.graphics.Rect
import androidx.compose.runtime.Immutable
import com.google.mlkit.vision.barcode.common.Barcode

@Immutable
data class DetectedBarcode(
    val rawValue: String,
    val displayValue: String,
    val format: Int,
    val formatName: String,
    val valueType: Int,
    val boundingBox: Rect?,
    val imageWidth: Int,
    val imageHeight: Int,
    val rotationDegrees: Int,
    val timestampMs: Long
)

fun barcodeFormatLabel(format: Int): String = when (format) {
    Barcode.FORMAT_QR_CODE -> "QR Code"
    Barcode.FORMAT_EAN_13 -> "EAN-13"
    Barcode.FORMAT_EAN_8 -> "EAN-8"
    Barcode.FORMAT_UPC_A -> "UPC-A"
    Barcode.FORMAT_UPC_E -> "UPC-E"
    Barcode.FORMAT_CODE_128 -> "Code 128"
    Barcode.FORMAT_CODE_39 -> "Code 39"
    Barcode.FORMAT_CODE_93 -> "Code 93"
    Barcode.FORMAT_CODABAR -> "Codabar"
    Barcode.FORMAT_ITF -> "ITF"
    Barcode.FORMAT_PDF417 -> "PDF417"
    Barcode.FORMAT_AZTEC -> "Aztec"
    Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
    else -> "Barcode"
}
