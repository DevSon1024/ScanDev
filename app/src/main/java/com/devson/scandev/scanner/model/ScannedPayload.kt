package com.devson.scandev.scanner.model

import androidx.compose.runtime.Immutable

@Immutable
sealed interface ScannedPayload {
    val rawValue: String
    val formatName: String

    @Immutable
    data class UpiPayment(
        override val rawValue: String,
        override val formatName: String,
        val payeeVpa: String,
        val payeeName: String?,
        val amount: String?,
        val transactionNote: String?,
        val currency: String?
    ) : ScannedPayload

    @Immutable
    data class WifiConfig(
        override val rawValue: String,
        override val formatName: String,
        val ssid: String,
        val password: String?,
        val encryptionType: String,
        val isHidden: Boolean
    ) : ScannedPayload

    @Immutable
    data class WebUrl(
        override val rawValue: String,
        override val formatName: String,
        val url: String,
        val host: String?
    ) : ScannedPayload

    @Immutable
    data class ContactVCard(
        override val rawValue: String,
        override val formatName: String,
        val fullName: String?,
        val phone: String?,
        val email: String?,
        val organization: String?
    ) : ScannedPayload

    @Immutable
    data class PhoneCall(
        override val rawValue: String,
        override val formatName: String,
        val number: String
    ) : ScannedPayload

    @Immutable
    data class SmsMessage(
        override val rawValue: String,
        override val formatName: String,
        val phoneNumber: String,
        val message: String?
    ) : ScannedPayload

    @Immutable
    data class EmailAddress(
        override val rawValue: String,
        override val formatName: String,
        val address: String,
        val subject: String?,
        val body: String?
    ) : ScannedPayload

    @Immutable
    data class GeoLocation(
        override val rawValue: String,
        override val formatName: String,
        val latitude: Double,
        val longitude: Double,
        val query: String?
    ) : ScannedPayload

    @Immutable
    data class DeviceImei(
        override val rawValue: String,
        override val formatName: String,
        val imei: String
    ) : ScannedPayload

    @Immutable
    data class ProductBarcode(
        override val rawValue: String,
        override val formatName: String,
        val code: String
    ) : ScannedPayload

    @Immutable
    data class PlainText(
        override val rawValue: String,
        override val formatName: String,
        val text: String
    ) : ScannedPayload
}
