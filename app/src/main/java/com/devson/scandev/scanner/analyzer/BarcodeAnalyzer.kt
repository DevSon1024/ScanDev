package com.devson.scandev.scanner.analyzer

import android.graphics.Rect
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.devson.scandev.scanner.model.DetectedBarcode
import com.devson.scandev.scanner.model.barcodeFormatLabel
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.ZoomSuggestionOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

class BarcodeAnalyzer(
    maxSupportedZoomRatio: Float,
    private val isAutoZoomEnabled: () -> Boolean,
    private val isScanningPaused: () -> Boolean,
    private val debounceMsProvider: () -> Long = { DEFAULT_DEBOUNCE_MS },
    private val onZoomSuggested: (Float) -> Boolean,
    private val onBarcodeDetected: (DetectedBarcode) -> Unit
) : ImageAnalysis.Analyzer {

    private val options = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
        .setZoomSuggestionOptions(
            ZoomSuggestionOptions.Builder { zoomRatio ->
                if (!isAutoZoomEnabled()) {
                    false
                } else {
                    onZoomSuggested(zoomRatio)
                }
            }
                .setMaxSupportedZoomRatio(maxSupportedZoomRatio)
                .build()
        )
        .build()

    private val scanner = BarcodeScanning.getClient(options)

    @Volatile
    private var lastDetectedValue: String? = null

    @Volatile
    private var lastDetectedTimestampMs: Long = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isScanningPaused()) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val rotationDegrees = imageProxy.imageInfo.rotationDegrees
        val imageWidth = imageProxy.width
        val imageHeight = imageProxy.height

        try {
            val inputImage = InputImage.fromMediaImage(mediaImage, rotationDegrees)
            scanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val match = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() } ?: return@addOnSuccessListener
                    val rawValue = match.rawValue ?: return@addOnSuccessListener
                    val now = System.currentTimeMillis()
                    if (rawValue == lastDetectedValue && now - lastDetectedTimestampMs < debounceMsProvider()) {
                        return@addOnSuccessListener
                    }

                    lastDetectedValue = rawValue
                    lastDetectedTimestampMs = now

                    onBarcodeDetected(
                        DetectedBarcode(
                            rawValue = rawValue,
                            displayValue = match.displayValue ?: rawValue,
                            format = match.format,
                            formatName = barcodeFormatLabel(match.format),
                            valueType = match.valueType,
                            boundingBox = match.boundingBox?.let(::Rect),
                            imageWidth = imageWidth,
                            imageHeight = imageHeight,
                            rotationDegrees = rotationDegrees,
                            timestampMs = now
                        )
                    )
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } catch (_: Exception) {
            imageProxy.close()
        }
    }

    fun close() {
        scanner.close()
    }

    private companion object {
        const val DEFAULT_DEBOUNCE_MS = 1500L
    }
}
