package com.qrlens.dip.barcode

import com.google.mlkit.vision.barcode.common.Barcode as MlKitBarcode
import com.google.zxing.BarcodeFormat

enum class BarcodeFormatType(
    val displayName: String,
    val is2D: Boolean,
    val zxingFormat: BarcodeFormat?,
    val mlKitFormat: Int?
) {
    QR_CODE("QR Code", is2D = true, zxingFormat = BarcodeFormat.QR_CODE, mlKitFormat = MlKitBarcode.FORMAT_QR_CODE),
    DATA_MATRIX("Data Matrix", is2D = true, zxingFormat = BarcodeFormat.DATA_MATRIX, mlKitFormat = MlKitBarcode.FORMAT_DATA_MATRIX),
    AZTEC("Aztec", is2D = true, zxingFormat = BarcodeFormat.AZTEC, mlKitFormat = MlKitBarcode.FORMAT_AZTEC),
    PDF_417("PDF417", is2D = true, zxingFormat = BarcodeFormat.PDF_417, mlKitFormat = MlKitBarcode.FORMAT_PDF417),
    MAXICODE("MaxiCode", is2D = true, zxingFormat = BarcodeFormat.MAXICODE, mlKitFormat = null),
    EAN_8("EAN-8", is2D = false, zxingFormat = BarcodeFormat.EAN_8, mlKitFormat = MlKitBarcode.FORMAT_EAN_8),
    EAN_13("EAN-13", is2D = false, zxingFormat = BarcodeFormat.EAN_13, mlKitFormat = MlKitBarcode.FORMAT_EAN_13),
    UPC_A("UPC-A", is2D = false, zxingFormat = BarcodeFormat.UPC_A, mlKitFormat = MlKitBarcode.FORMAT_UPC_A),
    UPC_E("UPC-E", is2D = false, zxingFormat = BarcodeFormat.UPC_E, mlKitFormat = MlKitBarcode.FORMAT_UPC_E),
    CODE_39("Code 39", is2D = false, zxingFormat = BarcodeFormat.CODE_39, mlKitFormat = MlKitBarcode.FORMAT_CODE_39),
    CODE_93("Code 93", is2D = false, zxingFormat = BarcodeFormat.CODE_93, mlKitFormat = MlKitBarcode.FORMAT_CODE_93),
    CODE_128("Code 128", is2D = false, zxingFormat = BarcodeFormat.CODE_128, mlKitFormat = MlKitBarcode.FORMAT_CODE_128),
    CODABAR("Codabar", is2D = false, zxingFormat = BarcodeFormat.CODABAR, mlKitFormat = MlKitBarcode.FORMAT_CODABAR),
    ITF("ITF", is2D = false, zxingFormat = BarcodeFormat.ITF, mlKitFormat = MlKitBarcode.FORMAT_ITF),
    GS1_DATABAR("GS1 DataBar", is2D = false, zxingFormat = BarcodeFormat.RSS_14, mlKitFormat = null),
    UNKNOWN("Barcode", is2D = false, zxingFormat = null, mlKitFormat = null);

    companion object {
        val selectableFormats: List<BarcodeFormatType> = entries.filter { it != UNKNOWN }

        val generatable1DFormats: List<BarcodeFormatType> = listOf(
            CODE_128,
            EAN_13,
            EAN_8,
            UPC_A,
            UPC_E,
            CODE_39,
            ITF
        )

        fun fromZxingFormat(format: BarcodeFormat): BarcodeFormatType = when (format) {
            BarcodeFormat.RSS_14, BarcodeFormat.RSS_EXPANDED -> GS1_DATABAR
            else -> entries.firstOrNull { it.zxingFormat == format } ?: UNKNOWN
        }

        fun fromMlKitFormat(format: Int): BarcodeFormatType =
            entries.firstOrNull { it.mlKitFormat == format } ?: UNKNOWN

        fun toZxingFormats(enabled: Set<BarcodeFormatType>): List<BarcodeFormat> {
            val normalized = enabled.ifEmpty { selectableFormats.toSet() }
            val formats = normalized.mapNotNull { it.zxingFormat }.toMutableList()
            if (GS1_DATABAR in normalized) {
                formats.add(BarcodeFormat.RSS_EXPANDED)
            }
            return formats.distinct()
        }

        fun toMlKitFormats(enabled: Set<BarcodeFormatType>): IntArray {
            val normalized = enabled.ifEmpty { selectableFormats.toSet() }
            return normalized.mapNotNull { it.mlKitFormat }.distinct().toIntArray()
        }

        fun fromNameOrDefault(name: String): BarcodeFormatType =
            entries.firstOrNull { it.name == name } ?: UNKNOWN
    }
}

enum class SemanticSubtype(val badgeLabel: String) {
    NONE(""),
    ISBN_10("ISBN-10"),
    ISBN_13("ISBN-13"),
    JAN("JAN"),
    GTIN_8("GTIN-8"),
    GTIN_12("GTIN-12"),
    GTIN_13("GTIN-13"),
    GTIN_14("GTIN-14");
}
