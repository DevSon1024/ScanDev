package com.devson.scandev.data.local

import com.devson.scandev.scanner.model.DetectedBarcode
import com.devson.scandev.scanner.model.ScannedPayload
import com.devson.scandev.scanner.parser.PayloadParser
import com.google.mlkit.vision.barcode.common.Barcode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class ScanHistoryRepository(private val dao: ScanHistoryDao) {

    fun observeAll(): Flow<List<ScanHistoryEntity>> = dao.observeAll()

    suspend fun insertPayload(payload: ScannedPayload, scannedAtMs: Long = System.currentTimeMillis()): Long {
        return withContext(Dispatchers.IO) {
            dao.insert(payload.toHistoryEntity(scannedAtMs))
        }
    }

    suspend fun updateFavorite(id: Long, isFavorite: Boolean) {
        withContext(Dispatchers.IO) {
            dao.updateFavorite(id, isFavorite)
        }
    }

    suspend fun deleteById(id: Long) {
        withContext(Dispatchers.IO) {
            dao.deleteById(id)
        }
    }

    suspend fun clearAll() {
        withContext(Dispatchers.IO) {
            dao.clearAll()
        }
    }
}

fun ScannedPayload.toHistoryEntity(scannedAtMs: Long): ScanHistoryEntity {
    val (type, title) = when (this) {
        is ScannedPayload.UpiPayment -> "UPI" to (payeeName ?: payeeVpa)
        is ScannedPayload.WifiConfig -> "WIFI" to ssid
        is ScannedPayload.WebUrl -> "URL" to (host ?: url)
        is ScannedPayload.ContactVCard -> "CONTACT" to (fullName ?: phone ?: email ?: "Contact")
        is ScannedPayload.PhoneCall -> "PHONE" to number
        is ScannedPayload.SmsMessage -> "SMS" to phoneNumber
        is ScannedPayload.EmailAddress -> "EMAIL" to address
        is ScannedPayload.GeoLocation -> "GEO" to (query ?: "$latitude, $longitude")
        is ScannedPayload.DeviceImei -> "IMEI" to imei
        is ScannedPayload.ProductBarcode -> "PRODUCT" to code
        is ScannedPayload.PlainText -> "TEXT" to text.trim().take(80).ifEmpty { rawValue }
    }
    return ScanHistoryEntity(
        rawValue = rawValue,
        displayTitle = title,
        payloadType = type,
        formatName = formatName,
        isFavorite = false,
        scannedAtMs = scannedAtMs
    )
}

fun ScanHistoryEntity.toScannedPayload(): ScannedPayload {
    val format = formatFromLabel(formatName)
    val syntheticBarcode = DetectedBarcode(
        rawValue = rawValue,
        displayValue = rawValue,
        format = format,
        formatName = formatName,
        valueType = Barcode.TYPE_UNKNOWN,
        boundingBox = null,
        imageWidth = 0,
        imageHeight = 0,
        rotationDegrees = 0,
        timestampMs = scannedAtMs
    )
    return PayloadParser.parse(syntheticBarcode)
}

private fun formatFromLabel(label: String): Int = when (label) {
    "QR Code" -> Barcode.FORMAT_QR_CODE
    "EAN-13" -> Barcode.FORMAT_EAN_13
    "EAN-8" -> Barcode.FORMAT_EAN_8
    "UPC-A" -> Barcode.FORMAT_UPC_A
    "UPC-E" -> Barcode.FORMAT_UPC_E
    "Code 128" -> Barcode.FORMAT_CODE_128
    "Code 39" -> Barcode.FORMAT_CODE_39
    "Code 93" -> Barcode.FORMAT_CODE_93
    "Codabar" -> Barcode.FORMAT_CODABAR
    "ITF" -> Barcode.FORMAT_ITF
    "PDF417" -> Barcode.FORMAT_PDF417
    "Aztec" -> Barcode.FORMAT_AZTEC
    "Data Matrix" -> Barcode.FORMAT_DATA_MATRIX
    else -> Barcode.FORMAT_UNKNOWN
}
