package com.qrlens.dip.barcode

import java.net.URI
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class BarcodeParseResult(
    val payload: ParsedPayload,
    val semanticSubtype: SemanticSubtype = SemanticSubtype.NONE
)

object BarcodeContentParser {

    fun parse(rawValue: String, format: BarcodeFormatType): BarcodeParseResult {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            return BarcodeParseResult(TextPayload(rawValue))
        }

        val subtype = detectSemanticSubtype(trimmed, format)

        // 1. Product / Linear numeric codes & GS1 Application Identifiers
        val gs1Result = if (format in setOf(
                BarcodeFormatType.GS1_DATABAR,
                BarcodeFormatType.CODE_128,
                BarcodeFormatType.DATA_MATRIX,
                BarcodeFormatType.QR_CODE,
                BarcodeFormatType.AZTEC
            )
        ) {
            Gs1Parser.parse(trimmed, format)
        } else {
            null
        }
        if (isProductFormat(format) || subtype == SemanticSubtype.ISBN_10 || gs1Result != null) {
            val resolvedSubtype = if (subtype == SemanticSubtype.NONE && gs1Result?.primaryGtin != null) {
                SemanticSubtype.GTIN_14
            } else {
                subtype
            }
            return BarcodeParseResult(
                payload = ProductPayload(
                    code = gs1Result?.primaryGtin ?: trimmed,
                    format = format,
                    semanticSubtype = resolvedSubtype,
                    gs1Fields = gs1Result?.fields.orEmpty()
                ),
                semanticSubtype = resolvedSubtype
            )
        }

