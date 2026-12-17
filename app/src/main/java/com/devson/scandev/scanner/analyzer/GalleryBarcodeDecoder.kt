package com.devson.scandev.scanner.analyzer

import android.content.Context
import android.graphics.Rect
import android.net.Uri
import com.devson.scandev.scanner.model.DetectedBarcode
import com.devson.scandev.scanner.model.barcodeFormatLabel
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object GalleryBarcodeDecoder {

    suspend fun decodeFromUri(context: Context, uri: Uri): Result<DetectedBarcode?> =
        withContext(Dispatchers.IO) {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build()
            val scanner = BarcodeScanning.getClient(options)

            try {
                val inputImage = InputImage.fromFilePath(context, uri)
                val barcodes = suspendCancellableCoroutine<List<Barcode>> { continuation ->
                    scanner.process(inputImage)
                        .addOnSuccessListener { result ->
                            if (continuation.isActive) {
                                continuation.resume(result)
                            }
                        }
                        .addOnFailureListener { exception ->
                            if (continuation.isActive) {
                                continuation.resumeWithException(exception)
                            }
                        }
                        .addOnCanceledListener {
                            if (continuation.isActive) {
                                continuation.cancel()
                            }
                        }
                }

                val match = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                val rawValue = match?.rawValue
                val detected = if (match != null && rawValue != null) {
                    DetectedBarcode(
                        rawValue = rawValue,
                        displayValue = match.displayValue ?: rawValue,
                        format = match.format,
                        formatName = barcodeFormatLabel(match.format),
                        valueType = match.valueType,
                        boundingBox = match.boundingBox?.let(::Rect),
                        imageWidth = inputImage.width,
                        imageHeight = inputImage.height,
                        rotationDegrees = inputImage.rotationDegrees,
                        timestampMs = System.currentTimeMillis()
                    )
                } else {
                    null
                }

                Result.success(detected)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                scanner.close()
            }
        }
}
