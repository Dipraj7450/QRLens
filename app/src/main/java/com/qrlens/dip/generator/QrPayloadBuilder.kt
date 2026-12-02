package com.qrlens.dip.generator

import com.qrlens.dip.barcode.BarcodeChecksumValidator
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.WifiEncryption
import java.util.Locale

enum class GeneratorType(
    val label: String,
    val barcodeFormat: BarcodeFormatType = BarcodeFormatType.QR_CODE,
    val is1DBarcode: Boolean = false
) {
    URL("Website URL"),
    TEXT("Plain Text"),
    WIFI("Wi-Fi"),
    VCARD("Contact (vCard)"),
    MECARD("MeCard"),
    EMAIL("Email"),
    SMS("SMS"),
    PHONE("Phone"),
    CALENDAR("Calendar Event"),
    GEO("Location"),
    SOCIAL("Social Profile"),
    APP_LINK("App Link"),
    PAYMENT("Payment Info"),
    PRODUCT("Product Info"),
    CUSTOM("Custom Payload"),
    BARCODE_CODE_128("Barcode • Code 128", BarcodeFormatType.CODE_128, true),
    BARCODE_EAN_13("Barcode • EAN-13", BarcodeFormatType.EAN_13, true),
    BARCODE_EAN_8("Barcode • EAN-8", BarcodeFormatType.EAN_8, true),
    BARCODE_UPC_A("Barcode • UPC-A", BarcodeFormatType.UPC_A, true),
    BARCODE_UPC_E("Barcode • UPC-E", BarcodeFormatType.UPC_E, true),
    BARCODE_CODE_39("Barcode • Code 39", BarcodeFormatType.CODE_39, true),
    BARCODE_ITF("Barcode • ITF", BarcodeFormatType.ITF, true)
}

object QrPayloadBuilder {

