package com.devson.scandev.scanner.parser

import android.net.Uri
import com.devson.scandev.scanner.model.DetectedBarcode
import com.devson.scandev.scanner.model.ScannedPayload
import com.google.mlkit.vision.barcode.common.Barcode

object PayloadParser {

    private val imeiCandidateFormats = setOf(
        Barcode.FORMAT_CODE_128,
        Barcode.FORMAT_CODE_39,
        Barcode.FORMAT_CODE_93,
        Barcode.FORMAT_ITF,
        Barcode.FORMAT_CODABAR
    )

    private val productFormats = setOf(
        Barcode.FORMAT_EAN_13,
        Barcode.FORMAT_EAN_8,
        Barcode.FORMAT_UPC_A,
        Barcode.FORMAT_UPC_E,
        Barcode.FORMAT_CODE_128,
        Barcode.FORMAT_CODE_39,
        Barcode.FORMAT_ITF,
        Barcode.FORMAT_CODABAR
    )

    fun parse(barcode: DetectedBarcode): ScannedPayload {
        val raw = barcode.rawValue
        val trimmed = raw.trim()
        val formatName = barcode.formatName

        if (trimmed.startsWith("upi://pay", ignoreCase = true)) {
            parseUpi(raw, trimmed, formatName)?.let { return it }
        }

        if (trimmed.startsWith("WIFI:", ignoreCase = true)) {
            parseWifi(raw, trimmed, formatName)?.let { return it }
        }

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            barcode.valueType == Barcode.TYPE_URL
        ) {
            return parseWebUrl(raw, trimmed, formatName)
        }

        if (trimmed.startsWith("BEGIN:VCARD", ignoreCase = true) ||
            trimmed.startsWith("MECARD:", ignoreCase = true) ||
            barcode.valueType == Barcode.TYPE_CONTACT_INFO
        ) {
            parseContact(raw, trimmed, formatName)?.let { return it }
        }

        if (trimmed.startsWith("tel:", ignoreCase = true) ||
            barcode.valueType == Barcode.TYPE_PHONE
        ) {
            val number = trimmed.removePrefixIgnoreCase("tel:").trim()
            if (number.isNotEmpty()) {
                return ScannedPayload.PhoneCall(rawValue = raw, formatName = formatName, number = number)
            }
        }

        if (trimmed.startsWith("smsto:", ignoreCase = true) ||
            trimmed.startsWith("sms:", ignoreCase = true) ||
            barcode.valueType == Barcode.TYPE_SMS
        ) {
            parseSms(raw, trimmed, formatName)?.let { return it }
        }

        if (trimmed.startsWith("mailto:", ignoreCase = true) ||
            trimmed.startsWith("MATMSG:", ignoreCase = true) ||
            barcode.valueType == Barcode.TYPE_EMAIL
        ) {
            parseEmail(raw, trimmed, formatName)?.let { return it }
        }

        if (trimmed.startsWith("geo:", ignoreCase = true) ||
            barcode.valueType == Barcode.TYPE_GEO
        ) {
            parseGeo(raw, trimmed, formatName)?.let { return it }
        }

        if (barcode.format in imeiCandidateFormats && LuhnValidator.isValidImei(trimmed)) {
            return ScannedPayload.DeviceImei(
                rawValue = raw,
                formatName = formatName,
                imei = trimmed
            )
        }

        if (barcode.format in productFormats) {
            return ScannedPayload.ProductBarcode(
                rawValue = raw,
                formatName = formatName,
                code = trimmed
            )
        }

