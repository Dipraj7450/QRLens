package com.qrlens.dip.result

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

data class NormalizedUrlResult(
    val rawUrl: String,
    val cleanUrl: String,
    val scheme: String,
    val host: String,
    val port: Int?,
    val path: String,
    val queryParams: List<Pair<String, String>>,
    val isHttps: Boolean,
    val strippedParamCount: Int
)

object UrlNormalizer {

    private val TRACKING_PARAMS = setOf(
        "fbclid", "gclid", "dclid", "yclid", "msclkid", "twclid",
        "mc_cid", "mc_eid", "igshid", "igsh", "_hsenc", "_hsmi",
        "hsctatracking", "ref", "ref_src", "ref_url", "si", "spm",
        "mkt_tok", "oly_enc_id", "oly_anon_id", "vero_id", "wickedid",
        "_openstat", "sc_channel", "sc_campaign", "sc_content", "sc_medium",
        "sc_outcome", "sc_geo", "sc_country"
    )

    fun isTrackingParam(name: String): Boolean {
        val lower = name.trim().lowercase(Locale.US)
        return lower.startsWith("utm_") || lower in TRACKING_PARAMS
    }

    fun normalize(rawUrl: String): NormalizedUrlResult {
        val trimmed = rawUrl.trim()
        val withScheme = if (trimmed.contains("://")) trimmed else "https://$trimmed"
        val parsed = runCatching { URI(withScheme) }.getOrNull()
        if (parsed == null || parsed.host.isNullOrBlank()) {
            val isHttps = trimmed.startsWith("https://", ignoreCase = true)
            return NormalizedUrlResult(
                rawUrl = trimmed,
                cleanUrl = trimmed,
                scheme = if (isHttps) "https" else "http",
                host = trimmed.substringAfter("://").substringBefore("/").substringBefore("?"),
                port = null,
                path = "",
                queryParams = emptyList(),
                isHttps = isHttps,
                strippedParamCount = 0
            )
        }

        val scheme = (parsed.scheme ?: "https").lowercase(Locale.US)
        val host = parsed.host.orEmpty()
        val port = parsed.port.takeIf { it > 0 }
        val path = parsed.rawPath.orEmpty().ifBlank { "/" }
        val rawQuery = parsed.rawQuery.orEmpty()

        val keptPairs = mutableListOf<Pair<String, String>>()
        val keptEncodedTokens = mutableListOf<String>()
        var strippedCount = 0

        if (rawQuery.isNotEmpty()) {
            rawQuery.split('&').forEach { token ->
                if (token.isBlank()) return@forEach
                val eqIdx = token.indexOf('=')
                val rawKey = if (eqIdx >= 0) token.substring(0, eqIdx) else token
                val rawVal = if (eqIdx >= 0) token.substring(eqIdx + 1) else ""
                val decodedKey = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
                val decodedVal = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
                if (isTrackingParam(decodedKey)) {
                    strippedCount++
                } else {
                    keptPairs.add(decodedKey to decodedVal)
                    keptEncodedTokens.add(
                        if (eqIdx >= 0) "$rawKey=$rawVal" else rawKey
                    )
                }
            }
        }

        val cleanQuery = keptEncodedTokens.joinToString("&").takeIf { it.isNotEmpty() }
        val cleanUrl = if (strippedCount == 0) {
            trimmed
        } else {
            buildString {
                append(scheme).append("://")
                if (!parsed.rawUserInfo.isNullOrEmpty()) {
                    append(parsed.rawUserInfo).append('@')
                }
                append(host)
                if (port != null) {
                    append(':').append(port)
                }
                if (parsed.rawPath.orEmpty().isNotEmpty()) {
                    append(parsed.rawPath)
                }
                if (cleanQuery != null) {
                    append('?').append(cleanQuery)
                }
                if (!parsed.rawFragment.isNullOrEmpty()) {
                    append('#').append(parsed.rawFragment)
                }
            }
        }

        return NormalizedUrlResult(
            rawUrl = trimmed,
            cleanUrl = cleanUrl,
            scheme = scheme,
            host = host,
            port = port,
            path = path,
            queryParams = keptPairs,
            isHttps = scheme == "https",
            strippedParamCount = strippedCount
        )
    }

    fun encodeParam(value: String): String =
        runCatching { URLEncoder.encode(value, "UTF-8") }.getOrDefault(value)
}
