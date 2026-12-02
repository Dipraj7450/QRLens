package com.qrlens.dip

import android.graphics.Color
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.WifiEncryption
import com.qrlens.dip.export.CsvExporter
import com.qrlens.dip.generator.QrPayloadBuilder
import com.qrlens.dip.generator.QrRenderStyle
import com.qrlens.dip.generator.QrSvgExporter
import com.qrlens.dip.history.ScanRecordEntity
import com.qrlens.dip.search.SearchUrlBuilder
import com.qrlens.dip.search.TemplateValidationResult
import com.qrlens.dip.security.UrlRiskLevel
import com.qrlens.dip.security.UrlSecurityAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAndExportTest {

    @Test
    fun `flags suspicious urls and never declares https guaranteed safe`() {
        val ipReport = UrlSecurityAnalyzer.analyze("http://192.168.1.50/login")
        assertEquals(UrlRiskLevel.HIGH_RISK, ipReport.riskLevel)
        assertTrue(ipReport.warnings.size >= 2)

        val atTrap = UrlSecurityAnalyzer.analyze("https://paypal.com@evil.example/auth")
        assertEquals(UrlRiskLevel.HIGH_RISK, atTrap.riskLevel)

        val punycode = UrlSecurityAnalyzer.analyze("https://xn--pple-43d.com")
        assertEquals(UrlRiskLevel.HIGH_RISK, punycode.riskLevel)

        val apkLink = UrlSecurityAnalyzer.analyze("https://files.example.org/app.apk")
        assertEquals(UrlRiskLevel.CAUTION, apkLink.riskLevel)
        assertTrue(apkLink.warnings.any { it.contains(".apk") })

        val shortener = UrlSecurityAnalyzer.analyze("https://bit.ly/3xYzAbC")
        assertEquals(UrlRiskLevel.CAUTION, shortener.riskLevel)

        val normalHttps = UrlSecurityAnalyzer.analyze("https://example.org/product")
        assertEquals(UrlRiskLevel.STANDARD_CHECK_REQUIRED, normalHttps.riskLevel)
    }

    @Test
    fun `validates and encodes custom search templates`() {
        assertTrue(SearchUrlBuilder.validateTemplate("https://shop.example.com/search?q={barcode}") is TemplateValidationResult.Valid)
        assertTrue(SearchUrlBuilder.validateTemplate("ftp://bad.example/{barcode}") is TemplateValidationResult.Invalid)
        assertTrue(SearchUrlBuilder.validateTemplate("https://missing-placeholder.com") is TemplateValidationResult.Invalid)

        val built = SearchUrlBuilder.buildSearchUrl("https://example.com/s?k={barcode}", "ABC 123+45")
        assertEquals("https://example.com/s?k=ABC+123%2B45", built)
    }

    @Test
    fun `csv exporter escapes commas quotes newlines and emits optional bom`() {
        val record = ScanRecordEntity(
            id = 42L,
            rawValue = "Line 1, \"Quoted\"\nLine 2",
            displayTitle = "Sample",
            barcodeFormat = "QR_CODE",
            contentType = "TEXT",
            timestampMillis = 1700000000000L,
            isFavorite = true,
            note = "Aisle 4, Shelf \"B\"",
            isInventoryItem = true,
            inventoryQuantity = 12,
            inventorySku = "SKU-009",
            inventoryCategory = "Hardware",
            productDescription = "Stainless bolts"
        )
        val csv = CsvExporter.generateCsvString(
            records = listOf(record),
            includeInventoryColumns = true,
            includeUtf8Bom = false
        )
        assertTrue(csv.startsWith("ID,Barcode Format,Content Type,Scanned Content,Date,Time,Annotation,Favorite Status"))
        assertTrue(csv.contains("\"Line 1, \"\"Quoted\"\"\nLine 2\""))
        assertTrue(csv.contains("\"Aisle 4, Shelf \"\"B\"\"\""))
        assertTrue(csv.contains("Favorite,Yes,12,SKU-009,Hardware,Stainless bolts"))

        val withBom = CsvExporter.generateCsvString(
            records = listOf(record),
            includeInventoryColumns = false,
            includeUtf8Bom = true
        )
        assertTrue(withBom.startsWith("\uFEFFID,Barcode Format,Content Type"))
        assertFalse(withBom.contains("SKU-009"))
    }

    @Test
    fun `qr payload builder formats all payload types and normalizes 1d checksums`() {
        val wifi = QrPayloadBuilder.buildWifi("Cafe;WiFi", "secret123", WifiEncryption.WPA, hidden = true)
        assertEquals("WIFI:T:WPA;S:Cafe\\;WiFi;P:secret123;H:true;;", wifi)
        assertFalse(wifi.contains("\n"))

        val vcard = QrPayloadBuilder.buildVCard("Jane Doe", "Acme", "+1234", "jane@acme.com", "", "", "")
        assertTrue(vcard.contains("BEGIN:VCARD"))
        assertTrue(vcard.contains("FN:Jane Doe"))
        assertTrue(vcard.contains("END:VCARD"))

        assertEquals("https://github.com/qrlens", QrPayloadBuilder.buildSocial("GitHub", "@qrlens"))
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.qrlens.dip",
            QrPayloadBuilder.buildAppLink("Google Play", "com.qrlens.dip")
        )

        val upi = QrPayloadBuilder.buildPayment("UPI", "shop@upi", "Shop", "99", "Order")
        assertTrue(upi.startsWith("upi://pay?pa=shop"))
        assertTrue(upi.contains("cu=INR"))

        val product = QrPayloadBuilder.buildProduct("9780134685991", "Book", "B1")
        assertEquals("PRODUCT:GTIN=9780134685991;NAME=Book;BATCH=B1;", product)

        // 12-digit EAN-13 auto check digit normalization -> 13 digits
        val (ean13, eanErr) = QrPayloadBuilder.validateAndNormalize1D(BarcodeFormatType.EAN_13, "978013468599")
        assertNull(eanErr)
        assertEquals("9780134685991", ean13)

        // 11-digit UPC-A auto check digit normalization -> 12 digits
        val (upcA, upcErr) = QrPayloadBuilder.validateAndNormalize1D(BarcodeFormatType.UPC_A, "03600029145")
        assertNull(upcErr)
        assertEquals("036000291452", upcA)
    }

    @Test
    fun `qr svg exporter generates valid xml svg for qr and 1d barcodes`() {
        val qrSvgResult = QrSvgExporter.buildQrSvg(
            content = "https://qrlens.local/vector",
            style = QrRenderStyle(
                foregroundColor = Color.BLACK,
                backgroundColor = Color.WHITE,
                gradientEndColor = Color.BLUE,
                frameLabel = "SCAN ME"
            )
        )
        assertTrue(qrSvgResult.isSuccess)
        val qrSvg = qrSvgResult.getOrThrow()
        assertTrue(qrSvg.contains("<svg"))
        assertTrue(qrSvg.contains("<linearGradient"))
        assertTrue(qrSvg.contains("SCAN ME"))
        assertTrue(qrSvg.trim().endsWith("</svg>"))

        val barcodeSvgResult = QrSvgExporter.build1DBarcodeSvg(
            content = "9780134685991",
            format = BarcodeFormatType.EAN_13,
            customLabel = "Book SKU"
        )
        assertTrue(barcodeSvgResult.isSuccess)
        val barcodeSvg = barcodeSvgResult.getOrThrow()
        assertTrue(barcodeSvg.contains("<svg"))
        assertTrue(barcodeSvg.contains("Book SKU"))
        assertTrue(barcodeSvg.trim().endsWith("</svg>"))
    }
}