    fun buildUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }

    fun buildWifi(ssid: String, password: String, encryption: WifiEncryption, hidden: Boolean): String {
        val typeCode = when (encryption) {
            WifiEncryption.WPA -> "WPA"
            WifiEncryption.WEP -> "WEP"
            WifiEncryption.OPEN -> "nopass"
        }
        val escapedSsid = escapeField(ssid.trim())
        val escapedPass = if (encryption == WifiEncryption.OPEN) "" else escapeField(password)
        val hiddenStr = if (hidden) "H:true;" else ""
        return "WIFI:T:$typeCode;S:$escapedSsid;P:$escapedPass;$hiddenStr;"
    }

    fun buildVCard(
        fullName: String,
        organization: String,
        phone: String,
        email: String,
        address: String,
        website: String,
        note: String
    ): String = buildString {
        appendLine("BEGIN:VCARD")
        appendLine("VERSION:3.0")
        if (fullName.isNotBlank()) {
            appendLine("FN:${fullName.trim()}")
            appendLine("N:${fullName.trim()};;;;")
        }
        if (organization.isNotBlank()) appendLine("ORG:${organization.trim()}")
        if (phone.isNotBlank()) appendLine("TEL;TYPE=CELL:${phone.trim()}")
        if (email.isNotBlank()) appendLine("EMAIL:${email.trim()}")
        if (address.isNotBlank()) appendLine("ADR:;;${address.trim()};;;;")
        if (website.isNotBlank()) appendLine("URL:${website.trim()}")
        if (note.isNotBlank()) appendLine("NOTE:${note.trim()}")
        append("END:VCARD")
    }

    fun buildMeCard(
        fullName: String,
        phone: String,
        email: String,
        organization: String,
        address: String,
        website: String,
        note: String
    ): String = buildString {
        append("MECARD:")
        if (fullName.isNotBlank()) append("N:${escapeField(fullName.trim())};")
        if (organization.isNotBlank()) append("ORG:${escapeField(organization.trim())};")
        if (phone.isNotBlank()) append("TEL:${escapeField(phone.trim())};")
        if (email.isNotBlank()) append("EMAIL:${escapeField(email.trim())};")
        if (address.isNotBlank()) append("ADR:${escapeField(address.trim())};")
        if (website.isNotBlank()) append("URL:${escapeField(website.trim())};")
        if (note.isNotBlank()) append("NOTE:${escapeField(note.trim())};")
        append(";")
    }

    fun buildEmail(recipient: String, subject: String, body: String): String {
        val params = mutableListOf<String>()
        if (subject.isNotBlank()) params += "subject=${encodeQuery(subject.trim())}"
        if (body.isNotBlank()) params += "body=${encodeQuery(body.trim())}"
        val query = if (params.isNotEmpty()) "?${params.joinToString("&")}" else ""
        return "mailto:${recipient.trim()}$query"
    }

    fun buildSms(phone: String, message: String): String =
        if (message.isBlank()) "smsto:${phone.trim()}" else "smsto:${phone.trim()}:${message.trim()}"

    fun buildPhone(phone: String): String = "tel:${phone.trim()}"

    fun buildCalendar(
        title: String,
        startDateYyyyMmDd: String,
        startTimeHhMm: String,
        endDateYyyyMmDd: String,
        endTimeHhMm: String,
        location: String,
        description: String
    ): String {
        val dtStart = formatICalTimestamp(startDateYyyyMmDd, startTimeHhMm)
        val dtEnd = formatICalTimestamp(
            endDateYyyyMmDd.ifBlank { startDateYyyyMmDd },
            endTimeHhMm.ifBlank { startTimeHhMm }
        )
        return buildString {
            appendLine("BEGIN:VEVENT")
            appendLine("SUMMARY:${title.trim()}")
            if (dtStart.isNotBlank()) appendLine("DTSTART:$dtStart")
            if (dtEnd.isNotBlank()) appendLine("DTEND:$dtEnd")
            if (location.isNotBlank()) appendLine("LOCATION:${location.trim()}")
            if (description.isNotBlank()) appendLine("DESCRIPTION:${description.trim()}")
            append("END:VEVENT")
        }
    }

    fun buildGeo(latitude: Double, longitude: Double, label: String): String {
        val base = String.format(Locale.US, "geo:%.6f,%.6f", latitude, longitude)
        return if (label.isBlank()) base else "$base?q=${encodeQuery(label.trim())}"
    }

    fun buildSocial(platform: String, handleOrUrl: String): String {
        val trimmed = handleOrUrl.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            return trimmed
        }
        val cleanHandle = trimmed.removePrefix("@").trim()
        return when (platform.lowercase(Locale.US)) {
            "instagram" -> "https://instagram.com/$cleanHandle"
            "x / twitter", "twitter", "x" -> "https://x.com/$cleanHandle"
            "linkedin" -> "https://linkedin.com/in/$cleanHandle"
            "github" -> "https://github.com/$cleanHandle"
            "youtube" -> "https://youtube.com/@$cleanHandle"
            "tiktok" -> "https://tiktok.com/@$cleanHandle"
            "telegram" -> "https://t.me/$cleanHandle"
            else -> "https://$trimmed"
        }
    }

    fun buildAppLink(storeType: String, packageOrUrl: String): String {
        val trimmed = packageOrUrl.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.contains("://")) return trimmed
        return when (storeType.lowercase(Locale.US)) {
            "google play" -> "https://play.google.com/store/apps/details?id=$trimmed"
            "app store" -> "https://apps.apple.com/app/id${trimmed.removePrefix("id")}"
            else -> trimmed
        }
    }

    fun buildPayment(
        method: String,
        address: String,
        recipientName: String,
        amount: String,
        note: String
    ): String {
        val addr = address.trim()
        val name = recipientName.trim()
        val amt = amount.trim()
        val msg = note.trim()
        return when (method.uppercase(Locale.US)) {
            "UPI" -> buildString {
                append("upi://pay?pa=${encodeQuery(addr)}")
                if (name.isNotBlank()) append("&pn=${encodeQuery(name)}")
                if (amt.isNotBlank()) append("&am=${encodeQuery(amt)}")
                if (msg.isNotBlank()) append("&tn=${encodeQuery(msg)}")
                append("&cu=INR")
            }
            "SEPA" -> buildString {
                appendLine("BCD")
                appendLine("002")
                appendLine("1")
                appendLine("SCT")
                appendLine("")
                appendLine(name.ifBlank { "Recipient" })
                appendLine(addr.uppercase(Locale.US))
                appendLine(if (amt.isNotBlank()) "EUR$amt" else "")
                appendLine("")
                append(msg)
            }
            "BITCOIN" -> buildString {
                append("bitcoin:$addr")
                val params = mutableListOf<String>()
                if (amt.isNotBlank()) params += "amount=${encodeQuery(amt)}"
                if (msg.isNotBlank()) params += "message=${encodeQuery(msg)}"
                if (params.isNotEmpty()) append("?${params.joinToString("&")}")
            }
            "ETHEREUM" -> "ethereum:$addr"
            else -> buildString {
                append("pay:$addr")
                val params = mutableListOf<String>()
                if (name.isNotBlank()) params += "name=${encodeQuery(name)}"
                if (amt.isNotBlank()) params += "amount=${encodeQuery(amt)}"
                if (msg.isNotBlank()) params += "note=${encodeQuery(msg)}"
                if (params.isNotEmpty()) append("?${params.joinToString("&")}")
            }
        }
    }

    fun buildProduct(gtin: String, name: String, batch: String): String {
        val cleanGtin = gtin.trim()
        val cleanName = name.trim()
        val cleanBatch = batch.trim()
        if (cleanName.isBlank() && cleanBatch.isBlank()) return cleanGtin
        return buildString {
            append("PRODUCT:")
            if (cleanGtin.isNotBlank()) append("GTIN=$cleanGtin;")
            if (cleanName.isNotBlank()) append("NAME=${escapeField(cleanName)};")
            if (cleanBatch.isNotBlank()) append("BATCH=${escapeField(cleanBatch)};")
        }
    }

    /**
     * Validates or auto-appends the GS1 Mod-10 check digit when given (N-1) digits for EAN/UPC.
     */
    fun validateAndNormalize1D(format: BarcodeFormatType, rawInput: String): Pair<String, String?> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return "" to "Enter barcode value to encode."
        return when (format) {
            BarcodeFormatType.EAN_13 -> {
                if (!trimmed.all { it.isDigit() }) {
                    "" to "EAN-13 must contain digits only."
                } else if (trimmed.length == 12) {
                    val check = BarcodeChecksumValidator.computeMod10CheckDigit(trimmed) ?: 0
                    "$trimmed$check" to null
                } else if (trimmed.length == 13) {
                    val res = BarcodeChecksumValidator.validate(trimmed, BarcodeFormatType.EAN_13)
                    if (res.isValid) trimmed to null else "" to res.message
                } else {
                    "" to "EAN-13 requires 12 data digits (auto check digit) or all 13 digits."
                }
            }
            BarcodeFormatType.EAN_8 -> {
                if (!trimmed.all { it.isDigit() }) {
                    "" to "EAN-8 must contain digits only."
                } else if (trimmed.length == 7) {
                    val check = BarcodeChecksumValidator.computeMod10CheckDigit(trimmed) ?: 0
                    "$trimmed$check" to null
                } else if (trimmed.length == 8) {
                    val res = BarcodeChecksumValidator.validate(trimmed, BarcodeFormatType.EAN_8)
                    if (res.isValid) trimmed to null else "" to res.message
                } else {
                    "" to "EAN-8 requires 7 data digits (auto check digit) or all 8 digits."
                }
            }
            BarcodeFormatType.UPC_A -> {
                if (!trimmed.all { it.isDigit() }) {
                    "" to "UPC-A must contain digits only."
                } else if (trimmed.length == 11) {
                    val check = BarcodeChecksumValidator.computeMod10CheckDigit(trimmed) ?: 0
                    "$trimmed$check" to null
                } else if (trimmed.length == 12) {
                    val res = BarcodeChecksumValidator.validate(trimmed, BarcodeFormatType.UPC_A)
                    if (res.isValid) trimmed to null else "" to res.message
                } else {
                    "" to "UPC-A requires 11 data digits (auto check digit) or all 12 digits."
                }
            }
            BarcodeFormatType.UPC_E -> {
                if (!trimmed.all { it.isDigit() } || trimmed.length != 8) {
                    "" to "UPC-E requires 8 numeric digits starting with 0 or 1."
                } else {
                    val res = BarcodeChecksumValidator.validate(trimmed, BarcodeFormatType.UPC_E)
                    if (res.isValid) trimmed to null else "" to res.message
                }
            }
            BarcodeFormatType.CODE_39 -> {
                val allowed = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ-. $/+%"
                val upper = trimmed.uppercase(Locale.US)
                if (upper.any { it !in allowed }) {
                    "" to "Code 39 allows 0-9, A-Z, space, and - . $ / + %."
                } else {
                    upper to null
                }
            }
            BarcodeFormatType.ITF -> {
                if (!trimmed.all { it.isDigit() } || trimmed.length < 2 || trimmed.length % 2 != 0) {
                    "" to "ITF requires an even number of digits (at least 2)."
                } else {
                    trimmed to null
                }
            }
            BarcodeFormatType.CODE_128 -> trimmed to null
            else -> trimmed to null
        }
    }

    private fun formatICalTimestamp(dateInput: String, timeInput: String): String {
        val dateDigits = dateInput.filter { it.isDigit() }
        if (dateDigits.length != 8) return ""
        val timeDigits = timeInput.filter { it.isDigit() }
        return if (timeDigits.length >= 4) {
            "${dateDigits}T${timeDigits.take(4)}00"
        } else {
            dateDigits
        }
    }

    private fun escapeField(value: String): String =
        value.replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(":", "\\:")
            .replace(",", "\\,")

    private fun encodeQuery(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