        // 2. Wi-Fi (WIFI:T:WPA;S:ssid;P:pass;H:true;;)
        if (trimmed.startsWith("WIFI:", ignoreCase = true)) {
            parseWifi(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }

        // 3. vCard
        if (trimmed.contains("BEGIN:VCARD", ignoreCase = true)) {
            parseVCard(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }

        // 4. MeCard
        if (trimmed.startsWith("MECARD:", ignoreCase = true)) {
            parseMeCard(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }

        // 5. Calendar / VEVENT
        if (trimmed.contains("BEGIN:VEVENT", ignoreCase = true) ||
            trimmed.contains("BEGIN:VCALENDAR", ignoreCase = true)
        ) {
            parseCalendar(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }

        // 6. Payment (UPI, SEPA EPC BCD, Bitcoin/Ethereum URI)
        if (trimmed.startsWith("upi://pay", ignoreCase = true)) {
            parseUpi(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }
        if (trimmed.startsWith("BCD\n", ignoreCase = false) || trimmed.startsWith("BCD\r\n", ignoreCase = false)) {
            parseSepaEpc(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }
        if (trimmed.startsWith("bitcoin:", ignoreCase = true) || trimmed.startsWith("ethereum:", ignoreCase = true)) {
            parseCryptoPayment(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }

        // 7. Email (mailto: or MATMSG:)
        if (trimmed.startsWith("mailto:", ignoreCase = true)) {
            parseMailto(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }
        if (trimmed.startsWith("MATMSG:", ignoreCase = true)) {
            parseMatMsg(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }

        // 8. SMS (smsto:, sms:)
        if (trimmed.startsWith("smsto:", ignoreCase = true) ||
            trimmed.startsWith("sms:", ignoreCase = true)
        ) {
            parseSms(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }

        // 9. Phone (tel:)
        if (trimmed.startsWith("tel:", ignoreCase = true)) {
            val number = trimmed.substring(4).trim()
            if (number.isNotBlank()) {
                return BarcodeParseResult(PhonePayload(number), subtype)
            }
        }

        // 10. Geo (geo:lat,lng)
        if (trimmed.startsWith("geo:", ignoreCase = true)) {
            parseGeo(trimmed)?.let { return BarcodeParseResult(it, subtype) }
        }

        // 11. Market / App Store links
        if (trimmed.startsWith("market://", ignoreCase = true)) {
            val pkg = extractQueryParam(trimmed, "id")
            return BarcodeParseResult(
                AppLinkPayload(storeName = "Google Play", packageOrAppId = pkg, url = trimmed),
                subtype
            )
        }

        // 12. URLs (detect App Store, Social Profiles, and standard Websites)
        if (looksLikeUrl(trimmed)) {
            val urlPayload = parseUrl(trimmed)
            detectAppLink(urlPayload)?.let { return BarcodeParseResult(it, subtype) }
            detectSocialLink(urlPayload)?.let { return BarcodeParseResult(it, subtype) }
            return BarcodeParseResult(urlPayload, subtype)
        }

        // 13. Bare email address
        if (isBareEmail(trimmed)) {
            return BarcodeParseResult(EmailPayload(recipient = trimmed), subtype)
        }

        // 14. Bare phone number
        if (isBarePhoneNumber(trimmed)) {
            return BarcodeParseResult(PhonePayload(phoneNumber = trimmed), subtype)
        }

        // 15. Fallback plain text
        return BarcodeParseResult(TextPayload(rawValue), subtype)
    }

    fun detectSemanticSubtype(rawValue: String, format: BarcodeFormatType): SemanticSubtype {
        val digitsOnly = rawValue.trim()
        return when (format) {
            BarcodeFormatType.EAN_13 -> when {
                digitsOnly.startsWith("978") || digitsOnly.startsWith("979") -> SemanticSubtype.ISBN_13
                digitsOnly.startsWith("45") || digitsOnly.startsWith("49") -> SemanticSubtype.JAN
                digitsOnly.length == 13 && digitsOnly.all { it.isDigit() } -> SemanticSubtype.GTIN_13
                else -> SemanticSubtype.NONE
            }
            BarcodeFormatType.EAN_8 -> SemanticSubtype.GTIN_8
            BarcodeFormatType.UPC_A, BarcodeFormatType.UPC_E -> SemanticSubtype.GTIN_12
            BarcodeFormatType.ITF -> if (digitsOnly.length == 14 && digitsOnly.all { it.isDigit() }) {
                SemanticSubtype.GTIN_14
            } else {
                SemanticSubtype.NONE
            }
            else -> {
                val compact = digitsOnly.replace("-", "").uppercase(Locale.US)
                if (compact.length == 10 && compact.take(9).all { it.isDigit() } &&
                    (compact[9].isDigit() || compact[9] == 'X') && isValidIsbn10(compact)
                ) {
                    SemanticSubtype.ISBN_10
                } else {
                    SemanticSubtype.NONE
                }
            }
        }
    }

    private fun parseUpi(raw: String): PaymentPayload? {
        val pa = extractQueryParam(raw, "pa")
        val pn = extractQueryParam(raw, "pn")
        val am = extractQueryParam(raw, "am")
        val cu = extractQueryParam(raw, "cu").ifBlank { "INR" }
        val tn = extractQueryParam(raw, "tn")
        if (pa.isBlank() && pn.isBlank()) return null
        return PaymentPayload(
            schemeLabel = "UPI",
            payeeAddress = pa,
            payeeName = pn,
            amount = am,
            currency = cu,
            note = tn,
            rawUri = raw
        )
    }

    private fun parseSepaEpc(raw: String): PaymentPayload? {
        val lines = raw.lines()
        if (lines.size < 7) return null
        val name = lines.getOrNull(5)?.trim().orEmpty()
        val iban = lines.getOrNull(6)?.trim().orEmpty()
        val amountRaw = lines.getOrNull(7)?.trim().orEmpty()
        val amount = amountRaw.removePrefix("EUR").trim()
        val note = lines.getOrNull(10)?.trim().orEmpty().ifBlank { lines.getOrNull(9)?.trim().orEmpty() }
        if (iban.isBlank() && name.isBlank()) return null
        return PaymentPayload(
            schemeLabel = "SEPA Transfer",
            payeeAddress = iban,
            payeeName = name,
            amount = amount,
            currency = if (amountRaw.startsWith("EUR")) "EUR" else "",
            note = note,
            rawUri = raw
        )
    }

    private fun parseCryptoPayment(raw: String): PaymentPayload? {
        val scheme = raw.substringBefore(':').uppercase(Locale.US)
        val after = raw.substringAfter(':')
        val address = after.substringBefore('?').trim()
        if (address.isBlank()) return null
        val amount = extractQueryParam(raw, "amount")
        val label = extractQueryParam(raw, "label")
        val message = extractQueryParam(raw, "message")
        return PaymentPayload(
            schemeLabel = scheme,
            payeeAddress = address,
            payeeName = label,
            amount = amount,
            currency = if (scheme == "BITCOIN") "BTC" else "ETH",
            note = message,
            rawUri = raw
        )
    }

    private fun detectAppLink(url: UrlPayload): AppLinkPayload? {
        val host = url.domain.lowercase(Locale.US)
        val uri = runCatching { URI(url.url) }.getOrNull() ?: return null
        val path = uri.path.orEmpty()
        return when {
            host == "play.google.com" && path.contains("/store/apps/details") -> {
                val pkg = extractQueryParam(url.url, "id")
                AppLinkPayload("Google Play", pkg, url.url)
            }
            host == "apps.apple.com" -> {
                val appId = path.substringAfterLast('/').ifBlank { path }
                AppLinkPayload("App Store", appId, url.url)
            }
            else -> null
        }
    }

    private fun detectSocialLink(url: UrlPayload): SocialPayload? {
        val host = url.domain.lowercase(Locale.US)
        val uri = runCatching { URI(url.url) }.getOrNull() ?: return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null
        val first = segments.first()
        return when (host) {
            "instagram.com" -> SocialPayload("Instagram", "@${first.removePrefix("@")}", url.url)
            "x.com", "twitter.com" -> SocialPayload("X / Twitter", "@${first.removePrefix("@")}", url.url)
            "github.com" -> SocialPayload("GitHub", first, url.url)
            "linkedin.com" -> {
                val handle = segments.drop(1).firstOrNull() ?: first
                SocialPayload("LinkedIn", handle, url.url)
            }
            "youtube.com" -> SocialPayload("YouTube", first, url.url)
            "tiktok.com" -> SocialPayload("TikTok", "@${first.removePrefix("@")}", url.url)
            "t.me", "telegram.me" -> SocialPayload("Telegram", "@${first.removePrefix("@")}", url.url)
            else -> null
        }
    }

    private fun extractQueryParam(rawUrl: String, key: String): String {
        val query = rawUrl.substringAfter('?', "")
        if (query.isBlank()) return ""
        for (pair in query.split('&')) {
            val kv = pair.split('=', limit = 2)
            if (kv.size == 2 && kv[0].equals(key, ignoreCase = true)) {
                return decodeUrlComponent(kv[1])
            }
        }
        return ""
    }

    private fun isValidIsbn10(isbn: String): Boolean {
        if (isbn.length != 10) return false
        var sum = 0
        for (i in 0 until 9) {
            sum += (10 - i) * (isbn[i] - '0')
        }
        val last = if (isbn[9] == 'X') 10 else (isbn[9] - '0')
        sum += last
        return sum % 11 == 0
    }

    private fun isProductFormat(format: BarcodeFormatType): Boolean =
        format in setOf(
            BarcodeFormatType.EAN_8,
            BarcodeFormatType.EAN_13,
            BarcodeFormatType.UPC_A,
            BarcodeFormatType.UPC_E,
            BarcodeFormatType.GS1_DATABAR
        )

    private fun parseWifi(raw: String): WifiPayload? {
        val body = raw.substring(5)
        val tokens = splitEscaped(body, ';')
        var ssid = ""
        var password = ""
        var encryption = WifiEncryption.OPEN
        var hidden = false

        for (token in tokens) {
            if (token.isBlank()) continue
            val idx = token.indexOf(':')
            if (idx <= 0) continue
            val key = token.substring(0, idx).uppercase(Locale.US)
            val value = unescapeQrField(token.substring(idx + 1))
            when (key) {
                "S" -> ssid = value
                "P" -> password = value
                "T" -> encryption = when (value.uppercase(Locale.US)) {
                    "WPA", "WPA2", "WPA3", "WPA2-EAP" -> WifiEncryption.WPA
                    "WEP" -> WifiEncryption.WEP
                    else -> WifiEncryption.OPEN
                }
                "H" -> hidden = value.equals("true", ignoreCase = true) || value == "1"
            }
        }
        if (ssid.isBlank() && password.isBlank()) return null
        if (password.isNotEmpty() && encryption == WifiEncryption.OPEN) {
            encryption = WifiEncryption.WPA
        }
        return WifiPayload(
            ssid = ssid,
            password = password,
            encryptionType = encryption,
            isHidden = hidden
        )
    }

    private fun parseVCard(raw: String): ContactPayload? {
        val unfolded = raw.replace("\r\n ", "").replace("\r\n\t", "")
            .replace("\n ", "").replace("\n\t", "")
        val lines = unfolded.lines()
        var fullName = ""
        var structuredName = ""
        var org = ""
        var title = ""
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        var address = ""
        var website = ""
        var note = ""

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.equals("BEGIN:VCARD", true) || trimmed.equals("END:VCARD", true)) continue
            val colonIdx = trimmed.indexOf(':')
            if (colonIdx <= 0) continue
            val propPart = trimmed.substring(0, colonIdx).uppercase(Locale.US)
            val propName = propPart.substringBefore(';')
            val value = trimmed.substring(colonIdx + 1).trim()
                .replace("\\n", "\n")
                .replace("\\,", ",")
                .replace("\\;", ";")

            when (propName) {
                "FN" -> fullName = value
                "N" -> {
                    val parts = value.split(';').filter { it.isNotBlank() }
                    structuredName = when {
                        parts.size >= 2 -> "${parts[1]} ${parts[0]}".trim()
                        else -> parts.joinToString(" ")
                    }
                }
                "ORG" -> org = value.replace(';', ' ').trim()
                "TITLE" -> title = value
                "TEL" -> if (value.isNotBlank()) phones += value
                "EMAIL" -> if (value.isNotBlank()) emails += value
                "ADR" -> address = value.split(';').filter { it.isNotBlank() }.joinToString(", ")
                "URL" -> website = value
                "NOTE" -> note = value
            }
        }
        val resolvedName = fullName.ifBlank { structuredName }
        if (resolvedName.isBlank() && phones.isEmpty() && emails.isEmpty() && org.isBlank()) return null
        return ContactPayload(
            fullName = resolvedName,
            organization = org,
            jobTitle = title,
            phones = phones.distinct(),
            emails = emails.distinct(),
            address = address,
            website = website,
            note = note,
            sourceFormat = "vCard"
        )
    }

    private fun parseMeCard(raw: String): ContactPayload? {
        val body = raw.substring(7)
        val tokens = splitEscaped(body, ';')
        var name = ""
        var org = ""
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        var address = ""
        var website = ""
        var note = ""

        for (token in tokens) {
            if (token.isBlank()) continue
            val idx = token.indexOf(':')
            if (idx <= 0) continue
            val key = token.substring(0, idx).uppercase(Locale.US)
            val value = unescapeQrField(token.substring(idx + 1))
            when (key) {
                "N" -> {
                    val parts = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    name = if (parts.size >= 2) "${parts[1]} ${parts[0]}" else value
                }
                "ORG" -> org = value
                "TEL" -> if (value.isNotBlank()) phones += value
                "EMAIL" -> if (value.isNotBlank()) emails += value
                "ADR" -> address = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
                "URL" -> website = value
                "NOTE" -> note = value
            }
        }
        if (name.isBlank() && phones.isEmpty() && emails.isEmpty()) return null
        return ContactPayload(
            fullName = name,
            organization = org,
            phones = phones.distinct(),
            emails = emails.distinct(),
            address = address,
            website = website,
            note = note,
            sourceFormat = "MeCard"
        )
    }

    private fun parseCalendar(raw: String): CalendarPayload? {
        val unfolded = raw.replace("\r\n ", "").replace("\n ", "")
        var summary = ""
        var dtStart = ""
        var dtEnd = ""
        var location = ""
        var description = ""

        for (line in unfolded.lines()) {
            val trimmed = line.trim()
            val idx = trimmed.indexOf(':')
            if (idx <= 0) continue
            val key = trimmed.substring(0, idx).substringBefore(';').uppercase(Locale.US)
            val value = trimmed.substring(idx + 1).trim()
                .replace("\\n", "\n")
                .replace("\\,", ",")
                .replace("\\;", ";")
            when (key) {
                "SUMMARY" -> summary = value
                "DTSTART" -> dtStart = value
                "DTEND" -> dtEnd = value
                "LOCATION" -> location = value
                "DESCRIPTION" -> description = value
            }
        }
        if (summary.isBlank() && dtStart.isBlank()) return null
        return CalendarPayload(
            summary = summary.ifBlank { "Event" },
            startRaw = dtStart,
            endRaw = dtEnd,
            startMillis = parseICalDate(dtStart),
            endMillis = parseICalDate(dtEnd),
            location = location,
            description = description
        )
    }

    private fun parseICalDate(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "yyyyMMdd'T'HHmmss'Z'" to true,
            "yyyyMMdd'T'HHmmss" to false,
            "yyyyMMdd" to false,
            "yyyy-MM-dd'T'HH:mm:ss'Z'" to true,
            "yyyy-MM-dd" to false
        )
        for ((pattern, utc) in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    if (utc) timeZone = TimeZone.getTimeZone("UTC")
                }
                return sdf.parse(raw.trim())?.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun parseMailto(raw: String): EmailPayload? {
        val afterScheme = raw.substring(7)
        val parts = afterScheme.split('?', limit = 2)
        val recipient = decodeUrlComponent(parts[0])
        var subject = ""
        var body = ""
        if (parts.size > 1) {
            for (param in parts[1].split('&')) {
                val kv = param.split('=', limit = 2)
                if (kv.size == 2) {
                    when (kv[0].lowercase(Locale.US)) {
                        "subject" -> subject = decodeUrlComponent(kv[1])
                        "body" -> body = decodeUrlComponent(kv[1])
                    }
                }
            }
        }
        if (recipient.isBlank() && subject.isBlank() && body.isBlank()) return null
        return EmailPayload(recipient = recipient, subject = subject, body = body)
    }

    private fun parseMatMsg(raw: String): EmailPayload? {
        val bodyStr = raw.substring(7)
        val tokens = splitEscaped(bodyStr, ';')
        var to = ""
        var sub = ""
        var body = ""
        for (token in tokens) {
            val idx = token.indexOf(':')
            if (idx <= 0) continue
            val key = token.substring(0, idx).uppercase(Locale.US)
            val value = unescapeQrField(token.substring(idx + 1))
            when (key) {
                "TO" -> to = value
                "SUB" -> sub = value
                "BODY" -> body = value
            }
        }
        if (to.isBlank() && sub.isBlank() && body.isBlank()) return null
        return EmailPayload(recipient = to, subject = sub, body = body)
    }

    private fun parseSms(raw: String): SmsPayload? {
        val afterScheme = raw.substringAfter(':')
        val queryParts = afterScheme.split('?', limit = 2)
        val mainPart = queryParts[0]
        val colonParts = mainPart.split(':', limit = 2)
        val phone = colonParts[0].trim()
        var message = if (colonParts.size > 1) colonParts[1] else ""
        if (message.isBlank() && queryParts.size > 1) {
            for (param in queryParts[1].split('&')) {
                val kv = param.split('=', limit = 2)
                if (kv.size == 2 && kv[0].equals("body", ignoreCase = true)) {
                    message = decodeUrlComponent(kv[1])
                }
            }
        }
        if (phone.isBlank() && message.isBlank()) return null
        return SmsPayload(phoneNumber = phone, message = message)
    }

    private fun parseGeo(raw: String): GeoPayload? {
        val afterScheme = raw.substring(4)
        val parts = afterScheme.split('?', limit = 2)
        val coords = parts[0].split(',')
        if (coords.size < 2) return null
        val lat = coords[0].trim().toDoubleOrNull() ?: return null
        val lng = coords[1].trim().toDoubleOrNull() ?: return null
        var label = ""
        if (parts.size > 1) {
            for (param in parts[1].split('&')) {
                val kv = param.split('=', limit = 2)
                if (kv.size == 2 && kv[0].equals("q", ignoreCase = true)) {
                    label = decodeUrlComponent(kv[1])
                }
            }
        }
        return GeoPayload(latitude = lat, longitude = lng, queryLabel = label)
    }

    private fun parseUrl(raw: String): UrlPayload {
        val normalized = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) {
            raw
        } else if (raw.contains("://")) {
            raw
        } else {
            "https://$raw"
        }
        val uri = runCatching { URI(normalized) }.getOrNull()
        val domain = uri?.host.orEmpty().removePrefix("www.")
        val scheme = uri?.scheme?.lowercase(Locale.US) ?: "https"
        return UrlPayload(url = normalized, domain = domain, scheme = scheme)
    }

    private fun looksLikeUrl(text: String): Boolean {
        if (text.contains('\n') || text.contains(' ')) return false
        val lower = text.lowercase(Locale.US)
        if (lower.startsWith("http://") || lower.startsWith("https://")) return true
        if (lower.startsWith("www.") && lower.length > 6 && lower.contains('.')) return true
        val domainRegex = Regex("""^[a-z0-9.-]+\.[a-z]{2,}(/.*|\?.*)?$""", RegexOption.IGNORE_CASE)
        return domainRegex.matches(text) && !text.contains('@')
    }

    private fun isBareEmail(text: String): Boolean {
        val emailRegex = Regex("""^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")
        return emailRegex.matches(text)
    }

    private fun isBarePhoneNumber(text: String): Boolean {
        if (text.length !in 7..20) return false
        val phoneRegex = Regex("""^\+?[0-9][0-9\s().-]{5,18}[0-9]$""")
        return phoneRegex.matches(text)
    }

    private fun splitEscaped(input: String, delimiter: Char): List<String> {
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
                result += current.toString()
                current.clear()
            } else {
                current.append(ch)
            }
        }
        if (current.isNotEmpty()) result += current.toString()
        return result
    }

    private fun unescapeQrField(value: String): String =
        value.replace("\\;", ";")
            .replace("\\:", ":")
            .replace("\\,", ",")
            .replace("\\\\", "\\")

    private fun decodeUrlComponent(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
}
