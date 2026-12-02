package com.qrlens.dip.search

import java.net.URI
import java.net.URLEncoder

sealed interface TemplateValidationResult {
    data object Valid : TemplateValidationResult
    data class Invalid(val message: String) : TemplateValidationResult
}

object SearchUrlBuilder {

    const val PLACEHOLDER = "{barcode}"
    const val ALT_PLACEHOLDER = "%s"

    fun validateTemplate(template: String): TemplateValidationResult {
        val trimmed = template.trim()
        if (trimmed.isEmpty()) {
            return TemplateValidationResult.Invalid("URL template cannot be empty.")
        }
        if (!trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.startsWith("http://", ignoreCase = true)
        ) {
            return TemplateValidationResult.Invalid("Template must start with https:// or http://.")
        }
        if (!trimmed.contains(PLACEHOLDER) && !trimmed.contains(ALT_PLACEHOLDER)) {
            return TemplateValidationResult.Invalid("Template must include {barcode} (or %s) where the code is inserted.")
        }
        val testUrl = trimmed.replace(PLACEHOLDER, "1234567890123").replace(ALT_PLACEHOLDER, "1234567890123")
        val uri = runCatching { URI(testUrl) }.getOrNull()
        if (uri == null || uri.host.isNullOrBlank()) {
            return TemplateValidationResult.Invalid("Please enter a valid web domain URL.")
        }
        return TemplateValidationResult.Valid
    }

    fun buildSearchUrl(template: String, barcodeValue: String): String {
        val encoded = URLEncoder.encode(barcodeValue.trim(), "UTF-8")
        return when {
            template.contains(PLACEHOLDER) -> template.replace(PLACEHOLDER, encoded)
            template.contains(ALT_PLACEHOLDER) -> template.replace(ALT_PLACEHOLDER, encoded)
            else -> "$template$encoded"
        }
    }
}
