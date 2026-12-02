package com.qrlens.dip.security

import java.net.URI
import java.util.Locale

enum class UrlRiskLevel {
    STANDARD_CHECK_REQUIRED,
    CAUTION,
    HIGH_RISK
}

data class UrlSecurityReport(
    val normalizedUrl: String,
    val host: String,
    val scheme: String,
    val riskLevel: UrlRiskLevel,
    val warnings: List<String>
)

object UrlSecurityAnalyzer {

    private val urlShorteners = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd",
        "buff.ly", "rebrand.ly", "rb.gy", "shorturl.at", "cutt.ly", "tiny.cc"
    )

    private val protectedBrandDomains = mapOf(
        "paypal" to setOf("paypal.com"),
        "google" to setOf("google.com", "accounts.google.com", "play.google.com", "youtube.com"),
        "apple" to setOf("apple.com", "icloud.com", "apps.apple.com"),
        "microsoft" to setOf("microsoft.com", "live.com", "outlook.com", "office.com"),
        "amazon" to setOf("amazon.com", "amazon.in", "amazon.co.uk", "amazon.de"),
        "instagram" to setOf("instagram.com"),
        "whatsapp" to setOf("whatsapp.com", "wa.me")
    )

    private val ipv4Regex = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")

    fun analyze(rawUrl: String): UrlSecurityReport {
        val warnings = mutableListOf<String>()
        val parsed = runCatching { URI(rawUrl.trim()) }.getOrNull()
        val scheme = parsed?.scheme?.lowercase(Locale.US).orEmpty()
        val host = parsed?.host?.lowercase(Locale.US).orEmpty()
        val authority = parsed?.rawAuthority.orEmpty()
        val port = parsed?.port ?: -1

        var highRisk = false

        // 1. Dangerous / non-web schemes
        if (scheme.isNotEmpty() && scheme !in setOf("http", "https")) {
            warnings += "Uses unusual scheme '$scheme:' instead of standard web HTTPS."
            highRisk = true
        }

        // 2. Unencrypted HTTP (never claim HTTPS == guaranteed safe)
        if (scheme == "http") {
            warnings += "Unencrypted HTTP connection — traffic can be intercepted on public networks."
        }

        // 3. Embedded credentials / '@' userinfo deception
        if (authority.contains('@') || rawUrl.contains("@")) {
            warnings += "Contains '@' userinfo in URL authority, a common technique to disguise the real destination."
            highRisk = true
        }

        // 4. Raw IP address host
        if (host.isNotBlank() && (ipv4Regex.matches(host) || host.contains(':'))) {
            warnings += "Points directly to an IP address ($host) rather than a registered domain name."
            highRisk = true
        }

        // 5. Punycode / IDN homograph indicator
        if (host.split('.').any { it.startsWith("xn--") }) {
            warnings += "Domain uses Punycode (xn--), which can mimic familiar brand names with lookalike characters."
            highRisk = true
        }

        // 6. Lookalike brand / deceptive subdomain check
        val cleanHost = host.removePrefix("www.")
        for ((brand, officialRoots) in protectedBrandDomains) {
            if (cleanHost.contains(brand)) {
                val isOfficial = officialRoots.any { root ->
                    cleanHost == root || cleanHost.endsWith(".$root")
                }
                if (!isOfficial) {
                    warnings += "Mentions '$brand' outside its official domain ($cleanHost); verify carefully for phishing."
                    highRisk = true
                    break
                }
            }
        }

        // 7. URL shortener hides final destination
        if (cleanHost in urlShorteners) {
            warnings += "Uses a URL shortener ($cleanHost); the true destination domain is hidden until opened."
        }

        // 8. Non-standard port
        if (port != -1 && port != 80 && port != 443) {
            warnings += "Connects to non-standard port $port."
        }

        // 9. Excessive subdomain depth (phishing pattern)
        if (host.count { it == '.' } >= 4) {
            warnings += "Has unusually deep subdomains ($host); verify the root domain carefully."
        }

        // 10. Executable / direct APK download links
        val pathLower = parsed?.path?.lowercase(Locale.US).orEmpty()
        if (pathLower.endsWith(".apk") || pathLower.endsWith(".exe") || pathLower.endsWith(".zip")) {
            warnings += "Points directly to a downloadable file (${pathLower.substringAfterLast('/')})."
        }

        // 11. Missing host
        if (host.isBlank()) {
            warnings += "Destination domain could not be verified."
            highRisk = true
        }

        val riskLevel = when {
            highRisk -> UrlRiskLevel.HIGH_RISK
            warnings.isNotEmpty() -> UrlRiskLevel.CAUTION
            else -> UrlRiskLevel.STANDARD_CHECK_REQUIRED
        }

        return UrlSecurityReport(
            normalizedUrl = rawUrl,
            host = host.ifBlank { "Unknown host" },
            scheme = scheme.ifBlank { "unknown" },
            riskLevel = riskLevel,
            warnings = warnings
        )
    }
}
