package com.devson.scandev.scanner.action

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.ContactsContract
import android.provider.Settings
import com.devson.scandev.scanner.model.ScannedPayload

object PayloadActionDispatcher {

    fun dispatchPrimaryAction(context: Context, payload: ScannedPayload): Result<String?> {
        return when (payload) {
            is ScannedPayload.UpiPayment -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(payload.rawValue))
                launchIntent(
                    context = context,
                    intent = Intent.createChooser(intent, "Pay via UPI"),
                    notFoundMessage = "No UPI payment app installed"
                )
            }

            is ScannedPayload.WifiConfig -> {
                val hasPassword = !payload.password.isNullOrEmpty()
                if (hasPassword) {
                    copyToClipboard(context, "Wi-Fi Password", payload.password.orEmpty())
                }
                val wifiResult = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    launchIntent(
                        context = context,
                        intent = Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY),
                        notFoundMessage = "Unable to open Wi-Fi settings"
                    ).recoverCatching {
                        launchIntent(
                            context = context,
                            intent = Intent(Settings.ACTION_WIFI_SETTINGS),
                            notFoundMessage = "Unable to open Wi-Fi settings"
                        ).getOrThrow()
                    }
                } else {
                    launchIntent(
                        context = context,
                        intent = Intent(Settings.ACTION_WIFI_SETTINGS),
                        notFoundMessage = "Unable to open Wi-Fi settings"
                    )
                }
                wifiResult.map {
                    if (hasPassword) "Wi-Fi password copied to clipboard" else null
                }
            }

            is ScannedPayload.WebUrl -> {
                launchIntent(
                    context = context,
                    intent = Intent(Intent.ACTION_VIEW, Uri.parse(payload.url)),
                    notFoundMessage = "No browser app installed to open this link"
                )
            }

            is ScannedPayload.ContactVCard -> {
                val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
                    type = ContactsContract.RawContacts.CONTENT_TYPE
                    payload.fullName?.let { putExtra(ContactsContract.Intents.Insert.NAME, it) }
                    payload.phone?.let { putExtra(ContactsContract.Intents.Insert.PHONE, it) }
                    payload.email?.let { putExtra(ContactsContract.Intents.Insert.EMAIL, it) }
                    payload.organization?.let { putExtra(ContactsContract.Intents.Insert.COMPANY, it) }
                }
                launchIntent(
                    context = context,
                    intent = intent,
                    notFoundMessage = "No contacts app installed"
                )
            }

            is ScannedPayload.PhoneCall -> {
                launchIntent(
                    context = context,
                    intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${payload.number}")),
                    notFoundMessage = "No phone dialer app installed"
                )
            }

            is ScannedPayload.SmsMessage -> {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${payload.phoneNumber}")).apply {
                    payload.message?.let { putExtra("sms_body", it) }
                }
                launchIntent(
                    context = context,
                    intent = intent,
                    notFoundMessage = "No messaging app installed"
                )
            }

            is ScannedPayload.EmailAddress -> {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${payload.address}")).apply {
                    payload.subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
                    payload.body?.let { putExtra(Intent.EXTRA_TEXT, it) }
                }
                launchIntent(
                    context = context,
                    intent = intent,
                    notFoundMessage = "No email app installed"
                )
            }

            is ScannedPayload.GeoLocation -> {
                val queryPart = payload.query?.let { "?q=${Uri.encode(it)}" }.orEmpty()
                val geoUri = Uri.parse("geo:${payload.latitude},${payload.longitude}$queryPart")
                launchIntent(
                    context = context,
                    intent = Intent(Intent.ACTION_VIEW, geoUri),
                    notFoundMessage = "No maps app installed"
                )
            }

            is ScannedPayload.DeviceImei -> {
                copyToClipboard(context, "Device IMEI", payload.imei)
            }

            is ScannedPayload.ProductBarcode -> {
                val searchUrl = "https://www.google.com/search?q=${Uri.encode(payload.code)}"
                launchIntent(
                    context = context,
                    intent = Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl)),
                    notFoundMessage = "No browser app installed to search product"
                )
            }

            is ScannedPayload.PlainText -> {
                copyToClipboard(context, "Scanned Text", payload.text)
            }
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String): Result<String?> {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: error("Clipboard service unavailable")
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            "Copied to clipboard"
        }
    }

    fun shareText(context: Context, text: String): Result<String?> {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return launchIntent(
            context = context,
            intent = Intent.createChooser(sendIntent, "Share scanned content"),
            notFoundMessage = "No app available to share content"
        )
    }

    private fun launchIntent(
        context: Context,
        intent: Intent,
        notFoundMessage: String
    ): Result<String?> {
        return runCatching {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            null
        }.recoverCatching { throwable ->
            if (throwable is ActivityNotFoundException) {
                throw IllegalStateException(notFoundMessage, throwable)
            }
            throw throwable
        }
    }
}