        return ScannedPayload.PlainText(
            rawValue = raw,
            formatName = formatName,
            text = raw
        )
    }

    private fun parseUpi(raw: String, trimmed: String, formatName: String): ScannedPayload.UpiPayment? {
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        val vpa = uri.getQueryParameter("pa")?.trim().orEmpty()
        if (vpa.isEmpty()) return null

        return ScannedPayload.UpiPayment(
            rawValue = raw,
            formatName = formatName,
            payeeVpa = vpa,
            payeeName = uri.getQueryParameter("pn")?.trim()?.takeIf { it.isNotEmpty() },
            amount = uri.getQueryParameter("am")?.trim()?.takeIf { it.isNotEmpty() },
            transactionNote = uri.getQueryParameter("tn")?.trim()?.takeIf { it.isNotEmpty() },
            currency = uri.getQueryParameter("cu")?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    private fun parseWifi(raw: String, trimmed: String, formatName: String): ScannedPayload.WifiConfig? {
        val body = trimmed.substring(5)
        val tokens = splitUnescaped(body, ';')
        var ssid = ""
        var password: String? = null
        var encryption = "nopass"
        var hidden = false

        for (token in tokens) {
            val sepIndex = findUnescapedChar(token, ':')
            if (sepIndex <= 0) continue
            val key = token.substring(0, sepIndex).uppercase()
            val value = unescapeWifiValue(token.substring(sepIndex + 1))
            when (key) {
                "S" -> ssid = value
                "P" -> password = value.takeIf { it.isNotEmpty() }
                "T" -> encryption = value.ifEmpty { "nopass" }
                "H" -> hidden = value.equals("true", ignoreCase = true)
            }
        }

        if (ssid.isEmpty()) return null

        return ScannedPayload.WifiConfig(
            rawValue = raw,
            formatName = formatName,
            ssid = ssid,
            password = password,
            encryptionType = encryption,
            isHidden = hidden
        )
    }

    private fun parseWebUrl(raw: String, trimmed: String, formatName: String): ScannedPayload.WebUrl {
        val normalized = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val host = runCatching { Uri.parse(normalized).host }.getOrNull()?.takeIf { it.isNotEmpty() }
        return ScannedPayload.WebUrl(
            rawValue = raw,
            formatName = formatName,
            url = normalized,
            host = host
        )
    }

    private fun parseContact(raw: String, trimmed: String, formatName: String): ScannedPayload.ContactVCard? {
        var fullName: String? = null
        var phone: String? = null
        var email: String? = null
        var org: String? = null

        if (trimmed.startsWith("MECARD:", ignoreCase = true)) {
            val tokens = splitUnescaped(trimmed.substring(7), ';')
            for (token in tokens) {
                val sep = token.indexOf(':')
                if (sep <= 0) continue
                val key = token.substring(0, sep).uppercase()
                val value = unescapeWifiValue(token.substring(sep + 1)).trim()
                if (value.isEmpty()) continue
                when (key) {
                    "N" -> if (fullName == null) fullName = value.replace(",", " ").trim()
                    "TEL" -> if (phone == null) phone = value
                    "EMAIL" -> if (email == null) email = value
                    "ORG" -> if (org == null) org = value
                }
            }
        } else {
            val lines = trimmed.lines()
            for (line in lines) {
                val colonIndex = line.indexOf(':')
                if (colonIndex <= 0) continue
                val propName = line.substring(0, colonIndex).substringBefore(';').trim().uppercase()
                val propValue = line.substring(colonIndex + 1).trim()
                if (propValue.isEmpty()) continue
                when (propName) {
                    "FN" -> fullName = propValue
                    "N" -> if (fullName == null) {
                        fullName = propValue.split(';').filter { it.isNotBlank() }.reversed().joinToString(" ").trim()
                    }
                    "TEL" -> if (phone == null) phone = propValue
                    "EMAIL" -> if (email == null) email = propValue
                    "ORG" -> if (org == null) org = propValue
                }
            }
        }

        if (fullName == null && phone == null && email == null && org == null) return null

        return ScannedPayload.ContactVCard(
            rawValue = raw,
            formatName = formatName,
            fullName = fullName,
            phone = phone,
            email = email,
            organization = org
        )
    }

    private fun parseSms(raw: String, trimmed: String, formatName: String): ScannedPayload.SmsMessage? {
        val withoutScheme = when {
            trimmed.startsWith("smsto:", ignoreCase = true) -> trimmed.substring(6)
            trimmed.startsWith("sms:", ignoreCase = true) -> trimmed.substring(4)
            else -> trimmed
        }

        val querySplit = withoutScheme.split('?', limit = 2)
        val mainPart = querySplit[0]
        val colonIndex = mainPart.indexOf(':')
        val number = if (colonIndex >= 0) mainPart.substring(0, colonIndex).trim() else mainPart.trim()
        val messageFromColon = if (colonIndex >= 0) mainPart.substring(colonIndex + 1).trim() else null
        val messageFromQuery = if (querySplit.size > 1) {
            runCatching { Uri.parse("sms:?${querySplit[1]}").getQueryParameter("body") }.getOrNull()
        } else {
            null
        }
        val message = (messageFromColon ?: messageFromQuery)?.takeIf { it.isNotEmpty() }

        if (number.isEmpty()) return null
        return ScannedPayload.SmsMessage(
            rawValue = raw,
            formatName = formatName,
            phoneNumber = number,
            message = message
        )
    }

    private fun parseEmail(raw: String, trimmed: String, formatName: String): ScannedPayload.EmailAddress? {
        if (trimmed.startsWith("MATMSG:", ignoreCase = true)) {
            val tokens = splitUnescaped(trimmed.substring(7), ';')
            var to = ""
            var sub: String? = null
            var body: String? = null
            for (token in tokens) {
                val sep = token.indexOf(':')
                if (sep <= 0) continue
                val key = token.substring(0, sep).uppercase()
                val value = unescapeWifiValue(token.substring(sep + 1))
                when (key) {
                    "TO" -> to = value.trim()
                    "SUB" -> sub = value.takeIf { it.isNotEmpty() }
                    "BODY" -> body = value.takeIf { it.isNotEmpty() }
                }
            }
            if (to.isEmpty()) return null
            return ScannedPayload.EmailAddress(
                rawValue = raw,
                formatName = formatName,
                address = to,
                subject = sub,
                body = body
            )
        }

        val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
        val address = trimmed.removePrefixIgnoreCase("mailto:").substringBefore('?').trim()
        if (address.isEmpty()) return null

        return ScannedPayload.EmailAddress(
            rawValue = raw,
            formatName = formatName,
            address = address,
            subject = uri?.getQueryParameter("subject")?.takeIf { it.isNotEmpty() },
            body = uri?.getQueryParameter("body")?.takeIf { it.isNotEmpty() }
        )
    }

    private fun parseGeo(raw: String, trimmed: String, formatName: String): ScannedPayload.GeoLocation? {
        val withoutScheme = trimmed.removePrefixIgnoreCase("geo:")
        val coordsPart = withoutScheme.substringBefore('?')
        val parts = coordsPart.split(',')
        if (parts.size < 2) return null

        val lat = parts[0].trim().toDoubleOrNull() ?: return null
        val lng = parts[1].trim().toDoubleOrNull() ?: return null
        val query = runCatching { Uri.parse(trimmed).getQueryParameter("q") }.getOrNull()?.takeIf { it.isNotEmpty() }

        return ScannedPayload.GeoLocation(
            rawValue = raw,
            formatName = formatName,
            latitude = lat,
            longitude = lng,
            query = query
        )
    }

    private fun splitUnescaped(input: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in input) {
            if (escaped) {
                current.append('\\').append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == delimiter) {
                result.add(current.toString())
                current.clear()
            } else {
                current.append(ch)
            }
        }
        if (current.isNotEmpty()) {
            result.add(current.toString())
        }
        return result
    }

    private fun findUnescapedChar(input: String, target: Char): Int {
        var escaped = false
        for (i in input.indices) {
            val ch = input[i]
            if (escaped) {
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == target) {
                return i
            }
        }
        return -1
    }

    private fun unescapeWifiValue(value: String): String {
        val sb = StringBuilder(value.length)
        var escaped = false
        for (ch in value) {
            if (escaped) {
                sb.append(ch)
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else {
                sb.append(ch)
            }
        }
        if (escaped) sb.append('\\')
        return sb.toString()
    }

    private fun String.removePrefixIgnoreCase(prefix: String): String {
        return if (startsWith(prefix, ignoreCase = true)) substring(prefix.length) else this
    }
}
