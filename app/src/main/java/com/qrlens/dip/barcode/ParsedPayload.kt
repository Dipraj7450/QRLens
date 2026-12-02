package com.qrlens.dip.barcode

sealed interface ParsedPayload {
    val contentType: ContentType
    fun summaryTitle(): String
}

data class UrlPayload(
    val url: String,
    val domain: String,
    val scheme: String
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.URL
    override fun summaryTitle(): String = domain.ifBlank { url }
}

data class WifiPayload(
    val ssid: String,
    val password: String,
    val encryptionType: WifiEncryption,
    val isHidden: Boolean = false
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.WIFI
    override fun summaryTitle(): String = ssid.ifBlank { "Hidden Wi-Fi Network" }
}

enum class WifiEncryption(val label: String) {
    WPA("WPA / WPA2 / WPA3"),
    WEP("WEP"),
    OPEN("Open (No Password)")
}

data class ContactPayload(
    val fullName: String,
    val organization: String = "",
    val jobTitle: String = "",
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val address: String = "",
    val website: String = "",
    val note: String = "",
    val sourceFormat: String = "vCard"
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.CONTACT
    override fun summaryTitle(): String =
        fullName.ifBlank { organization.ifBlank { emails.firstOrNull() ?: phones.firstOrNull() ?: "Contact" } }
}

data class CalendarPayload(
    val summary: String,
    val startRaw: String = "",
    val endRaw: String = "",
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val location: String = "",
    val description: String = ""
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.CALENDAR
    override fun summaryTitle(): String = summary.ifBlank { "Calendar Event" }
}

data class PhonePayload(
    val phoneNumber: String
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.PHONE
    override fun summaryTitle(): String = phoneNumber
}

data class EmailPayload(
    val recipient: String,
    val subject: String = "",
    val body: String = ""
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.EMAIL
    override fun summaryTitle(): String = recipient.ifBlank { "Email Draft" }
}

data class SmsPayload(
    val phoneNumber: String,
    val message: String = ""
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.SMS
    override fun summaryTitle(): String = phoneNumber.ifBlank { "SMS Message" }
}

data class GeoPayload(
    val latitude: Double,
    val longitude: Double,
    val queryLabel: String = ""
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.GEO
    override fun summaryTitle(): String =
        queryLabel.ifBlank { String.format(java.util.Locale.US, "%.5f, %.5f", latitude, longitude) }
}

data class ProductPayload(
    val code: String,
    val format: BarcodeFormatType,
    val semanticSubtype: SemanticSubtype,
    val gs1Fields: List<Gs1Field> = emptyList()
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.PRODUCT
    override fun summaryTitle(): String {
        val gtin = gs1Fields.firstOrNull { it.ai == "01" || it.ai == "02" }?.value
        if (!gtin.isNullOrBlank()) return "GS1 • $gtin"
        val prefix = if (semanticSubtype != SemanticSubtype.NONE) "${semanticSubtype.badgeLabel} " else ""
        return "$prefix$code"
    }
}

data class SocialPayload(
    val platform: String,
    val handle: String,
    val url: String
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.SOCIAL
    override fun summaryTitle(): String = if (handle.isNotBlank()) "$platform • $handle" else platform
}

data class AppLinkPayload(
    val storeName: String,
    val packageOrAppId: String,
    val url: String
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.APP_LINK
    override fun summaryTitle(): String = if (packageOrAppId.isNotBlank()) "$storeName • $packageOrAppId" else storeName
}

data class PaymentPayload(
    val schemeLabel: String,
    val payeeAddress: String,
    val payeeName: String = "",
    val amount: String = "",
    val currency: String = "",
    val note: String = "",
    val rawUri: String
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.PAYMENT
    override fun summaryTitle(): String = when {
        payeeName.isNotBlank() && amount.isNotBlank() -> "$payeeName ($amount $currency)".trim()
        payeeName.isNotBlank() -> "$schemeLabel • $payeeName"
        payeeAddress.isNotBlank() -> "$schemeLabel • $payeeAddress"
        else -> schemeLabel
    }
}

data class TextPayload(
    val text: String
) : ParsedPayload {
    override val contentType: ContentType get() = ContentType.TEXT
    override fun summaryTitle(): String = text.lineSequence().firstOrNull()?.take(80).orEmpty().ifBlank { "Plain Text" }
}
