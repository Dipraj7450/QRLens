package com.qrlens.dip.history

import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.barcode.SemanticSubtype

data class BatchSessionEntity(
    val id: Long = 0L,
    val name: String,
    val createdMillis: Long = System.currentTimeMillis(),
    val notes: String = ""
)

data class ScanRecordEntity(
    val id: Long = 0L,
    val rawValue: String,
    val displayTitle: String,
    val barcodeFormat: String,
    val semanticSubtype: String = SemanticSubtype.NONE.name,
    val contentType: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val note: String = "",
    val isInventoryItem: Boolean = false,
    val inventoryQuantity: Int = 1,
    val inventorySku: String = "",
    val inventoryCategory: String = "",
    val productDescription: String = "",
    val sessionId: Long = 0L,
    val sessionName: String = "",
    val scanAngleDeg: Int = 0,
    val confidenceScore: Float = 1.0f,
    val scanLatencyMs: Long = 0L
) {
    fun formatEnum(): BarcodeFormatType = BarcodeFormatType.fromNameOrDefault(barcodeFormat)
    fun contentTypeEnum(): ContentType = ContentType.fromNameOrDefault(contentType)
    fun subtypeEnum(): SemanticSubtype =
        SemanticSubtype.entries.firstOrNull { it.name == semanticSubtype } ?: SemanticSubtype.NONE

    fun isSensitiveType(): Boolean = contentTypeEnum() in SENSITIVE_TYPES

    companion object {
        val SENSITIVE_TYPES = setOf(
            ContentType.WIFI,
            ContentType.PAYMENT,
            ContentType.CONTACT,
            ContentType.PHONE,
            ContentType.EMAIL
        )

        fun maskRawValue(rawValue: String, type: ContentType): String {
            return when (type) {
                ContentType.WIFI -> rawValue.replace(Regex("P:([^;]+)"), "P:••••••••")
                ContentType.PAYMENT -> if (rawValue.length <= 10) "••••••••" else rawValue.take(6) + "••••••" + rawValue.takeLast(4)
                ContentType.PHONE -> if (rawValue.length <= 4) "••••" else "••••" + rawValue.takeLast(4)
                ContentType.EMAIL -> {
                    val at = rawValue.indexOf('@')
                    if (at <= 1) "••••@•••" else rawValue.take(1) + "••••" + rawValue.substring(at)
                }
                ContentType.CONTACT -> "Protected vCard contact (${rawValue.length} chars)"
                else -> rawValue
            }
        }
    }
}
