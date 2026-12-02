package com.qrlens.dip

import com.qrlens.dip.barcode.AppLinkPayload
import com.qrlens.dip.barcode.BarcodeChecksumValidator
import com.qrlens.dip.barcode.BarcodeContentParser
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.CalendarPayload
import com.qrlens.dip.barcode.ContactPayload
import com.qrlens.dip.barcode.EmailPayload
import com.qrlens.dip.barcode.GeoPayload
import com.qrlens.dip.barcode.PaymentPayload
import com.qrlens.dip.barcode.PhonePayload
import com.qrlens.dip.barcode.ProductPayload
import com.qrlens.dip.barcode.SemanticSubtype
import com.qrlens.dip.barcode.SmsPayload
import com.qrlens.dip.barcode.SocialPayload
import com.qrlens.dip.barcode.TextPayload
import com.qrlens.dip.barcode.UrlPayload
import com.qrlens.dip.barcode.WifiEncryption
import com.qrlens.dip.barcode.WifiPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarcodeContentParserTest {

    @Test
    fun `parses https and bare domain urls`() {
        val httpsResult = BarcodeContentParser.parse("https://developer.android.com/jetpack", BarcodeFormatType.QR_CODE)
        assertTrue(httpsResult.payload is UrlPayload)
        val urlPayload = httpsResult.payload as UrlPayload
        assertEquals("developer.android.com", urlPayload.domain)
        assertEquals("https", urlPayload.scheme)

        val bareResult = BarcodeContentParser.parse("www.example.org/docs", BarcodeFormatType.QR_CODE)
        assertTrue(bareResult.payload is UrlPayload)
        assertEquals("https://www.example.org/docs", (bareResult.payload as UrlPayload).url)
    }

    @Test
    fun `parses wifi qr with escaped delimiters`() {
        val raw = """WIFI:T:WPA;S:Office\;Net;P:Pass\:123\;!;H:true;;"""
        val res = BarcodeContentParser.parse(raw, BarcodeFormatType.QR_CODE)
        assertTrue(res.payload is WifiPayload)
        val wifi = res.payload as WifiPayload
        assertEquals("Office;Net", wifi.ssid)
        assertEquals("Pass:123;!", wifi.password)
        assertEquals(WifiEncryption.WPA, wifi.encryptionType)
        assertTrue(wifi.isHidden)
    }

    @Test
    fun `parses vcard and mecard contacts`() {
        val vcard = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Ada Lovelace
            ORG:Analytical Engines
            TEL:+15550199
            EMAIL:ada@example.com
            END:VCARD
        """.trimIndent()
        val vcardRes = BarcodeContentParser.parse(vcard, BarcodeFormatType.QR_CODE).payload as ContactPayload
        assertEquals("Ada Lovelace", vcardRes.fullName)
        assertEquals("Analytical Engines", vcardRes.organization)
        assertEquals(listOf("+15550199"), vcardRes.phones)
        assertEquals(listOf("ada@example.com"), vcardRes.emails)

        val mecard = "MECARD:N:Turing,Alan;TEL:0123456;EMAIL:alan@bletchley.org;;"
        val mecardRes = BarcodeContentParser.parse(mecard, BarcodeFormatType.QR_CODE).payload as ContactPayload
        assertEquals("Alan Turing", mecardRes.fullName)
        assertEquals(listOf("0123456"), mecardRes.phones)
    }

    @Test
    fun `parses calendar vevent`() {
        val ical = """
            BEGIN:VEVENT
            SUMMARY:Inventory Audit
            DTSTART:20261205T090000
            DTEND:20261205T103000
            LOCATION:Warehouse B
            DESCRIPTION:Annual barcode count
            END:VEVENT
        """.trimIndent()
        val event = BarcodeContentParser.parse(ical, BarcodeFormatType.QR_CODE).payload as CalendarPayload
        assertEquals("Inventory Audit", event.summary)
        assertEquals("Warehouse B", event.location)
        assertTrue(event.startMillis != null)
    }

    @Test
    fun `parses email sms phone and geo payloads`() {
        val email = BarcodeContentParser.parse("mailto:hi@test.com?subject=Hello&body=World", BarcodeFormatType.QR_CODE).payload as EmailPayload
        assertEquals("hi@test.com", email.recipient)
        assertEquals("Hello", email.subject)
        assertEquals("World", email.body)

        val sms = BarcodeContentParser.parse("smsto:+14155550100:On my way", BarcodeFormatType.QR_CODE).payload as SmsPayload
        assertEquals("+14155550100", sms.phoneNumber)
        assertEquals("On my way", sms.message)

        val phone = BarcodeContentParser.parse("tel:+14155550100", BarcodeFormatType.QR_CODE).payload as PhonePayload
        assertEquals("+14155550100", phone.phoneNumber)

        val geo = BarcodeContentParser.parse("geo:37.4220,-122.0841?q=HQ", BarcodeFormatType.QR_CODE).payload as GeoPayload
        assertEquals(37.4220, geo.latitude, 0.0001)
        assertEquals(-122.0841, geo.longitude, 0.0001)
        assertEquals("HQ", geo.queryLabel)
    }

    @Test
    fun `classifies ean13 isbn13 jan and plain text`() {
        val isbn = BarcodeContentParser.parse("9780134685991", BarcodeFormatType.EAN_13).payload as ProductPayload
        assertEquals(SemanticSubtype.ISBN_13, isbn.semanticSubtype)

        val jan = BarcodeContentParser.parse("4901234567890", BarcodeFormatType.EAN_13).payload as ProductPayload
        assertEquals(SemanticSubtype.JAN, jan.semanticSubtype)

        val text = BarcodeContentParser.parse("Shelf A-14 Bin 3", BarcodeFormatType.CODE_128).payload as TextPayload
        assertEquals("Shelf A-14 Bin 3", text.text)
    }

    @Test
    fun `parses social app link and payment payloads`() {
        val ig = BarcodeContentParser.parse("https://instagram.com/qrlens_app", BarcodeFormatType.QR_CODE).payload as SocialPayload
        assertEquals("Instagram", ig.platform)
        assertEquals("@qrlens_app", ig.handle)

        val gh = BarcodeContentParser.parse("https://github.com/octocat", BarcodeFormatType.QR_CODE).payload as SocialPayload
        assertEquals("GitHub", gh.platform)
        assertEquals("octocat", gh.handle)

        val x = BarcodeContentParser.parse("https://x.com/androiddev", BarcodeFormatType.QR_CODE).payload as SocialPayload
        assertEquals("X / Twitter", x.platform)
        assertEquals("@androiddev", x.handle)

        val play = BarcodeContentParser.parse("https://play.google.com/store/apps/details?id=com.qrlens.dip", BarcodeFormatType.QR_CODE).payload as AppLinkPayload
        assertEquals("Google Play", play.storeName)
        assertEquals("com.qrlens.dip", play.packageOrAppId)

        val market = BarcodeContentParser.parse("market://details?id=com.qrlens.dip", BarcodeFormatType.QR_CODE).payload as AppLinkPayload
        assertEquals("Google Play", market.storeName)
        assertEquals("com.qrlens.dip", market.packageOrAppId)

        val upi = BarcodeContentParser.parse("upi://pay?pa=shop@upi&pn=Coffee%20Bar&am=150.00&cu=INR&tn=Latte", BarcodeFormatType.QR_CODE).payload as PaymentPayload
        assertEquals("UPI", upi.schemeLabel)
        assertEquals("shop@upi", upi.payeeAddress)
        assertEquals("Coffee Bar", upi.payeeName)
        assertEquals("150.00", upi.amount)
        assertEquals("INR", upi.currency)

        val btc = BarcodeContentParser.parse("bitcoin:bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh?amount=0.015", BarcodeFormatType.QR_CODE).payload as PaymentPayload
        assertEquals("BITCOIN", btc.schemeLabel)
        assertEquals("0.015", btc.amount)
        assertEquals("BTC", btc.currency)

        val sepa = """
            BCD
            002
            1
            SCT
            COBADEFFXXX
            Acme GmbH
            DE89370400440532013000
            EUR42.50
            
            
            Invoice 104
        """.trimIndent()
        val sepaRes = BarcodeContentParser.parse(sepa, BarcodeFormatType.QR_CODE).payload as PaymentPayload
        assertEquals("SEPA Transfer", sepaRes.schemeLabel)
        assertEquals("DE89370400440532013000", sepaRes.payeeAddress)
        assertEquals("Acme GmbH", sepaRes.payeeName)
        assertEquals("42.50", sepaRes.amount)
        assertEquals("EUR", sepaRes.currency)
    }

    @Test
    fun `validates barcode checksums for ean8 ean13 upca upce and itf14`() {
        // Mod-10 computation
        assertEquals(1, BarcodeChecksumValidator.computeMod10CheckDigit("978013468599"))

        // EAN-13 valid & invalid
        val validEan13 = BarcodeChecksumValidator.validate("9780134685991", BarcodeFormatType.EAN_13)
        assertTrue(validEan13.isApplicable && validEan13.isValid)
        val badEan13 = BarcodeChecksumValidator.validate("9780134685999", BarcodeFormatType.EAN_13)
        assertTrue(badEan13.isApplicable && !badEan13.isValid)
        assertEquals(1, badEan13.expectedCheckDigit)

        // EAN-8 valid & invalid
        val validEan8 = BarcodeChecksumValidator.validate("96385074", BarcodeFormatType.EAN_8)
        assertTrue(validEan8.isValid)
        val badEan8 = BarcodeChecksumValidator.validate("96385070", BarcodeFormatType.EAN_8)
        assertFalse(badEan8.isValid)

        // UPC-A valid & invalid
        val validUpcA = BarcodeChecksumValidator.validate("036000291452", BarcodeFormatType.UPC_A)
        assertTrue(validUpcA.isValid)
        val badUpcA = BarcodeChecksumValidator.validate("036000291459", BarcodeFormatType.UPC_A)
        assertFalse(badUpcA.isValid)

        // UPC-E valid & invalid
        val validUpcE = BarcodeChecksumValidator.validate("04252614", BarcodeFormatType.UPC_E)
        assertTrue(validUpcE.isValid)
        val badUpcE = BarcodeChecksumValidator.validate("04252619", BarcodeFormatType.UPC_E)
        assertFalse(badUpcE.isValid)

        // ITF-14 valid & invalid
        val validItf14 = BarcodeChecksumValidator.validate("10012345678902", BarcodeFormatType.ITF)
        assertTrue(validItf14.isValid)
        val badItf14 = BarcodeChecksumValidator.validate("10012345678909", BarcodeFormatType.ITF)
        assertFalse(badItf14.isValid)
    }
}
